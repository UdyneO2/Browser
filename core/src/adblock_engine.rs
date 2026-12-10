use adblock::lists::{FilterSet, ParseOptions};
use adblock::request::Request;
use adblock::Engine;
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::RwLock;

pub struct AdBlock {
    engine: RwLock<Engine>,
    enabled: AtomicBool,
    blocked: AtomicU64,
    lists: RwLock<Vec<String>>,
}

impl AdBlock {
    pub fn new() -> Self {
        AdBlock {
            engine: RwLock::new(Engine::new_with_filter_set(FilterSet::new(false))),
            enabled: AtomicBool::new(true),
            blocked: AtomicU64::new(0),
            lists: RwLock::new(Vec::new()),
        }
    }

    /// Adds a filter list (EasyList syntax) and rebuilds the engine.
    /// Returns the number of rule lines across all loaded lists.
    pub fn load_list(&self, text: &str) -> u32 {
        let mut lists = self.lists.write().unwrap();
        lists.push(text.to_string());
        let mut set = FilterSet::new(false);
        let mut accepted = 0u32;
        for l in lists.iter() {
            set.add_filter_list(l.clone(), ParseOptions::default());
            accepted += l
                .lines()
                .map(str::trim)
                .filter(|x| !x.is_empty() && !x.starts_with('!') && !x.starts_with('['))
                .count() as u32;
        }
        *self.engine.write().unwrap() = Engine::new_with_filter_set(set);
        accepted
    }

    pub fn clear(&self) {
        self.lists.write().unwrap().clear();
        *self.engine.write().unwrap() = Engine::new_with_filter_set(FilterSet::new(false));
    }

    pub fn set_enabled(&self, on: bool) {
        self.enabled.store(on, Ordering::Relaxed);
    }

    pub fn should_block(&self, url: &str, source_url: &str, request_type: &str) -> bool {
        if !self.enabled.load(Ordering::Relaxed) {
            return false;
        }
        let req = match Request::new(url, source_url, request_type, "GET") {
            Ok(r) => r,
            Err(_) => return false,
        };
        let hit = self.engine.read().unwrap().check_network_request(&req).should_block();
        if hit {
            self.blocked.fetch_add(1, Ordering::Relaxed);
        }
        hit
    }

    pub fn cosmetic_css(&self, url: &str) -> String {
        if !self.enabled.load(Ordering::Relaxed) {
            return String::new();
        }
        let res = self.engine.read().unwrap().url_cosmetic_resources(url);
        let mut sels: Vec<&String> = res.hide_selectors.iter().collect();
        sels.sort();
        if sels.is_empty() {
            return String::new();
        }
        let joined = sels.iter().map(|s| s.as_str()).collect::<Vec<_>>().join(",\n");
        format!("{joined} {{ display: none !important; }}")
    }

    pub fn blocked_count(&self) -> u64 {
        self.blocked.load(Ordering::Relaxed)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const LIST: &str = "||ads.example.com^\n||tracker.net^$third-party\n@@||ads.example.com/allowed.js\nexample.org##.banner-ad\n";

    #[test]
    fn blocks_listed_hosts_and_respects_exceptions() {
        let a = AdBlock::new();
        assert!(a.load_list(LIST) >= 4);
        assert!(a.should_block("https://ads.example.com/x.js", "https://site.com/", "script"));
        assert!(!a.should_block("https://ads.example.com/allowed.js", "https://site.com/", "script"));
        assert!(a.should_block("https://tracker.net/p.gif", "https://site.com/", "image"));
        assert!(!a.should_block("https://site.com/app.js", "https://site.com/", "script"));
        assert_eq!(a.blocked_count(), 2);
    }

    #[test]
    fn disabled_blocks_nothing() {
        let a = AdBlock::new();
        a.load_list(LIST);
        a.set_enabled(false);
        assert!(!a.should_block("https://ads.example.com/x.js", "https://site.com/", "script"));
        assert_eq!(a.cosmetic_css("https://example.org/"), "");
    }

    #[test]
    fn cosmetic_rules_become_css() {
        let a = AdBlock::new();
        a.load_list(LIST);
        let css = a.cosmetic_css("https://example.org/page");
        assert!(css.contains(".banner-ad"), "{css}");
        assert!(css.contains("display: none !important"));
        assert_eq!(a.cosmetic_css("https://other.com/"), "");
    }

    #[test]
    fn clear_forgets_lists() {
        let a = AdBlock::new();
        a.load_list(LIST);
        a.clear();
        assert!(!a.should_block("https://ads.example.com/x.js", "https://site.com/", "script"));
        a.load_list("||other.com^\n");
        assert!(a.should_block("https://other.com/a.js", "https://site.com/", "script"));
        assert!(!a.should_block("https://ads.example.com/x.js", "https://site.com/", "script"));
    }

    #[test]
    fn bad_urls_do_not_panic() {
        let a = AdBlock::new();
        assert!(!a.should_block("not a url", "also not", "script"));
    }
}
