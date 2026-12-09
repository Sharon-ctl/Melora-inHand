# Melora inHand

Melora for Android: a fast, simple music player that searches and streams through YouTube Music without an account. It is the phone version of [Melora-Desk](https://github.com/Sharon-ctl/Melora-Desk), and it shares the same Rust code for search, queue and stream lookup.

> Early version (0.0.6). Search, playback, queue and the system media card are available; see [Status](#status).

## How it is built

```
rust/melora-core    YouTube Music client (same code as Melora-Desk) + HTTPS transport
rust/melora-ffi     UniFFI bridge: MeloraEngine { search, upNext, stream }
android/            Jetpack Compose UI + Media3 playback service
```

Rust does the thinking, Android does the playing. Background audio, the lock screen, headset buttons and Bluetooth controls all go through Android's own media session, which is what keeps playback reliable with the screen off.

### The media card

Melora does not draw its own notification. Every track in the queue carries its title, artist, duration and square artwork, and Android builds the notification and the quick settings media card from that. On Android 13 and newer the system shows the cover full-bleed behind the title and play button. On older versions you get the classic notification layout.

## Build

You need Rust, Android Studio (or the SDK and NDK), and `cargo-ndk`.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --locked

cargo test --workspace            # core tests, runs anywhere
bash scripts/build-core.sh debug  # .so for every ABI + Kotlin bindings
gradle -p android assembleDebug
```

Pushing to `main` runs the same steps in GitHub Actions and uploads the APK as a build artifact. Pushing a `v*` tag attaches it to a release.

## Status

- [x] Rust core ported from Melora-Desk, tests passing
- [x] UniFFI bridge and Kotlin bindings
- [x] Search, now playing, queue, mini player
- [x] Home recommendations, liked songs, and local playlists
- [x] Language, artist and genre discovery filters; similar tracks based on liked songs
- [x] Playback position restore, volume control and Android audio output picker
- [x] Android backup and restore for likes, playlists, settings and playback state
- [x] In-app APK updates through Android's PackageInstaller session API
- [x] Stable release signing for compatible in-app updates
- [x] Single-track autoplay queue for normal playback; playlists keep their saved order
- [x] Floating glass mini player, per-song likes, and accent color settings
- [x] GitHub release update check and Android APK installer flow
- [x] Media3 service with MediaSession, artwork and notification controls
- [ ] First run on real devices (stream URLs from googlevideo can behave differently per network)
- [ ] Stable release signing key (CI debug signing can require uninstalling before installing a new release)

YouTube Music's unauthenticated interface can change or restrict requests. Some tracks, regions or networks may not be available for anonymous playback.

## License

MIT. See [LICENSE](LICENSE). Transport icons are Google Material Icons (Apache-2.0), adapted from Melora-Desk; see [the icon attribution](android/app/src/main/assets/icons/LICENSE.txt).
