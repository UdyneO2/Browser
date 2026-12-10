use crate::CoreError;
use hickory_resolver::config::{ConnectionConfig, NameServerConfig, ResolverConfig, CLOUDFLARE, GOOGLE, QUAD9};
use hickory_resolver::net::runtime::TokioRuntimeProvider;
use hickory_resolver::{Resolver, TokioResolver};
use reqwest::dns::{Addrs, Name, Resolve, Resolving};
use std::net::{IpAddr, SocketAddr};
use std::sync::{Arc, RwLock};

struct State {
    provider: String,
    resolver: Option<Arc<TokioResolver>>,
}

/// DNS resolver shared by the HTTP client; the provider can be swapped at runtime.
pub struct SharedResolver {
    state: RwLock<State>,
}

pub fn config_for(provider: &str) -> Result<Option<ResolverConfig>, CoreError> {
    Ok(match provider {
        "system" => None,
        "cloudflare" => Some(ResolverConfig::https(&CLOUDFLARE)),
        "google" => Some(ResolverConfig::https(&GOOGLE)),
        "quad9" => Some(ResolverConfig::https(&QUAD9)),
        other => return Err(CoreError::Invalid(format!("unknown dns provider: {other}"))),
    })
}

fn build(cfg: ResolverConfig) -> Result<Arc<TokioResolver>, CoreError> {
    let r = Resolver::builder_with_config(cfg, TokioRuntimeProvider::default())
        .build()
        .map_err(|e| CoreError::Net(e.to_string()))?;
    Ok(Arc::new(r))
}

impl SharedResolver {
    pub fn new() -> Self {
        SharedResolver { state: RwLock::new(State { provider: "system".into(), resolver: None }) }
    }

    pub fn set_provider(&self, provider: &str) -> Result<(), CoreError> {
        let resolver = match config_for(provider)? {
            None => None,
            Some(cfg) => Some(build(cfg)?),
        };
        *self.state.write().unwrap() = State { provider: provider.into(), resolver };
        Ok(())
    }

    pub fn set_custom(&self, ip: &str, server_name: &str, path: &str) -> Result<(), CoreError> {
        let ip: IpAddr = ip.parse().map_err(|_| CoreError::Invalid("bad ip".into()))?;
        if server_name.trim().is_empty() {
            return Err(CoreError::Invalid("empty server name".into()));
        }
        let path = if path.is_empty() { "/dns-query" } else { path };
        let ns = NameServerConfig::new(ip, true, vec![ConnectionConfig::https(server_name.into(), Some(path.into()))]);
        let mut cfg = ResolverConfig::default();
        cfg.name_servers = vec![ns];
        let r = build(cfg)?;
        *self.state.write().unwrap() = State { provider: format!("custom:{server_name}"), resolver: Some(r) };
        Ok(())
    }

    pub fn provider(&self) -> String {
        self.state.read().unwrap().provider.clone()
    }

    pub async fn lookup(&self, host: &str) -> Result<Vec<IpAddr>, CoreError> {
        if let Ok(ip) = host.parse::<IpAddr>() {
            return Ok(vec![ip]);
        }
        let resolver = self.state.read().unwrap().resolver.clone();
        match resolver {
            Some(r) => {
                let l = r.lookup_ip(host).await.map_err(|e| CoreError::Net(e.to_string()))?;
                Ok(l.iter().collect())
            }
            None => {
                let it = tokio::net::lookup_host((host, 0)).await.map_err(|e| CoreError::Net(e.to_string()))?;
                Ok(it.map(|s| s.ip()).collect())
            }
        }
    }
}

impl Resolve for SharedResolver {
    fn resolve(&self, name: Name) -> Resolving {
        let host = name.as_str().to_string();
        let resolver = self.state.read().unwrap().resolver.clone();
        Box::pin(async move {
            let ips: Vec<IpAddr> = match resolver {
                Some(r) => r.lookup_ip(host.as_str()).await?.iter().collect(),
                None => tokio::net::lookup_host((host.as_str(), 0)).await?.map(|s| s.ip()).collect(),
            };
            let addrs: Addrs = Box::new(ips.into_iter().map(|ip| SocketAddr::new(ip, 0)));
            Ok(addrs)
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn provider_configs() {
        assert!(config_for("system").unwrap().is_none());
        for p in ["cloudflare", "google", "quad9"] {
            let c = config_for(p).unwrap().unwrap();
            assert!(!c.name_servers.is_empty(), "{p}");
        }
        assert!(config_for("evil").is_err());
    }

    #[tokio::test]
    async fn ip_literals_skip_dns_and_system_resolves_localhost() {
        let r = SharedResolver::new();
        assert_eq!(r.lookup("1.2.3.4").await.unwrap(), vec!["1.2.3.4".parse::<IpAddr>().unwrap()]);
        assert!(!r.lookup("localhost").await.unwrap().is_empty());
    }

    #[tokio::test]
    async fn switching_provider_and_custom_validation() {
        let r = SharedResolver::new();
        r.set_provider("cloudflare").unwrap();
        assert_eq!(r.provider(), "cloudflare");
        assert!(r.set_custom("nope", "dns.example", "/dns-query").is_err());
        assert!(r.set_custom("9.9.9.9", "", "").is_err());
        r.set_custom("9.9.9.9", "dns.quad9.net", "").unwrap();
        assert_eq!(r.provider(), "custom:dns.quad9.net");
        r.set_provider("system").unwrap();
        assert_eq!(r.provider(), "system");
    }
}
