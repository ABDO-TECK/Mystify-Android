//! Short-lived tap after equalizer and effect, before the volume. No FFT, locks or allocation in the callback.
use crate::eq::EqShared;
use std::sync::atomic::{AtomicU32, AtomicU64, AtomicUsize, Ordering};
use symphonia::core::dsp::{complex::Complex, fft::Fft};

const N: usize = 4096;
const CAP: usize = N * 2;
#[derive(Debug)]
pub(crate) struct Tap {
    ring: Box<[AtomicU64]>,
    head: AtomicUsize,
    lease: AtomicU32,
}
impl Default for Tap {
    fn default() -> Self {
        Self {
            ring: (0..CAP).map(|_| AtomicU64::new(0)).collect(),
            head: AtomicUsize::new(0),
            lease: AtomicU32::new(0),
        }
    }
}
impl Tap {
    pub fn requested(&self) -> bool {
        self.lease
            .try_update(Ordering::Acquire, Ordering::Relaxed, |n| n.checked_sub(1))
            .is_ok()
    }
    pub fn push(&self, frame: &[f32]) {
        let raw_l = frame.first().copied().unwrap_or(0.0);
        let raw_r = frame.get(1).copied().unwrap_or(raw_l);
        let l = if raw_l.is_finite() { raw_l } else { 0.0 }.to_bits() as u64;
        let r = if raw_r.is_finite() { raw_r } else { 0.0 }.to_bits() as u64;
        let h = self.head.load(Ordering::Relaxed);
        self.ring[h % CAP].store(l | (r << 32), Ordering::Relaxed);
        self.head.store(h.wrapping_add(1), Ordering::Release);
    }
}
pub struct Spectrum {
    fft: Fft,
    bins: Vec<Complex>,
    window: Vec<f32>,
    last: usize,
    stale_reads: u32,
}
impl Default for Spectrum {
    fn default() -> Self {
        Self {
            fft: Fft::new(N),
            bins: vec![Complex::new(0., 0.); N],
            window: (0..N)
                .map(|i| 0.5 - 0.5 * (std::f32::consts::TAU * i as f32 / N as f32).cos())
                .collect(),
            last: 0,
            stale_reads: 0,
        }
    }
}
impl Spectrum {
    /// Hann window. Pack L and R into a single complex transform and sum
    /// power in conjugate bins, so out-of-phase stereo stays visible.
    pub fn read(&mut self, eq: &EqShared, edges: &[f32], levels: &mut [f32]) {
        assert_eq!(edges.len(), levels.len() + 1);
        let tap = &eq.tap;
        // 256 callbacks (~0.5–1.0s on low-latency Android AAudio bursts) avoids starving
        // the tap during minor UI/GC jitter while still sleeping promptly when hidden.
        tap.lease.store(256, Ordering::Release);
        let h = tap.head.load(Ordering::Acquire);
        if h == self.last {
            self.stale_reads = self.stale_reads.saturating_add(1);
            if self.stale_reads >= 2 {
                for v in levels.iter_mut() {
                    if !v.is_finite() {
                        *v = 0.0;
                    } else {
                        *v = (*v * 0.84).max(0.0);
                        if *v < 0.004 {
                            *v = 0.0;
                        }
                    }
                }
            }
            return;
        }
        self.stale_reads = 0;
        self.last = h;
        for i in 0..N {
            let bits = tap.ring[h.wrapping_sub(N).wrapping_add(i) % CAP].load(Ordering::Relaxed);
            let re = f32::from_bits(bits as u32);
            let im = f32::from_bits((bits >> 32) as u32);
            self.bins[i] = Complex::new(
                if re.is_finite() { re } else { 0.0 },
                if im.is_finite() { im } else { 0.0 },
            )
            .scale(self.window[i]);
        }
        self.fft.fft_inplace(&mut self.bins);
        let sr = eq.sample_rate().max(44_100) as f32;
        let per = sr / N as f32;
        let power = |k: usize| {
            let a = self.bins[k];
            let p = a.re * a.re + a.im * a.im;
            if p.is_finite() { p } else { 0.0 }
        };
        for (pair, v) in edges.windows(2).zip(levels) {
            if !v.is_finite() {
                *v = 0.0;
            }
            let start = ((pair[0] / per).round() as usize).max(1);
            let end = ((pair[1] / per).round() as usize).max(start + 1).min(N / 2);
            let p = (start..end)
                .map(|k| power(k) + power(N - k))
                .fold(0., f32::max);
            let db = 10. * (p * 4. / (N * N) as f32).max(1e-10).log10();
            let raw_t = (db + 78.) / 78.;
            let t = if raw_t.is_finite() { raw_t.clamp(0., 1.) } else { 0.0 };
            let next = *v + (t - *v) * if t > *v { 0.72 } else { 0.21 };
            *v = if next.is_finite() { next.clamp(0., 1.) } else { 0.0 };
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn locates_antiphase_tone_and_sleeps_when_hidden() {
        let eq = EqShared::new();
        let mut fft = Spectrum::default();
        let mut levels = [0.; 3];
        let edges = [20., 800., 1200., 20000.];
        assert!(!eq.tap.requested());
        fft.read(&eq, &edges, &mut levels);
        assert!(eq.tap.requested());
        for i in 0..N {
            let x = (i as f32 * std::f32::consts::TAU * 1000. / 48000.).sin() * 0.5;
            eq.tap.push(&[x, -x]);
        }
        fft.read(&eq, &edges, &mut levels);
        assert!(
            levels[1] > 0.6 && levels[0] < 0.15 && levels[2] < 0.15,
            "{levels:?}"
        );
        // Lease stays alive through >100 low-latency AAudio bursts and sleeps after 256.
        for _ in 0..120 {
            assert!(eq.tap.requested());
        }
        for _ in 0..140 {
            eq.tap.requested();
        }
        assert!(!eq.tap.requested());
    }
    #[test]
    fn sanitizes_nan_inf_and_decays_stale_reads() {
        let eq = EqShared::new();
        let mut fft = Spectrum::default();
        let mut levels = [f32::NAN, f32::INFINITY, 0.8];
        let edges = [20., 800., 1200., 20000.];
        fft.read(&eq, &edges, &mut levels);
        for i in 0..N {
            if i % 16 == 0 {
                eq.tap.push(&[f32::NAN, f32::NEG_INFINITY]);
            } else {
                let x = (i as f32 * std::f32::consts::TAU * 1000. / 48000.).sin() * 0.5;
                eq.tap.push(&[x, x]);
            }
        }
        fft.read(&eq, &edges, &mut levels);
        assert!(levels.iter().all(|v| v.is_finite() && (0.0..=1.0).contains(v)), "{levels:?}");
        assert!(levels[1] > 0.3, "expected tone energy to survive sanitized NaNs: {levels:?}");

        let peak_before = levels[1];
        for _ in 0..60 {
            fft.read(&eq, &edges, &mut levels);
        }
        assert!(levels[1] < peak_before && levels[1] == 0.0, "expected stale bars to decay cleanly to 0: {levels:?}");
    }
    #[test]
    fn level_does_not_depend_on_the_volume() {
        let level = |volume| {
            let eq = std::sync::Arc::new(EqShared::new());
            let (mut fft, mut levels) = (Spectrum::default(), [0.]);
            fft.read(&eq, &[800., 1200.], &mut levels);
            let mut fx = crate::eq::EqRuntime::new(eq.clone(), 48000., 2);
            fx.begin_buffer();
            for i in 0..N {
                let x = (i as f32 * std::f32::consts::TAU * 1000. / 48000.).sin() * 0.5;
                fx.frame(&mut [x, x], volume);
            }
            fft.read(&eq, &[800., 1200.], &mut levels);
            levels[0]
        };
        assert!(level(1.) > 0.6);
        assert_eq!(level(1.), level(0.));
    }
}
