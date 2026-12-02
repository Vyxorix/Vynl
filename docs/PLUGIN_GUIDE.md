# Vynl Music Source Plugin Guide

Vynl is designed so the player core (`:core:player`) and UI know nothing about specific music backends. Every music provider implements a single source-agnostic contract and integrates through one of two extension models:

1. **Bundled Gradle Source Module** (`:source:<name>`) — best for open, tracker-free backends (e.g., Audius, Jamendo, Internet Archive, Subsonic/Navidrome, Local MediaStore).
2. **Standalone External Plugin APK** (`com.vynl.source.PLUGIN`) — best for third-party extractors or policy-sensitive sources (such as `plugins/vynl-source-youtube` / `com.vynl.plugin.youtube`) that must remain outside the main Vynl APK.

---

## Option 1: Bundled Gradle Source Module

### 1. Create the module
Create `:source:<my_source>` with `build.gradle.kts` depending on `api(project(":core:source"))` and register it in `settings.gradle.kts` and `app/build.gradle.kts`.

### 2. Implement `MusicSource`
Implement `com.vynl.core.source.MusicSource` (or `RefreshableMusicSource` if your resolver supports an in-app refresh action):

```kotlin
@Singleton
class MyCustomMusicSource @Inject constructor(
    private val httpClient: OkHttpClient,
    private val json: Json,
    private val configProvider: SourceConfigProvider
) : MusicSource {
    override val kind: SourceKind = SourceKind.AUDIUS // or new SourceKind entry
    override val capabilities: SourceCapabilities = SourceCapabilities(
        supportsSearch = true,
        supportsTrackLookup = true,
        supportsStreamResolution = true,
        supportsSuggestions = true,
        supportsTrending = true
    )
    // Implement healthCheck(), search(), lookupTrack(), resolveStream(), fetchSuggestions(), fetchTrending()
}
```

### 3. Error Isolation Rules
- **Never throw uncaught exceptions** from `search()`, `resolveStream()`, or `healthCheck()`. Return `SourceResult.Failure(SourceError.*)` with an accurate subtype (`Network`, `RateLimited`, `NotFound`, `ParseError`, or `Unavailable`).
- `MusicSourceRegistry` executes searches concurrently inside `coroutineScope` and isolates each provider so a failing source logs to the Health Dashboard without blocking healthy sources or crashing playback.

### 4. Bind with Hilt `@IntoSet`
```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class MyCustomSourceModule {
    @Binds
    @IntoSet
    abstract fun bindSource(impl: MyCustomMusicSource): MusicSource
}
```

### 5. Credentials & User Secrets
Never hardcode API keys or passwords. Read user-entered secrets via `SourceConfigProvider` backed by `VynlEncryptedSecretStore` (AES-256-GCM in Android Keystore).

---

## Option 2: External Installable Plugin APK (`com.vynl.source.PLUGIN`)

Vynl discovers external plugin APKs automatically at runtime via `PluginDiscoveryManager` (`PackageManager.queryIntentContentProviders` for `com.vynl.source.PLUGIN`) and communicates over `ContentResolver.call(...)` using JSON payloads defined in `VynlPluginContract`.

### 1. Manifest Declaration (in the plugin APK)
```xml
<provider
    android:name=".MyPluginProvider"
    android:authorities="com.example.vynl.plugin.provider"
    android:exported="true">
    <intent-filter>
        <action android:name="com.vynl.source.PLUGIN" />
    </intent-filter>
    <meta-data android:name="vynl.plugin.source_kind" android:value="YOUTUBE" />
    <meta-data android:name="vynl.plugin.display_name" android:value="My Plugin" />
    <meta-data android:name="vynl.plugin.streaming_only" android:value="true" />
</provider>
```
> Keep `vynl.plugin.streaming_only` set to `true` for streaming-only sources so Vynl sets `supportsDownloads = false`.

### 2. Required `ContentProvider.call(method, arg, extras)` Methods
Return a `Bundle` containing `KEY_PAYLOAD_JSON` (`"payload_json"`) serialized as UTF-8 JSON:

| Method | Request `extras` | Response DTO (`VynlPluginContract`) |
|---|---|---|
| `ping` | *(none)* | `PluginHealthResponsePayload` |
| `search` | `query` (String), `filter` (String), `limit` (Int) | `PluginSearchResponsePayload` |
| `lookup_track` | `track_id` (String) | `PluginTrackLookupPayload` |
| `resolve_stream` | `track_id` (String), `quality` (String) | `PluginStreamResponsePayload` |
| `fetch_suggestions` | `query` (String) | `PluginSuggestionsPayload` |
| `fetch_trending` | `limit` (Int) | `PluginTracksListPayload` |
| `refresh_resolver` | *(none)* | `PluginRefreshResponsePayload` |

### 3. Reference Implementation
See `plugins/vynl-source-youtube/` (`com.vynl.plugin.youtube`) for a complete standalone Gradle project implementing NewPipeExtractor with client profile fallbacks, bounded retries, error classification, streaming-only enforcement, and unit/Robolectric tests.

---

## Provider Testing Checklist
Before submitting a new source module or plugin:
1. Add `MockWebServer` or recorded-response tests covering `healthCheck()`, `search()`, `lookupTrack()`, and `resolveStream()` across quality presets.
2. Verify HTTP 401/403, 404, 429 (`Retry-After`), malformed JSON, and offline `UnknownHostException` return clean `SourceResult.Failure` errors.
3. Verify secrets/passwords never appear in logs or unencrypted storage.
4. Run `gradle ktlintCheck detekt testDebugUnitTest`.
