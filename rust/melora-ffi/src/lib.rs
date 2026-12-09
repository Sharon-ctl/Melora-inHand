//! UniFFI bridge. Kotlin gets a `MeloraEngine` with blocking calls (run them
//! on `Dispatchers.IO`), plain records and one error type.

use std::fmt;
use std::sync::Arc;

use melora_core::transport::UreqTransport;
use melora_core::ytm::parse::{art_url_sized, video_thumb_url};
use melora_core::ytm::{Stream, Track, YtmClient, YtmError};

uniffi::setup_scaffolding!();

/// Artwork size asked from Google's image hosts. Big enough for the system
/// media card, which draws the cover full-bleed.
const ART_PX: u32 = 544;

#[derive(Debug, uniffi::Error)]
pub enum MeloraError {
    /// Network trouble or an unexpected answer.
    Failed { reason: String },
    /// YouTube refused to play this one (region, age, removed...).
    Unplayable { reason: String },
}

impl fmt::Display for MeloraError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            MeloraError::Failed { reason } | MeloraError::Unplayable { reason } => {
                f.write_str(reason)
            }
        }
    }
}

impl std::error::Error for MeloraError {}

impl From<YtmError> for MeloraError {
    fn from(e: YtmError) -> Self {
        match e {
            YtmError::Unplayable(reason) => MeloraError::Unplayable { reason },
            other => MeloraError::Failed {
                reason: other.to_string(),
            },
        }
    }
}

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct TrackInfo {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub duration_secs: Option<u32>,
    /// Always set: falls back to the video thumbnail.
    pub art_url: String,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct StreamInfo {
    pub url: String,
    /// googlevideo wants the same user agent that asked for the URL.
    pub user_agent: String,
    pub content_length: u64,
    pub duration_secs: Option<f64>,
    pub itag: u32,
}

fn track_info(t: Track) -> TrackInfo {
    let art_url = t
        .art_url
        .as_deref()
        .map(|u| art_url_sized(u, ART_PX))
        .unwrap_or_else(|| video_thumb_url(&t.id));
    TrackInfo {
        id: t.id,
        title: t.title,
        artist: t.artist,
        duration_secs: t.duration,
        art_url,
    }
}

fn stream_info(s: Stream) -> StreamInfo {
    StreamInfo {
        url: s.url,
        user_agent: s.user_agent.to_owned(),
        content_length: s.content_length,
        duration_secs: s.duration,
        itag: s.itag,
    }
}

#[derive(uniffi::Object)]
pub struct MeloraEngine {
    client: YtmClient<UreqTransport>,
}

#[uniffi::export]
impl MeloraEngine {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::new(Self {
            client: YtmClient::new(UreqTransport::new()),
        })
    }

    pub fn search(&self, query: String) -> Result<Vec<TrackInfo>, MeloraError> {
        Ok(self
            .client
            .search(&query)?
            .into_iter()
            .map(track_info)
            .collect())
    }

    /// What YouTube Music would autoplay after `video_id`.
    pub fn up_next(&self, video_id: String) -> Result<Vec<TrackInfo>, MeloraError> {
        Ok(self
            .client
            .up_next(&video_id)?
            .into_iter()
            .map(track_info)
            .collect())
    }

    /// Resolve a playable audio stream, trying each client profile in turn.
    pub fn stream(&self, video_id: String) -> Result<StreamInfo, MeloraError> {
        let mut last = MeloraError::Failed {
            reason: "no stream clients available".into(),
        };
        for attempt in 0..self.client.profile_count() {
            match self.client.stream(&video_id, attempt) {
                Ok(s) => return Ok(stream_info(s)),
                Err(e) => last = e.into(),
            }
        }
        Err(last)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn track_gets_sized_art() {
        let t = Track {
            id: "AAAAAAAAAAA".into(),
            title: "T".into(),
            artist: "A".into(),
            duration: Some(200),
            art_url: Some("https://lh3.googleusercontent.com/abc=w60-h60-l90-rj".into()),
        };
        let i = track_info(t);
        assert_eq!(
            i.art_url,
            "https://lh3.googleusercontent.com/abc=w544-h544-l90-rj"
        );
        assert_eq!(i.duration_secs, Some(200));
    }

    #[test]
    fn track_without_art_falls_back_to_thumbnail() {
        let t = Track {
            id: "BBBBBBBBBBB".into(),
            ..Track::default()
        };
        assert_eq!(
            track_info(t).art_url,
            "https://i.ytimg.com/vi/BBBBBBBBBBB/hqdefault.jpg"
        );
    }

    #[test]
    fn unplayable_keeps_its_kind() {
        let e: MeloraError = YtmError::Unplayable("Sign in".into()).into();
        assert!(matches!(e, MeloraError::Unplayable { .. }));
        let e: MeloraError = YtmError::NoStream.into();
        assert!(matches!(e, MeloraError::Failed { .. }));
    }
}
