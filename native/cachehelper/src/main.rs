//! CLI entry point for the CacheManager root helper.
//!
//! Usage:
//!   cachehelper scan
//!   cachehelper clean <package> [<package>...]
//!   cachehelper --version

use std::io;

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let code = match args.first().map(String::as_str) {
        Some("scan") => run_scan(),
        Some("clean") => run_clean(&args[1..]),
        Some("--version") | Some("-V") => {
            println!("cachehelper {}", env!("CARGO_PKG_VERSION"));
            0
        }
        _ => {
            eprintln!("usage: cachehelper scan | clean <package>...");
            2
        }
    };
    std::process::exit(code);
}

fn run_scan() -> i32 {
    let stdout = io::stdout();
    let mut out = io::BufWriter::new(stdout.lock());
    match cachehelper::scan_to(&mut out) {
        Ok(()) => 0,
        Err(e) => {
            eprintln!("cachehelper: scan failed: {}", e);
            2
        }
    }
}

fn run_clean(pkgs: &[String]) -> i32 {
    if pkgs.is_empty() {
        eprintln!("usage: cachehelper clean <package>...");
        return 2;
    }
    let stdout = io::stdout();
    let mut out = io::BufWriter::new(stdout.lock());
    cachehelper::clean_to(pkgs, &mut out);
    0
}
