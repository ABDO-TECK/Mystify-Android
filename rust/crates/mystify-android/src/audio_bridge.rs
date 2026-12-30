//! Audio Studio JNI bridge: 6/12-band parametric EQ, 8 audio effects, real-time pitch shifter,
//! 32-band FFT spectrum analyzer, transitions/normalization, and beat-matched Mix planning.

use mystify_core::mix::{
    self, Beatmatch, FxStyle, Grid, LoopStyle, Preset, Song, Transition,
};
use mystify_player::{Blend, EqBlend, EqConfig, EqEffect, FilterBlend, Spectrum, VolumeBlend};
use serde::{Deserialize, Serialize};
use std::sync::Mutex;

/// Number of logarithmically spaced spectrum bars published to Compose.
pub const SPECTRUM_BARS: usize = 32;

/// Number of points emitted for the live biquad EQ frequency response curve.
pub const CURVE_POINTS: usize = 32;

fn log_edges<const N: usize>(min_hz: f32, max_hz: f32) -> [f32; N] {
    let denom = (N - 1) as f32;
    let ratio = max_hz / min_hz;
    std::array::from_fn(|i| min_hz * ratio.powf(i as f32 / denom))
}

/// Logarithmically spaced FFT bin edges from 30 Hz to 16 kHz.
pub fn spectrum_edges() -> [f32; SPECTRUM_BARS + 1] {
    log_edges(30.0, 16_000.0)
}

/// Per-session FFT spectrum state (kept inside `ActiveAuth` behind a `Mutex`).
pub struct VisualizerState {
    spectrum: Spectrum,
    edges: [f32; SPECTRUM_BARS + 1],
    levels: [f32; SPECTRUM_BARS],
}

impl Default for VisualizerState {
    fn default() -> Self {
        Self {
            spectrum: Spectrum::default(),
            edges: spectrum_edges(),
            levels: [0.0; SPECTRUM_BARS],
        }
    }
}

impl VisualizerState {
    /// Reads the latest post-EQ, pre-volume FFT magnitudes into 32 normalized `0..=1` bars.
    pub fn sample(&mut self, eq: &mystify_player::EqShared) -> [f32; SPECTRUM_BARS] {
        self.spectrum.read(eq, &self.edges, &mut self.levels);
        self.levels
    }
}

/// Wire JSON configuration for EQ, audio effects, and real-time pitch shift.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(default)]
pub struct EqConfigJson {
    pub enabled: bool,
    pub pro_mode: bool,
    pub gains: [f32; 12],
    pub auto_preamp: bool,
    pub preamp_db: f32,
    pub effect_index: usize,
    pub pitch_semitones: f32,
    pub pitch_current_only: bool,
}

impl Default for EqConfigJson {
    fn default() -> Self {
        Self {
            enabled: false,
            pro_mode: false,
            gains: [0.0; 12],
            auto_preamp: true,
            preamp_db: 0.0,
            effect_index: 0,
            pitch_semitones: 0.0,
            pitch_current_only: false,
        }
    }
}

impl EqConfigJson {
    pub fn to_core(&self) -> EqConfig {
        let clamped_gains = self.gains.map(|g| if g.is_finite() { g.clamp(-6.0, 6.0) } else { 0.0 });
        let preamp = if self.auto_preamp {
            None
        } else {
            let db = if self.preamp_db.is_finite() {
                self.preamp_db.clamp(-18.0, 6.0)
            } else {
                0.0
            };
            Some(db)
        };
        let pitch = if self.pitch_semitones.is_finite() {
            self.pitch_semitones.clamp(-12.0, 12.0)
        } else {
            0.0
        };
        EqConfig {
            enabled: self.enabled,
            gains: clamped_gains,
            preamp,
            effect: EqEffect::from_index(self.effect_index),
            pitch_semitones: pitch,
            pitch_current_only: self.pitch_current_only,
        }
    }
}

/// Evaluates the exact biquad filter cascade response across 32 log-spaced frequencies (20 Hz..18 kHz).
pub fn response_curve(cfg: &EqConfig, sample_rate: f32) -> Vec<f32> {
    let freqs: [f32; CURVE_POINTS] = log_edges(20.0, 18_000.0);
    let mut out = vec![0.0f32; CURVE_POINTS];
    if !cfg.enabled {
        return out;
    }
    cfg.response_db(sample_rate.max(1000.0), &freqs, &mut out);
    for v in &mut out {
        if !v.is_finite() {
            *v = 0.0;
        }
    }
    out
}

/// Wire JSON configuration for global playback transitions and loudness normalization.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(default)]
pub struct TransitionsConfigJson {
    pub gapless: bool,
    pub crossfade_ms: u64,
    pub smart_crossfade: bool,
    pub manual_crossfade: bool,
    pub normalize_lufs: Option<f32>,
}

impl Default for TransitionsConfigJson {
    fn default() -> Self {
        Self {
            gapless: true,
            crossfade_ms: 0,
            smart_crossfade: false,
            manual_crossfade: false,
            normalize_lufs: None,
        }
    }
}

/// Wire JSON configuration for a single pair Mix transition between two tracks.
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(default)]
pub struct MixPairConfigJson {
    pub context_uri: String,
    pub from_uri: String,
    pub from_duration_ms: u64,
    pub to_uri: String,
    pub to_duration_ms: u64,
    pub preset: Option<String>,
    pub bars: u8,
    pub volume: String,
    pub eq: String,
    pub filter: String,
    pub effect: String,
    pub looping: String,
    pub beatmatch: String,
}

impl Default for MixPairConfigJson {
    fn default() -> Self {
        Self {
            context_uri: String::new(),
            from_uri: String::new(),
            from_duration_ms: 0,
            to_uri: String::new(),
            to_duration_ms: 0,
            preset: Some("blend".to_string()),
            bars: 8,
            volume: "Overlap".to_string(),
            eq: "EqSwap".to_string(),
            filter: "None".to_string(),
            effect: "none".to_string(),
            looping: "none".to_string(),
            beatmatch: "auto".to_string(),
        }
    }
}

pub fn parse_preset(name: &str) -> Option<Preset> {
    match name.trim().to_ascii_lowercase().as_str() {
        "fade" => Some(Preset::Fade),
        "rise" => Some(Preset::Rise),
        "blend" => Some(Preset::Blend),
        "wave" => Some(Preset::Wave),
        "melt" => Some(Preset::Melt),
        "slam" => Some(Preset::Slam),
        "dissolve" => Some(Preset::Dissolve),
        "surge" => Some(Preset::Surge),
        "afterglow" => Some(Preset::Afterglow),
        "no_transition" | "notransition" => Some(Preset::NoTransition),
        _ => None,
    }
}

pub fn parse_volume(name: &str) -> VolumeBlend {
    match name.trim().to_ascii_lowercase().as_str() {
        "linear" => VolumeBlend::Linear,
        "overlap" => VolumeBlend::Overlap,
        "cut" => VolumeBlend::Cut,
        "fadeinfadeout" | "fade_in_fade_out" => VolumeBlend::FadeInFadeOut,
        "cutinfadeout" | "cut_in_fade_out" => VolumeBlend::CutInFadeOut,
        "fadeincutout" | "fade_in_cut_out" => VolumeBlend::FadeInCutOut,
        "fadeinfastout" | "fade_in_fast_out" => VolumeBlend::FadeInFastOut,
        "slowinfastout" | "slow_in_fast_out" => VolumeBlend::SlowInFastOut,
        "switcheroo" => VolumeBlend::Switcheroo,
        _ => VolumeBlend::Smooth,
    }
}

pub fn parse_eq_blend(name: &str) -> EqBlend {
    match name.trim().to_ascii_lowercase().as_str() {
        "bassswap" | "bass_swap" => EqBlend::BassSwap,
        "rise" => EqBlend::Rise,
        "eqswap" | "eq_swap" => EqBlend::EqSwap,
        "bassswapatend" | "bass_swap_at_end" => EqBlend::BassSwapAtEnd,
        "bassswapatstart" | "bass_swap_at_start" => EqBlend::BassSwapAtStart,
        "basscuts" | "bass_cuts" => EqBlend::BassCuts,
        "nobass" | "no_bass" => EqBlend::NoBass,
        "startfadeout" | "start_fade_out" => EqBlend::StartFadeOut,
        "bassfadeout" | "bass_fade_out" => EqBlend::BassFadeOut,
        _ => EqBlend::None,
    }
}

pub fn parse_filter_blend(name: &str) -> FilterBlend {
    match name.trim().to_ascii_lowercase().as_str() {
        "lowpass" | "low_pass" => FilterBlend::LowPass,
        "highpass" | "high_pass" => FilterBlend::HighPass,
        "lowpassin" | "low_pass_in" => FilterBlend::LowPassIn,
        "highpassin" | "high_pass_in" => FilterBlend::HighPassIn,
        "lowpassinlowpass" | "low_pass_in_low_pass" => FilterBlend::LowPassInLowPass,
        "lowpassinhighpass" | "low_pass_in_high_pass" => FilterBlend::LowPassInHighPass,
        "highpassinhighpass" | "high_pass_in_high_pass" => FilterBlend::HighPassInHighPass,
        "highpassinlowpass" | "high_pass_in_low_pass" => FilterBlend::HighPassInLowPass,
        "highpasshalf" | "high_pass_half" => FilterBlend::HighPassHalf,
        "noiseoutend" | "noise_out_end" => FilterBlend::NoiseOutEnd,
        _ => FilterBlend::None,
    }
}

pub fn parse_fx_style(name: &str) -> FxStyle {
    match name.trim().to_ascii_lowercase().as_str() {
        "reverb_out_centre" => FxStyle::ReverbOutCentre,
        "reverb_cut_end" => FxStyle::ReverbCutEnd,
        "reverb_out_end" => FxStyle::ReverbOutEnd,
        "echo_half_cut_end" => FxStyle::EchoHalfCutEnd,
        "echo_half_out_end" => FxStyle::EchoHalfOutEnd,
        "echo3_q_cut_end" | "echo_3q_cut_end" => FxStyle::Echo3QCutEnd,
        "echo3_q_out_end" | "echo_3q_out_end" => FxStyle::Echo3QOutEnd,
        "echo1_cut_end" | "echo_1_cut_end" => FxStyle::Echo1CutEnd,
        "echo1_out_end" | "echo_1_out_end" => FxStyle::Echo1OutEnd,
        "delay_half_cut_end" => FxStyle::DelayHalfCutEnd,
        "delay3_q_cut_end" | "delay_3q_cut_end" => FxStyle::Delay3QCutEnd,
        _ => FxStyle::None,
    }
}

pub fn parse_loop_style(name: &str) -> LoopStyle {
    match name.trim().to_ascii_lowercase().as_str() {
        "one_beat" => LoopStyle::OneBeat,
        "two_beat" => LoopStyle::TwoBeat,
        "four_beat" => LoopStyle::FourBeat,
        "eight_beat" => LoopStyle::EightBeat,
        "sixteen_beat" => LoopStyle::SixteenBeat,
        "halving_end" => LoopStyle::HalvingEnd,
        _ => LoopStyle::None,
    }
}

pub fn parse_beatmatch(name: &str) -> Beatmatch {
    match name.trim().to_ascii_lowercase().as_str() {
        "on" => Beatmatch::On,
        "off" => Beatmatch::Off,
        _ => Beatmatch::Auto,
    }
}

/// Plans a concrete DSP [`Blend`] using Spotify tempo/grid analysis when available.
pub fn build_blend(
    cfg: &MixPairConfigJson,
    from_bpm: f32,
    to_bpm: f32,
    from_grid: Option<&Grid>,
    to_grid: Option<&Grid>,
) -> Option<Blend> {
    let preset = cfg.preset.as_deref().and_then(parse_preset);
    if preset == Some(Preset::NoTransition) {
        return None;
    }
    let bars = match cfg.bars {
        2 | 4 | 8 | 16 => cfg.bars,
        _ => 8,
    };
    let transition = Transition {
        bars,
        volume: parse_volume(&cfg.volume),
        eq: parse_eq_blend(&cfg.eq),
        filter: parse_filter_blend(&cfg.filter),
        preset,
        effect: parse_fx_style(&cfg.effect),
        looping: parse_loop_style(&cfg.looping),
        beatmatch: parse_beatmatch(&cfg.beatmatch),
        ..Default::default()
    };
    let a = Song {
        duration_ms: cfg.from_duration_ms,
        bpm: from_bpm,
        grid: from_grid,
    };
    let b = Song {
        duration_ms: cfg.to_duration_ms,
        bpm: to_bpm,
        grid: to_grid,
    };
    mix::plan(&a, &b, Some(&transition))
}

/// Helper constructor for `ActiveAuth::visualizer`.
pub fn new_visualizer() -> Mutex<VisualizerState> {
    Mutex::new(VisualizerState::default())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn spectrum_edges_are_strictly_monotonic() {
        let edges = spectrum_edges();
        assert_eq!(edges.len(), SPECTRUM_BARS + 1);
        assert!((edges[0] - 30.0).abs() < 0.01);
        assert!((edges[SPECTRUM_BARS] - 16_000.0).abs() < 1.0);
        for w in edges.windows(2) {
            assert!(w[1] > w[0]);
        }
    }

    #[test]
    fn eq_config_json_converts_and_clamps_correctly() {
        let json = EqConfigJson {
            enabled: true,
            pro_mode: true,
            gains: [10.0, 5.0, -9.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 3.0],
            auto_preamp: false,
            preamp_db: -25.0,
            effect_index: 7,
            pitch_semitones: 18.0,
            pitch_current_only: true,
        };
        let core = json.to_core();
        assert!(core.enabled);
        assert_eq!(core.gains[0], 6.0);
        assert_eq!(core.gains[2], -6.0);
        assert_eq!(core.preamp, Some(-18.0));
        assert_eq!(core.effect, EqEffect::Reverb);
        assert_eq!(core.pitch_semitones, 12.0);
        assert!(core.pitch_current_only);

        let curve = response_curve(&core, 48_000.0);
        assert_eq!(curve.len(), CURVE_POINTS);
        assert!(curve.iter().all(|v| v.is_finite()));

        // Auto preamp with bass boost yields >0 dB net low-frequency tilt vs high mids.
        let boost = EqConfigJson {
            enabled: true,
            auto_preamp: true,
            gains: [6.0, 5.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
            ..Default::default()
        }
        .to_core();
        let boost_curve = response_curve(&boost, 48_000.0);
        assert!(boost_curve[2] > boost_curve[20]);
    }

    #[test]
    fn build_blend_handles_presets_and_no_transition() {
        for preset_name in ["fade", "rise", "blend", "wave"] {
            let cfg = MixPairConfigJson {
                from_duration_ms: 180_000,
                to_duration_ms: 180_000,
                preset: Some(preset_name.to_string()),
                bars: 8,
                ..Default::default()
            };
            let blend = build_blend(&cfg, 120.0, 120.0, None, None);
            assert!(blend.is_some(), "expected blend for preset {preset_name}");
            assert!(blend.unwrap().length_ms >= 250);
        }

        let none_cfg = MixPairConfigJson {
            from_duration_ms: 180_000,
            to_duration_ms: 180_000,
            preset: Some("no_transition".to_string()),
            ..Default::default()
        };
        assert!(build_blend(&none_cfg, 120.0, 120.0, None, None).is_none());
    }
}
