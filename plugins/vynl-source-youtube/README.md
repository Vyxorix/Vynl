# Vynl YouTube Source Plugin (`com.vynl.plugin.youtube`)

Standalone, separately installable YouTube source plugin for **Vynl** powered by [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor).

## Design & Policy Boundaries
- **Not bundled in the main Vynl APK**: Built in its own standalone Gradle project (`com.vynl.plugin.youtube`) so the main Vynl APK (`com.vynl.app`) contains zero YouTube extraction code or dependencies.
- **Streaming only — zero downloads**: Exposes `vynl.plugin.streaming_only=true` and `streamingOnly=true`, requests only `android.permission.INTERNET`, and provides ephemeral playback URLs without permanent storage or download managers.
- **User choice notice**: Vynl requires a one-time user acknowledgment in **Settings > Sources** before enabling this plugin, noting that YouTube extraction may conflict with YouTube's Terms of Service.
- **Resilience**: Cycles through client profiles (`YT Music Web Remix`, `YouTube Android Client`, `YouTube Web Standard`) with bounded retries, clear error classification, and an in-app **Refresh Resolver** IPC action.

## Build & Test Standalone
```bash
cd plugins/vynl-source-youtube
gradle testDebugUnitTest assembleDebug
```
