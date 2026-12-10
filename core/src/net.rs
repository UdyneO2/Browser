use crate::dns::SharedResolver;
use crate::CoreError;
use std::sync::Arc;
use std::time::Duration;

#[allow(deprecated)]
fn tls_config() -> rustls::ClientConfig {
    let mut roots = rustls::RootCertStore::empty();
    roots.extend(webpki_roots::TLS_SERVER_ROOTS.iter().cloned());
    let provider = Arc::new(rustls::crypto::ring::default_provider());
    rustls::ClientConfig::builder_with_provider(provider)
        .with_safe_default_protocol_versions()
        .expect("protocol versions")
        .with_root_certificates(roots)
        .with_no_client_auth()
}

pub fn build_client(dns: Arc<SharedResolver>) -> Result<reqwest::Client, CoreError> {
    reqwest::Client::builder()
        .use_preconfigured_tls(tls_config())
        .dns_resolver(dns)
        .connect_timeout(Duration::from_secs(15))
        .read_timeout(Duration::from_secs(30))
        .redirect(reqwest::redirect::Policy::limited(10))
        .build()
        .map_err(|e| CoreError::Net(e.to_string()))
}
