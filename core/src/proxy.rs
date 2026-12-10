//! Loopback HTTP/CONNECT proxy. The WebView is pointed at it (ProxyController) so that
//! every connection the browser makes resolves names through our secure DNS.

use crate::dns::SharedResolver;
use std::io;
use std::net::IpAddr;
use std::sync::Arc;
use std::time::Duration;
use tokio::io::{copy_bidirectional, AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};

pub async fn bind() -> io::Result<(TcpListener, u16)> {
    let l = TcpListener::bind("127.0.0.1:0").await?;
    let port = l.local_addr()?.port();
    Ok((l, port))
}

pub async fn serve(l: TcpListener, dns: Arc<SharedResolver>) {
    loop {
        let Ok((s, _)) = l.accept().await else { continue };
        let dns = dns.clone();
        tokio::spawn(async move {
            let _ = handle(s, dns).await;
        });
    }
}

async fn connect(dns: &SharedResolver, host: &str, port: u16) -> io::Result<TcpStream> {
    let mut ips = dns.lookup(host).await.map_err(|e| io::Error::new(io::ErrorKind::Other, e.to_string()))?;
    ips.sort_by_key(|ip: &IpAddr| ip.is_ipv6()); // IPv4 first
    let mut last = io::Error::new(io::ErrorKind::NotFound, "no addresses");
    for ip in ips {
        match tokio::time::timeout(Duration::from_secs(8), TcpStream::connect((ip, port))).await {
            Ok(Ok(s)) => {
                let _ = s.set_nodelay(true);
                return Ok(s);
            }
            Ok(Err(e)) => last = e,
            Err(_) => last = io::Error::new(io::ErrorKind::TimedOut, "connect timeout"),
        }
    }
    Err(last)
}

fn split_host_port(t: &str, default: u16) -> Option<(String, u16)> {
    if let Some(rest) = t.strip_prefix('[') {
        let (h, tail) = rest.split_once(']')?;
        let port = tail.strip_prefix(':').map(|p| p.parse().ok()).unwrap_or(Some(default))?;
        return Some((h.to_string(), port));
    }
    match t.rsplit_once(':') {
        Some((h, p)) => Some((h.to_string(), p.parse().ok()?)),
        None => Some((t.to_string(), default)),
    }
}

async fn handle(mut client: TcpStream, dns: Arc<SharedResolver>) -> io::Result<()> {
    let mut buf = Vec::with_capacity(2048);
    let mut tmp = [0u8; 2048];
    let end = loop {
        if let Some(p) = buf.windows(4).position(|w| w == b"\r\n\r\n") {
            break p + 4;
        }
        if buf.len() > 32 * 1024 {
            return Ok(());
        }
        let n = client.read(&mut tmp).await?;
        if n == 0 {
            return Ok(());
        }
        buf.extend_from_slice(&tmp[..n]);
    };
    let head = String::from_utf8_lossy(&buf[..end]).to_string();
    let leftover = buf[end..].to_vec();
    let mut lines = head.split("\r\n");
    let first = lines.next().unwrap_or("");
    let mut parts = first.split_whitespace();
    let (method, target) = match (parts.next(), parts.next()) {
        (Some(m), Some(t)) => (m.to_string(), t.to_string()),
        _ => return bad(&mut client, "400 Bad Request").await,
    };

    if method.eq_ignore_ascii_case("CONNECT") {
        let Some((host, port)) = split_host_port(&target, 443) else {
            return bad(&mut client, "400 Bad Request").await;
        };
        let mut up = match connect(&dns, &host, port).await {
            Ok(s) => s,
            Err(_) => return bad(&mut client, "502 Bad Gateway").await,
        };
        client.write_all(b"HTTP/1.1 200 Connection Established\r\n\r\n").await?;
        if !leftover.is_empty() {
            up.write_all(&leftover).await?;
        }
        let _ = copy_bidirectional(&mut client, &mut up).await;
        return Ok(());
    }

    // Plain HTTP with an absolute URI.
    let Ok(u) = url::Url::parse(&target) else {
        return bad(&mut client, "400 Bad Request").await;
    };
    if u.scheme() != "http" {
        return bad(&mut client, "400 Bad Request").await;
    }
    let host = u.host_str().unwrap_or("").to_string();
    let port = u.port().unwrap_or(80);
    let mut path = u.path().to_string();
    if let Some(q) = u.query() {
        path.push('?');
        path.push_str(q);
    }
    let mut out = format!("{method} {path} HTTP/1.1\r\n");
    for l in lines {
        if l.is_empty() {
            continue;
        }
        let name = l.split(':').next().unwrap_or("").to_ascii_lowercase();
        if matches!(name.as_str(), "proxy-connection" | "connection" | "proxy-authorization" | "keep-alive") {
            continue;
        }
        out.push_str(l);
        out.push_str("\r\n");
    }
    out.push_str("Connection: close\r\n\r\n");
    let mut up = match connect(&dns, &host, port).await {
        Ok(s) => s,
        Err(_) => return bad(&mut client, "502 Bad Gateway").await,
    };
    up.write_all(out.as_bytes()).await?;
    if !leftover.is_empty() {
        up.write_all(&leftover).await?;
    }
    let _ = copy_bidirectional(&mut client, &mut up).await;
    Ok(())
}

async fn bad(c: &mut TcpStream, status: &str) -> io::Result<()> {
    c.write_all(format!("HTTP/1.1 {status}\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").as_bytes()).await
}
