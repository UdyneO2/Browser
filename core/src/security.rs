use url::Url;

/// http:// -> https://. Local/private hosts and non-http schemes are left alone.
pub fn upgrade_https(input: &str) -> String {
    let Ok(mut u) = Url::parse(input) else { return input.to_string() };
    if u.scheme() != "http" {
        return input.to_string();
    }
    let host = u.host_str().unwrap_or("");
    if host == "localhost" || host.ends_with(".local") || host.ends_with(".localhost") {
        return input.to_string();
    }
    if let Ok(ip) = host.trim_matches(['[', ']']).parse::<std::net::IpAddr>() {
        let private = match ip {
            std::net::IpAddr::V4(v) => v.is_private() || v.is_loopback() || v.is_link_local(),
            std::net::IpAddr::V6(v) => v.is_loopback(),
        };
        if private {
            return input.to_string();
        }
    }
    // Explicit :80 means "default http port"; drop it so https uses 443.
    if u.port() == Some(80) {
        let _ = u.set_port(None);
    }
    if u.set_scheme("https").is_err() {
        return input.to_string();
    }
    u.to_string()
}

/// Turns address-bar text into a URL: URLs stay URLs, hosts get https://, anything else is a search.
/// `search_template` contains `%s`.
pub fn normalize_input(input: &str, search_template: &str) -> String {
    let s = input.trim();
    if s.is_empty() {
        return String::new();
    }
    if let Ok(u) = Url::parse(s) {
        if matches!(u.scheme(), "http" | "https" | "file" | "about" | "data" | "content") && (u.has_host() || u.scheme() != "http" && u.scheme() != "https") {
            return s.to_string();
        }
    }
    let has_space = s.contains(char::is_whitespace);
    let looks_host = !has_space
        && (s.contains('.') || s.starts_with("localhost") || s.parse::<std::net::IpAddr>().is_ok())
        && !s.ends_with('.');
    if looks_host {
        if let Ok(u) = Url::parse(&format!("https://{s}")) {
            if u.host_str().is_some() {
                return upgrade_https(&format!("http://{s}")).replace("http://", "https://");
            }
        }
    }
    let q: String = url::form_urlencoded::byte_serialize(s.as_bytes()).collect();
    search_template.replace("%s", &q)
}

const MEDIA_EXT: &[&str] = &[
    "mp4", "m4v", "webm", "mkv", "mov", "avi", "3gp", "mp3", "m4a", "aac", "ogg", "opus", "flac", "wav", "m3u8", "mpd", "ts",
];

pub fn looks_like_media(url: &str, mime: &str) -> bool {
    let m = mime.to_ascii_lowercase();
    if m.starts_with("video/") || m.starts_with("audio/") || m.contains("mpegurl") || m.contains("dash+xml") {
        return true;
    }
    if let Ok(u) = Url::parse(url) {
        if let Some(ext) = u.path().rsplit('.').next() {
            return MEDIA_EXT.contains(&ext.to_ascii_lowercase().as_str());
        }
    }
    false
}

fn sanitize(name: &str) -> String {
    let cleaned: String = name
        .chars()
        .map(|c| if c.is_control() || "/\\:*?\"<>|".contains(c) { '_' } else { c })
        .collect();
    let t = cleaned.trim().trim_matches('.').to_string();
    if t.is_empty() { "download".into() } else { t.chars().take(120).collect() }
}

/// File name from Content-Disposition (filename*= / filename=) or the URL path.
pub fn file_name_from(url: &str, content_disposition: &str) -> String {
    let cd = content_disposition;
    if let Some(i) = cd.to_ascii_lowercase().find("filename*=") {
        let v = cd[i + 10..].split(';').next().unwrap_or("").trim();
        let v = v.rsplit("''").next().unwrap_or(v);
        let dec = percent_decode(v);
        if !dec.is_empty() {
            return sanitize(&dec);
        }
    }
    if let Some(i) = cd.to_ascii_lowercase().find("filename=") {
        let v = cd[i + 9..].split(';').next().unwrap_or("").trim().trim_matches('"');
        if !v.is_empty() {
            return sanitize(v);
        }
    }
    if let Ok(u) = Url::parse(url) {
        if let Some(seg) = u.path_segments().and_then(|s| s.last()) {
            let d = percent_decode(seg);
            if !d.is_empty() {
                return sanitize(&d);
            }
        }
        if let Some(h) = u.host_str() {
            return sanitize(h);
        }
    }
    "download".into()
}

fn percent_decode(s: &str) -> String {
    let b = s.as_bytes();
    let mut out = Vec::with_capacity(b.len());
    let mut i = 0;
    while i < b.len() {
        if b[i] == b'%' && i + 2 < b.len() {
            if let Ok(v) = u8::from_str_radix(&s[i + 1..i + 3], 16) {
                out.push(v);
                i += 3;
                continue;
            }
        }
        out.push(b[i]);
        i += 1;
    }
    String::from_utf8_lossy(&out).into_owned()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn upgrades_public_http_only() {
        assert_eq!(upgrade_https("http://example.com/a?b=1"), "https://example.com/a?b=1");
        assert_eq!(upgrade_https("http://example.com:80/"), "https://example.com/");
        assert_eq!(upgrade_https("http://localhost:8080/"), "http://localhost:8080/");
        assert_eq!(upgrade_https("http://192.168.1.5/"), "http://192.168.1.5/");
        assert_eq!(upgrade_https("https://example.com/"), "https://example.com/");
        assert_eq!(upgrade_https("ftp://example.com/"), "ftp://example.com/");
        assert_eq!(upgrade_https("garbage"), "garbage");
    }

    #[test]
    fn address_bar_input() {
        let t = "https://duckduckgo.com/?q=%s";
        assert_eq!(normalize_input("https://a.com/x", t), "https://a.com/x");
        assert_eq!(normalize_input("a.com/x", t), "https://a.com/x");
        assert_eq!(normalize_input("kucing lucu", t), "https://duckduckgo.com/?q=kucing+lucu");
        assert_eq!(normalize_input("rust", t), "https://duckduckgo.com/?q=rust");
        assert_eq!(normalize_input("  ", t), "");
        assert_eq!(normalize_input("about:blank", t), "about:blank");
    }

    #[test]
    fn media_detection() {
        assert!(looks_like_media("https://a.com/v.MP4?x=1", ""));
        assert!(looks_like_media("https://a.com/stream", "application/vnd.apple.mpegurl"));
        assert!(looks_like_media("https://a.com/x", "video/webm"));
        assert!(!looks_like_media("https://a.com/index.html", "text/html"));
    }

    #[test]
    fn file_names() {
        assert_eq!(file_name_from("https://a.com/dir/file%20one.zip?x=1", ""), "file one.zip");
        assert_eq!(file_name_from("https://a.com/x", "attachment; filename=\"r.pdf\""), "r.pdf");
        assert_eq!(file_name_from("https://a.com/x", "attachment; filename*=UTF-8''na%C3%AFve.txt"), "naïve.txt");
        assert_eq!(file_name_from("https://a.com/x", "attachment; filename=\"../../etc/passwd\""), "_.._etc_passwd");
        assert!(!file_name_from("https://a.com/x", "filename=\"../../etc/passwd\"").contains('/'));
    }
}
