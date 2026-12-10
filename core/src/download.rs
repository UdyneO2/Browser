//! IDM-style download engine: multi-segment parallel ranges, pause/resume that
//! survives restarts, queue with concurrency limit, speed limit, retries.

use crate::{CoreError, DownloadInfo, DownloadRequest};
use futures_util::StreamExt;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, AtomicU32, AtomicU64, AtomicU8, Ordering::Relaxed};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};
use tokio::io::{AsyncSeekExt, AsyncWriteExt};
use tokio::sync::Semaphore;
use tokio::task::JoinSet;

const RUN: u8 = 0;
const PAUSE: u8 = 1;
const CANCEL: u8 = 2;
const MIN_SEGMENT: u64 = 256 * 1024;
const MAX_SEGMENTS: u32 = 16;
const MAX_RETRIES: u32 = 5;

#[derive(Clone, Copy, PartialEq, Eq, Debug, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
enum Status {
    Queued,
    Running,
    Paused,
    Completed,
    Failed,
    Cancelled,
}

impl Status {
    fn as_str(self) -> &'static str {
        match self {
            Status::Queued => "queued",
            Status::Running => "running",
            Status::Paused => "paused",
            Status::Completed => "completed",
            Status::Failed => "failed",
            Status::Cancelled => "cancelled",
        }
    }
}

#[derive(Serialize, Deserialize, Clone)]
struct Persist {
    id: String,
    url: String,
    dest_path: String,
    segments: u32,
    user_agent: String,
    cookie: String,
    referer: String,
    total: u64,
    resumable: bool,
    seg_done: Vec<u64>,
    status: Status,
    error: String,
}

struct Task {
    id: String,
    req: DownloadRequest,
    /// URL after redirects, set by the probe.
    final_url: Mutex<String>,
    total: AtomicU64,
    resumable: AtomicBool,
    seg_done: Mutex<Vec<Arc<AtomicU64>>>,
    status: Mutex<Status>,
    error: Mutex<String>,
    control: AtomicU8,
    speed: AtomicU64,
    /// Held by the running worker; a new worker waits for the previous one to exit.
    run_lock: tokio::sync::Mutex<()>,
}

impl Task {
    fn set_status(&self, s: Status) {
        *self.status.lock().unwrap() = s;
    }
    fn status(&self) -> Status {
        *self.status.lock().unwrap()
    }
    fn downloaded(&self) -> u64 {
        if self.status() == Status::Completed {
            return self.total.load(Relaxed);
        }
        self.seg_done.lock().unwrap().iter().map(|a| a.load(Relaxed)).sum()
    }
    fn fractions(&self) -> Vec<f32> {
        let total = self.total.load(Relaxed);
        let done: Vec<u64> = self.seg_done.lock().unwrap().iter().map(|a| a.load(Relaxed)).collect();
        let n = done.len() as u64;
        if n == 0 || total == 0 {
            return Vec::new();
        }
        if self.status() == Status::Completed {
            return vec![1.0; n as usize];
        }
        if !self.resumable.load(Relaxed) {
            return vec![(done[0] as f32 / total as f32).min(1.0)];
        }
        let chunk = (total + n - 1) / n;
        done.iter()
            .enumerate()
            .map(|(i, d)| {
                let size = chunk.min(total.saturating_sub(i as u64 * chunk)).max(1);
                (*d as f32 / size as f32).min(1.0)
            })
            .collect()
    }
    fn info(&self) -> DownloadInfo {
        DownloadInfo {
            segment_fractions: self.fractions(),
            id: self.id.clone(),
            url: self.req.url.clone(),
            dest_path: self.req.dest_path.clone(),
            status: self.status().as_str().into(),
            total_bytes: self.total.load(Relaxed),
            downloaded_bytes: self.downloaded(),
            segments: self.seg_done.lock().unwrap().len() as u32,
            resumable: self.resumable.load(Relaxed),
            error: self.error.lock().unwrap().clone(),
            speed_bps: if self.status() == Status::Running { self.speed.load(Relaxed) } else { 0 },
        }
    }
    fn persist(&self) -> Persist {
        Persist {
            id: self.id.clone(),
            url: self.req.url.clone(),
            dest_path: self.req.dest_path.clone(),
            segments: self.req.segments,
            user_agent: self.req.user_agent.clone(),
            cookie: self.req.cookie.clone(),
            referer: self.req.referer.clone(),
            total: self.total.load(Relaxed),
            resumable: self.resumable.load(Relaxed),
            seg_done: self.seg_done.lock().unwrap().iter().map(|a| a.load(Relaxed)).collect(),
            status: self.status(),
            error: self.error.lock().unwrap().clone(),
        }
    }
}

struct Limiter {
    bps: AtomicU64,
    window: tokio::sync::Mutex<(Instant, u64)>,
}

impl Limiter {
    async fn take(&self, n: u64) {
        let bps = self.bps.load(Relaxed);
        if bps == 0 {
            return;
        }
        let wait = {
            let mut w = self.window.lock().await;
            let now = Instant::now();
            if now.duration_since(w.0) >= Duration::from_secs(1) {
                *w = (now, 0);
            }
            w.1 += n;
            if w.1 > bps {
                Some((w.0 + Duration::from_secs(1)).saturating_duration_since(now))
            } else {
                None
            }
        };
        if let Some(d) = wait {
            tokio::time::sleep(d).await;
        }
    }
}

struct Inner {
    rt: Arc<tokio::runtime::Runtime>,
    client: reqwest::Client,
    index_path: PathBuf,
    tasks: Mutex<HashMap<String, Arc<Task>>>,
    order: Mutex<Vec<String>>,
    slots: Arc<Semaphore>,
    max_concurrent: AtomicU32,
    limiter: Limiter,
    counter: AtomicU64,
}

#[derive(Clone)]
pub struct Manager {
    inner: Arc<Inner>,
}

#[derive(Debug)]
enum RunErr {
    Stopped,
    Fail(String),
}

impl From<reqwest::Error> for RunErr {
    fn from(e: reqwest::Error) -> Self {
        RunErr::Fail(e.to_string())
    }
}
impl From<std::io::Error> for RunErr {
    fn from(e: std::io::Error) -> Self {
        RunErr::Fail(e.to_string())
    }
}

impl Manager {
    pub fn new(rt: Arc<tokio::runtime::Runtime>, client: reqwest::Client, data_dir: PathBuf) -> Result<Self, CoreError> {
        std::fs::create_dir_all(&data_dir)?;
        let inner = Arc::new(Inner {
            rt,
            client,
            index_path: data_dir.join("downloads.json"),
            tasks: Mutex::new(HashMap::new()),
            order: Mutex::new(Vec::new()),
            slots: Arc::new(Semaphore::new(3)),
            max_concurrent: AtomicU32::new(3),
            limiter: Limiter { bps: AtomicU64::new(0), window: tokio::sync::Mutex::new((Instant::now(), 0)) },
            counter: AtomicU64::new(0),
        });
        let m = Manager { inner };
        m.load_index();
        Ok(m)
    }

    fn load_index(&self) {
        let Ok(text) = std::fs::read_to_string(&self.inner.index_path) else { return };
        let Ok(items) = serde_json::from_str::<Vec<Persist>>(&text) else { return };
        let mut tasks = self.inner.tasks.lock().unwrap();
        let mut order = self.inner.order.lock().unwrap();
        for p in items {
            // A download that was active when the app died comes back paused.
            let status = match p.status {
                Status::Queued | Status::Running => Status::Paused,
                s => s,
            };
            let t = Arc::new(Task {
                id: p.id.clone(),
                req: DownloadRequest {
                    url: p.url.clone(),
                    dest_path: p.dest_path.clone(),
                    segments: p.segments,
                    user_agent: p.user_agent,
                    cookie: p.cookie,
                    referer: p.referer,
                },
                final_url: Mutex::new(p.url),
                total: AtomicU64::new(p.total),
                resumable: AtomicBool::new(p.resumable),
                seg_done: Mutex::new(p.seg_done.into_iter().map(|d| Arc::new(AtomicU64::new(d))).collect()),
                status: Mutex::new(status),
                error: Mutex::new(p.error),
                control: AtomicU8::new(if status == Status::Paused { PAUSE } else { RUN }),
                speed: AtomicU64::new(0),
                run_lock: tokio::sync::Mutex::new(()),
            });
            order.push(t.id.clone());
            tasks.insert(t.id.clone(), t);
        }
    }

    fn save_index(&self) {
        let items: Vec<Persist> = {
            let tasks = self.inner.tasks.lock().unwrap();
            let order = self.inner.order.lock().unwrap();
            order.iter().filter_map(|id| tasks.get(id)).map(|t| t.persist()).collect()
        };
        if let Ok(json) = serde_json::to_string(&items) {
            let tmp = self.inner.index_path.with_extension("tmp");
            if std::fs::write(&tmp, json).is_ok() {
                let _ = std::fs::rename(&tmp, &self.inner.index_path);
            }
        }
    }

    fn get(&self, id: &str) -> Result<Arc<Task>, CoreError> {
        self.inner.tasks.lock().unwrap().get(id).cloned().ok_or_else(|| CoreError::NotFound(id.into()))
    }

    pub fn start(&self, mut req: DownloadRequest) -> Result<String, CoreError> {
        let u = url::Url::parse(&req.url).map_err(|e| CoreError::Invalid(e.to_string()))?;
        if !matches!(u.scheme(), "http" | "https") {
            return Err(CoreError::Invalid("only http(s) downloads are supported".into()));
        }
        if req.dest_path.trim().is_empty() {
            return Err(CoreError::Invalid("empty destination".into()));
        }
        if let Some(parent) = std::path::Path::new(&req.dest_path).parent() {
            if !parent.as_os_str().is_empty() {
                std::fs::create_dir_all(parent)?;
            }
        }
        req.segments = req.segments.clamp(1, MAX_SEGMENTS);
        let n = self.inner.counter.fetch_add(1, Relaxed);
        let nanos = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_nanos()).unwrap_or(0);
        let id = format!("{:x}{:03x}", nanos, n & 0xfff);
        let task = Arc::new(Task {
            id: id.clone(),
            final_url: Mutex::new(req.url.clone()),
            req,
            total: AtomicU64::new(0),
            resumable: AtomicBool::new(false),
            seg_done: Mutex::new(Vec::new()),
            status: Mutex::new(Status::Queued),
            error: Mutex::new(String::new()),
            control: AtomicU8::new(RUN),
            speed: AtomicU64::new(0),
            run_lock: tokio::sync::Mutex::new(()),
        });
        self.inner.tasks.lock().unwrap().insert(id.clone(), task.clone());
        self.inner.order.lock().unwrap().push(id.clone());
        self.spawn_worker(task);
        self.save_index();
        Ok(id)
    }

    fn spawn_worker(&self, task: Arc<Task>) {
        let me = self.clone();
        self.inner.rt.spawn(async move {
            let _run = task.run_lock.lock().await;
            if task.control.load(Relaxed) != RUN {
                return;
            }
            let _permit = match me.inner.slots.clone().acquire_owned().await {
                Ok(p) => p,
                Err(_) => return,
            };
            if task.control.load(Relaxed) != RUN {
                return;
            }
            task.set_status(Status::Running);
            *task.error.lock().unwrap() = String::new();
            me.save_index();
            let res = me.download(&task).await;
            task.speed.store(0, Relaxed);
            match res {
                Ok(()) => task.set_status(Status::Completed),
                Err(RunErr::Stopped) => { /* pause/cancel already set the status */ }
                Err(RunErr::Fail(e)) => {
                    *task.error.lock().unwrap() = e;
                    task.set_status(Status::Failed);
                }
            }
            me.save_index();
        });
    }

    pub fn pause(&self, id: &str) -> Result<(), CoreError> {
        let t = self.get(id)?;
        if matches!(t.status(), Status::Queued | Status::Running) {
            t.control.store(PAUSE, Relaxed);
            t.set_status(Status::Paused);
            self.save_index();
        }
        Ok(())
    }

    pub fn resume(&self, id: &str) -> Result<(), CoreError> {
        let t = self.get(id)?;
        if matches!(t.status(), Status::Paused | Status::Failed) {
            t.control.store(RUN, Relaxed);
            t.set_status(Status::Queued);
            self.spawn_worker(t);
            self.save_index();
        }
        Ok(())
    }

    pub fn cancel(&self, id: &str, delete_file: bool) -> Result<(), CoreError> {
        let t = self.get(id)?;
        if t.status() != Status::Completed {
            t.control.store(CANCEL, Relaxed);
            t.set_status(Status::Cancelled);
        }
        if delete_file {
            let path = t.req.dest_path.clone();
            let t2 = t.clone();
            self.inner.rt.spawn(async move {
                let _g = t2.run_lock.lock().await; // wait for the worker to stop
                let _ = tokio::fs::remove_file(&path).await;
            });
        }
        self.save_index();
        Ok(())
    }

    pub fn remove(&self, id: &str) -> Result<(), CoreError> {
        let t = self.get(id)?;
        if !matches!(t.status(), Status::Completed | Status::Cancelled | Status::Failed) {
            t.control.store(CANCEL, Relaxed);
            t.set_status(Status::Cancelled);
        }
        self.inner.tasks.lock().unwrap().remove(id);
        self.inner.order.lock().unwrap().retain(|x| x != id);
        self.save_index();
        Ok(())
    }

    pub fn info(&self, id: &str) -> Result<DownloadInfo, CoreError> {
        Ok(self.get(id)?.info())
    }

    pub fn list(&self) -> Vec<DownloadInfo> {
        let tasks = self.inner.tasks.lock().unwrap();
        let order = self.inner.order.lock().unwrap();
        order.iter().filter_map(|id| tasks.get(id)).map(|t| t.info()).collect()
    }

    pub fn set_speed_limit(&self, bps: u64) {
        self.inner.limiter.bps.store(bps, Relaxed);
    }

    pub fn set_max_concurrent(&self, n: u32) {
        let n = n.clamp(1, 8);
        let old = self.inner.max_concurrent.swap(n, Relaxed);
        if n > old {
            self.inner.slots.add_permits((n - old) as usize);
        } else if n < old {
            let slots = self.inner.slots.clone();
            let diff = old - n;
            self.inner.rt.spawn(async move {
                if let Ok(p) = slots.acquire_many_owned(diff).await {
                    p.forget();
                }
            });
        }
    }

    // ------------------------------------------------------------------ worker

    fn request(&self, t: &Task, url: &str) -> reqwest::RequestBuilder {
        let mut rb = self.inner.client.get(url);
        if !t.req.user_agent.is_empty() {
            rb = rb.header(reqwest::header::USER_AGENT, &t.req.user_agent);
        }
        if !t.req.cookie.is_empty() {
            rb = rb.header(reqwest::header::COOKIE, &t.req.cookie);
        }
        if !t.req.referer.is_empty() {
            rb = rb.header(reqwest::header::REFERER, &t.req.referer);
        }
        rb
    }

    /// Learns size and range support with a 1-byte ranged GET.
    async fn probe(&self, t: &Task) -> Result<(), RunErr> {
        let url = t.final_url.lock().unwrap().clone();
        let resp = self.request(t, &url).header(reqwest::header::RANGE, "bytes=0-0").send().await?;
        let status = resp.status();
        if !status.is_success() {
            return Err(RunErr::Fail(format!("HTTP {}", status.as_u16())));
        }
        *t.final_url.lock().unwrap() = resp.url().to_string();
        if status.as_u16() == 206 {
            let total = resp
                .headers()
                .get(reqwest::header::CONTENT_RANGE)
                .and_then(|v| v.to_str().ok())
                .and_then(|v| v.rsplit('/').next())
                .and_then(|v| v.parse::<u64>().ok())
                .unwrap_or(0);
            t.total.store(total, Relaxed);
            t.resumable.store(total > 0, Relaxed);
        } else {
            t.total.store(resp.content_length().unwrap_or(0), Relaxed);
            t.resumable.store(false, Relaxed);
        }
        Ok(())
    }

    async fn download(&self, t: &Arc<Task>) -> Result<(), RunErr> {
        let have_state = t.total.load(Relaxed) > 0 && !t.seg_done.lock().unwrap().is_empty();
        if !have_state {
            self.probe(t).await?;
        }
        if t.control.load(Relaxed) != RUN {
            return Err(RunErr::Stopped);
        }
        let total = t.total.load(Relaxed);
        let resumable = t.resumable.load(Relaxed);
        let path = PathBuf::from(&t.req.dest_path);

        if !resumable {
            // Single stream; cannot resume, restart from byte 0.
            *t.seg_done.lock().unwrap() = vec![Arc::new(AtomicU64::new(0))];
            tokio::fs::File::create(&path).await?;
            return self.run_ticker(t, self.clone().single_stream(t.clone(), path)).await;
        }

        let seg_n = ((total + MIN_SEGMENT - 1) / MIN_SEGMENT).clamp(1, t.req.segments as u64) as usize;
        let chunk = (total + seg_n as u64 - 1) / seg_n as u64;
        {
            let mut sd = t.seg_done.lock().unwrap();
            let size_ok = std::fs::metadata(&path).map(|m| m.len() == total).unwrap_or(false);
            if sd.len() != seg_n || !size_ok {
                *sd = (0..seg_n).map(|_| Arc::new(AtomicU64::new(0))).collect();
                let f = std::fs::OpenOptions::new().create(true).write(true).truncate(false).open(&path)?;
                f.set_len(total)?;
            }
        }
        let mut set: JoinSet<Result<(), RunErr>> = JoinSet::new();
        for i in 0..seg_n {
            let start = i as u64 * chunk;
            let end = ((i as u64 + 1) * chunk).min(total) - 1;
            let done = t.seg_done.lock().unwrap()[i].clone();
            let me = self.clone();
            let task = t.clone();
            let p = path.clone();
            set.spawn(async move { me.segment(task, p, start, end, done).await });
        }
        let fut = async move {
            let mut first_err: Option<RunErr> = None;
            while let Some(r) = set.join_next().await {
                match r {
                    Ok(Ok(())) => {}
                    Ok(Err(e)) => {
                        if first_err.is_none() || matches!(first_err, Some(RunErr::Stopped)) {
                            first_err = Some(e);
                        }
                        set.abort_all();
                    }
                    Err(e) => {
                        if !e.is_cancelled() && first_err.is_none() {
                            first_err = Some(RunErr::Fail(e.to_string()));
                        }
                    }
                }
            }
            match first_err {
                Some(e) => Err(e),
                None => Ok(()),
            }
        };
        self.run_ticker(t, fut).await?;
        let got: u64 = t.seg_done.lock().unwrap().iter().map(|a| a.load(Relaxed)).sum();
        if got != total {
            return Err(RunErr::Fail(format!("incomplete: {got}/{total} bytes")));
        }
        Ok(())
    }

    /// Polls `fut` while updating speed and saving the index once per second.
    async fn run_ticker<F: std::future::Future<Output = Result<(), RunErr>>>(&self, t: &Arc<Task>, fut: F) -> Result<(), RunErr> {
        tokio::pin!(fut);
        let mut tick = tokio::time::interval(Duration::from_secs(1));
        tick.tick().await;
        let mut last = t.downloaded();
        loop {
            tokio::select! {
                r = &mut fut => return r,
                _ = tick.tick() => {
                    let now = t.downloaded();
                    t.speed.store(now.saturating_sub(last), Relaxed);
                    last = now;
                    self.save_index();
                }
            }
        }
    }

    async fn segment(&self, t: Arc<Task>, path: PathBuf, start: u64, end: u64, done: Arc<AtomicU64>) -> Result<(), RunErr> {
        let mut retries = 0u32;
        loop {
            if t.control.load(Relaxed) != RUN {
                return Err(RunErr::Stopped);
            }
            let from = start + done.load(Relaxed);
            if from > end {
                return Ok(());
            }
            match self.segment_once(&t, &path, from, end, &done).await {
                Ok(()) => {
                    if start + done.load(Relaxed) > end {
                        return Ok(());
                    }
                    // stream ended early: fall through to retry
                }
                Err(RunErr::Stopped) => return Err(RunErr::Stopped),
                Err(RunErr::Fail(e)) => {
                    if e.starts_with("HTTP 4") {
                        return Err(RunErr::Fail(e));
                    }
                }
            }
            retries += 1;
            if retries > MAX_RETRIES {
                return Err(RunErr::Fail("too many retries".into()));
            }
            tokio::time::sleep(Duration::from_millis(300 * (1 << retries.min(5)))).await;
        }
    }

    async fn segment_once(&self, t: &Task, path: &PathBuf, from: u64, end: u64, done: &AtomicU64) -> Result<(), RunErr> {
        let url = t.final_url.lock().unwrap().clone();
        let resp = self.request(t, &url).header(reqwest::header::RANGE, format!("bytes={from}-{end}")).send().await?;
        let code = resp.status().as_u16();
        if code != 206 {
            return Err(RunErr::Fail(format!("HTTP {code}")));
        }
        let mut file = tokio::fs::OpenOptions::new().write(true).open(path).await?;
        file.seek(std::io::SeekFrom::Start(from)).await?;
        let mut remaining = end - from + 1;
        let mut stream = resp.bytes_stream();
        while let Some(chunk) = stream.next().await {
            if t.control.load(Relaxed) != RUN {
                file.flush().await?;
                return Err(RunErr::Stopped);
            }
            let mut b = chunk?;
            if b.len() as u64 > remaining {
                b.truncate(remaining as usize);
            }
            file.write_all(&b).await?;
            let n = b.len() as u64;
            done.fetch_add(n, Relaxed);
            remaining -= n;
            self.inner.limiter.take(n).await;
            if remaining == 0 {
                break;
            }
        }
        file.flush().await?;
        Ok(())
    }

    async fn single_stream(self, t: Arc<Task>, path: PathBuf) -> Result<(), RunErr> {
        let mut retries = 0u32;
        loop {
            let done = t.seg_done.lock().unwrap()[0].clone();
            done.store(0, Relaxed);
            let url = t.final_url.lock().unwrap().clone();
            let attempt: Result<(), RunErr> = async {
                let resp = self.request(&t, &url).send().await?;
                if !resp.status().is_success() {
                    return Err(RunErr::Fail(format!("HTTP {}", resp.status().as_u16())));
                }
                let mut file = tokio::fs::File::create(&path).await?;
                let mut stream = resp.bytes_stream();
                while let Some(chunk) = stream.next().await {
                    if t.control.load(Relaxed) != RUN {
                        return Err(RunErr::Stopped);
                    }
                    let b = chunk?;
                    file.write_all(&b).await?;
                    done.fetch_add(b.len() as u64, Relaxed);
                    self.inner.limiter.take(b.len() as u64).await;
                }
                file.flush().await?;
                Ok(())
            }
            .await;
            match attempt {
                Ok(()) => {
                    t.total.store(done.load(Relaxed), Relaxed);
                    return Ok(());
                }
                Err(RunErr::Stopped) => return Err(RunErr::Stopped),
                Err(RunErr::Fail(e)) => {
                    retries += 1;
                    if retries > MAX_RETRIES || e.starts_with("HTTP 4") {
                        return Err(RunErr::Fail(e));
                    }
                    tokio::time::sleep(Duration::from_millis(300 * (1 << retries.min(5)))).await;
                }
            }
        }
    }
}
