//! Permanent Rust Stress, Concurrency & Latency test suite (Phase 9+ Constitution Gate).

#[cfg(test)]
mod tests {
    use crate::audio_bridge::{response_curve, EqConfigJson, VisualizerState};
    use crate::{engine_info_json, playplay_self_test, PlayerSnapshotJson};
    use mystify_player::PlayerState;
    use std::sync::{Arc, Mutex};
    use std::thread;
    use std::time::Instant;

    #[test]
    fn stress_concurrent_playplay_v5_self_tests() {
        let start = Instant::now();
        let handles: Vec<_> = (0..8)
            .map(|_| thread::spawn(|| playplay_self_test().expect("PlayPlay v5 under contention")))
            .collect();
        for h in handles {
            h.join().expect("thread finished");
        }
        let elapsed_ms = start.elapsed().as_millis();
        eprintln!("stress_concurrent_playplay_v5: 8 threads in {elapsed_ms} ms");
        assert!(elapsed_ms < 30_000, "PlayPlay contention too slow: {elapsed_ms} ms");
    }

    #[test]
    fn stress_dsp_eq_curve_and_fft_visualizer_bounds() {
        let vis = Arc::new(Mutex::new(VisualizerState::default()));
        let eq_shared = Arc::new(mystify_player::EqShared::default());

        let start = Instant::now();
        let handles: Vec<_> = (0..6)
            .map(|t| {
                let vis = Arc::clone(&vis);
                let eq_shared = Arc::clone(&eq_shared);
                thread::spawn(move || {
                    for i in 0..400usize {
                        let gain = (((i + t * 13) % 13) as f32) - 6.0;
                        let cfg = EqConfigJson {
                            enabled: true,
                            pro_mode: true,
                            gains: [gain; 12],
                            auto_preamp: i % 2 == 0,
                            preamp_db: if i % 5 == 0 { f32::NAN } else { -2.0 },
                            effect_index: i % 8,
                            pitch_semitones: ((i % 25) as f32) - 12.0,
                            pitch_current_only: false,
                        }
                        .to_core();
                        let curve = response_curve(&cfg, 48_000.0);
                        assert_eq!(curve.len(), 32);
                        assert!(curve.iter().all(|v| v.is_finite() && *v >= -48.0 && *v <= 48.0));

                        if i % 4 == 0 {
                            let mut guard = vis.lock().expect("visualizer mutex");
                            let bars = guard.sample(&eq_shared);
                            assert!(bars.iter().all(|b| b.is_finite() && *b >= 0.0 && *b <= 1.5));
                        }
                    }
                })
            })
            .collect();

        for h in handles {
            h.join().expect("DSP stress thread joined");
        }
        let elapsed_ms = start.elapsed().as_millis();
        eprintln!("stress_dsp_eq_curve_and_fft: 2400 iterations across 6 threads in {elapsed_ms} ms");
        assert!(elapsed_ms < 15_000, "DSP stress exceeded latency budget: {elapsed_ms} ms");
    }

    #[test]
    fn stress_jni_json_serialization_burst() {
        let start = Instant::now();
        let state = PlayerState::default();
        for _ in 0..2_000 {
            let info = engine_info_json();
            assert!(info.contains("binary-delta"));
            let snap_json = serde_json::to_string(&PlayerSnapshotJson::from(&state)).unwrap();
            let parsed: PlayerSnapshotJson = serde_json::from_str(&snap_json).unwrap();
            assert_eq!(parsed.repeat, "off");
        }
        let elapsed_ms = start.elapsed().as_millis();
        eprintln!("stress_jni_json_serialization: 2000 round-trips in {elapsed_ms} ms");
        assert!(elapsed_ms < 10_000, "JSON serialization burst too slow: {elapsed_ms} ms");
    }

    #[test]
    fn stress_delta_header_rejection_under_fuzz_burst() {
        let dir = tempfile::tempdir().unwrap();
        let file = dir.path().join("fuzz.delta");
        let mut seed = 0xdead_beef_cafe_babeu64;
        for case in 0..64 {
            let len = (case * 3) % 160;
            let mut buf = vec![0u8; len];
            for b in &mut buf {
                seed = seed.wrapping_mul(6364136223846793005).wrapping_add(1);
                *b = (seed >> 56) as u8;
            }
            if case % 5 == 0 && buf.len() >= 4 {
                buf[0..4].copy_from_slice(mystify_delta::MAGIC);
            }
            std::fs::write(&file, &buf).unwrap();
            let _ = mystify_delta::inspect_delta_header(&file);
        }
    }
}
