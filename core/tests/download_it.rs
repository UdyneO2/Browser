use std::sync::atomic::{AtomicUsize, Ordering::SeqCst};
use std::sync::Arc;
use std::time::{Duration, Instant};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;
use udyneos_core::{Core, DownloadRequest};

fn data(n: usize) -> Arc<Vec<u8>> {
    Arc::new((0..n).map(|i| ((i * 31 + i / 7) % 251) as u8).collect())
}

struct Srv {
    port: u16,
    ranged: Arc<AtomicUsize>,
}

/// Minimal HTTP server. `ranges`: honour Range. `delay_ms`: pause between 16 KiB writes.
fn serve(rt: &tokio::runtime::Handle, body: Arc<Vec<u8>>, ranges: bool, delay_ms: u64) -> Srv {
    let std_l = std::net::TcpListener::bind("127.0.0.1:0").unwrap();
    std_l.set_nonblocking(true).unwrap();
    let port = std_l.local_addr().unwrap().port();
    let ranged = Arc::new(AtomicUsize::new(0));
    let r2 = ranged.clone();
    rt.spawn(async move {
        let l = TcpListener::from_std(std_l).unwrap();
        loop {
            let (mut s, _) = l.accept().await.unwrap();
            let body = body.clone();
            let r2 = r2.clone();
            tokio::spawn(async move {
                let mut buf = vec![0u8; 4096];
                let mut req = Vec::new();
                while !req.windows(4).any(|w| w == b"\r\n\r\n") {
                    let n = s.read(&mut buf).await.unwrap_or(0);
                    if n == 0 {
                        return;
                    }
                    req.extend_from_slice(&buf[..n]);
                }
                let text = String::from_utf8_lossy(&req).to_lowercase();
                let total = body.len();
                let range = text.lines().find_map(|l| l.strip_prefix("range: bytes=")).and_then(|v| {
                    let (a, b) = v.trim().split_once('-')?;
                    Some((a.parse::<usize>().ok()?, b.parse::<usize>().ok()?))
                });
                let (head, slice) = match (ranges, range) {
                    (true, Some((a, b))) => {
                        r2.fetch_add(1, SeqCst);
                        let b = b.min(total - 1);
                        (
                            format!("HTTP/1.1 206 Partial Content\r\nContent-Range: bytes {a}-{b}/{total}\r\nContent-Length: {}\r\nConnection: close\r\n\r\n", b - a + 1),
                            &body[a..=b],
                        )
                    }
                    _ => (format!("HTTP/1.1 200 OK\r\nContent-Length: {total}\r\nConnection: close\r\n\r\n"), &body[..]),
                };
                if s.write_all(head.as_bytes()).await.is_err() {
                    return;
                }
                for c in slice.chunks(16 * 1024) {
                    if s.write_all(c).await.is_err() {
                        return;
                    }
                    if delay_ms > 0 {
                        tokio::time::sleep(Duration::from_millis(delay_ms)).await;
                    }
                }
            });
        }
    });
    Srv { port, ranged }
}

fn req(port: u16, dest: &std::path::Path, segments: u32) -> DownloadRequest {
    DownloadRequest {
        url: format!("http://127.0.0.1:{port}/file.bin"),
        dest_path: dest.to_string_lossy().into(),
        segments,
        user_agent: "UdyneosTest".into(),
        cookie: String::new(),
        referer: String::new(),
    }
}

fn wait_status(core: &Core, id: &str, want: &str, secs: u64) -> udyneos_core::DownloadInfo {
    let t0 = Instant::now();
    loop {
        let i = core.download_info(id.into()).unwrap();
        if i.status == want {
            return i;
        }
        if i.status == "failed" && want != "failed" {
            panic!("download failed: {}", i.error);
        }
        assert!(t0.elapsed() < Duration::from_secs(secs), "timeout waiting for {want}, now {} ({}/{})", i.status, i.downloaded_bytes, i.total_bytes);
        std::thread::sleep(Duration::from_millis(20));
    }
}

fn tmp(name: &str) -> std::path::PathBuf {
    let d = std::env::temp_dir().join(format!("udy-{name}-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&d);
    std::fs::create_dir_all(&d).unwrap();
    d
}

// The server runs on its own runtime so the Core runtime is exercised exactly as in the app.
fn server_rt() -> tokio::runtime::Runtime {
    tokio::runtime::Builder::new_multi_thread().worker_threads(2).enable_all().build().unwrap()
}

#[test]
fn multi_segment_download_is_byte_exact() {
    let srt = server_rt();
    let body = data(3 * 1024 * 1024 + 123);
    let srv = serve(srt.handle(), body.clone(), true, 0);
    let dir = tmp("seg");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let dest = dir.join("out/file.bin");
    let id = core.download_start(req(srv.port, &dest, 4)).unwrap();
    let info = wait_status(&core, &id, "completed", 20);
    assert_eq!(info.total_bytes, body.len() as u64);
    assert_eq!(info.downloaded_bytes, body.len() as u64);
    assert_eq!(info.segments, 4);
    assert_eq!(info.segment_fractions, vec![1.0f32; 4]);
    assert!(info.resumable);
    assert_eq!(std::fs::read(&dest).unwrap(), *body);
    // 1 probe + 4 segment requests
    assert_eq!(srv.ranged.load(SeqCst), 5);
}

#[test]
fn falls_back_to_single_stream_without_range_support() {
    let srt = server_rt();
    let body = data(700_000);
    let srv = serve(srt.handle(), body.clone(), false, 0);
    let dir = tmp("norange");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let dest = dir.join("f.bin");
    let id = core.download_start(req(srv.port, &dest, 8)).unwrap();
    let info = wait_status(&core, &id, "completed", 20);
    assert!(!info.resumable);
    assert_eq!(info.segments, 1);
    assert_eq!(std::fs::read(&dest).unwrap(), *body);
}

#[test]
fn pause_then_resume_completes_correctly() {
    let srt = server_rt();
    let body = data(2 * 1024 * 1024);
    let srv = serve(srt.handle(), body.clone(), true, 8); // ~2 MiB over 2 segments, slow enough to pause
    let dir = tmp("pause");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let dest = dir.join("f.bin");
    let id = core.download_start(req(srv.port, &dest, 2)).unwrap();
    // wait until some bytes arrived
    let t0 = Instant::now();
    while core.download_info(id.clone()).unwrap().downloaded_bytes < 100_000 {
        assert!(t0.elapsed() < Duration::from_secs(10));
        std::thread::sleep(Duration::from_millis(10));
    }
    core.download_pause(id.clone()).unwrap();
    std::thread::sleep(Duration::from_millis(300));
    let p = core.download_info(id.clone()).unwrap();
    assert_eq!(p.status, "paused");
    assert!(p.downloaded_bytes > 0 && p.downloaded_bytes < body.len() as u64, "partial: {}", p.downloaded_bytes);
    assert_eq!(p.segment_fractions.len(), 2);
    assert!(p.segment_fractions.iter().all(|f| (0.0..1.0).contains(f)), "{:?}", p.segment_fractions);
    let frozen = p.downloaded_bytes;
    std::thread::sleep(Duration::from_millis(300));
    assert_eq!(core.download_info(id.clone()).unwrap().downloaded_bytes, frozen, "must not progress while paused");
    core.download_resume(id.clone()).unwrap();
    let done = wait_status(&core, &id, "completed", 30);
    assert_eq!(done.downloaded_bytes, body.len() as u64);
    assert_eq!(std::fs::read(&dest).unwrap(), *body);
}

#[test]
fn survives_restart_and_resumes_from_saved_progress() {
    let srt = server_rt();
    let body = data(2 * 1024 * 1024);
    let srv = serve(srt.handle(), body.clone(), true, 8);
    let dir = tmp("restart");
    let state: String = dir.join("state").to_string_lossy().into();
    let dest = dir.join("f.bin");
    let id;
    let saved;
    {
        let core = Core::new(state.clone()).unwrap();
        id = core.download_start(req(srv.port, &dest, 2)).unwrap();
        while core.download_info(id.clone()).unwrap().downloaded_bytes < 200_000 {
            std::thread::sleep(Duration::from_millis(10));
        }
        core.download_pause(id.clone()).unwrap();
        std::thread::sleep(Duration::from_millis(300));
        saved = core.download_info(id.clone()).unwrap().downloaded_bytes;
        assert!(saved > 0);
    } // Core dropped: "app killed"
    let core = Core::new(state).unwrap();
    let listed = core.download_list();
    assert_eq!(listed.len(), 1);
    assert_eq!(listed[0].status, "paused");
    assert_eq!(listed[0].downloaded_bytes, saved, "progress must persist");
    core.download_resume(id.clone()).unwrap();
    wait_status(&core, &id, "completed", 30);
    assert_eq!(std::fs::read(&dest).unwrap(), *body);
}

#[test]
fn cancel_removes_partial_file() {
    let srt = server_rt();
    let srv = serve(srt.handle(), data(2 * 1024 * 1024), true, 8);
    let dir = tmp("cancel");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let dest = dir.join("f.bin");
    let id = core.download_start(req(srv.port, &dest, 2)).unwrap();
    while core.download_info(id.clone()).unwrap().downloaded_bytes < 50_000 {
        std::thread::sleep(Duration::from_millis(10));
    }
    core.download_cancel(id.clone(), true).unwrap();
    assert_eq!(core.download_info(id).unwrap().status, "cancelled");
    let t0 = Instant::now();
    while dest.exists() {
        assert!(t0.elapsed() < Duration::from_secs(5), "partial file not deleted");
        std::thread::sleep(Duration::from_millis(20));
    }
}

#[test]
fn http_error_marks_failed_and_bad_input_is_rejected() {
    let srt = server_rt();
    // nothing listens on this port
    let dead = std::net::TcpListener::bind("127.0.0.1:0").unwrap().local_addr().unwrap().port();
    let dir = tmp("err");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let id = core.download_start(req(dead, &dir.join("x.bin"), 2)).unwrap();
    let i = wait_status(&core, &id, "failed", 20);
    assert!(!i.error.is_empty());
    let mut bad = req(dead, &dir.join("y.bin"), 2);
    bad.url = "file:///etc/passwd".into();
    assert!(core.download_start(bad).is_err());
    let mut bad = req(dead, &dir.join("y.bin"), 2);
    bad.url = "nonsense".into();
    assert!(core.download_start(bad).is_err());
    assert!(core.download_info("nope".into()).is_err());
    drop(srt);
}

#[test]
fn speed_limit_slows_transfer() {
    let srt = server_rt();
    let body = data(600_000);
    let srv = serve(srt.handle(), body.clone(), true, 0);
    let dir = tmp("limit");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    core.download_set_speed_limit(200_000); // ~3 s for 600 KB
    let t0 = Instant::now();
    let id = core.download_start(req(srv.port, &dir.join("f.bin"), 2)).unwrap();
    wait_status(&core, &id, "completed", 30);
    assert!(t0.elapsed() >= Duration::from_millis(1500), "took only {:?}", t0.elapsed());
    assert_eq!(std::fs::read(dir.join("f.bin")).unwrap(), *body);
}

// ---------------------------------------------------------------- proxy

fn http_roundtrip(addr: &str, req: &[u8]) -> Vec<u8> {
    use std::io::{Read, Write};
    let mut s = std::net::TcpStream::connect(addr).unwrap();
    s.set_read_timeout(Some(Duration::from_secs(5))).unwrap();
    s.write_all(req).unwrap();
    let mut out = Vec::new();
    let _ = s.read_to_end(&mut out);
    out
}

#[test]
fn proxy_tunnels_connect_and_forwards_plain_http() {
    let srt = server_rt();
    let body = data(5000);
    let srv = serve(srt.handle(), body.clone(), true, 0);
    let dir = tmp("proxy");
    let core = Core::new(dir.join("state").to_string_lossy().into()).unwrap();
    let pport = core.proxy_start().unwrap();
    assert_eq!(core.proxy_start().unwrap(), pport, "idempotent");
    let paddr = format!("127.0.0.1:{pport}");

    // Plain HTTP via absolute URI; "localhost" must be resolved by our resolver.
    let r = http_roundtrip(&paddr, format!("GET http://localhost:{}/x HTTP/1.1\r\nHost: localhost:{}\r\nProxy-Connection: keep-alive\r\n\r\n", srv.port, srv.port).as_bytes());
    let text = String::from_utf8_lossy(&r);
    assert!(text.starts_with("HTTP/1.1 200 OK"), "{}", &text[..text.len().min(80)]);
    assert!(r.ends_with(&body[..]), "body mismatch");

    // CONNECT tunnel: after the 200 the bytes must flow through unchanged.
    let r = http_roundtrip(&paddr, format!("CONNECT 127.0.0.1:{} HTTP/1.1\r\nHost: 127.0.0.1:{}\r\n\r\nGET /t HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n", srv.port, srv.port).as_bytes());
    let text = String::from_utf8_lossy(&r);
    assert!(text.starts_with("HTTP/1.1 200 Connection Established"), "{}", &text[..text.len().min(80)]);
    assert!(r.ends_with(&body[..]));

    // Unreachable target -> 502, junk -> 400.
    let dead = std::net::TcpListener::bind("127.0.0.1:0").unwrap().local_addr().unwrap().port();
    let r = http_roundtrip(&paddr, format!("CONNECT 127.0.0.1:{dead} HTTP/1.1\r\n\r\n").as_bytes());
    assert!(String::from_utf8_lossy(&r).starts_with("HTTP/1.1 502"));
    let r = http_roundtrip(&paddr, b"nonsense\r\n\r\n");
    assert!(String::from_utf8_lossy(&r).starts_with("HTTP/1.1 400"));
}
