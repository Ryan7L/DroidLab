# DroidLab — Agent Instructions

WanAndroid client (Chinese developer community). Single `:app` module, two product flavors:
`wanandroid` (`com.ryan.wanandroid`, in-app update on) and `devdroid` (`com.crayon.devdroid`, in-app update on).

## Toolchain

| Tool | Version |
|------|---------|
| Gradle | 9.4.1 |
| AGP | 9.2.1 |
| Kotlin | 2.2.21 |
| JDK | 17 (`jvmToolchain(17)`) |
| compileSdk / targetSdk | 36 |
| minSdk | 24 |

Version catalog at `gradle/libs.versions.toml`. Annotations via **kapt** (not KSP).

## Build commands

```bash
# Debug build (wanandroid flavor)
./gradlew assembleWanandroidDebug

# Debug build (devdroid flavor)
./gradlew assembleDevdroidDebug

# Full build (both flavors × both types = 4 variants)
./gradlew build

# Clean
./gradlew clean
```

Lint is configured with `abortOnError = false` — lint errors never fail the build.

## No tests exist

There are no `src/test/` or `src/androidTest/` directories and zero test dependencies. Running test tasks will succeed vacuously.

## Dual architecture

The codebase is actively transitioning. **Do not mix the two patterns.**

### Legacy — `com.ryan.wanandroid`

- Mixed Java/Kotlin, RxJava 2 Observables, EventBus, `per.goweii.rxhttp` networking
- MVVM: `BaseMvvmActivity` / `BaseMvvmFragment` / `BaseViewModel` in `core.base.mvvm`
- Feature modules under `module/` with `ui/` + `vm/` subpackages

### Modern — `com.ryan.devdroid` (target architecture)

- Kotlin only, Coroutines + Flow + StateFlow, Retrofit 3 + Kotlinx Serialization, Room
- Clean architecture: `data/` (repository, remote, local, mapper) → `domain/` (model) → `ui/`
- No DI framework — singletons via `object` / companion + DCL; ViewModels use `viewModelFactory`
- Custom URL Router at `common.core.router` with scheme `wana://www.wanandroid.com/`
- Architecture doc: `app/src/main/java/com/ryan/devdroid/android_mvvm_architecture.md`

**New features should follow the `devdroid` pattern.**

## Key entrypoints

| What | File |
|------|------|
| Application class | `app/.../wanandroid/common/WanApp.kt` — runs 8 `InitTask`s in `onCreate()` |
| Launcher Activity | `app/.../module/main/ui/activity/MainActivity.kt` — ViewPager with TrendingFragment (left) + MainFragment (right, 5 bottom tabs) |
| Deep link handler | `app/.../module/main/ui/activity/RouterActivity.kt` — handles `https://`, `wana://`, text shares |
| Room DB singleton | `app/.../devdroid/data/local/WanDb.kt` — access via `WanDb.db()` |
| Retrofit client | `app/.../devdroid/common/core/network/RetrofitClient.kt` |
| API services | `app/.../devdroid/common/core/network/ApiService.kt` (base), `data/remote/api/` (concrete) |

## Build configuration quirks

- **`local.properties`** (gitignored) provides `BuildConfig` fields: Google Ad IDs, WanPwd encryption keys, CDKey class, Developer ID. Missing keys fall back to empty strings.
- **Signing**: both debug and release use `demo.jks` at the repo root. Password defaults in `app/build.gradle.kts` if `local.properties` keys are absent.
- **`gradle.properties`** sets several AGP compatibility flags to legacy/off values (`nonTransitiveRClass=false`, `nonFinalResIds=false`, etc.). `enableJetifier=true` is still on.
- **No ProGuard/R8 active** — `isMinifyEnabled = false` and `isShrinkResources = false` on both build types.
- **CI** (`.github/workflows/android.yml`) is broken: uses JDK 11 but the project requires 17.

## UI conventions

- ViewBinding + XML layouts (no Compose, no data binding)
- ViewPager (v1, not ViewPager2) for main shell
- No Jetpack Navigation — use the custom `Router` or direct Activity/Fragment launches
- 6 locales: Chinese (default), Arabic, English, Spanish, French, Russian
- Dark mode via `values-night/` resource qualifiers
- Theme switching via empty `MainActivity` subclasses (`MainActivityRed`, etc.) toggled through `PackageManager`

## Dependencies worth knowing

- **EventBus** (greenrobot) for inter-component events in legacy code
- **BRVAH** (BaseRecyclerViewAdapterHelper) — both v2 (legacy) and v4 (modern) are declared
- **SmartRefreshLayout** for pull-to-refresh patterns
- **Glide 5** for images, with OkHttp integration
- **RxHttp** (`per.goweii.rxhttp`) for legacy networking
- **Room 2.8.4** with `room.incremental=true` annotation argument

## What NOT to do

- Do not add Compose dependencies — the project uses XML layouts
- Do not add a DI framework — dependencies are manually wired
- Do not add Jetpack Navigation — use the existing custom Router
- Do not put new code in `com.ryan.wanandroid` — use `com.ryan.devdroid`
- Do not add `kapt` processors — if adding new annotation processing, prefer KSP where available
- Do not assume tests exist — there are none
