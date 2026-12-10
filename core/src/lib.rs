//! Udyneos Browser core: ad block, secure DNS, segmented download engine.
//! Exposed to Kotlin through UniFFI (proc-macro mode).

uniffi::setup_scaffolding!();

pub mod adblock_engine;
pub mod download;
pub mod dns;
pub mod net;
pub mod proxy;
pub mod security;

use std::sync::Arc;

#[derive(Debug, thiserror::Error, uniffi::Error)]
#[uniffi(flat_error)]
pub enum CoreError {
    #[error("invalid argument: {0}")]
    Invalid(String),
    #[error("io error: {0}")]
    Io(String),
    #[error("network error: {0}")]
    Net(String),
    #[error("not found: {0}")]
    NotFound(String),
}

impl From<std::io::Error> for CoreError {
    fn from(e: std::io::Error) -> Self {
        CoreError::Io(e.to_string())
    }
}

#[derive(uniffi::Record, Clone, Debug)]
pub struct DownloadInfo {
    pub id: String,
    pub url: String,
    pub dest_path: String,
    /// queued | running | paused | completed | failed | cancelled
    pub status: String,
    pub total_bytes: u64,
    pub downloaded_bytes: u64,
    pub segments: u32,
    pub resumable: bool,
    pub error: String,
    pub speed_bps: u64,
    /// Progress of each parallel segment, 0.0..=1.0 (empty until the size is known).
    pub segment_fractions: Vec<f32>,
}

#[derive(uniffi::Record, Clone, Debug)]
pub struct DownloadRequest {
    pub url: String,
    pub dest_path: String,
    pub segments: u32,
    pub user_agent: String,
    pub cookie: String,
    pub referer: String,
}

/// Single entry point used from Kotlin.
#[derive(uniffi::Object)]
pub struct Core {
    rt: Arc<tokio::runtime::Runtime>,
    adblock: adblock_engine::AdBlock,
    dns: Arc<dns::SharedResolver>,
    downloads: download::Manager,
    proxy_port: std::sync::Mutex<Option<u16>>,
}

#[uniffi::export]
impl Core {
    #[uniffi::constructor]
    pub fn new(data_dir: String) -> Result<Arc<Self>, CoreError> {
        let rt = Arc::new(
            tokio::runtime::Builder::new_multi_thread()
                .worker_threads(2)
                .enable_all()
                .build()?,
        );
        let dns = Arc::new(dns::SharedResolver::new());
        let client = net::build_client(dns.clone())?;
        let downloads = download::Manager::new(rt.clone(), client, data_dir.into())?;
        Ok(Arc::new(Core {
            rt,
            adblock: adblock_engine::AdBlock::new(),
            dns,
            downloads,
            proxy_port: std::sync::Mutex::new(None),
        }))
    }

    // ---------- ad block ----------
    pub fn adblock_load_list(&self, text: String) -> u32 {
        self.adblock.load_list(&text)
    }
    pub fn adblock_clear(&self) {
        self.adblock.clear()
    }
    pub fn adblock_set_enabled(&self, enabled: bool) {
        self.adblock.set_enabled(enabled)
    }
    pub fn adblock_should_block(&self, url: String, source_url: String, request_type: String) -> bool {
        self.adblock.should_block(&url, &source_url, &request_type)
    }
    /// CSS that hides ad elements on the page (inject at document start).
    pub fn adblock_cosmetic_css(&self, url: String) -> String {
        self.adblock.cosmetic_css(&url)
    }
    pub fn adblock_blocked_count(&self) -> u64 {
        self.adblock.blocked_count()
    }

    // ---------- security ----------
    /// Returns the https:// form of an http:// URL; other URLs are returned unchanged.
    pub fn upgrade_https(&self, url: String) -> String {
        security::upgrade_https(&url)
    }
    pub fn normalize_input(&self, input: String, search_template: String) -> String {
        security::normalize_input(&input, &search_template)
    }
    pub fn looks_like_media(&self, url: String, mime: String) -> bool {
        security::looks_like_media(&url, &mime)
    }
    pub fn file_name_from_url(&self, url: String, content_disposition: String) -> String {
        security::file_name_from(&url, &content_disposition)
    }

    // ---------- dns ----------
    /// provider: "system" | "cloudflare" | "google" | "quad9"
    pub fn dns_set_provider(&self, provider: String) -> Result<(), CoreError> {
        self.dns.set_provider(&provider)
    }
    /// Custom DoH server: IP address, TLS server name, DoH path (e.g. "/dns-query").
    pub fn dns_set_custom_doh(&self, ip: String, server_name: String, path: String) -> Result<(), CoreError> {
        self.dns.set_custom(&ip, &server_name, &path)
    }
    pub fn dns_provider(&self) -> String {
        self.dns.provider()
    }
    pub fn dns_resolve(&self, host: String) -> Result<Vec<String>, CoreError> {
        let d = self.dns.clone();
        self.rt
            .block_on(async move { d.lookup(&host).await })
            .map(|v| v.into_iter().map(|a| a.to_string()).collect())
    }

    /// Starts (once) the loopback proxy that resolves names through the configured DNS.
    /// Returns its port; point the WebView at 127.0.0.1:<port>.
    pub fn proxy_start(&self) -> Result<u16, CoreError> {
        let mut g = self.proxy_port.lock().unwrap();
        if let Some(p) = *g {
            return Ok(p);
        }
        let dns = self.dns.clone();
        let (listener, port) = self.rt.block_on(proxy::bind())?;
        self.rt.spawn(proxy::serve(listener, dns));
        *g = Some(port);
        Ok(port)
    }

    // ---------- downloads ----------
    pub fn download_start(&self, req: DownloadRequest) -> Result<String, CoreError> {
        self.downloads.start(req)
    }
    pub fn download_pause(&self, id: String) -> Result<(), CoreError> {
        self.downloads.pause(&id)
    }
    pub fn download_resume(&self, id: String) -> Result<(), CoreError> {
        self.downloads.resume(&id)
    }
    pub fn download_cancel(&self, id: String, delete_file: bool) -> Result<(), CoreError> {
        self.downloads.cancel(&id, delete_file)
    }
    pub fn download_remove(&self, id: String) -> Result<(), CoreError> {
        self.downloads.remove(&id)
    }
    pub fn download_info(&self, id: String) -> Result<DownloadInfo, CoreError> {
        self.downloads.info(&id)
    }
    pub fn download_list(&self) -> Vec<DownloadInfo> {
        self.downloads.list()
    }
    /// 0 = unlimited.
    pub fn download_set_speed_limit(&self, bytes_per_sec: u64) {
        self.downloads.set_speed_limit(bytes_per_sec)
    }
    pub fn download_set_max_concurrent(&self, n: u32) {
        self.downloads.set_max_concurrent(n)
    }
}
