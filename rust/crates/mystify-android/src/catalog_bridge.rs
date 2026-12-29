//! JSON DTOs converting `mystify-core` catalog and podcast pages into stable JNI payloads.

use mystify_core::{
    catalog::{
        AlbumPage, ArtistPage, Card, EntityKind, HomeChip, HomeData, HomeSection, ImageSet,
        LibraryItem, LibraryKind, LibraryV3, PlaylistPage, SearchData, TopResult, Track,
        COLLECTION_TRACKS_URI, LIKED_SONGS_URI,
    },
    podcast::{Episode, ShowPage},
};
use serde::{Deserialize, Serialize};

/// Always fall back to `best_url()` when `pick(size)` has no listed source.
pub fn pick_art(art: &ImageSet, target: u32) -> Option<String> {
    art.pick(target).or_else(|| art.best_url())
}

pub fn entity_kind_label(kind: EntityKind) -> &'static str {
    match kind {
        EntityKind::Album => "album",
        EntityKind::Playlist => "playlist",
        EntityKind::Artist => "artist",
        EntityKind::Track => "track",
        EntityKind::Other => "other",
    }
}

pub fn library_kind_label(kind: LibraryKind) -> &'static str {
    match kind {
        LibraryKind::LikedSongs => "liked_songs",
        LibraryKind::YourEpisodes => "your_episodes",
        LibraryKind::Playlist => "playlist",
        LibraryKind::Artist => "artist",
        LibraryKind::Album => "album",
        LibraryKind::Show => "show",
        LibraryKind::Audiobook => "audiobook",
        LibraryKind::Episode => "episode",
        LibraryKind::Folder => "folder",
        LibraryKind::Other => "other",
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct TrackJson {
    pub uri: String,
    pub title: String,
    pub artists: String,
    #[serde(default)]
    pub artist_uri: String,
    pub album: String,
    pub album_uri: String,
    pub duration_ms: u64,
    pub art_url: Option<String>,
    #[serde(default)]
    pub color: Option<u32>,
    pub playable: bool,
    #[serde(default)]
    pub explicit: bool,
    #[serde(default)]
    pub uid: Option<String>,
}

impl From<&Track> for TrackJson {
    fn from(t: &Track) -> Self {
        Self {
            uri: t.uri.clone(),
            title: t.title.clone(),
            artists: t.artist_names.clone(),
            artist_uri: t
                .artists
                .first()
                .map(|a| a.uri.clone())
                .unwrap_or_default(),
            album: t.album.as_ref().map(|a| a.name.clone()).unwrap_or_default(),
            album_uri: t.album.as_ref().map(|a| a.uri.clone()).unwrap_or_default(),
            duration_ms: t.duration_ms,
            art_url: pick_art(&t.art, 640),
            color: t.color,
            playable: t.playable,
            explicit: t.explicit,
            uid: None,
        }
    }
}

impl TrackJson {
    pub fn from_with_uid(t: &Track, uid: Option<&str>) -> Self {
        let mut dto = Self::from(t);
        dto.uid = uid.filter(|u| !u.is_empty()).map(str::to_string);
        dto
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct CardJson {
    pub uri: String,
    pub kind: String,
    pub title: String,
    pub subtitle: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub round: bool,
    pub track: Option<TrackJson>,
}

impl From<&Card> for CardJson {
    fn from(c: &Card) -> Self {
        Self {
            uri: c.uri.clone(),
            kind: entity_kind_label(c.kind).to_string(),
            title: c.title.clone(),
            subtitle: c.subtitle.clone(),
            art_url: pick_art(&c.art, 320),
            color: c.color,
            round: c.round,
            track: c.track.as_ref().map(TrackJson::from),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct HomeChipJson {
    pub id: String,
    pub label: String,
}

impl From<&HomeChip> for HomeChipJson {
    fn from(c: &HomeChip) -> Self {
        Self {
            id: c.id.clone(),
            label: c.label.clone(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct HomeSectionJson {
    pub uri: String,
    pub title: String,
    pub subtitle: String,
    pub cards: Vec<CardJson>,
}

impl From<&HomeSection> for HomeSectionJson {
    fn from(s: &HomeSection) -> Self {
        Self {
            uri: s.uri.clone(),
            title: s.title.clone(),
            subtitle: s.subtitle.clone(),
            cards: s.cards.iter().map(CardJson::from).collect(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct HomeJson {
    pub ok: bool,
    pub cached: bool,
    pub greeting: String,
    pub chips: Vec<HomeChipJson>,
    pub sections: Vec<HomeSectionJson>,
}

impl HomeJson {
    pub fn from_data(d: &HomeData, cached: bool) -> Self {
        Self {
            ok: true,
            cached,
            greeting: d.greeting.clone(),
            chips: d.chips.iter().map(HomeChipJson::from).collect(),
            sections: d.sections.iter().map(HomeSectionJson::from).collect(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct SearchJson {
    pub ok: bool,
    pub query: String,
    pub top_track: Option<TrackJson>,
    pub top_card: Option<CardJson>,
    pub tracks: Vec<TrackJson>,
    pub albums: Vec<CardJson>,
    pub artists: Vec<CardJson>,
    pub playlists: Vec<CardJson>,
    pub profiles: Vec<CardJson>,
    pub podcasts: Vec<CardJson>,
    pub audiobooks: Vec<CardJson>,
    pub episodes: Vec<CardJson>,
    pub authors: Vec<CardJson>,
}

impl From<&SearchData> for SearchJson {
    fn from(d: &SearchData) -> Self {
        let (top_track, top_card) = match &d.top {
            Some(TopResult::Track(t)) => (Some(TrackJson::from(t)), None),
            Some(TopResult::Card(c)) => (None, Some(CardJson::from(c))),
            None => (None, None),
        };
        Self {
            ok: true,
            query: d.query.clone(),
            top_track,
            top_card,
            tracks: d.tracks.iter().map(TrackJson::from).collect(),
            albums: d.albums.iter().map(CardJson::from).collect(),
            artists: d.artists.iter().map(CardJson::from).collect(),
            playlists: d.playlists.iter().map(CardJson::from).collect(),
            profiles: d.profiles.iter().map(CardJson::from).collect(),
            podcasts: d.podcasts.iter().map(CardJson::from).collect(),
            audiobooks: d.audiobooks.iter().map(CardJson::from).collect(),
            episodes: d.episodes.iter().map(CardJson::from).collect(),
            authors: d.authors.iter().map(CardJson::from).collect(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct LibraryItemJson {
    pub uri: String,
    pub kind: String,
    pub name: String,
    pub subtitle: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub pinned: bool,
    pub count: Option<u64>,
    pub added_at: String,
    pub played_at: String,
}

impl From<&LibraryItem> for LibraryItemJson {
    fn from(i: &LibraryItem) -> Self {
        Self {
            uri: i.uri.clone(),
            kind: library_kind_label(i.kind).to_string(),
            name: i.name.clone(),
            subtitle: i.subtitle.clone(),
            art_url: pick_art(&i.art, 320),
            color: i.color,
            pinned: i.pinned,
            count: i.count,
            added_at: i.added_at.clone(),
            played_at: i.played_at.clone(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct LibraryJson {
    pub ok: bool,
    pub cached: bool,
    pub total_count: u64,
    pub items: Vec<LibraryItemJson>,
}

impl LibraryJson {
    pub fn from_data(d: &LibraryV3, cached: bool) -> Self {
        Self {
            ok: true,
            cached,
            total_count: d.total_count,
            items: d.items.iter().map(LibraryItemJson::from).collect(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct AlbumPageJson {
    pub ok: bool,
    pub cached: bool,
    pub uri: String,
    pub title: String,
    pub artist_names: String,
    pub artist_uri: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub tracks: Vec<TrackJson>,
    pub total_ms: u64,
    pub year: String,
    pub release_date: String,
    pub album_type: String,
    pub label: String,
    pub copyright: String,
}

impl AlbumPageJson {
    pub fn from_page(p: &AlbumPage, cached: bool) -> Self {
        Self {
            ok: true,
            cached,
            uri: p.uri.clone(),
            title: p.title.clone(),
            artist_names: p.artist_names.clone(),
            artist_uri: p
                .artists
                .first()
                .map(|a| a.uri.clone())
                .unwrap_or_default(),
            art_url: pick_art(&p.art, 640),
            color: p.color,
            tracks: p.tracks.iter().map(TrackJson::from).collect(),
            total_ms: p.total_ms,
            year: p.year.clone(),
            release_date: p.release_date.clone(),
            album_type: p.album_type.clone(),
            label: p.label.clone(),
            copyright: p.copyright.clone(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct PlaylistPageJson {
    pub ok: bool,
    pub cached: bool,
    pub uri: String,
    pub title: String,
    pub description: String,
    pub owner: String,
    pub owner_id: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub is_liked_songs: bool,
    pub is_owned: bool,
    pub tracks: Vec<TrackJson>,
    pub total_tracks: u64,
    pub total_ms: u64,
}

impl PlaylistPageJson {
    pub fn from_page(p: &PlaylistPage, viewer_username: &str, cached: bool) -> Self {
        let is_liked_songs = p.uri == COLLECTION_TRACKS_URI || p.uri == LIKED_SONGS_URI;
        let is_owned = is_liked_songs
            || (!viewer_username.is_empty() && viewer_username.eq_ignore_ascii_case(&p.owner_id));
        let tracks = p
            .tracks
            .iter()
            .enumerate()
            .map(|(i, t)| TrackJson::from_with_uid(t, p.uids.get(i).map(String::as_str)))
            .collect();
        Self {
            ok: true,
            cached,
            uri: p.uri.clone(),
            title: p.title.clone(),
            description: p.description.clone(),
            owner: p.owner.clone(),
            owner_id: p.owner_id.clone(),
            art_url: pick_art(&p.art, 640),
            color: p.color,
            is_liked_songs,
            is_owned,
            tracks,
            total_tracks: p.total_tracks,
            total_ms: p.total_ms,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct ArtistPageJson {
    pub ok: bool,
    pub cached: bool,
    pub uri: String,
    pub name: String,
    pub bio: String,
    pub monthly_listeners: u64,
    pub followers: u64,
    pub art_url: Option<String>,
    pub header_art_url: Option<String>,
    pub color: Option<u32>,
    pub verified: bool,
    pub top_tracks: Vec<TrackJson>,
    pub albums: Vec<CardJson>,
    pub singles: Vec<CardJson>,
}

impl ArtistPageJson {
    pub fn from_page(p: &ArtistPage, cached: bool) -> Self {
        Self {
            ok: true,
            cached,
            uri: p.uri.clone(),
            name: p.name.clone(),
            bio: p.bio.clone(),
            monthly_listeners: p.monthly_listeners,
            followers: p.followers,
            art_url: pick_art(&p.art, 640),
            header_art_url: pick_art(&p.header_art, 1080),
            color: p.color,
            verified: p.verified,
            top_tracks: p.top_tracks.iter().map(TrackJson::from).collect(),
            albums: p.albums.iter().map(CardJson::from).collect(),
            singles: p.singles.iter().map(CardJson::from).collect(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct EpisodeJson {
    pub uri: String,
    pub name: String,
    pub show_uri: String,
    pub show_name: String,
    pub publisher: String,
    pub description: String,
    pub duration_ms: u64,
    pub release_date: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub explicit: bool,
    pub playable: bool,
    pub is_video: bool,
}

impl From<&Episode> for EpisodeJson {
    fn from(e: &Episode) -> Self {
        Self {
            uri: e.uri.clone(),
            name: e.name.clone(),
            show_uri: e.show_uri.clone(),
            show_name: e.show_name.clone(),
            publisher: e.publisher.clone(),
            description: e.description.clone(),
            duration_ms: e.duration_ms,
            release_date: e.release_date.clone(),
            art_url: pick_art(&e.art, 320),
            color: e.color,
            explicit: e.explicit,
            playable: e.playable,
            is_video: e.is_video,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct ShowPageJson {
    pub ok: bool,
    pub cached: bool,
    pub uri: String,
    pub name: String,
    pub publisher: String,
    pub description: String,
    pub art_url: Option<String>,
    pub color: Option<u32>,
    pub is_audiobook: bool,
    pub is_podcast: bool,
    pub total_episodes: u64,
    pub next_offset: Option<u64>,
    pub episodes: Vec<EpisodeJson>,
    pub tracks: Vec<TrackJson>,
}

impl ShowPageJson {
    pub fn from_page(p: &ShowPage, cached: bool) -> Self {
        let tracks = p
            .episodes
            .iter()
            .map(|e| TrackJson::from(&e.as_track()))
            .collect();
        Self {
            ok: true,
            cached,
            uri: p.show.uri.clone(),
            name: p.show.name.clone(),
            publisher: p.show.publisher.clone(),
            description: p.show.description.clone(),
            art_url: pick_art(&p.show.art, 640),
            color: p.show.color,
            is_audiobook: p.show.is_audiobook,
            is_podcast: p.show.is_podcast,
            total_episodes: p.total_episodes,
            next_offset: p.next_offset,
            episodes: p.episodes.iter().map(EpisodeJson::from).collect(),
            tracks,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use mystify_core::catalog::{ArtistRef, ImageSource};

    #[test]
    fn track_dto_carries_color_artist_uri_and_uid() {
        let track = Track {
            uri: "spotify:track:123".into(),
            title: "Midnight".into(),
            artists: vec![ArtistRef {
                uri: "spotify:artist:a1".into(),
                name: "Nova".into(),
            }],
            artist_names: "Nova".into(),
            color: Some(0x1DB954),
            art: ImageSet {
                sources: vec![ImageSource {
                    url: "https://example.com/cover.jpg".into(),
                    width: Some(640),
                    height: Some(640),
                }],
            },
            playable: true,
            explicit: true,
            duration_ms: 215_000,
            ..Default::default()
        };
        let dto = TrackJson::from_with_uid(&track, Some("row_uid_1"));
        assert_eq!(dto.artist_uri, "spotify:artist:a1");
        assert_eq!(dto.color, Some(0x1DB954));
        assert_eq!(dto.uid.as_deref(), Some("row_uid_1"));
        assert_eq!(dto.art_url.as_deref(), Some("https://example.com/cover.jpg"));
        assert!(dto.explicit);
    }

    #[test]
    fn playlist_dto_detects_ownership_and_aligns_uids() {
        let page = PlaylistPage {
            uri: "spotify:playlist:abc".into(),
            title: "Night Drive".into(),
            owner: "You".into(),
            owner_id: "alice".into(),
            tracks: vec![Track {
                uri: "spotify:track:t1".into(),
                title: "Cruisin".into(),
                ..Default::default()
            }],
            uids: vec!["uid-1".into()],
            total_tracks: 1,
            ..Default::default()
        };
        let dto = PlaylistPageJson::from_page(&page, "ALICE", true);
        assert!(dto.cached);
        assert!(dto.is_owned);
        assert!(!dto.is_liked_songs);
        assert_eq!(dto.tracks[0].uid.as_deref(), Some("uid-1"));
    }

    #[test]
    fn home_and_library_dtos_round_trip_json() {
        let home = HomeJson::from_data(
            &HomeData {
                greeting: "Hello".into(),
                chips: vec![HomeChip {
                    id: "music".into(),
                    label: "Music".into(),
                }],
                sections: vec![],
            },
            true,
        );
        let raw = serde_json::to_string(&home).unwrap();
        let parsed: HomeJson = serde_json::from_str(&raw).unwrap();
        assert_eq!(parsed, home);

        let lib = LibraryJson::from_data(
            &LibraryV3 {
                items: vec![LibraryItem {
                    uri: COLLECTION_TRACKS_URI.into(),
                    kind: LibraryKind::LikedSongs,
                    name: "Liked Songs".into(),
                    pinned: true,
                    ..Default::default()
                }],
                total_count: 1,
            },
            false,
        );
        let raw_lib = serde_json::to_string(&lib).unwrap();
        let parsed_lib: LibraryJson = serde_json::from_str(&raw_lib).unwrap();
        assert_eq!(parsed_lib.items[0].kind, "liked_songs");
        assert!(parsed_lib.items[0].pinned);
    }
}
