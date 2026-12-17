# DRAEVX — NEURAL CORE Architecture & Documentation

## Project Structure (`app/src/main/java/com/example/draevx/`)
- `core/database/` — Room Database (`DraevxDatabase`) with 10 tables: instances, installed Minecraft versions, mods, GUI profiles, downloaded artworks, download tasks, Java runtimes, touch control layouts, 3D character models, and Microsoft accounts.
- `core/preferences/` — DataStore (`LauncherPreferences`) for video/renderer defaults, mouse cursor settings, download policies, and onboarding completion.
- `core/security/` — Android Keystore AES-256-GCM token vault (`KeyStoreTokenVault`), unified API config file loader (`ApiConfigManager` / `ApiConfigParser`), Zip-Slip path traversal guard (`SafeArchiveExtractor`), and SHA-1/SHA-256 `IntegrityVerifier`.
- `core/network/` — HTTPS-only clients for Mojang Piston Meta API, Modrinth API v2, CurseForge Eternal API v1, Fabric/Quilt Meta APIs, AniList GraphQL API, Jikan API v4, and Microsoft OAuth2 Device Code -> Xbox Live -> XSTS -> Minecraft Services.
- `core/downloads/` — Shared `CentralDownloadManager` supporting pause, resume (`Range`), cancel, retry, live byte speed, SHA-1 verification, free-space checks, and offline artwork thumbnail generation.
- `core/storage/` — `StorageAnalyzer` with real directory usage breakdown, large-file scanner, cache cleaner, and ZIP instance backup/restore.
- `core/telemetry/` — Real Android RAM, CPU/ABI, Thermal Status, Vulkan/GLES, Storage, and Choreographer UI FPS monitor + `DiagnosticsLogger`.
- `engine/minecraft/` — `MinecraftLaunchEngine` (`options.txt` writer, JVM argument validator, authentic command builder, native `ProcessBuilder` runner) and pre-installed `DraevxFpsBoostEngine`.
- `engine/characters/` — Real binary `.glb`/`.vrm` glTF 2.0 static mesh parser (`Static3DMeshEngine`) with animation playback permanently disabled.
- `engine/models/` — Custom Anime GUI Studio models, 7 editable theme presets, safe JSON validation, and 5 Touch Control presets.
- `ui/` — Landscape-only Jetpack Compose interface (`DraevxRootApp`, `DashboardScreen`, `GuiStudioScreen`, `InstancesScreen`, `ModHubScreen`, `PerformanceAndFpsBoostScreen`, `AnimeGalleryScreen`, `Character3DScreen`, `DownloadsStorageScreen`, `SettingsScreen`).

## API Integrations & Config File
- **Zero-Key APIs (Active Out of the Box)**: Mojang Piston Meta, Modrinth v2, Fabric Meta, Quilt Meta, AniList GraphQL, Jikan v4.
- **Configurable Keys (`api_config.json` or `.env` — Never Hardcoded)**:
  Both keys are loaded dynamically by `ApiConfigManager` in priority order:
  1. Runtime config file at `<filesDir>/config/api_config.json` (auto-initialized from template; importable/exportable/editable in **Settings → 11. Account & API Config**; supports JSON or `KEY=VALUE` `.env` format).
  2. Encrypted Android Keystore backup (`KeyStoreTokenVault`).
  3. Build-time `.env` / AI Studio Secrets (`BuildConfig.MICROSOFT_CLIENT_ID` & `BuildConfig.CURSEFORGE_API_KEY`).
  - Template at project root: `/api_config.example.json` (`api_config.json` is gitignored):
    - `microsoft_client_id` / `MICROSOFT_CLIENT_ID` — Microsoft Entra / Azure Public Client App ID for official Microsoft Minecraft OAuth sign-in (https://portal.azure.com).
    - `curseforge_api_key` / `CURSEFORGE_API_KEY` — Optional CurseForge Eternal API key for browsing CurseForge in Mod Hub (https://console.curseforge.com/).

## Licenses & Attributions
- Minecraft is a trademark of Mojang Synergies AB. DRAEVX is an independent open-architecture launcher.
- Modrinth API v2 used under Modrinth API terms; optimization mods (Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling, ModernFix) are fetched directly from Modrinth with version/loader compatibility verification.
- Real anime artwork is fetched live from AniList GraphQL API and Jikan API v4 with studio/creator attribution.
- Open CC0 / CC-BY 3D sample models are sourced from VRM Consortium and Khronos glTF-Sample-Assets.
- Note on Native Android OpenJDK / GL Bridge: Running desktop Minecraft Java bytecode natively on Android requires an Android-compiled OpenJDK (`arm64-v8a`) and OpenGL-to-GLES/Vulkan bridge (e.g., PojavLauncher GPL-3.0 native libraries). DRAEVX verifies local JRE binaries transparently and never fakes execution or bypasses Microsoft authentication.
