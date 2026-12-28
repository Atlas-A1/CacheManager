//! Core logic of the native root helper used by CacheManager.
//!
//! The helper is executed through `su` (it needs root to read and clear other
//! apps' cache directories).  It deliberately has no external dependencies so
//! it can be compiled quickly on a phone.
//!
//! Two commands are supported:
//!
//! * `scan`  - prints `package<TAB>bytes` for every package that has at least
//!   one existing cache directory, followed by `@@SCAN_END@@`.
//! * `clean <pkg>...` - clears the *contents* of the four known cache
//!   directories for each valid package and prints `@@S:<n>:<pkg>` /
//!   `@@P:<n>:<pkg>` progress markers followed by `@@CLEAN_END@@`.

use std::collections::BTreeSet;
use std::fs;
use std::io::{self, Write};
use std::os::unix::fs::MetadataExt;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicUsize, Ordering};
use std::sync::mpsc;
use std::thread;

pub const SCAN_END: &str = "@@SCAN_END@@";
pub const CLEAN_END: &str = "@@CLEAN_END@@";

/// Parent directories searched for cache folders, together with the cache
/// folder names that are measured inside each package directory.
const SCAN_ROOTS: &[(&str, &[&str])] = &[
    ("/data/data", &["cache", "code_cache"]),
    ("/data/user_de/0", &["cache"]),
    ("/data/media/0/Android/data", &["cache"]),
];

/// Returns true when `pkg` is a syntactically valid Android package name.
/// Mirrors `CleanRules.isValidPackage` on the Java side (and also rejects
/// `android`, matching [`CleanRules`]'s extra guard).
pub fn is_valid_pkg(pkg: &str) -> bool {
    if pkg.is_empty() || pkg == "android" || pkg.len() > 255 {
        return false;
    }
    let mut segments = 0usize;
    for seg in pkg.split('.') {
        if seg.is_empty() {
            return false;
        }
        if !seg
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'_')
        {
            return false;
        }
        segments += 1;
    }
    segments >= 2
}

/// The four cache directories the app has always cleared for each package.
pub fn cache_dirs_for(pkg: &str) -> [PathBuf; 4] {
    let base = Path::new("/data/data").join(pkg);
    let user_de = Path::new("/data/user_de/0").join(pkg);
    let external = Path::new("/data/media/0/Android/data").join(pkg);
    [
        base.join("cache"),
        base.join("code_cache"),
        user_de.join("cache"),
        external.join("cache"),
    ]
}

/// True when `path` exists and is a real directory (not a symlink).
fn is_real_dir(path: &Path) -> bool {
    match fs::symlink_metadata(path) {
        Ok(m) => m.file_type().is_dir(),
        Err(_) => false,
    }
}

/// Sums allocated blocks (`st_blocks * 512`) below `path`, including the
/// directory entries themselves, without ever following symbolic links.
/// This matches what `du -sk` counts.
fn accumulate_blocks(path: &Path, total: &mut u64) {
    let meta = match fs::symlink_metadata(path) {
        Ok(m) => m,
        Err(_) => return,
    };
    *total = total.saturating_add(meta.blocks().saturating_mul(512));
    if meta.file_type().is_dir() {
        if let Ok(entries) = fs::read_dir(path) {
            for entry in entries.flatten() {
                accumulate_blocks(&entry.path(), total);
            }
        }
    }
}

/// Disk usage of a single cache directory in KiB (1 KiB blocks), rounded up
/// exactly like `du -sk`.  Returns 0 when the directory is missing or is a
/// symlink (symlinks themselves are not followed).
pub fn dir_size_kib(path: &Path) -> u64 {
    match fs::symlink_metadata(path) {
        Ok(m) => {
            if !m.file_type().is_dir() {
                return 0;
            }
        }
        Err(_) => return 0,
    }
    let mut blocks = 0u64;
    accumulate_blocks(path, &mut blocks);
    blocks.saturating_add(1023) / 1024
}

/// Total cache size of a package in bytes, matching the old `du -sk` pipeline
/// (each cache folder is rounded up to KiB separately, then converted to bytes).
pub fn pkg_cache_bytes(pkg: &str) -> u64 {
    let mut kib = 0u64;
    for dir in cache_dirs_for(pkg) {
        kib = kib.saturating_add(dir_size_kib(&dir));
    }
    kib.saturating_mul(1024)
}

/// Lists valid package directory names inside `parent` that contain at least
/// one real cache subdirectory from `subdirs`.  Symbolic links are ignored.
fn collect_pkg_names(parent: &Path, subdirs: &[&str]) -> Vec<String> {
    let mut out = Vec::new();
    let entries = match fs::read_dir(parent) {
        Ok(e) => e,
        Err(_) => return out,
    };
    for entry in entries.flatten() {
        // DirEntry::file_type does not follow symlinks.
        let is_dir = match entry.file_type() {
            Ok(t) => t.is_dir(),
            Err(_) => continue,
        };
        if !is_dir {
            continue;
        }
        let name = entry.file_name();
        let pkg = match name.to_str() {
            Some(s) => s,
            None => continue,
        };
        if !is_valid_pkg(pkg) {
            continue;
        }
        if subdirs.iter().any(|sub| is_real_dir(&entry.path().join(sub))) {
            out.push(pkg.to_string());
        }
    }
    out.sort();
    out
}

/// Discovers all packages that currently have at least one cache directory.
fn discover_packages() -> io::Result<Vec<String>> {
    // Without root /data/data is unreadable; report that as an error so the
    // Java side can fall back to its legacy shell script.
    fs::read_dir("/data/data").map_err(|e| {
        io::Error::new(
            e.kind(),
            format!("cannot read /data/data (root required): {}", e),
        )
    })?;

    let mut names = BTreeSet::new();
    for (parent, subdirs) in SCAN_ROOTS {
        for name in collect_pkg_names(Path::new(parent), subdirs) {
            names.insert(name);
        }
    }
    Ok(names.into_iter().collect())
}

/// Writes the scan protocol to `out` in parallel.  Each line is
/// `package<TAB>bytes`, followed by the [`SCAN_END`] sentinel.
pub fn scan_to<W: Write>(out: &mut W) -> io::Result<()> {
    let packages = discover_packages()?;
    let sizes = measure_packages(&packages);
    for (pkg, bytes) in packages.iter().zip(sizes.iter()) {
        writeln!(out, "{}\t{}", pkg, bytes)?;
    }
    writeln!(out, "{}", SCAN_END)?;
    out.flush()
}

fn measure_packages(packages: &[String]) -> Vec<u64> {
    let n = packages.len();
    let mut sizes = vec![0u64; n];
    if n == 0 {
        return sizes;
    }
    let cpus = thread::available_parallelism()
        .map(|v| v.get())
        .unwrap_or(1)
        .clamp(1, 8);
    let workers = cpus.min(n);
    let next = AtomicUsize::new(0);
    let (tx, rx) = mpsc::channel::<(usize, u64)>();
    let all_done = thread::scope(|scope| {
        for _ in 0..workers {
            let tx = tx.clone();
            let next = &next;
            scope.spawn(move || loop {
                let i = next.fetch_add(1, Ordering::Relaxed);
                if i >= packages.len() {
                    break;
                }
                let bytes = pkg_cache_bytes(&packages[i]);
                if tx.send((i, bytes)).is_err() {
                    break;
                }
            });
        }
        drop(tx);
        for (i, bytes) in rx {
            if i < n {
                sizes[i] = bytes;
            }
        }
    });
    let _ = all_done;
    sizes
}

/// Removes everything inside `dir` while keeping `dir` itself.  Symbolic
/// links are never followed: a link inside the cache is removed as a link,
/// and a cache directory that is itself a symlink is left untouched.
/// `fs::remove_dir_all` on Unix uses `openat(O_NOFOLLOW)` internally, so the
/// directory removal is race-safe as well.
pub fn clear_dir_contents(dir: &Path) {
    if !is_real_dir(dir) {
        return;
    }
    let entries = match fs::read_dir(dir) {
        Ok(e) => e,
        Err(_) => return,
    };
    for entry in entries.flatten() {
        let path = entry.path();
        let is_dir = match fs::symlink_metadata(&path) {
            Ok(m) => m.file_type().is_dir(),
            Err(_) => continue,
        };
        if is_dir {
            let _ = fs::remove_dir_all(&path);
        } else {
            let _ = fs::remove_file(&path);
        }
    }
}

/// Clears all four cache directories of a single package.
pub fn clear_pkg(pkg: &str) {
    for dir in cache_dirs_for(pkg) {
        clear_dir_contents(&dir);
    }
}

/// Runs the clean protocol, calling `clear` for every valid package (which
/// lets tests inject a fake clearer).  Invalid package names are skipped
/// without consuming a progress index, mirroring `CleanRules.buildScript`.
pub fn clean_with<W: Write, F: FnMut(&str)>(pkgs: &[String], out: &mut W, mut clear: F) {
    let mut n = 0usize;
    for pkg in pkgs {
        if !is_valid_pkg(pkg) {
            continue;
        }
        n += 1;
        let _ = writeln!(out, "@@S:{}:{}", n, pkg);
        let _ = out.flush();
        clear(pkg);
        let _ = writeln!(out, "@@P:{}:{}", n, pkg);
        let _ = out.flush();
    }
    let _ = writeln!(out, "{}", CLEAN_END);
    let _ = out.flush();
}

/// Writes the clean protocol to `out`, actually clearing the cache folders.
pub fn clean_to<W: Write>(pkgs: &[String], out: &mut W) {
    clean_with(pkgs, out, clear_pkg);
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Cursor;
    use std::os::unix::fs::symlink;

    fn temp_root(tag: &str) -> PathBuf {
        let dir = std::env::temp_dir().join(format!(
            "cachehelper-test-{}-{}",
            tag,
            std::process::id()
        ));
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(&dir).unwrap();
        dir
    }

    fn write_file(path: &Path, bytes: usize) {
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent).unwrap();
        }
        fs::write(path, vec![b'x'; bytes]).unwrap();
    }

    #[test]
    fn validates_package_names_like_java() {
        assert!(is_valid_pkg("com.example.app"));
        assert!(is_valid_pkg("com.a_b.c1"));
        assert!(is_valid_pkg("a.b"));
        assert!(!is_valid_pkg(""));
        assert!(!is_valid_pkg("android"));
        assert!(!is_valid_pkg("single"));
        assert!(!is_valid_pkg("com..app"));
        assert!(!is_valid_pkg(".com.app"));
        assert!(!is_valid_pkg("com.app."));
        assert!(!is_valid_pkg("com/app"));
        assert!(!is_valid_pkg("com.a-b"));
        assert!(!is_valid_pkg("com.app\nrm"));
        assert!(!is_valid_pkg("../data"));
        assert!(!is_valid_pkg("com.تطبيق"));
    }

    #[test]
    fn counts_blocks_without_following_symlinks() {
        let root = temp_root("size");
        let cache = root.join("cache");
        write_file(&cache.join("a.bin"), 8192);
        write_file(&cache.join("sub/b.bin"), 4096);
        let outside = root.join("outside");
        write_file(&outside.join("big.bin"), 4 * 1024 * 1024);
        symlink(&outside, cache.join("link_to_outside")).unwrap();
        symlink(outside.join("big.bin"), cache.join("link_to_file")).unwrap();

        let size = dir_size_kib(&cache);
        // 12 KiB of real data plus metadata blocks, nowhere near the 4 MiB target.
        assert!(size >= 12, "size too small: {}", size);
        assert!(size < 1024, "symlink target was followed: {}", size);

        // A symlink passed as the cache directory itself is not followed.
        let link_cache = root.join("link_cache");
        symlink(&outside, &link_cache).unwrap();
        assert_eq!(dir_size_kib(&link_cache), 0);
        // Missing paths are 0.
        assert_eq!(dir_size_kib(&root.join("missing")), 0);

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn collects_only_real_package_dirs_with_cache() {
        let root = temp_root("collect");
        write_file(&root.join("com.a.app/cache/x"), 10);
        write_file(&root.join("com.b.app/code_cache/y"), 10);
        write_file(&root.join("com.c.app/files/z"), 10);
        write_file(&root.join("not_a_pkg/cache/z"), 10);
        let real_target = root.join("target");
        fs::create_dir_all(&real_target).unwrap();
        fs::create_dir_all(&root.join("com.d.app")).unwrap();
        symlink(&real_target, root.join("com.d.app/cache")).unwrap();
        symlink(&root.join("com.a.app"), root.join("com.link.app")).unwrap();

        let names = collect_pkg_names(&root, &["cache", "code_cache"]);
        assert_eq!(names, vec!["com.a.app".to_string(), "com.b.app".to_string()]);

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn clearing_keeps_dir_and_symlink_targets() {
        let root = temp_root("clear");
        let cache = root.join("cache");
        write_file(&cache.join("a.bin"), 100);
        write_file(&cache.join("sub/b.bin"), 100);
        let sentinel_dir = root.join("sentinel");
        write_file(&sentinel_dir.join("keep.txt"), 32);
        symlink(&sentinel_dir, cache.join("link_dir")).unwrap();
        symlink(sentinel_dir.join("keep.txt"), cache.join("link_file")).unwrap();

        clear_dir_contents(&cache);

        assert!(cache.is_dir(), "cache dir itself must stay");
        assert_eq!(fs::read_dir(&cache).unwrap().count(), 0, "cache must be empty");
        assert!(sentinel_dir.join("keep.txt").is_file(), "symlink target was deleted");
        assert_eq!(fs::read(&sentinel_dir.join("keep.txt")).unwrap(), vec![b'x'; 32]);

        // A cache path that is itself a symlink is not touched.
        let link_cache = root.join("link_cache");
        symlink(&sentinel_dir, &link_cache).unwrap();
        clear_dir_contents(&link_cache);
        assert!(sentinel_dir.join("keep.txt").is_file());

        let _ = fs::remove_dir_all(&root);
    }

    #[test]
    fn clean_protocol_matches_java_markers() {
        let pkgs = vec![
            "com.a.app".to_string(),
            "bad/pkg".to_string(),
            "android".to_string(),
            "com.b.app".to_string(),
        ];
        let mut out = Cursor::new(Vec::new());
        let mut cleared = Vec::new();
        clean_with(&pkgs, &mut out, |pkg| cleared.push(pkg.to_string()));
        assert_eq!(cleared, vec!["com.a.app".to_string(), "com.b.app".to_string()]);
        let text = String::from_utf8(out.into_inner()).unwrap();
        assert_eq!(
            text,
            "@@S:1:com.a.app\n@@P:1:com.a.app\n@@S:2:com.b.app\n@@P:2:com.b.app\n@@CLEAN_END@@\n"
        );
    }
}
