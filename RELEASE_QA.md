# Release device checks

Run these checks on physical devices before calling a release production ready. The Android CI build verifies compilation and Rust tests, but cannot validate OEM audio routing or local document providers.

## Playback and audio

- [ ] Search for a track, play it, pause, resume, seek, skip, and repeat.
- [ ] Pause for more than ten minutes, then resume from the system media card.
- [ ] Start a sleep timer, close the app screen, and confirm playback pauses at the deadline.
- [ ] Switch between the phone speaker, wired audio, and Bluetooth from the audio output chooser.
- [ ] Disconnect Bluetooth during playback and confirm audio resumes on the phone speaker.
- [ ] Try an unavailable or region blocked track and confirm the retry message and local diagnostics are useful.

## Library and local audio

- [ ] Add MP3, AAC/M4A, and FLAC files through the system document picker.
- [ ] Play local files in sequence, add them to a playlist, and restart the app to verify access persists.
- [ ] Rename a playlist, reorder tracks, remove a track, and confirm the saved order survives restart.
- [ ] Export the library, import it on a clean install, and verify likes, playlists, and listening history.
- [ ] Import a malformed or oversized file and confirm the existing library stays intact.

## Android and release

- [ ] Verify notification permission and media controls on Android 13 and newer.
- [ ] Verify background playback and audio focus when another app starts audio.
- [ ] Switch playback between built-in output and each connected Bluetooth media device while music is playing.
- [ ] Confirm devices exposing multiple Bluetooth profiles appear once and audio remains audible after route changes.
- [ ] Let autoplay run through several tracks; confirm played titles are not suggested again and notification Next appears for its prefetched track.
- [ ] Add tracks with both Add to queue and Play next during playlist playback; confirm autoplay resumes after the last queued item.
- [ ] Complete an in-app update and confirm the downloaded APK is removed after PackageInstaller stages it.
- [ ] Connect with Android Auto and browse Recent songs, Liked songs, and Playlists.
- [ ] Start a song and a playlist from Android Auto; verify next, previous, and resume controls.
- [ ] Open synced lyrics, confirm the active line follows playback, and check the plain-lyrics fallback.
- [ ] Open lyrics for a track with no match and verify the empty state does not interrupt playback.
- [ ] Check screen transitions, lyrics panel changes, list updates, and mini-player motion on a lower-end device.
- [ ] Install a signed update over the previous stable build and verify app data remains intact.
- [ ] Check TalkBack labels, large font scaling, and portrait/landscape layouts.
