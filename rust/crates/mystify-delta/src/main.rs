use mystify_delta::{apply_delta_file, create_delta_file, sha256_file};
use std::path::PathBuf;
use std::process::ExitCode;

fn main() -> ExitCode {
    let args: Vec<String> = std::env::args().collect();
    let res = match args.get(1).map(String::as_str) {
        Some("diff") if args.len() == 5 => {
            let old_p = PathBuf::from(&args[2]);
            let new_p = PathBuf::from(&args[3]);
            let out_p = PathBuf::from(&args[4]);
            create_delta_file(&old_p, &new_p, &out_p)
                .and_then(|r| serde_json::to_string(&r).map_err(|e| e.to_string()))
        }
        Some("patch") if args.len() >= 5 && args.len() <= 7 => {
            let old_p = PathBuf::from(&args[2]);
            let patch_p = PathBuf::from(&args[3]);
            let out_p = PathBuf::from(&args[4]);
            let exp_patch = args.get(5).map(String::as_str);
            let exp_target = args.get(6).map(String::as_str);
            apply_delta_file(&old_p, &patch_p, &out_p, exp_patch, exp_target)
                .and_then(|r| serde_json::to_string(&r).map_err(|e| e.to_string()))
        }
        Some("sha256") if args.len() == 3 => sha256_file(&PathBuf::from(&args[2])),
        _ => {
            eprintln!("Usage:");
            eprintln!("  mystify-delta diff <old_apk> <new_apk> <out_delta>");
            eprintln!("  mystify-delta patch <old_apk> <delta> <out_apk> [expected_patch_sha256] [expected_target_sha256]");
            eprintln!("  mystify-delta sha256 <file>");
            return ExitCode::from(2);
        }
    };

    match res {
        Ok(out) => {
            println!("{out}");
            ExitCode::SUCCESS
        }
        Err(err) => {
            eprintln!("error: {err}");
            ExitCode::FAILURE
        }
    }
}
