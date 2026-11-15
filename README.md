# AUREL Hi-Res — Qobuz Edition (Android alpha)

An independent Android music player with a Qobuz-inspired visual design, native HTTPS Qobuz API integration, token and email/password sign-in attempts, searchable tracks/albums, user favourites, playlists, native MediaPlayer playback where Qobuz supplies a playable HTTPS stream, queue, repeat, shuffle, 3-band Android EQ, and requested audio quality up to 24-bit/192 kHz.

**Important: This is an alpha source project, not a compiled APK.** The execution environment used to prepare it did not have Android SDK, Gradle or APK signing tools, and could not download them. Runtime compatibility and Qobuz authentication/streaming have not been tested with a real account. It must be compiled and tested on an Android device before distribution. The current Qobuz API may use protected segmented streams that this app cannot decode.

## Build APK

### Android Studio
1. Open the `AurelHiRes` directory in Android Studio (JDK 17 recommended).
2. Let Gradle sync, install Android SDK 35 if prompted.
3. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Debug APK should appear at `app/build/outputs/apk/debug/app-debug.apk`.

### GitHub Actions
Upload the project to a private GitHub repository (include the hidden `.github/workflows/android.yml` file). Use **Actions → Build Android APK → Run workflow**, then download the `AurelHiRes-debug-apk` build artifact. This creates a debug-signed APK. **No user credentials belong in the repository.**

## Authentication
- Token: Supply your own Qobuz `X-User-Auth-Token`, approved `app_id`, and matching `app_secret` inside the login screen. `user_id` is an optional equality check; subscription status is extracted from the API response rather than accepted as text.
- Password: Sends email/password to Qobuz `user/login` through HTTPS and expects a token in reply. Qobuz may deny this flow due to CAPTCHA/OAuth requirements. Password is never saved. Use token login if rejected.
- Token and app secret are persisted with AES-256 GCM in Android Keystore-protected preferences. Android backup is disabled. The supplied sample token/credentials are **not embedded**.

## Playback limitations
- This alpha requests a signed Qobuz stream using the older `track/getFileUrl` and current `file/url` endpoints. It only plays if the server returns a **direct HTTPS file URL** that Android MediaPlayer supports. Protected/segmented Qobuz `qbz-1` streams are **not** implemented. That requires an authorized, compatible stream SDK; no DRM bypass is attempted.
- Quality settings set an **upper bound on the requested source**. They do not guarantee the returned format, hardware output rate, exclusive DAC control, bit-perfect output, or subscription entitlement.
- No offline download, no Qobuz Connect support, no Android Auto, no dedicated service for uninterrupted background playback, and no device-level bit-perfect USB DAC engine in this alpha.
- Direct password flow, catalogue responses, playback signatures, API rate limits and formats may change without warning.

## Safety & privacy
Never put live access tokens or App Secrets into source control, APK resources or public bug reports. As the token was pasted into a chat, consider invalidating/rotating it if it is a live credential. Connect only your own authorized Qobuz account. This app is **not** affiliated with or endorsed by Qobuz.

## Layout
- `app/src/main/java/com/aurel/hires/` — native Android host, API bridge, Android Keystore.
- `app/src/main/assets/` — local responsive HTML/CSS/JS interface.
- `.github/workflows/android.yml` — remote debug APK builder.

## Technical choices
Gradle 8.9, Android Gradle Plugin 8.7.3, JDK 17, compile/target SDK 35, min SDK 26, Java, built-in Android WebView and MediaPlayer. No external runtime dependencies.

## API references
- Qobuz API terms: https://static.qobuz.com/apps/api/QobuzAPI-TermsofUse.pdf
- Qobuz Help: https://help.qobuz.com/en/articles/10206-how-do-i-experience-hi-res-on-android
- 2026 community API capture and OAuth behavior: https://github.com/arthursoares/qobuz_tidal_api_client/blob/main/docs/api-spec.md
