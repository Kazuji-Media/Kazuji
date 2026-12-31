# Kazuji - Agent Development Guide

**Project:** Kazuji - Free and open-source manga reader for Android
**Fork lineage:** Kazuji is a fork of [Futon](https://github.com/AppFuton/Futon), itself a fork of [Kotatsu](https://github.com/KotatsuApp/Kotatsu).
**Language:** Kotlin  
**Build System:** Gradle with Kotlin DSL  
**Minimum SDK:** 23 (Android 6.0+)  
**Target SDK:** 36

---

## Build Commands

### Standard Builds

```bash
# Debug build (disposable debug signing; applicationIdSuffix = .debug)
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Release build (uses signingConfigs.release env vars or interactive prompt)
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk

# Nightly build (auto-generates version from date; applicationIdSuffix = .nightly)
./gradlew assembleNightly
# Output: app/build/outputs/apk/nightly/app-nightly.apk

# CI PR check command (.github/workflows/debug.yml)
./gradlew :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:assembleDebug \
  --stacktrace --no-build-cache --no-configuration-cache
```

### Build Variants & Signing

- **Signing env vars (`app/build.gradle`):** `release` and `nightly` read `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` (prompting interactively if unset).
- **Installable Dev signing (`.github/workflows/stable-dev.yml`):** passing `-PstableDevSigning=true` signs `debug` with `DEV_KEYSTORE_FILE`, `DEV_KEYSTORE_PASSWORD`, `DEV_KEY_ALIAS`, and `DEV_KEY_PASSWORD` (`io.github.kazuji.debug`).
- **Parsers override:** pass `-DparsersVersionOverride=<full-commit-sha>` to test a specific commit of `Kazuji-Media/kotatsu-parsers-redo` instead of `gradle/libs.versions.toml` (`versions.parsers`).

### Lint & Verification

```bash
# Run all checks (lint + tests)
./gradlew check

# Lint only (abortOnError true in app/build.gradle)
./gradlew lint

# Lint specific variant
./gradlew lintDebug
```

### Testing

```bash
# Run ALL unit tests (fast, JVM-only)
./gradlew test

# Run tests for specific variant
./gradlew testDebugUnitTest

# Run instrumented tests (requires device/emulator)
./gradlew connectedDebugAndroidTest

# Run a specific test class
./gradlew test --tests "io.github.kazuji.core.github.VersionIdTest"

# Run a specific test method
./gradlew test --tests "io.github.kazuji.core.github.VersionIdTest.testVersionIdParse"

# Run instrumented test class
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.kazuji.core.db.MangaDatabaseTest

# Run specific instrumented test method
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.kazuji.core.db.MangaDatabaseTest#migrateAll
```

### Local Proof vs Device Proof

- **Local (JVM / host):** `./gradlew :app:testDebugUnitTest`, `./gradlew lint`, `./gradlew assembleDebug`, and `./gradlew assembleDebugAndroidTest` prove compilation, JVM unit logic (with `unitTests.includeAndroidResources true`), lint compliance, and APK packaging.
- **Device / emulator:** `./gradlew connectedDebugAndroidTest` (via `io.github.kazuji.HiltTestRunner`) and real-device APK runs are required to prove Room migrations (`MangaDatabaseTest#migrateAll`), `AppValidator` package signature verification (`CERT_SHA256`), WorkManager jobs, WebView/Cloudflare flows, and UI behavior. Ephemeral PR debug APKs cannot upgrade `Kazuji Dev` (`stableDevSigning`) or `io.github.kazuji` release installs because their signing certificates differ.

### Clean & Rebuild

```bash
# Clean build artifacts
./gradlew clean

# Full rebuild
./gradlew clean assembleDebug
```

---

## Code Style Guidelines

### Import Organization

Imports follow a strict order:
1. Android/AndroidX imports (grouped by component)
2. Third-party libraries (Hilt, Kotlin coroutines, etc.)
3. Internal project imports (`io.github.kazuji.*`)
4. `javax.inject` imports (always last)

```kotlin
import android.content.Intent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import io.github.kazuji.R
import io.github.kazuji.core.ui.BaseActivity
import javax.inject.Inject
```

**Import Aliases:** Use for Material components:
```kotlin
import com.google.android.material.R as materialR
import androidx.appcompat.R as appcompatR
```

### Formatting & Indentation

- **Source of truth:** `.editorconfig` and `gradle.properties` (`kotlin.code.style=official`)
- **Indentation:** `.editorconfig` sets `indent_style = space`, `indent_size = 4`, `tab_width = 4` (many legacy files still use tabs; match the file being edited and follow `.editorconfig` for new code)
- **Line length:** Max 120 characters (soft limit)
- **Trailing commas:** Enabled for Kotlin (`ij_kotlin_allow_trailing_comma = true`, `ij_kotlin_allow_trailing_comma_on_call_site = true`)
- **Expression bodies:** Prefer for single-expression functions
- **Charset:** UTF-8
- **End of line:** LF (Unix style)
- **Final newline:** Required

**EditorConfig Rules (`.editorconfig`):**
```
indent_style = space
indent_size = 4
tab_width = 4
max_line_length = 120
insert_final_newline = true
disabled_rules = no-wildcard-imports, no-unused-imports
```

### Naming Conventions

#### Classes & Interfaces (PascalCase)
Use suffixes to indicate purpose:
- `*Activity`, `*Fragment`, `*Service` — Android components
- `*ViewModel` — ViewModels
- `*Repository` — Repositories
- `*UseCase` — Domain use cases
- `*Dao` — Room DAOs
- `*Entity` — Database entities
- `*AD` — Adapter Delegates (e.g., `BookmarkLargeAD`)
- `*Helper` — Helper classes
- `*Worker` — WorkManager workers

#### Variables & Functions (camelCase)
```kotlin
val isResumeEnabled        // Boolean: is/has/should prefix
val onOpenReader           // Event flow
private val viewModel by viewModels<MainViewModel>()
fun adjustFabVisibility()  // Descriptive verbs
```

**Constants:**
```kotlin
private const val MAX_PARALLELISM = 4
private const val NO_ID = 0L

companion object {
    private const val TAGS_LIMIT = 12
    const val TAG_ONESHOT = "oneshot"  // Public constants
}
```

### Type Annotations

**Use explicit types when:**
- Clarity improves understanding
- Type inference is ambiguous
- Public API contracts

**Omit when:**
- Type is obvious from right-hand side
- Local variables with clear initialization

```kotlin
// Explicit type for clarity
val settings: AppSettings = ...

// Type inference acceptable
val count = list.size
```

---

## Error Handling

### Exception Patterns

#### runCatchingCancellable
**Always use** `org.koitharu.kotatsu.parsers.util.runCatchingCancellable` instead of standard `runCatching` to preserve `CancellationException`:

```kotlin
runCatchingCancellable {
    LocalMangaParser(localManga.url.toUri()).getMangaInfo()
}.onFailure {
    it.printStackTraceDebug()
}.getOrNull()
```

#### Debug Stack Traces
Use `printStackTraceDebug()` extension (`app/src/debug/kotlin/io/github/kazuji/core/util/ext/Debug.kt`) — prints/logs in `debug` builds and compiles to no-op in `release` and `nightly`:

```kotlin
} catch (e: IllegalStateException) {
    e.printStackTraceDebug()
}
```

#### CancellationException Handling
**Never swallow** `CancellationException` — always re-throw:

```kotlin
try {
    doWork()
} catch (e: CancellationException) {
    throw e  // REQUIRED - do not catch or ignore
} catch (e: Throwable) {
    e.printStackTraceDebug()
    Result.failure()
}
```

#### ViewModel Error Handling
Use `BaseViewModel` (`app/src/main/kotlin/io/github/kazuji/core/ui/BaseViewModel.kt`) and `MutableEventFlow` (`app/src/main/kotlin/io/github/kazuji/core/util/ext/EventFlow.kt`):

```kotlin
val onError = MutableEventFlow<Throwable>()

// Extension function from BaseViewModel for flow error handling
repository.observeData()
    .withErrorHandling()
    .stateIn(viewModelScope, SharingStarted.Lazily, defaultValue)
```

### Null Safety

```kotlin
checkNotNull(value) { "Descriptive error message" }  // With message
requireNotNull(value)
value?.let { /* safe access */ }
value ?: defaultValue  // Elvis operator
```

---

## Dependency Injection (Hilt)

### Component Annotations

```kotlin
@AndroidEntryPoint      // Activities, Fragments, Services, Views
@HiltViewModel          // ViewModels
@HiltWorker             // WorkManager Workers
@HiltAndroidTest        // Test classes
```

### Scope Annotations

```kotlin
@Singleton              // Application-wide single instance
@Reusable               // May be pooled, not guaranteed singleton
@ViewModelScoped        // Scoped to ViewModel lifecycle
```

### Injection Patterns

#### Constructor Injection (Preferred)
```kotlin
@Singleton
class LocalMangaRepository @Inject constructor(
    private val storageManager: LocalStorageManager,
    private val localMangaIndex: LocalMangaIndex,
    @LocalStorageChanges private val localStorageChanges: MutableSharedFlow<LocalManga?>,
    private val settings: AppSettings,
) : MangaRepository
```

#### Field Injection (Android Components Only)
```kotlin
@AndroidEntryPoint
class MainActivity : BaseActivity<ActivityMainBinding>() {
    @Inject
    lateinit var settings: AppSettings
    
    private val viewModel by viewModels<MainViewModel>()
}
```

#### Assisted Injection (Workers)
```kotlin
@HiltWorker
class TrackWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val captchaHandler: CaptchaHandler,
) : CoroutineWorker(context, workerParams)
```

### Custom Qualifiers
Define in `app/src/main/kotlin/io/github/kazuji/local/data/Qualifiers.kt`:

```kotlin
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class LocalStorageChanges

// Usage:
@LocalStorageChanges 
private val localStorageChanges: MutableSharedFlow<LocalManga?>
```

---

## Coroutines & Flow

### Dispatcher Usage

**Always specify dispatchers explicitly:**

```kotlin
launchJob(Dispatchers.Default) {
    // CPU-intensive work
}

withContext(Dispatchers.IO) {
    // I/O operations
}

viewModelScope + Dispatchers.IO  // Combined scope
```

### Flow Patterns

#### StateFlow for UI State
```kotlin
val isRunning = scheduler.observeIsRunning()
    .stateIn(viewModelScope + Dispatchers.IO, SharingStarted.Lazily, false)
```

#### SharedFlow for Events
```kotlin
val onOpenReader = MutableEventFlow<Manga>()  // Custom event flow

// Emit event
onOpenReader.call(manga)
```

#### Flow Transformations
```kotlin
combine(
    observeHeader(),
    quickFilter.appliedOptions,
    repository.observeTrackingLog(limit, filters)
) { header, filters, list ->
    // Transform
}.catch { e ->
    emit(listOf(e.toErrorState(canRetry = false)))
}.stateIn(viewModelScope + Dispatchers.IO, SharingStarted.Eagerly, listOf(LoadingState))
```

### Concurrency Control

#### ChannelFlow for Parallel Processing
```kotlin
channelFlow {
    for (file in files) {
        launch(dispatcher) {
            runCatchingCancellable {
                val result = processFile(file)
                send(result)
            }
        }
    }
}
```

#### Semaphore for Limited Parallelism
```kotlin
private val semaphore = Semaphore(MAX_PARALLELISM)

semaphore.withPermit {
    // Limited concurrent execution
}
```

---

## Project Structure

### Feature-Based Architecture

```
app/src/main/kotlin/io/github/kazuji/
├── <feature>/
│   ├── data/           # Repositories, DAOs, Entities
│   ├── domain/         # Use cases, Business logic
│   └── ui/             # Activities, Fragments, ViewModels
│       ├── adapter/    # RecyclerView adapters
│       └── model/      # UI models
├── core/               # Shared utilities
│   ├── db/            # Database
│   ├── network/       # OkHttp, interceptors
│   ├── prefs/         # Settings
│   ├── ui/            # Base UI classes
│   └── util/          # Extensions
```

Also present: `app/src/main/kotlin/eu/kanade/tachiyomi/` (Mihon extension compatibility layer), Jetpack Compose (`buildFeatures.compose = true` in `app/build.gradle`), and design tokens in [DESIGN.md](./DESIGN.md).

### Main Features
- `tracker/` — Manga tracking
- `reader/` — Manga reader
- `favourites/` — Favorites management
- `history/` — Reading history
- `search/` — Search functionality
- `download/` — Download manager
- `local/` — Local manga storage
- `bookmarks/` — Bookmarks
- `scrobbling/` — External service integration
- `settings/` — App configuration
- Other feature packages: `alternatives/`, `backups/`, `browser/`, `details/`, `explore/`, `filter/`, `image/`, `list/`, `main/`, `mihon/`, `picker/`, `remotelist/`, `stats/`, `suggestions/`, `sync/`, `widget/`

---

## Testing

### Test Organization

```
app/src/
├── test/                    # Unit tests (JVM-only, fast)
│   └── kotlin/io/github/kazuji/
│       └── *Test.kt
└── androidTest/             # Instrumented tests (requires device)
    ├── assets/              # Test data (JSON, backups)
    └── kotlin/io/github/kazuji/
        ├── HiltTestRunner.kt     # Custom runner
        ├── Instrumentation.kt    # awaitForIdle() helper
        ├── SampleData.kt         # Test data loader
        └── *Test.kt
```

### Unit Test Pattern

```kotlin
class VersionIdTest {
    @Test
    fun testVersionIdParse() {
        val version = VersionId("2.0")
        assertEquals(2, version.major)
        assertEquals(0, version.minor)
    }
    
    @Test
    fun testCoroutines() = runTest {  // kotlinx-coroutines-test
        val result = suspendingFunction()
        assertNotNull(result)
    }
}
```

### Instrumented Test Pattern

```kotlin
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class AppShortcutManagerTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)
    
    @Inject
    lateinit var repository: HistoryRepository
    
    @Inject
    lateinit var database: MangaDatabase
    
    @Before
    fun setUp() {
        hiltRule.inject()
        database.clearAllTables()
    }
    
    @Test
    fun testFeature() = runTest {
        // Setup
        repository.addOrUpdate(/* ... */)
        
        // Wait for async operations
        InstrumentationRegistry.getInstrumentation().awaitForIdle()
        
        // Assert
        assertEquals(expected, actual)
    }
}
```

### Test Data Loading

```kotlin
// Use centralized SampleData
val manga = SampleData.manga
val categories = SampleData.categories

// Load custom assets
context.assets.open("kazuji_test.bak").use { input ->
    // Process test file
}
```

---

## Performance Guidelines

**From CONTRIBUTING.md:**
> Performance matters. In the case of choosing between source code beauty and performance, performance should be a priority.

### Do's
- Profile before optimizing
- Use `Dispatchers.Default` for CPU-intensive work
- Use `Dispatchers.IO` for I/O operations
- Limit parallelism with `Semaphore`
- Use `StateFlow` with `SharingStarted.Lazily` when appropriate
- Avoid blocking the main thread

### Don'ts
- Add unnecessary dependencies (APK size matters)
- Create unnecessary object allocations in hot paths
- Use nested flows when flat transformations suffice
- Ignore memory leaks (LeakCanary is enabled in `debug` and `nightly`, configurable in `app/src/debug/kotlin/io/github/kazuji/KazujiApp.kt`)

---

## Contribution Rules

**From CONTRIBUTING.md:**
1. **Assign issues** to yourself before working on them
2. **Open discussion** for new features before implementation
3. **Translations** currently carry forward the [Futon Weblate project](https://hosted.weblate.org/engage/futon/) (`.weblate` points to `futon/strings`).
4. **Manga sources:** Gradle (`app/build.gradle`, `gradle/libs.versions.toml`) and `.github/workflows/parser-nightly.yml` build against [Kazuji-Media/kotatsu-parsers-redo](https://github.com/Kazuji-Media/kotatsu-parsers-redo) (upstream docs in `CONTRIBUTING.md`/`README.md` still link `Kotatsu-Redo/kotatsu-parsers-redo`).
5. **Do not modify** README or info files (except typos)
6. **Avoid new dependencies** unless required

---

## Common Patterns

### ViewModel Setup
```kotlin
@HiltViewModel
class MyViewModel @Inject constructor(
    private val repository: MyRepository,
    private val settings: AppSettings,
) : BaseViewModel() {
    
    val onError = MutableEventFlow<Throwable>()
    
    val data = repository.observeData()
        .withErrorHandling()
        .stateIn(viewModelScope + Dispatchers.IO, SharingStarted.Lazily, emptyList())
}
```

### Repository Pattern
```kotlin
@Singleton
class MyRepository @Inject constructor(
    private val dao: MyDao,
) {
    suspend fun getData(): List<Data> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            dao.getAll()
        }.getOrThrow()
    }
    
    fun observeData(): Flow<List<Data>> = dao.observeAll()
}
```

### Worker Pattern
```kotlin
@HiltWorker
class MyWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: MyRepository,
) : CoroutineWorker(context, params) {
    
    override suspend fun doWork(): Result = try {
        repository.doWork()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        e.printStackTraceDebug()
        Result.failure()
    }
}
```

---

## Blast Radius & Recovery

- **Database & migrations (`app/src/main/kotlin/io/github/kazuji/core/db/`, `app/src/androidTest/assets/db/`):** Schema or migration defects affect persisted user libraries, history, and bookmarks on upgrade; verify migrations with `MangaDatabaseTest#migrateAll` (Room generates schemas under gitignored `app/schemas/` via `app/build.gradle`).
- **Versioning & signing (`app/build.gradle`, `app/src/main/AndroidManifest.xml`, `AppValidator.kt`):** Release builds enforce matching `versionName`/`versionCode` against the `v*` tag (`.github/workflows/release.yml`), and `AppValidator` checks the release certificate SHA-256 (`CERT_SHA256`).
- **Parsers dependency (`gradle/libs.versions.toml`):** Updating `versions.parsers` affects all built-in manga sources globally (`.github/workflows/parser-nightly.yml` commits verified parser SHAs to `main`).
- **How to undo a real problem:**
  - Revert a breaking commit via PR with `git revert <sha>`.
  - For a parser regression from `parser-nightly.yml`, revert `gradle/libs.versions.toml` to the previous `versions.parsers` commit SHA (test locally first with `-DparsersVersionOverride=<full-sha>`).
  - For a failed unpublished `v*` release, retry via `.github/workflows/release.yml` (`workflow_dispatch` with `tag`) once fixed; for an already-published release, bump `versionName`/`versionCode` in both `app/build.gradle` and `app/src/main/AndroidManifest.xml` and push a new `v*` tag rather than moving the published tag.

---

## Resources

- **Discord:** https://discord.gg/9sqBHXhwzz
- **Parsers Repo (Gradle/CI):** https://github.com/Kazuji-Media/kotatsu-parsers-redo
- **Original Kotatsu:** https://github.com/KotatsuApp/Kotatsu
- **CI/CD Setup:** See [CI.md](./CI.md)
- **Contributing:** See [CONTRIBUTING.md](./CONTRIBUTING.md)
- **Design Tokens:** See [DESIGN.md](./DESIGN.md)
- **Build & Dependencies:** See [app/build.gradle](./app/build.gradle) and [gradle/libs.versions.toml](./gradle/libs.versions.toml)

---

**Generated for AI coding agents operating in this repository.**
