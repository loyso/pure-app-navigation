# Pure App Navigation

A specification for a prototype Android photo viewer: a grid of local gallery photos that opens a full-screen viewer with a **shared element transition**, built on **Navigation 3**, **Jetpack Compose**, **Hilt**, **Room 3** and **Coil 3**, test-first.

This document is written for a coding agent (Claude Code). It carries not only *what* to build but *why*, which options were rejected, and what each name means. Read it in order. Sections build on each other.

---

## 0. How to read this document

**Rules for the agent.**

1. **TDD, strictly.** Every implementation step starts with a failing test. No production code without a red test first, except Gradle wiring and pure declarations (data classes, interfaces). Screenshot tests cannot fail first: record goldens with `recordRoborazziDebug`, review them by eye, commit, and from then on run `verifyRoborazziDebug`.
2. **Decisions in §6 (ADR) are settled.** Do not revisit them unless a decision is technically impossible as written. If it is, stop, write the reason into `DECISIONS.md` (create it at the repo root), choose the closest alternative listed in the ADR, and continue.
3. **Internet defaults are suspicious.** Most tutorials target Navigation 2, Fragments, XML Views, or alpha-era Navigation 3. **Banned in this project:**
   - Navigation 2 and its tooling: `NavController`, `NavHost`, `rememberNavController`, `NavGraphBuilder`, `composable<T>`, `SavedStateHandle.toRoute()`, any `androidx.navigation:navigation-*` artifact, and `androidx.hilt:hilt-navigation-compose` (it pulls Navigation 2 in transitively).
   - Alpha-era Nav3 names: `EntryProviderBuilder` (now `EntryProviderScope`), `onBack = { count -> }`, `rememberSceneSetupNavEntryDecorator`, `rememberSavedStateNavEntryDecorator`, a single `sceneStrategy` parameter.
   - Views-era patterns: `Fragment`, `Intent` for in-app navigation, `startActivityForResult`, `LiveData`, `AndroidView`, a `Dialog` or `ModalBottomSheet` as a shared-element target.
   - `kapt` (use KSP only), mocking frameworks (use fakes).
4. **Use only the building blocks in §3.** Do not invent new architectural patterns. If something does not fit a block, it is either a missing block (record it in `DECISIONS.md`) or a sign the design is drifting.
5. **Push logic down the purity levels (§2).** If a block can live at a lower level, it must.
6. **Versions.** Use the latest **stable** versions at implementation time, recorded in `gradle/libs.versions.toml`. As of December 2026 the reviewed baseline is: Navigation 3 `1.2.x`, Compose Animation `1.13.x`, `androidx.hilt` `1.4.x`, Room 3 `3.0.x` (`androidx.room3`), Coil `3.7.x`. Verify the items in §18 against current docs before relying on them.
7. **Project identity.** `namespace` and `applicationId` = `com.example.pureapp`. Packages: `com.example.pureapp.core.model`, `.core.nav`, `.core.db`, `.core.data`, `.core.testing`, and `com.example.pureapp` (+ `.ui`, `.di`, `.gallery`) in `:app`. `minSdk = 26`; `compileSdk = targetSdk =` latest stable (≥ 36). Robolectric `@Config(sdk = [...])` pinned to the highest level it supports.

---

## 1. Goal and non-goals

**Goal.** A working prototype that proves the architecture end to end:

- A grid of photos from the device's local gallery (`MediaStore`).
- Tapping a photo opens a full-screen viewer; the thumbnail **flies** into the viewer image (shared element), and flies back on Back, including predictive back.
- The navigation state survives rotation **and process death**: kill the process while viewing a photo, relaunch from recents, land on the same photo with the grid under it.
- A deep link `https://pureapp.example/photo/{id}` opens the viewer with the grid underneath, both on cold start and while the app is running.
- Every block is tested at the lowest possible purity level; screenshots cover the UI.

**Non-goals for the prototype, and why.**

| Not now | Why not now |
|---|---|
| Video playback (Media3/ExoPlayer) | The player is a scarce hardware resource with its own lifetime rules (§17). It would dominate the prototype; shared element on stills proves the navigation core first. |
| Paging 3 | Thousands of items need cursors, not `List`. Orthogonal to navigation; adds its own vocabulary. Roadmap. |
| Feature modularization | Splitting by feature is about build time and team scale. The prototype has two screens. **Purity modules (§8.1) are in scope**; feature modules are not. |
| Cloud sync, server, Firebase | No server contract yet. The three-shape pattern (ADR-07) is designed so it plugs in later. |
| Editing, sharing, any callee returning a result | The `ContinuationStore` mechanism (§14) is designed and documented but not built: no screen needs it yet. |
| Removable SD card | `MediaStore` exposes extra volumes; handled later (§9.3 TODO). |
| Photo pager in the viewer (swipe between photos) | Shared element keys change while swiping, and the grid must scroll to the new item before Back. Roadmap. |

---

## 2. Purity levels

Every block belongs to exactly one level. **The level decides the test type.**

| Level | What it may touch | Test type | Speed |
|---|---|---|---|
| **L0 — pure Kotlin** | Kotlin stdlib, `kotlinx.serialization`, `navigation3-runtime` (`NavKey`, `NavBackStack`; it brings Compose runtime transitively but **no `android.jar`**), `javax.inject` / Dagger annotations. No `android.*`, no coroutines. | Plain JUnit on the JVM | milliseconds |
| **L1 — pure Kotlin + coroutines** | L0 plus `kotlinx.coroutines`, `Flow`, Compose runtime snapshot state, Room 3 runtime (KMP, JVM target). No `android.*`. Dependencies are interfaces with hand-written fakes. | `runTest` with virtual time, Turbine for flows | milliseconds |
| **L2 — Android via Robolectric** | Android framework, Hilt graph, Compose UI, Activity. | Robolectric on the JVM: `@HiltAndroidTest`, Compose UI tests, Roborazzi screenshots | seconds |
| **L3 — device only** | Real `MediaStore` queries, real process death, GPU-rendered animation. | Instrumented tests and `adb` scripts | tens of seconds |

**Rules.**

- If a block can be moved one level down, move it. L3 exists only where Robolectric does not tell the truth (§5.3).
- L3 blocks are **thin adapters with no logic**: they translate an Android API into an L0/L1 interface and nothing else.
- L0 and L1 code lives in Kotlin/JVM Gradle modules **without `android.jar` on the classpath** (§8.1), so an `android.*` import does not compile. The rule is enforced by the compiler, not by review — the same idea as `DEPS`/`include_rules` in Chromium.
- The "no coroutines" part of L0 is enforced by the compiler only in `:core:model`. `:core:nav` declares `androidx.compose.runtime:runtime` (JVM variant) explicitly for `Snapshot`, which brings coroutines transitively; its L0 files must not use them — checked by review.
- **No mocking frameworks.** Hand-written fakes implementing the same interface, all in `:core:testing`. Fakes are readable, debuggable and predictable for both humans and agents.

---

## 3. Catalog of building blocks ("Lego")

A finite set of blocks, one pattern per concept. Each block has a contract, allowed dependencies, a purity level, a module, a test template and an example. **Generate code by assembling these blocks, not by inventing new shapes.**

### 3.1 `Route` — L0, `:core:nav`

**Contract.** A `@Serializable` type implementing `NavKey`, describing *where* the user is. Holds **identifiers only**, never loaded data, bitmaps or objects.

**Why.** The back stack is persisted across process death by serializing the routes. Identifiers are tiny and deterministic: from an id, everything else is re-derived (§4.7). Objects inflate the saved state, go stale, and can exceed the binder transaction limit (~1 MB).

```kotlin
// :core:nav — Route.kt
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Grid : Route
    @Serializable data class Viewer(val mediaId: Long) : Route
}
```

**Test template.** Round-trip serialization: `Json.decodeFromString<Route>(Json.encodeToString<Route>(r)) == r` for every subtype.

### 3.2 Data shapes — L0, `:core:model` and `:core:db`

```kotlin
// :core:model — MediaWire.kt  (what an external provider delivers; today MediaStore)
data class MediaWire(
    val id: Long,
    val contentUri: String,        // content:// as String, so this module stays L0
    val width: Int,                // 0 if unknown
    val height: Int,
    val orientation: Int,          // 0, 90, 180, 270
    val dateTakenMs: Long,
    val mimeType: String,
    val volume: String?,           // MediaStore volume name (API 29+), null before
)

// :core:model — MediaData.kt  (what the app thinks in)
data class MediaData(
    val id: Long,
    val contentUri: String,
    val width: Int,                // already rotated by orientation; 0 if unknown
    val height: Int,
    val takenAtEpochMs: Long,
) {
    val aspectRatio: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 1f
}

// :core:db — MediaRow.kt  (a row of our table)
@Entity(tableName = "media")
data class MediaRow(
    @PrimaryKey val id: Long,
    val contentUri: String,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val dateTakenMs: Long,
    val mimeType: String,
    val volume: String?,
    val generation: Long = 0,      // assigned only by MediaDao.replaceSnapshot, see §3.5
)
```

### 3.3 `Mapper` — L0

**Contract.** A top-level extension function `fun A.toB(): B`. No class, no injection, no side effects. Lives in the lowest module that sees both types (`:core:db` for Wire→Row and Row→Data).

```kotlin
// :core:db — Mappers.kt
fun MediaWire.toRow(): MediaRow = MediaRow(
    id, contentUri, width, height, orientation, dateTakenMs, mimeType, volume,
)

fun MediaRow.toMediaData(): MediaData {
    val rotated = orientation == 90 || orientation == 270
    return MediaData(
        id = id,
        contentUri = contentUri,
        width = if (rotated) height else width,
        height = if (rotated) width else height,
        takenAtEpochMs = dateTakenMs,
    )
}
```

**Test template.** One test per version seam ("a row from schema v1 maps to the expected `MediaData`") plus rotation and unknown-size cases.

### 3.4 `MediaSource` — interface L1 (`:core:data`), real implementation L3 (`:app`), fake L1 (`:core:testing`)

**Contract.** The only door to the device gallery. Emits snapshots of the gallery index as `MediaWire` records.

```kotlin
// :core:data — MediaSource.kt
interface MediaSource {
    /** Emits the full current index, then a new one on every gallery change or refresh(). */
    fun observe(): Flow<List<MediaWire>>

    /** Forces a re-query, e.g. after the user changed a partial selection (ContentObserver may not fire). */
    fun refresh()
}
```

- `MediaStoreSource` (`:app`, L3): `ContentResolver` query + `ContentObserver` wrapped in `callbackFlow`, merged with a refresh trigger. No logic beyond translating cursor columns to `MediaWire` (§9.2).
- `FakeMediaSource` (`:core:testing`, L1): backed by a `MutableStateFlow<List<MediaWire>>` the test controls; `refresh()` re-emits the current value.

**Why the seam.** Without it, the gallery cannot be tested off a device. With it, everything above the seam is L1.

### 3.5 `Dao` — L1, `:core:db`; fake in `:core:testing`

**Contract.** Room 3 `@Dao` interface. Reads return `Flow` (a subscription), writes are `suspend`. Replacing the whole snapshot is one transaction.

```kotlin
// :core:db — MediaDao.kt
@Dao
interface MediaDao {
    @Query("SELECT * FROM media ORDER BY dateTakenMs DESC, id DESC")
    fun observeAll(): Flow<List<MediaRow>>

    @Query("SELECT * FROM media WHERE id = :id")
    fun observe(id: Long): Flow<MediaRow?>

    @Upsert suspend fun upsertAll(rows: List<MediaRow>)

    @Query("SELECT MAX(generation) FROM media")
    suspend fun maxGeneration(): Long?

    @Query("DELETE FROM media WHERE generation < :generation")
    suspend fun deleteOlderThan(generation: Long)

    /** Atomic: the UI never observes a half-applied snapshot. Ignores `generation` in input rows. */
    @Transaction
    suspend fun replaceSnapshot(rows: List<MediaRow>) {
        val gen = (maxGeneration() ?: 0L) + 1
        upsertAll(rows.map { it.copy(generation = gen) })
        deleteOlderThan(gen)
    }
}
```

**Why `Flow` for reads and not `suspend`.** `suspend` = "give me the value now"; the caller owns refreshing. `Flow` = subscription: Room's invalidation tracker re-emits when the table changes. Writing to the table automatically updates every screen. This is what makes the database the single source of truth.

**Why `generation` and not `DELETE … WHERE id NOT IN (:keep)`.** A bound `IN` list hits SQLite's limit of 999 variables on older SQLite builds — a gallery with more than 999 photos would crash on minSdk-26-era devices. A generation counter deletes everything not touched by the latest snapshot with one constant-size statement. The bundled SQLite driver (§8.4) also gives a modern SQLite on every API level.

**Fake.** `FakeMediaDao` implements `MediaDao` over a `MutableStateFlow<List<MediaRow>>`, including `replaceSnapshot` semantics, so repositories are testable without Room. The real DAO is tested with an in-memory Room database on the JVM.

### 3.6 `Indexer` — L1, `:core:data`

**Contract.** Moves data from a source into the database. **Never** pushes data to the UI. This is the "source writes the DB, the DB writes the UI" rule (§4.5). Starting is idempotent and **independent of any screen**: it is triggered by the first read of the repository (§3.7), so a deep link straight into the viewer indexes too.

```kotlin
// :core:data — MediaIndexer.kt
@Singleton
class MediaIndexer @Inject constructor(
    private val source: MediaSource,
    private val dao: MediaDao,
    private val permissions: PermissionStatus,
    @Dispatcher(PureDispatchers.IO) private val io: CoroutineDispatcher,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private var job: Job? = null

    @Synchronized
    fun ensureStarted(): Job = job?.takeIf { it.isActive } ?: scope.launch(io) {
        permissions.access.first { it != Access.NeedsPermission }        // wait for access, then index
        source.observe().collect { wires -> dao.replaceSnapshot(wires.map(MediaWire::toRow)) }
    }.also { job = it }

    fun refresh() = source.refresh()
}
```

**Test template (L1).** `FakeMediaSource` + `FakeMediaDao` + `FakePermissionStatus`: nothing indexed while `NeedsPermission`; insert, update, deletion of a removed photo; `refresh()` after the source changed brings the new row; "`ensureStarted()` twice → one collector".

### 3.7 `Repository` — L1, `:core:data`

**Contract.** A `@Singleton` exposing `Flow<…Data>` to the UI layer and hiding storage formats. Reads come from the DAO only. Never exposes `*Row` or `*Wire` types.

```kotlin
// :core:data — MediaRepository.kt
@Singleton
class MediaRepository @Inject constructor(
    private val dao: MediaDao,
    private val indexer: MediaIndexer,
) {
    val all: Flow<List<MediaData>> = dao.observeAll()
        .onStart { indexer.ensureStarted() }
        .map { rows -> rows.map(MediaRow::toMediaData) }

    fun one(id: Long): Flow<MediaData?> = dao.observe(id)
        .onStart { indexer.ensureStarted() }
        .map { it?.toMediaData() }
}
```

Two `.map` calls on different levels: the outer one maps the `Flow`, the inner one maps the `List`. `onStart` makes indexing a consequence of anyone reading, not of a particular screen existing.

**Test template (L1).** `repo.one(id)` with access granted and the photo in `FakeMediaSource` reaches the row without any grid involved.

### 3.8 `PermissionStatus` and permission decisions — L0/L1, `:core:data`; Android implementation in `:app`

```kotlin
// :core:data — Access.kt
enum class Access { NeedsPermission, Partial, Granted }

/** L0: which permissions to request on a given API level. Literal strings, no android.Manifest. */
fun requiredPermissions(sdkInt: Int): List<String> = when {
    sdkInt >= 34 -> listOf("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
    sdkInt >= 33 -> listOf("android.permission.READ_MEDIA_IMAGES")
    else         -> listOf("android.permission.READ_EXTERNAL_STORAGE")
}

/** L0: interpret granted permissions. */
fun interpretAccess(sdkInt: Int, granted: Set<String>): Access = /* table-tested */

// :core:data — PermissionStatus.kt (L1)
interface PermissionStatus {
    val access: StateFlow<Access>
    fun refresh()   // re-read from the system, e.g. on resume or after a permission result
}
```

`AndroidPermissionStatus` (`:app`, L3-thin) uses `ContextCompat.checkSelfPermission` for `requiredPermissions(Build.VERSION.SDK_INT)` and feeds `interpretAccess`. `FakePermissionStatus` lives in `:core:testing`.

### 3.9 `ViewModel` — logic L1, module `:app`

**Contract.** One per `NavEntry` (§4.3). Receives its `Route` **as a constructor parameter via Hilt assisted injection** (ADR-04). Exposes exactly one `StateFlow<…UiState>` and plain methods for events. No `Context`, no Compose types, no `android.*` beyond the `ViewModel` base class.

```kotlin
// :app — ViewerViewModel.kt
@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel @AssistedInject constructor(
    @Assisted val route: Route.Viewer,
    repo: MediaRepository,
) : ViewModel() {

    val state: StateFlow<ViewerUiState> = repo.one(route.mediaId)
        .map { media -> if (media == null) ViewerUiState.NotFound else ViewerUiState.Ready(media) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewerUiState.Loading)

    @AssistedFactory
    interface Factory { fun create(route: Route.Viewer): ViewerViewModel }
}

sealed interface ViewerUiState {
    data object Loading : ViewerUiState                         // the database has not answered yet (initialValue)
    data object NotFound : ViewerUiState                        // the row does not exist (null from the DAO)
    data class Ready(val media: MediaData) : ViewerUiState
}
```

```kotlin
// :app — GridViewModel.kt
@HiltViewModel
class GridViewModel @Inject constructor(
    repo: MediaRepository,
    private val indexer: MediaIndexer,
    private val permissions: PermissionStatus,
) : ViewModel() {

    val state: StateFlow<GridUiState> = combine(permissions.access, repo.all) { access, items ->
        GridUiState(access, if (access == Access.NeedsPermission) emptyList() else items)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GridUiState(permissions.access.value, null))

    fun onResume() { permissions.refresh(); indexer.refresh() }
    fun onPermissionResult() { permissions.refresh(); indexer.refresh() }
}

data class GridUiState(val access: Access, val items: List<MediaData>?)   // items == null → loading
```

`GridContent` renders loading whenever `items == null`, regardless of `access`. The permission request is launched **only by a user action** (a button in the `NeedsPermission` and `Partial` states), never automatically on every start.

**Test template (L1).** Construct directly — no Hilt in unit tests: `ViewerViewModel(Route.Viewer(42), MediaRepository(FakeMediaDao(rows)))`. Use `MainDispatcherRule` from `:core:testing` (sets `Dispatchers.setMain(StandardTestDispatcher())`), collect `state` with Turbine, assert `Loading → Ready`.

> Purity caveat: `androidx.lifecycle.ViewModel` and `viewModelScope` are an Android artifact, so ViewModels live in `:app`. Their **logic** is still L1: they depend only on interfaces and pure types, and their tests run on the JVM without Robolectric. If a ViewModel grows real logic, extract it into an L1 class in `:core:data` (a reducer or state machine) and keep the ViewModel a thin wrapper.

### 3.10 `Screen` + `Content` — L2, `:app`

**Contract.** A pair of composables per destination.

- `ViewerScreen(vm: ViewerViewModel, onBack: () -> Unit)` — **stateful wrapper**: collects `vm.state` with `collectAsStateWithLifecycle()`, passes plain data and lambdas down. Contains no layout.
- `ViewerContent(state: ViewerUiState, onBack: () -> Unit)` — **stateless**: a pure function of its parameters. Previews and screenshot tests target only `*Content`.

**Signature rule.** `*Content` parameters may only be data and lambdas. `*Screen` may additionally take its own ViewModel. If a back stack, `Navigator`, a repository, a `SharedTransitionScope` or a `NavController` appears in any composable's parameter list, the boundary is broken. Shared-transition scopes and the image loader come through `CompositionLocal`s (§10.3, ADR-08).

### 3.11 `*Entries()` — L2, `:app`

**Contract.** An extension on `EntryProviderScope` contributing `entry<…>` registrations for one feature area. The root composes them.

```kotlin
// :app — GalleryEntries.kt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

fun EntryProviderScope<NavKey>.galleryEntries(nav: Navigator) {
    entry<Route.Grid> {
        GridScreen(vm = hiltViewModel(), onOpen = nav::openViewer)
    }
    entry<Route.Viewer> { route ->
        ViewerScreen(
            vm = hiltViewModel<ViewerViewModel, ViewerViewModel.Factory>(creationCallback = { it.create(route) }),
            onBack = { nav.back() },
        )
    }
}
```

**Why.** `entryProvider { }` is a type-dispatch table — semantically `when (key) { is Grid -> …; is Viewer -> … }` — built through a receiver-lambda DSL: `entryProvider` creates a scope object and runs the lambda with it as `this`, so `entry<T>` is a method call on that scope that registers `T::class → factory` (`reified` makes `T::class` available). The outer lambda runs once and fills the table; the inner lambdas run on every recomposition of their screen. Splitting registrations into extensions keeps the root file small and lets feature modules contribute entries later without the root knowing their internals.

**Rule.** Each `Route` subtype is registered in exactly one `*Entries()` function. Duplicates fail only at runtime.

### 3.12 `Navigator`, `RouteStack`, `NavBackStackAdapter` — L0/L1, `:core:nav`

**Contract.** `Navigator` is the only API for changing the back stack: named, typed operations over a minimal `RouteStack` interface. `NavBackStackAdapter` binds `RouteStack` to Nav3's `NavBackStack`.

```kotlin
// :core:nav — RouteStack.kt
interface RouteStack {
    val routes: List<Route>
    fun push(route: Route)
    fun pop(): Boolean                       // false and no-op when only the root is left
    fun replaceAll(routes: List<Route>)      // atomic; rejects an empty list
}

// :core:nav — Navigator.kt
class Navigator(private val stack: RouteStack) {
    fun openViewer(mediaId: Long) {
        if (stack.routes.lastOrNull() != Route.Viewer(mediaId)) stack.push(Route.Viewer(mediaId))
    }
    fun back(): Boolean = stack.pop()
    fun openDeepLink(url: String): Boolean = parseRoute(url)?.let { stack.replaceAll(it); true } ?: false
}

// :core:nav — NavBackStackAdapter.kt (L1: Compose snapshot state, no android)
class NavBackStackAdapter(private val backStack: NavBackStack<NavKey>) : RouteStack {
    override val routes: List<Route> get() = backStack.filterIsInstance<Route>()
    override fun push(route: Route) { backStack.add(route) }
    override fun pop(): Boolean = if (backStack.size > 1) { backStack.removeAt(backStack.lastIndex); true } else false
    override fun replaceAll(routes: List<Route>) {
        require(routes.isNotEmpty()) { "NavDisplay cannot render an empty back stack" }
        Snapshot.withMutableSnapshot { backStack.clear(); backStack.addAll(routes) }
    }
}
```

**Why a facade.** Screens never see the mutable list; they receive lambdas that are **closures over `nav`**, captured in `App()`, and never see what they close over. A feature cannot `clear()` the stack by accident. Typos in transition arguments are caught at the call site. `FakeRouteStack` (an `ArrayList` wrapper in `:core:testing`) makes every navigation rule an L0 test; `NavBackStackAdapter` is tested on the JVM against a real `NavBackStack`.

**Why `openViewer` refuses a duplicate top.** Entries are identified by a content key derived from the route's value (§4.3). Two equal routes would share one ViewModel and one saved state. A double tap must not push the same route twice.

### 3.13 `SharedKey` and `gridCacheKey` — L0, `:core:model`

```kotlin
// :core:model — SharedKey.kt
data class SharedKey(val mediaId: Long, val part: Part) {
    enum class Part { Image, Bounds }
}

// :core:model — ImageKeys.kt
fun gridCacheKey(mediaId: Long): String = "grid:$mediaId"
```

**Why a data class.** String keys match silently and wrongly. A data class key including the item id and the *part* of the item cannot collide across items or parts.

### 3.14 `parseRoute` — L0, `:core:nav`

```kotlin
fun parseRoute(url: String): List<Route>?
```

Returns the **whole path**, not a single screen. Otherwise Back from a deep-linked viewer exits the app. Takes a `String`, not `android.net.Uri`, to stay L0; the activity converts `Uri` to `String` in one line.

| Input | Output |
|---|---|
| `https://pureapp.example/photo/42` | `[Grid, Viewer(42)]` |
| `https://pureapp.example/` and `https://pureapp.example` | `[Grid]` |
| `pureapp-test://photo/42` (debug scheme: `photo` is the **host**) | `[Grid, Viewer(42)]` |
| `https://pureapp.example/photo/abc`, `/photo/`, other hosts, other paths | `null` |

### 3.15 Small declarations

```kotlin
// :core:data — Qualifiers.kt
enum class PureDispatchers { Default, IO }
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class Dispatcher(val value: PureDispatchers)
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationScope

// :app — ui/Motion.kt
object Motion { const val NAV_MS = 400 }       // Int for tween(); convert with toLong() for the test clock
fun pureForward(): ContentTransform = fadeIn(tween(Motion.NAV_MS)) togetherWith fadeOut(tween(Motion.NAV_MS))
fun pureBack(): ContentTransform = pureForward()

// :app — ui/ImageLoaderLocal.kt
val LocalPureImageLoader = staticCompositionLocalOf<ImageLoader> { error("No ImageLoader provided") }

// :app — ui/TestTags.kt
object TestTags {
    fun gridCell(id: Long) = "grid-cell-$id"
    fun viewer(id: Long) = "viewer-$id"
}
```

`PureTheme` is a plain `MaterialTheme` wrapper in `:app/ui/Theme.kt`. The root composable sets `Modifier.semantics { testTagsAsResourceId = true }` so test tags appear as resource ids in `uiautomator dump` (§12).

---

## 4. Mental model

The vocabulary the rest of the document uses. Short, but every later decision follows from it.

### 4.1 Three axes

Every object is described by three independent questions.

- **Declaration graph — what is needed to create it?** Constructor parameters and Hilt `@Provides`/`@Binds`. A DAG: acyclic by requirement, checked at compile time. Dagger turns it into plain generated code — no reflection, no runtime lookup. A missing dependency is a build error, not a crash on the fourth screen.
- **Storage duration — who owns it and how long does it live?** `@Singleton`, ViewModel, `remember`, or nothing (a plain value). A tree. In C++ the lexical position decides storage duration; here an annotation declares it and the compiler decides where the field lives.
- **Frame — how does it reach the screen?** The composition tree, recomposed many times per second, holding nothing durable. Almost always: **as a parameter**.

Live objects at a moment in time are not a separate axis: they are the projection of the first two (type from the graph, lifetime from the scope, birth at first request). You do not write them; you inspect them with a profiler.

### 4.2 Two lifetime boundaries

Inside the UI there are exactly two lifetimes we bind things to, with nothing in between:

- **Process** — repositories, Room, image loader, indexer, app coroutine scope.
- **`NavEntry`** — ViewModel store, ViewModels, saved UI state of one destination.

`Activity` is not a level: it is the window holder, destroyed on rotation, and stores nothing. Composables have no lifetime; they are functions. (Hilt also has `ActivityRetainedComponent`, which hosts the stores; we bind nothing to it and use no `@ActivityRetainedScoped`.)

`NavEntry` is the atom of *navigation*, not of the app: services, workers and widgets live without it and reach data through the process level. That is why repositories are singletons.

### 4.3 The chain

`Route` (key) **1:1** `NavEntry` **1:1** `ViewModelStore` **1:N** `ViewModel`.

The first two links are fixed by the library (with `rememberViewModelStoreNavEntryDecorator`). The last is a convention: **one ViewModel per entry by default**. A second ViewModel in the same entry is justified only by a different lifetime of data within the screen or a reusable block with its own logic — never by "the screen is big".

**Identity is by value, not by position.** Entries are identified by a `contentKey` derived from the route's value. Equal routes at different positions (`[Grid, Viewer(42), Viewer(42)]`) share one `ViewModelStore` and one saved state. If independent instances of the same destination are ever needed, add an activation id to the route — the same idea as `continuationId` (§4.7, §14) — serialized with it so it survives process death. The back stack is a `List` because order matters and repeats are legal, not because repeats are isolated. Prototype rule: `Navigator.openViewer(id)` does nothing if the top is already `Viewer(id)`.

### 4.4 Two flows, both one-way

```
MediaRepository ──Flow──► ViewModel ──StateFlow──► Composable     what to show
List<Route> ─────────────────────────────────────► NavDisplay     where the user is
```

They meet only in composition. The repository knows nothing about the back stack; the back stack knows nothing about the data. Events go up as lambda calls to the owner of the state, which changes the state; the new value flows down. There is no reflection back down the same channel.

### 4.5 Source writes the DB, the DB writes the UI

`MediaIndexer` writes `MediaStore` snapshots into Room and tells nobody. Room re-emits `observeAll()`; the `StateFlow` updates; the grid recomposes. "Refresh the screen" stops being an operation. The same rule will apply to network sources later.

### 4.6 Generator, broadcast, cell

The project's terms for Kotlin flows. Avoid "cold/hot" — it predicts nothing.

- **`Flow` — generator.** A factory of generators: the body runs again for each collector. Two collectors, two independent executions. Positions are per collector; underlying data (a table, a list) may be shared.
- **`SharedFlow` — broadcast.** A subscriber list, no body; with the default `replay = 0`, no stored value. Not subscribed at emit time — missed it.
- **`StateFlow` — broadcast plus a cell.** Holds one value; `.value` is readable any time; initial value mandatory; equal consecutive values are dropped.
- **`stateIn` — runs the generator once into a cell.** One real subscriber upstream, any number downstream. Needs a `scope` (a running generator must have an owner who stops it) and an `initialValue` (a cell cannot be empty). `WhileSubscribed(5_000)` keeps the upstream subscription 5 s after the last collector leaves: rotation survives, backgrounding does not.

Rule: **state is a `StateFlow`; one-off events are rare and are usually better expressed as state.**

### 4.7 Continuations, made explicit

Kotlin coroutines are stackless: a `suspend` function compiles into a state machine; its continuation lives on the heap and **dies with the process**. Lua with Eris/Pluto can serialize a whole coroutine stack; Kotlin cannot. So in this architecture, everything that must survive process death is expressed as **data**, never as a suspended call:

- `Route` = the program counter (which point of the app's "program").
- The fields of the route (`mediaId`, later `continuationId`) = the identity of this activation.
- Rows in Room (and later the `ContinuationStore`, §14) = the locals.

After process death nothing *resumes*. Everything is **recomputed deterministically from the key**: the back stack is restored from its serialized routes, ViewModels are re-created with those routes, subscriptions re-query Room. A test for whether something may go into a `Route`: delete every object, keep only these fields — can the same state be reached again? If yes, it belongs; if it is a `Bitmap` or a live player, it does not.

---

## 5. Test strategy

Tests come before architecture because they dictate the seams.

### 5.1 Tooling

| Purpose | Tool |
|---|---|
| Test framework | JUnit 4 everywhere (Robolectric requires it; one framework is simpler for agents). Assertions via `kotlin.test`. |
| Coroutines | `kotlinx-coroutines-test` (`runTest`, `StandardTestDispatcher`); `MainDispatcherRule` in `:core:testing` |
| Flows | Turbine |
| Android on JVM | Robolectric, `@GraphicsMode(GraphicsMode.Mode.NATIVE)`, `testOptions.unitTests.isIncludeAndroidResources = true` |
| Room | In-memory Room 3 database on the JVM with `BundledSQLiteDriver`; `MigrationTestHelper` against schemas exported via the Room Gradle plugin's `schemaDirectory` |
| Hilt | `hilt-android-testing`: `@HiltAndroidTest`, `HiltAndroidRule` (rule order 0, before the compose rule), `@TestInstallIn` to replace modules, `@Config(application = HiltTestApplication::class)` |
| Compose UI | `createAndroidComposeRule<HiltTestActivity>()`; `HiltTestActivity` is an `@AndroidEntryPoint ComponentActivity` declared in `:app/src/debug/AndroidManifest.xml`; `StateRestorationTester` |
| Images in tests | `coil-test`: `FakeImageLoaderEngine` returning a solid `ColorImage` per request, so goldens show deterministic colored boxes instead of empty ones (Coil cannot load `content://` under Robolectric) |
| Screenshots | Roborazzi |
| Permissions in Robolectric | `shadowOf(application).grantPermissions(...)` or `FakePermissionStatus` |
| Device | AndroidX Test instrumented tests + `adb` scripts in `scripts/` |

**Test replacements in `:app/src/test/.../di/`:** `TestSourceModule` (→ `FakeMediaSource`), `TestPermissionModule` (→ `FakePermissionStatus`), `TestDatabaseModule` (→ in-memory database), `TestCoroutinesModule` (→ test dispatchers and scope), `TestImageModule` (→ `ImageLoader` with `FakeImageLoaderEngine`). Each uses `@TestInstallIn(components = [SingletonComponent::class], replaces = [...])`.

### 5.2 What is tested where

| Block | Level | Test |
|---|---|---|
| `Route` serialization | L0 | round-trip for every subtype |
| `parseRoute` | L0 | the table in §3.14 |
| `Navigator` | L0 | over `FakeRouteStack`: open, open-same-top is a no-op, back at root returns `false` and leaves `[Grid]`, deep link replaces stack, invalid link returns `false` |
| `NavBackStackAdapter` | L1 | against a real `NavBackStack`: push/pop/replaceAll reflect; replaceAll rejects empty |
| Mappers | L0 | one per version seam; rotation; unknown size → aspect 1 |
| Permission decisions | L0 | `requiredPermissions` and `interpretAccess` tables per API level |
| `MediaDao` | L1 | in-memory Room on JVM: ordering with ties, `Flow` re-emission after write, `replaceSnapshot` deletes removed rows atomically |
| Migrations | L1 | `MigrationTestHelper`; v1 created now, real migration with the SD card TODO |
| `MediaIndexer` | L1 | fakes: waits for access, insert, update, delete-on-removal, refresh, idempotent start |
| `MediaRepository` | L1 | fakes; maps rows, emits on change, reading starts the indexer |
| Production database | L2 | Robolectric: `DatabaseModule.db(ctx)` builds `PureDatabase` on the Android variant of Room and runs one query (catches JVM-vs-Android Room mismatches early) |
| ViewModels | L1 | constructed directly with route + fakes; `MainDispatcherRule`; Turbine |
| Hilt graph | L2 | `@HiltAndroidTest` that the app graph assembles with test modules |
| `*Content` composables | L2 | Roborazzi goldens: grid loading/empty/loaded/needs-permission/partial; viewer loading/ready/not-found |
| Navigation wiring | L2 | Compose UI test: tap `grid-cell-<id>` → `viewer-<id>` visible; back → grid visible |
| Deep link | L0 + L2 + L3 | `parseRoute` at L0; at L2 `ActivityScenario.launch(viewIntent)` shows `viewer-<id>` with no grid frame first, and a second intent via `onNewIntent` replaces the stack; `adb` script at L3 |
| Saved state | L2 | `StateRestorationTester`: back stack and grid scroll position survive save/restore |
| Shared element | L2 + manual | Roborazzi frames at fixed clock offsets (§10.7); one manual device pass |
| `MediaStoreSource` | L3 | instrumented smoke: returns at least the images inserted by the test |
| Process death | L3 | `scripts/process_death.sh` with assertions (§12) |

### 5.3 What Robolectric does not tell the truth about

- **`MediaStore`**: shadows do not reproduce real provider queries, volumes or permissions. → L3, kept thin.
- **Process death**: `ActivityScenario.recreate()` and `StateRestorationTester` simulate *configuration change / save-restore*, not killing the process. Real process death is an `adb` script.
- **Rendering**: Robolectric native graphics produce real pixels but not identical to a device GPU. Goldens are recorded under Robolectric; the transition is checked by eye on a device once.

---

## 6. Architecture Decision Records

Format: **Context → Options → Decision → Cost.**

### ADR-01 Single Activity + Compose
- **Context.** Views, Fragments, RecyclerView are in maintenance mode since Google's "Compose First" (I/O, May 2026): not deprecated, no new features. Shared elements require a single composition (§10.1).
- **Options.** (a) Fragments + XML; (b) multiple activities with Compose; (c) one activity, all screens in Compose.
- **Decision.** (c). Activity is the window holder, Intent receiver and composition root, nothing else.
- **Cost.** Other system entry points (services, widgets) still exist; they reach data via the process level.

### ADR-02 Navigation 3
- **Context.** Nav2 keeps the back stack hidden inside `NavController` — a second source of truth next to Compose state, endless desync. Nav3 (1.0 stable since 19 Nov 2025) makes the back stack a plain observable list owned by the app.
- **Options.** (a) Nav2; (b) hand-rolled `AnimatedContent` + `SnapshotStateList` + `SaveableStateHolder`; (c) Nav3.
- **Decision.** (c). Hand-rolled (b) is ~30 lines for a shallow app but loses predictive back with progress, per-entry `ViewModelStore`, scene strategies (list-detail) and direction-aware transitions.
- **Cost.** All edge cases that Nav2 used to own (deep link parsing, results) are ours. We write `parseRoute` ourselves — which is what we want: it is L0.

### ADR-03 Hilt from the start
- **Context.** The OS instantiates `Application`, `Activity`, `Service` via no-arg constructors; we do not own `main()`. Something must assemble the graph.
- **Options.** (a) Manual container on `Application` with `by lazy`; (b) Hilt.
- **Decision.** (b) Hilt. Reasons: target architecture; `@TestInstallIn` lets L2 tests swap the source, permissions, database, dispatchers and image loader cleanly; assisted injection is the documented way to pass Nav3 keys into ViewModels.
- **Cost.** Annotation ceremony (`@Module`, `@InstallIn`, `@Provides` vs `@Binds`, qualifiers) — accidental complexity from Java's "metadata only on declarations". And the **avalanche** (§11).
- **Rules.**
  - Constructors are cheap (store references only).
  - `@Inject constructor` for our own classes; `@Provides` for third-party types and builders; `@Binds` for interface → implementation; qualifiers for general types (`CoroutineDispatcher`, `CoroutineScope`, `String`).
  - `@Module` objects are recipe folders, not runtime objects; `@InstallIn` decides from which component the recipes are visible; `@Singleton` decides caching. Visibility and caching are different questions.
  - `PureApp : Application` has an empty body with `@HiltAndroidApp`, no `@Inject` fields.
  - **Activity may field-inject composition-root objects only** (the `ImageLoader`, ADR-08). Everything else reaches the UI through ViewModels.
  - Never reach into `Application` from deep code; `EntryPoint` only where Hilt cannot reach (none expected in the prototype).
  - JVM modules that declare `@Inject` classes apply the Dagger KSP compiler themselves so their factories are generated where they are compiled.

### ADR-04 Passing the Route to the ViewModel: assisted injection
- **Context.** A ViewModel needs its route (`mediaId`). Hilt builds the graph by type; `42` is a runtime value.
- **Options.** (a) `SavedStateHandle` + `toRoute()` — **a Navigation 2 pattern; do not use**; (b) custom `ViewModelProvider.Factory`; (c) Hilt assisted injection with `hiltViewModel<VM, VM.Factory>(creationCallback = { it.create(route) })`, as in the official Nav3 recipe.
- **Decision.** (c), with `hiltViewModel` from `androidx.hilt:hilt-lifecycle-viewmodel-compose` (package `androidx.hilt.lifecycle.viewmodel.compose`).
- **Why it is better than (a) even ignoring correctness.** The route is a plain constructor parameter, so ViewModel tests construct it directly. Process death is handled one level up: the back stack is restored from serialized routes, the entry is recreated, the factory receives the restored route.
- **Requirement.** `rememberViewModelStoreNavEntryDecorator()` must be in `NavDisplay.entryDecorators`, otherwise ViewModels are scoped to the Activity and two `Viewer` entries for different photos share one ViewModel.
- **Correction note.** Earlier design discussion described (a). It is wrong for Nav3.

### ADR-05 Room 3
- **Context.** Need a local SSOT with reactive queries and safe schema evolution across years of installed versions.
- **Options.** (a) Room (Google; annotations; SQL in `@Query` strings checked at compile time); (b) SQLDelight (CashApp; SQL-first `.sq` files generating Kotlin; older than Room); (c) Exposed (JetBrains; typesafe DSL on JDBC — server-side, no JDBC on Android).
- **Decision.** (a) **Room 3** (`androidx.room3`): KSP only, Room Gradle plugin with `schemaDirectory("$projectDir/schemas")`, `BundledSQLiteDriver`.
- **Why.** Migrations: exported schemas + `MigrationTestHelper` validate every migration column by column; `AutoMigration` covers simple diffs. Paging 3 integrates directly with Room. Room 3 is Kotlin Multiplatform with a JVM target, so DAOs and tables live in a pure JVM module (`:core:db`) and are tested without Android. The historic SQLDelight advantage (KMP) is gone since Room 3.0 (announced March 2026, stable 3.0.x since September 2026).
- **Cost.** Schema lives in two places (row class + query strings); refactoring SQL is weaker than SQLDelight's IDE plugin. There is no LINQ in Kotlin: lambdas compile to code, not expression trees; Exposed's DSL is expression templates on JDBC.

### ADR-06 Mirror `MediaStore` into Room
- **Context.** `MediaStore` is already a database. Copying it looks redundant.
- **Options.** (a) Query `MediaStore` directly into `Flow`s; (b) index it into Room via `MediaIndexer`.
- **Decision.** (b).
- **Why.** One SSOT pattern for every future source (cloud, SD card): sources write Room, UI reads Room. Room gives typed queries, migrations, Paging, fast lookups by id for `Viewer(42)` after process death. The UI never talks to a `ContentResolver`.
- **Cost.** Sync logic (snapshot replace with generations) and duplicated storage (small: metadata only, no pixels).

### ADR-07 Three data shapes
- **Context.** The OS provider, the local database and the app's code evolve on different schedules. Installed app versions live for years.
- **Options.** (a) One model everywhere; (b) three.
- **Decision.** (b) `MediaWire` / `MediaRow` / `MediaData` (§3.2, §7).
- **Why.** Different reasons to change. `MediaStore` columns differ by API level (the OS is our "server" whose versions we do not control); the Room schema changes only by migration; `MediaData` changes when the UI needs it. One model would couple all three versions. `orientation` and `generation` already show it: they exist in one shape and not in another.
- **Cost.** Mappers. Accepted: mappers are the version seams and the cheapest code to test (L0).

### ADR-08 Image loader: Coil 3, one loader through a `CompositionLocal`
- **Context.** Jetpack has no image loader. Google's image performance guide recommends Coil for Kotlin-first/Compose projects, Glide as the alternative, and one loader per process.
- **Options.** (a) Coil 3 (Kotlin, coroutines, Compose-native, KMP); (b) Glide (mature, Compose integration still beta); (c) Fresco / Landscapist wrappers.
- **Decision.** (a) Coil 3, depending on `coil-core` and `coil-compose-core` **only** (not `coil-compose`, which installs Coil's own singleton loader). One `ImageLoader` provided by Hilt as `@Singleton`, field-injected into `MainActivity`, exposed as `LocalPureImageLoader` at the composition root, and passed explicitly: `AsyncImage(model, contentDescription, imageLoader = LocalPureImageLoader.current)`.
- **Why the local.** Two loaders mean two memory caches; the grid's thumbnail would not be found by the viewer, and the shared element would start from an empty box.
- **Cost.** If the app later integrates tightly with Glide-based Google components, reconsider (roadmap §17). Never run two loaders side by side.

### ADR-09 Screenshot tests: Roborazzi
- **Options.** (a) Roborazzi (Robolectric, JVM, same run as other L2 tests); (b) Compose Preview Screenshot Testing (Google, tied to `@Preview`, younger); (c) Paparazzi (layoutlib-based, weaker for Compose animation internals).
- **Decision.** (a). Screenshots target only `*Content` composables with fixed state and the fake image engine.
- **Cost.** Robolectric rendering ≠ device GPU (§5.3).

### ADR-10 Gradle and KSP (not Bazel, not kapt)
- **Context.** The Android Gradle Plugin (AGP) is the only supported implementation of the Android build pipeline (manifest merge, aapt2, D8/R8, variants, signing). Android Studio tooling assumes AGP. `rules_android` for Bazel is still a development preview.
- **Decision.** Gradle with Kotlin DSL and a version catalog. **KSP** for Hilt/Dagger and Room: kapt generates Java stubs, is slower and loses Kotlin specifics; Room 3 is KSP-only. Pure modules are ordinary Kotlin/JVM modules buildable by anything — the build system is a replaceable detail.

### ADR-11 Pure JVM modules
- **Context.** "Don't import Android in core" is unenforceable by convention.
- **Decision.** `:core:model`, `:core:nav`, `:core:db`, `:core:data`, `:core:testing` are `kotlin("jvm")` modules. `android.*` does not compile there.
- **Fallback.** If Room 3 does not build in a JVM module, `:core:db` becomes an Android library; `MediaIndexer`, `MediaRepository` and `FakeMediaDao` move with it and stay plain local unit tests without Robolectric. Record the choice in `DECISIONS.md`.

### ADR-12 Navigator over `RouteStack`
- **Options.** (a) Pass the back stack to screens; (b) pass lambdas built ad hoc in `App()`; (c) `Navigator` facade over a `RouteStack` interface, lambdas taken from it.
- **Decision.** (c). Screens receive only lambdas (`nav::openViewer`, `{ nav.back() }`) — closures over `nav` captured in `App()` — never the `Navigator` itself.

### ADR-13 Results between screens: deferred, `ContinuationStore` designed
- See §14. Not built in the prototype.

---

## 7. Naming conventions

| Name | Meaning | Why this name |
|---|---|---|
| `MediaWire` | A record as delivered by an external contract we do not control: today `MediaStore`, later a server. | "Wire" = on the boundary, shaped by someone else. Not `DTO` (an Enterprise acronym that says nothing about ownership). |
| `MediaRow` | A row of our SQLite table. | It *is* a row. Not `MediaEntity`: "entity" (from JPA/Hibernate) means anything. The `@Entity` annotation name is fixed by Room; the class name is ours. |
| `MediaData` | The shape the app thinks in. | Not "domain model": "domain" means subject area, and the app has no separate domain layer. |
| `toRow()`, `toMediaData()` | Mappers between shapes. | Read as conversions; not `toDomain()` (Clean Architecture jargon). |
| `Route`, `Route.Grid`, `Route.Viewer` | Where the user is; implements `NavKey`. | One sealed hierarchy; "screen" is not a type. |
| `*Screen` / `*Content` | Stateful wrapper / stateless composable. | Makes the preview/screenshot boundary visible in the name. |
| `*UiState` | State of one screen. | |
| `*ViewModel` | One per entry. | |
| `*Repository` | Process-level SSOT facade over a DAO. | |
| `*Dao` | Room data access object (behavior). | DAO = the porter, DTO = the box. We do not use DTO. |
| `*Source` | Door to an external provider. | |
| `*Indexer` | Copies a source into the database. | Says what it does; not `SyncManager`. |
| `Navigator`, `RouteStack`, `NavBackStackAdapter` | Facade, its minimal storage interface, and the Nav3 binding. | |
| `*Entries()` | `EntryProviderScope` extension per feature. | |
| `SharedKey`, `gridCacheKey` | Shared element match key; image memory-cache key. | |
| `Access`, `PermissionStatus` | Gallery access level and its observable source. | |
| `Fake*` | Hand-written test doubles in `:core:testing`. | Never `Mock*`. |
| `TestTags` | Stable test tags. | One place for UI tests and `adb` scripts. |
| `Motion` | Animation constants. | Tests need deterministic durations. |
| `continuationId`, `ContinuationStore` | Identity of a suspended activation and the durable store of its locals (§14). | Named by mechanism, not by one use case. Not `draftId`/`DraftRepository` (domain-specific), not `sessionId` (means auth), not `resumeId` (half the meaning), not `localsId` (collides with local variables). |
| `@ApplicationScope` | Qualifier for the process-wide `CoroutineScope`. | It is a *qualifier*, unrelated to Hilt scopes. Three meanings of "scope" collide in one line: Dagger scope (`@Singleton`: how long cached), qualifier (which of two equal types), `CoroutineScope` (owner of coroutines). Keep them distinct in names and comments. |
| `@Dispatcher(PureDispatchers.IO)` | Qualified `CoroutineDispatcher`. | Hardcoding `Dispatchers.IO` inside a class makes it untestable with virtual time. |

File names equal the main type name.

---

## 8. Architecture

### 8.1 Modules

```
:core:model    kotlin("jvm")  L0     MediaWire, MediaData, SharedKey, gridCacheKey
:core:nav      kotlin("jvm")  L0/L1  Route (: NavKey), parseRoute, RouteStack, Navigator, NavBackStackAdapter
:core:db       kotlin("jvm")  L1     MediaRow, MediaDao, PureDatabase, mappers Wire→Row and Row→Data      (Room 3, KSP)
:core:data     kotlin("jvm")  L0/L1  MediaSource, MediaIndexer, MediaRepository, Access, PermissionStatus,
                                     requiredPermissions, interpretAccess, qualifiers                    (Dagger KSP)
:core:testing  kotlin("jvm")         FakeMediaSource, FakeRouteStack, FakeMediaDao, FakePermissionStatus,
                                     MainDispatcherRule, fixtures
:app           android app    L2/L3  Hilt modules, ViewModels, composables, entries, MediaStoreSource,
                                     AndroidPermissionStatus, MainActivity, PureApp, TestTags, Motion
```

Dependencies: `:core:db` → `:core:model`; `:core:data` → `:core:db`, `:core:model`; `:core:nav` → nothing of ours (plus `navigation3-runtime` and Compose runtime); `:app` → all; tests of every module → `:core:testing`.

### 8.2 Layers in the app module

```kotlin
// PureApp.kt
@HiltAndroidApp
class PureApp : Application()          // empty on purpose
```

```kotlin
// MainActivity.kt — window holder, Intent receiver, composition root
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var imageLoader: ImageLoader            // composition-root object (ADR-03, ADR-08)
    private val deepLinks = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Cold start: seed the stack directly, so the grid never flashes before the viewer.
        val initial = if (savedInstanceState == null) intent?.data?.toString()?.let(::parseRoute) else null
        setContent {
            PureTheme {
                CompositionLocalProvider(LocalPureImageLoader provides imageLoader) {
                    App(
                        initialRoutes = initial ?: listOf(Route.Grid),
                        deepLinks = deepLinks,
                        onDeepLinkConsumed = { deepLinks.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {        // without this the second link is silently ignored
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinks.value = intent.data?.toString()
    }
}
```

```kotlin
// App.kt — the only owner of the back stack
@Composable
fun App(initialRoutes: List<Route>, deepLinks: StateFlow<String?>, onDeepLinkConsumed: () -> Unit) {
    val backStack = rememberNavBackStack(*initialRoutes.toTypedArray())   // initial elements apply only without saved state
    val nav = remember(backStack) { Navigator(NavBackStackAdapter(backStack)) }

    val url by deepLinks.collectAsStateWithLifecycle()
    LaunchedEffect(url) { url?.let { nav.openDeepLink(it); onDeepLinkConsumed() } }

    SharedTransitionLayout(Modifier.semantics { testTagsAsResourceId = true }) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavDisplay(
                backStack = backStack,
                onBack = { nav.back() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                transitionSpec = { pureForward() },               // built from Motion.NAV_MS
                popTransitionSpec = { pureBack() },
                predictivePopTransitionSpec = { pureBack() },
                entryProvider = entryProvider {
                    galleryEntries(nav)
                },
            )
        }
    }
}
```

**What one `nav.openViewer(42)` does.** The list mutates → `NavDisplay` recomposes → the provider maps `Viewer(42)` to a `NavEntry` → decorators attach a saveable state holder and a `ViewModelStore` → the internal `AnimatedContent` starts the transition with both entries composed (this is what lets shared elements match) → `hiltViewModel` resolves `ViewerViewModel` (possibly triggering the avalanche, §11) → the ViewModel subscribes to `repo.one(42)` → Room answers → frame. Back reverses it: entry removed → store cleared → `onCleared()` → `viewModelScope` cancelled → Room subscription released. Releasing resources is also a derivative of the list.

### 8.3 `NavKey` and purity

`navigation3-runtime` has a JVM target, so `:core:nav` depends on it and `Route : NavKey` directly; no app-side key wrapper is needed. It brings Compose runtime transitively — acceptable: no `android.jar` comes with it.

`rememberNavBackStack(...)` returns `NavBackStack<NavKey>` and uses a reflective serializer on Android, which handles the sealed `Route` hierarchy. A typed alternative (`NavBackStack<Route>` via `rememberSerializable(serializer = …)`) removes the `filterIsInstance` in the adapter; adopt it if the current docs show it as stable, and record the choice.

### 8.4 Hilt modules (`:app/di/`)

```kotlin
@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(
        @ApplicationContext ctx: Context,
        @Dispatcher(PureDispatchers.IO) io: CoroutineDispatcher,
    ): PureDatabase =
        Room.databaseBuilder<PureDatabase>(context = ctx, name = ctx.getDatabasePath("pure.db").absolutePath)
            .setDriver(BundledSQLiteDriver())          // androidx.sqlite:sqlite-bundled, declared explicitly in :app
            .setQueryCoroutineContext(io)
            .build()
    @Provides fun mediaDao(db: PureDatabase): MediaDao = db.mediaDao()
}

@Module @InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides @Dispatcher(PureDispatchers.IO) fun io(): CoroutineDispatcher = Dispatchers.IO
    @Provides @Dispatcher(PureDispatchers.Default) fun default(): CoroutineDispatcher = Dispatchers.Default
    @Provides @Singleton @ApplicationScope
    fun appScope(@Dispatcher(PureDispatchers.Default) d: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + d)
}

@Module @InstallIn(SingletonComponent::class)
abstract class SourceModule {
    @Binds abstract fun mediaSource(impl: MediaStoreSource): MediaSource
}

@Module @InstallIn(SingletonComponent::class)
abstract class PermissionModule {
    @Binds abstract fun permissionStatus(impl: AndroidPermissionStatus): PermissionStatus
}

@Module @InstallIn(SingletonComponent::class)
object ImageModule {
    @Provides @Singleton
    fun imageLoader(@ApplicationContext ctx: Context): ImageLoader = ImageLoader.Builder(ctx).build()
}
```

`SupervisorJob` is mandatory in the app scope: without it one failed child cancels the scope and every later launch silently does nothing. `@Provides` without parameters are the leaves of the graph; everything with parameters is an inner node.

### 8.5 Scope map

```
Process ── SingletonComponent      PureDatabase, MediaRepository, MediaIndexer, PermissionStatus,
           @Singleton              ImageLoader, @ApplicationScope CoroutineScope   (MediaDao: unscoped, cheap)
   └── ActivityRetainedComponent   hosts the stores; nothing of ours is bound here
        ├── ViewModelComponent     GridViewModel, ViewerViewModel (one per NavEntry via the decorator)
        └── ActivityComponent      empty — a healthy sign in a single-activity app
```

Placement rule: ask **who owns it**. Process → `@Singleton`. One entry → ViewModel. Nothing → it is a parameter.

---

## 9. Data source: local gallery

### 9.1 Permissions (minSdk 26)

| API level | Permission | Notes |
|---|---|---|
| 26–32 | `READ_EXTERNAL_STORAGE` | `android:maxSdkVersion="32"` in the manifest |
| 33 | `READ_MEDIA_IMAGES` | |
| 34+ | `READ_MEDIA_IMAGES` + `READ_MEDIA_VISUAL_USER_SELECTED` | The user may grant **partial access** (selected photos only). The grid renders what is accessible and offers "select more". |

- Request with `rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions())` inside `GridScreen`, then call `vm.onPermissionResult()`. The typed contract API is the only `ActivityResult` use in the app: talking to the system is still request/response; in-app navigation is not.
- `GridScreen` calls `vm.onResume()` from `LifecycleResumeEffect`: access can change in system settings while the app is in the background, and on API 34+ the user can change a partial selection. `onResume()` and `onPermissionResult()` refresh both the permission status and the source: with `Partial` → `Partial` the `StateFlow` drops the equal value and `ContentObserver` is not guaranteed to fire, so without an explicit source refresh newly selected photos may never appear (verify on a device).
- Decision logic is L0 (§3.8). Only the launcher call is L2.
- Google Play policy restricts broad photo access to apps whose core purpose is media browsing; a gallery app qualifies. Photo Picker is **not** a substitute: it picks, it does not browse.

### 9.2 `MediaStoreSource` (`:app`, L3, thin)

- Query `MediaStore.Images.Media` on the external volume: `_ID`, `DATE_TAKEN` (fallback `DATE_ADDED * 1000`), `WIDTH`, `HEIGHT`, `ORIENTATION`, `MIME_TYPE`, `VOLUME_NAME` (29+).
- `WIDTH`/`HEIGHT` may be 0 or null: map to 0. Rotation is applied in `toMediaData()` (§3.3), not here.
- Build `contentUri` with `ContentUris.withAppendedId(...)` and store it as a `String`. Coil loads `content://` strings directly.
- Observe changes with a `ContentObserver` inside `callbackFlow`: `trySend` from the callback (it is not `suspend`); `awaitClose { unregister }` is mandatory. Merge with a `MutableSharedFlow<Unit>(extraBufferCapacity = 1)` fed by `refresh()`. Re-query on any trigger; `conflate()`.
- Run queries on the IO dispatcher.

### 9.3 TODO: removable SD card

`MediaStore.getExternalVolumeNames(context)` (29+) lists volumes including removable ones. Plan: query each volume; `MediaWire.volume` is already in place; the indexer replaces snapshots per volume and deletes a volume's rows when it disappears. This brings the first real migration (e.g. an index on `volume`) — a good first exercise for `MigrationTestHelper`. Not in the prototype.

---

## 10. Shared element transition — the core

### 10.1 Mechanism

`Modifier.sharedElement()` is not an animation "between screens". `SharedTransitionLayout` keeps an **overlay inside one composition**; when two composables with the same key exist at once — one leaving, one entering — the element is lifted into the overlay and its bounds are interpolated. Both sides must live under the same `SharedTransitionLayout`.

Consequence: **one composition is required.** Two windows are two compositions with no shared coordinates. That is why the old `ActivityOptions.makeSceneTransitionAnimation` relied on snapshots and was unreliable — and why this app has one activity.

### 10.2 Two scopes, two jobs

- `SharedTransitionScope` (from `SharedTransitionLayout`) — **where** the overlay is; provides `sharedElement`, `sharedBounds`, `rememberSharedContentState`.
- `AnimatedVisibilityScope` — **who is entering and who is leaving**; in Nav3 it comes from `LocalNavAnimatedContentScope.current`, the `AnimatedContentScope` of `NavDisplay`'s internal `AnimatedContent`.

Both are required. `NavDisplay` also has a `sharedTransitionScope` parameter (since 1.1.0): that one is for an *entry moving between scenes* (single pane ↔ list-detail), not for sharing elements between entries. Not needed in the prototype; it matters for adaptive layouts.

### 10.3 Providing scopes without polluting signatures

```kotlin
// :app — ui/SharedMedia.kt
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope> {
    error("No SharedTransitionLayout above")
}

@Composable
fun Modifier.sharedMedia(key: SharedKey): Modifier {
    val shared = LocalSharedTransitionScope.current
    val visibility = LocalNavAnimatedContentScope.current
    return with(shared) {
        this@sharedMedia.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
        )
    }
}
```

Screens call `Modifier.sharedMedia(SharedKey(id, SharedKey.Part.Image))`. `*Content` composables stay previewable: previews and screenshot tests wrap them in `SharedPreviewHost`:

```kotlin
@Composable
fun SharedPreviewHost(imageLoader: ImageLoader, content: @Composable () -> Unit) {
    SharedTransitionLayout {
        AnimatedContent(targetState = Unit) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides this@SharedTransitionLayout,
                LocalNavAnimatedContentScope provides this,
                LocalPureImageLoader provides imageLoader,
            ) { content() }
        }
    }
}
```

(`LocalNavAnimatedContentScope` expects an `AnimatedContentScope`; an `AnimatedVisibility` scope does not fit.)

### 10.4 Modifier order

Identical on both sides. Everything that must **not** be shared goes before `sharedElement()`; size modifiers and `.clip(shape)` go after. Different chains on the two sides produce jumps.

### 10.5 Known seams

- **`Dialog` / `ModalBottomSheet` are separate windows.** A shared element cannot fly into them. If a dialog-like target is ever needed, draw it as an overlay `Box` in the same composition.
- **`ContentScale` is not animated.** The grid shows `Crop` (square cells), the viewer shows `Fit`; `sharedElement` snaps the scale at the end. Options:
  - (a) accept the snap;
  - (b) `sharedBounds()` on a container with `resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(contentScale, alignment)`, plus `Modifier.skipToLookaheadSize()` on the image;
  - (c) `sharedBounds()` with `RemeasureToBounds` — the docs recommend it when the two sides have different aspect ratios, which is exactly this case.
  **Prototype (a), (b) and (c); choose by screenshots and a device check; record the result in `DECISIONS.md`.**
- **Clip shape.** Clip with `.clip(shape)` after `sharedElement()`. To animate a corner radius, drive it from `LocalNavAnimatedContentScope.current.transition`. (`clipInOverlayDuringTransition` clips to a parent's bounds; it does not interpolate shapes.)
- **Top bars and overlays** that must stay above the flying element: `Modifier.renderInSharedTransitionScopeOverlay()`.
- **Predictive back.** With `targetSdk ≥ 36` predictive back is on by default; do **not** set `android:enableOnBackInvokedCallback`. `NavDisplay` drives a seekable transition from the gesture; shared elements follow its progress through `predictivePopTransitionSpec`.

### 10.6 Images without a blank frame

The viewer must not start from an empty box while the full image decodes.

- Grid requests: `memoryCacheKey(gridCacheKey(id))` and a bounded size (thumbnail).
- Viewer requests: `placeholderMemoryCacheKey(gridCacheKey(id))`, so the grid bitmap is shown instantly as the placeholder; the full-resolution image replaces it after decoding. The viewer **must not** set `memoryCacheKey` to the grid key, or it would be served the thumbnail. Use `crossfade(false)` on viewer requests to avoid a second animation on top of the shared transition.
- Both requests go through the single `LocalPureImageLoader` (ADR-08); otherwise the placeholder lookup misses.
- Pass `String` URIs into composables, not `Painter`s: painters are not stable and cause extra recompositions.

### 10.7 Testing the transition

- Test host: Hilt UI test with `TestImageModule` (fake engine: one solid color per `mediaId`). Set `composeTestRule.mainClock.autoAdvance = false`, click `grid-cell-<id>`, capture frame 0, then three times `mainClock.advanceTimeBy(Motion.NAV_MS.toLong() / 3)` capturing after each — frames at 0, ⅓, ⅔ and the full duration. Goldens catch regressions in bounds and ordering.
- Do not assert intermediate pixel values in unit tests — only via screenshots.
- Device screenshots and scripts: turn system animations off first (`adb shell settings put global window_animation_scale 0`, same for `transition_animation_scale` and `animator_duration_scale`), restore afterwards. Roborazzi uses `mainClock` control instead.
- One manual device pass for: blank-frame absence, `ContentScale` choice, predictive back feel.

### 10.8 Grid position on return

The grid entry stays in the back stack under the viewer; its `LazyGridState` comes from `rememberLazyGridState()` inside the entry and is saved by the saveable-state decorator, so scroll position survives. During the back transition both entries are composed, so the target cell exists for matching **as long as it is within the visible range**. Pager support (the returned item may be off-screen) is roadmap.

---

## 11. Initialization and the avalanche

### 11.1 The avalanche

With Hilt, the first request for a type triggers a depth-first walk down its dependency graph, constructing every not-yet-created singleton on the way — **on the thread that asked**. Each `@Singleton` binding is wrapped in Dagger's `DoubleCheck` provider: created on first `get()` under double-checked locking, then cached — a Meyers singleton in another coat. That is why singletons are lazy and thread-safe, and why the avalanche runs wherever the first request happens.

- **Order** is deterministic: derived from the graph.
- **Moment** is decided by whoever asks first: in this app, `MainActivity`'s field injection in `super.onCreate()` (only `ImageLoader`) and then the first `hiltViewModel()` in the first composition — on the main thread, between `setContent` and the first frame.
- **Cost** is invisible at the call site: `hiltViewModel()` looks like a field read and may cost a database open.
- Some third-party SDKs initialize through manifest-merged `ContentProvider`s **before** `Application.onCreate()` — "hell before `main()`" moved from the linker to the manifest merger.

### 11.2 Rules for the prototype

- **Constructors only store references.** No I/O, no queries, no decoding in any `@Inject` constructor or `@Provides` body except trivial builders (building the Room database does not open the file until first use).
- All DAO work runs off the main thread: writes on `@Dispatcher(IO)`, `Flow` queries via Room's own dispatching.
- `MediaIndexer.ensureStarted()` launches on the app scope with the IO dispatcher, triggered by the first read of `MediaRepository` (any screen, including a deep-linked viewer), and waits for access before touching `MediaStore`.
- Measure once: System Trace of a cold start; look for `Provider.get()` stacks before the first `doFrame`. Record time-to-first-frame in `DECISIONS.md`.

### 11.3 Not in the prototype (design notes)

- **Two-phase initialization.** Separate construction (cheap) from warm-up (`suspend fun warm()`), collected via `@IntoSet` multibinding and run in explicit phases (Critical / Visible / Idle) off the main thread. Construction still avalanches, but becomes free; the work gets a schedule.
- **Prefetch by navigation distance.** The app's states form a graph with cycles; the back stack is the DFS stack — the current path from the root to the current node. Backwards, distance is deterministic (index from the top). Forwards, it is probabilistic (children of the top route, weighted by observed transitions — a weighted frontier, neither pure DFS nor BFS). This is a streaming metric like distance-to-camera in game worlds: warm the likely next entry's graph and image in the background while the user is still on the grid; release entries deeper than N, keeping only their route (restoration is deterministic). Possible only because the back stack became data.

---

## 12. Process death and saved state

- `rememberNavBackStack` persists the list of routes through configuration changes and process death (routes are `@Serializable` and implement `NavKey`).
- ViewModels are **not** persisted; they are recreated from restored routes via the assisted factory (ADR-04). Everything they show comes from Room.
- `rememberSaveable` inside entries (grid scroll) is persisted by `rememberSaveableStateHolderNavEntryDecorator`.
- Deep links: on cold start `parseRoute(intent.data)` seeds the stack only when `savedInstanceState == null`, so an old link is not re-applied after recreation; warm links come through `onNewIntent` and are consumed once.

`scripts/process_death.sh` — asserts, not just runs:

```bash
#!/usr/bin/env bash
# Assumes the app has FULL gallery access: with partial access the chosen id may be invisible to the app.
set -euo pipefail
PKG=com.example.pureapp
SCALES="window_animation_scale transition_animation_scale animator_duration_scale"

restore() { for s in $SCALES; do adb shell settings put global "$s" 1; done; }
trap restore EXIT
for s in $SCALES; do adb shell settings put global "$s" 0; done

# A real photo id from the device; no head/sed pipe (SIGPIPE under pipefail), strip \r from old adb.
OUT=$(adb shell content query --uri content://media/external/images/media --projection _id | tr -d '\r')
ID=$(awk -F'_id=' 'NF>1 { sub(/[^0-9].*/, "", $2); print $2; exit }' <<<"$OUT")
[[ "$ID" =~ ^[0-9]+$ ]] || { echo "No photos on device"; exit 1; }

dump() { adb exec-out uiautomator dump /dev/tty; }

adb shell am force-stop $PKG
adb shell am start -W -n $PKG/.MainActivity -a android.intent.action.VIEW -d "https://pureapp.example/photo/$ID"
sleep 2
PID_BEFORE=$(adb shell pidof $PKG | tr -d '\r' || true)

adb shell input keyevent KEYCODE_HOME          # background first: am kill only kills background processes
sleep 1
adb shell am kill $PKG
adb shell am start -W -n $PKG/.MainActivity    # relaunch as from recents
sleep 2
PID_AFTER=$(adb shell pidof $PKG | tr -d '\r' || true)
[[ -n "$PID_BEFORE" && -n "$PID_AFTER" && "$PID_BEFORE" != "$PID_AFTER" ]] || { echo "Process was not killed"; exit 1; }

dump | grep -q "resource-id=\"viewer-$ID\"" || { echo "Viewer $ID not restored"; exit 1; }

adb shell input keyevent KEYCODE_BACK          # the grid must be underneath
sleep 1
dump | grep -q 'resource-id="grid-cell-' || { echo "Grid not under the viewer"; exit 1; }

echo "OK: viewer-$ID restored after process death, grid underneath"
```

`-n` (explicit component) makes the link reach the app even though the domain is not verified; without it Android 12+ sends `https://` links to the browser.

---

## 13. Deep links

- Manifest: an `intent-filter` on `MainActivity` with `VIEW`, `DEFAULT`, `BROWSABLE`, `https://pureapp.example` with path prefix `/photo`, `android:autoVerify="true"`, and `android:launchMode="singleTop"`. Debug builds additionally accept `pureapp-test://photo/{id}` (in `src/debug/AndroidManifest.xml`) so scripts exercise resolution without a verified domain.
- The manifest only tells the OS "these URLs are mine". Where they lead inside the app is `parseRoute` (L0). Nothing about in-app destinations is declarative at the OS level.
- Cold start seeds the stack in `onCreate`; warm links arrive in `onNewIntent` → `deepLinks` → `Navigator.openDeepLink`, which **replaces** the stack with the parsed path.
- App Links (`https` + `assetlinks.json` proving domain ownership) cannot be intercepted by other apps and fall back to the website when the app is not installed; custom schemes can be hijacked. Production links use `https`.
- Manual check: `adb shell am start -W -n com.example.pureapp/.MainActivity -a android.intent.action.VIEW -d "https://pureapp.example/photo/<id>"`. Run it twice to exercise `onNewIntent`. `-W` prints launch timing.

---

## 14. TODO: `ContinuationStore` — results between screens

**Not built in the prototype. Designed here so the first callee does not improvise.**

### 14.1 Problem

A call site (e.g. a sharing screen) opens a callee (e.g. an editor) and needs its result (`editedMediaId`). In the Activity era this was `startActivityForResult` with Intents. Inside one composition it looks like a function call that suspends between screens — but a Kotlin continuation cannot survive process death (§4.7). The return address must be **data**.

### 14.2 Design

- The call site creates a `continuationId` (UUID) when it starts the flow and puts it into both routes: `Route.Sharing(continuationId)`, `Route.VideoEditor(mediaId, continuationId)`. The id is the identity of this activation: two concurrent flows get two ids, two distinct entries (§4.3), and never share state.
- `ContinuationStore` (`@Singleton`) is one generic Room table `continuations(id TEXT, slot TEXT, payloadJson TEXT, updatedAt INTEGER, PRIMARY KEY(id, slot))` with typed access via `KSerializer` and `reified` helpers:
  ```kotlin
  suspend fun <T : Any> put(id: String, slot: String, value: T, ser: KSerializer<T>)
  fun <T : Any> observe(id: String, slot: String, ser: KSerializer<T>): Flow<T?>
  suspend fun clear(id: String)
  ```
  Several typed arguments are one `@Serializable` class, not several slots.
- The callee writes its result and pops itself (`onDone = { nav.back() }` from its `*Entries()`); it does not know who called it. Back returns to whatever entry is actually below — a property of the stack, not something to program. The call site's ViewModel is already subscribed (it stays alive under the callee) and receives the value through Room. No `LaunchedEffect`, no callback.
- Writes go through the app scope, not `viewModelScope`: popping the callee cancels its `viewModelScope` and could cut the write short.
- A callee reachable from a deep link or a notification must be opened with a full path under it (e.g. `[Grid, VideoEditor(...)]`), so Back from it leads somewhere meaningful.
- Cleanup: the flow's owner calls `clear(continuationId)` on completion or cancellation; a periodic sweep removes rows older than N days.
- Rule of thumb: if the result has meaning to a third place (a draft, an album cover), it is a **domain entity** with its own repository, not a continuation. `ContinuationStore` is only for values that matter to exactly one call site.

### 14.3 Rejected options

- **`ResultEventBus`** (Nav3 since 1.2.0: `LocalResultEventBus`, `ResultEffect`, `conflateAsState`, `rememberResultEventBusNavEntryDecorator`): the recipe positions it for transient one-time events; it lives in memory and needs its own decorator. Not durable.
- **`ResultStore` recipe** (state-based, `rememberSaveable`): survives recreation within the limits of the saved-state bundle; not a durable store, and couples the result to composition.
- **Writing into the previous entry's saved state** (Nav2 habit): fragile, depends on stack position.
- **Stackful continuations (Lua + Eris/Pluto)**: would serialize the actual suspended call, but only across the Lua heap — not across the C/JVM stack where Compose and rendering live. Native resources still need reconstruction from ids. The serialize/reconstruct boundary stays exactly where it is; only the spelling of the serializable half changes, at the cost of a JNI layer and lost tooling. Stackless + explicit `Route` + store is the same math written out by hand.

---

## 15. Implementation sequence

Each step: **write failing tests → implement → green**; from step 8c on, also run the app. Commit per step.

| # | Step | Tests first |
|---|---|---|
| 0 | Gradle skeleton: modules and dependencies from §8.1, version catalog, KSP, Hilt, Room 3 Gradle plugin with `schemaDirectory`, Compose, Nav3, Coil (`coil-core`, `coil-compose-core`, `coil-test`), Roborazzi, Robolectric, Turbine. `./gradlew test` runs all JVM tests. | One trivial test per module proves the wiring; a scratch `android.*` import in `:core:*` fails to compile. |
| 1 | `:core:model`: `MediaWire`, `MediaData`, `SharedKey`, `gridCacheKey`. | L0. |
| 2 | `:core:nav`: `Route`, `parseRoute`, `RouteStack`, `Navigator`; `FakeRouteStack` in `:core:testing`. | L0: serialization round-trip, URL table, navigator rules. |
| 3 | `:core:db`: `MediaRow`, `MediaDao` with `replaceSnapshot`, `PureDatabase` (version 1, schema exported), mappers; `FakeMediaDao`. Also a minimal `DatabaseModule` in `:app`. | L0 mappers; L1 DAO on in-memory Room; `MigrationTestHelper` creates v1; **L2 Robolectric test in `:app` that builds the database via `DatabaseModule.db(ctx)` and runs one query** — this decides the ADR-11 fallback now, not at step 8. |
| 4 | `:core:data`: `MediaSource` (with `refresh()`), `Access`, `requiredPermissions`, `interpretAccess`, `PermissionStatus`, qualifiers; `FakeMediaSource`, `FakePermissionStatus`, `MainDispatcherRule`. | L0 permission tables. |
| 5 | `MediaIndexer`, `MediaRepository`. | L1 with fakes: waits for access, refresh, idempotent start, reading the repository starts indexing. |
| 6 | `:core:nav`: `NavBackStackAdapter`. | L1 against a real `NavBackStack`. |
| 7 | ViewModels (`GridViewModel`, `ViewerViewModel`) with assisted injection. | L1, constructed directly. |
| 8a | Composables: `*Content`, `*Screen`, `PureTheme`, `SharedPreviewHost`, `TestTags`, `Motion`, `LocalPureImageLoader`. | Roborazzi goldens for every `UiState` (record → review → verify). |
| 8b | Hilt modules, `PureApp`, test modules, `HiltTestActivity`. | L2: the graph assembles with test modules. |
| 8c | `MainActivity`, `App()`, `galleryEntries`, decorators, transition specs. First app run. | L2 UI test: grid → viewer → back. |
| 9 | `MediaStoreSource`, `AndroidPermissionStatus`, permission flow. | L3 instrumented smoke; L2 screenshots of permission states. |
| 10 | Shared element: `sharedMedia`, cache keys, `ContentScale` options (a)/(b)/(c). | Roborazzi transition frames; manual device pass; decision recorded. |
| 11 | Saved state and process death. | `StateRestorationTester`; `scripts/process_death.sh` passes. |
| 12 | Deep links: manifest, `onNewIntent`, debug scheme, cold-start seeding. | L2 `ActivityScenario` tests (cold and warm); `adb` check. |
| 13 | Cold start measurement; `DECISIONS.md` complete. | — |

---

## 16. Acceptance criteria

- [ ] `./gradlew test` passes; all L0/L1 tests run without an emulator and without Robolectric.
- [ ] An `android.*` import does not compile in any `:core:*` module.
- [ ] No banned artifact or API from §0 rule 3 is on any classpath or in any source file.
- [ ] Grid shows local photos; partial-access state on API 34+ renders correctly; revoking access in settings updates the grid on resume.
- [ ] Tap → thumbnail flies into the viewer with **no blank frame**; Back and predictive back fly it home.
- [ ] Back returns to the same grid scroll position; Back at the grid root exits the app.
- [ ] Rotation on the viewer keeps the same photo without a visible reload.
- [ ] `scripts/process_death.sh` prints `OK`.
- [ ] Cold deep link on a fresh install opens `[Grid, Viewer(id)]` and shows the photo (not `NotFound`) without the grid flashing first; a second link while the app runs also works.
- [ ] Adding photos to a partial selection makes them appear after returning to the app.
- [ ] A double tap on a grid cell pushes one viewer, not two.
- [ ] Roborazzi goldens exist for all `UiState`s and four transition frames, recorded with the fake image engine.
- [ ] No composable parameter list contains `Navigator`, a back stack, a repository or a transition scope; only `*Screen` takes a ViewModel.
- [ ] Exactly one `ImageLoader` exists in the process.
- [ ] `DECISIONS.md` records versions, the `ContentScale` choice, the typed-back-stack choice (§8.3), any ADR fallback, and cold-start timing.

---

## 17. Roadmap

Each item notes what in this document already prepares for it.

- **Video with Media3/ExoPlayer.** `ExoPlayer` holds a hardware decoder: one per viewer entry, created in the ViewModel (`@ViewModelScoped` dependency), `release()` in `onCleared()` — leaking players stops playback on many devices. `SimpleCache` must be **exactly one per process** (`@Singleton`): two instances on one directory throw. Background playback and lock-screen controls are a `MediaSessionService` — a second OS entry point living without any Activity, reaching data through singletons. Player listener → `callbackFlow`. Video thumbnails via a Coil video decoder or Media3 frame extraction.
- **Glide** as an alternative loader if tighter integration with Glide-based Google components is needed (ADR-08). Never both at once.
- **Pager in the viewer** with shared-element return to an off-screen grid item (scroll the grid to the current item before the back transition).
- **Paging 3** with `PagingSource` from Room for very large galleries.
- **Removable SD card** (§9.3).
- **Cloud: Firebase Storage / a server.** Adds a network `MediaWire`; `ignoreUnknownKeys = true`, additive-only fields with defaults; the indexer pattern stays: the network writes the DB.
- **WorkManager** for sync that survives process death (`@HiltWorker`, `@AssistedInject`).
- **DataStore** for settings.
- **Adaptive layouts**: list-detail via Nav3 scene strategies; then `NavDisplay(sharedTransitionScope = …)` matters.
- **Feature modularization**: `Route` in a thin API module visible to all; `*Entries()` in feature modules that do not see each other; one `Route` subtype per owning module.
- **`ContinuationStore`** with the first callee (editor, album cover picker) (§14).
- **Two-phase init and navigation-distance prefetch** (§11.3).
- **Baseline Profiles and Macrobenchmark** for cold start once there is something to measure.

---

## 18. Verification points for the agent

Confirm against current official documentation before relying on them; record findings in `DECISIONS.md`.

1. Latest stable versions of every library in §0 rule 6.
2. Nav3 signatures and artifacts: the JVM variant of `androidx.compose.runtime:runtime` for `Snapshot` in `:core:nav`, `rememberNavBackStack`, `NavBackStack` constructor (for the adapter test), `NavDisplay` parameters (`entryDecorators`, `onBack`, `transitionSpec`, `popTransitionSpec`, `predictivePopTransitionSpec`, `sharedTransitionScope`), `EntryProviderScope` generics, `LocalNavAnimatedContentScope`, and whether a typed `NavBackStack<Route>` is stable (§8.3).
3. Room 3: `Room.databaseBuilder` signature on Android, `setQueryCoroutineContext`, `BundledSQLiteDriver` artifact (`androidx.sqlite:sqlite-bundled`), whether `@ConstructedBy` is required for the JVM target, `@Transaction` on interface default methods, JVM-module support, `MigrationTestHelper` constructor on JVM.
4. Dagger/Hilt: KSP processing of `@Inject` classes in JVM modules; `hiltViewModel` `creationCallback` overload in `androidx.hilt:hilt-lifecycle-viewmodel-compose`.
5. Coil 3: `memoryCacheKey`, `placeholderMemoryCacheKey`, `crossfade(false)`, `AsyncImage(imageLoader = …)` in `coil-compose-core`, `FakeImageLoaderEngine` in `coil-test`.
6. Shared transition APIs: `ResizeMode.scaleToBounds(...)`, `RemeasureToBounds`, `skipToLookaheadSize`, `renderInSharedTransitionScopeOverlay`.
7. Roborazzi under Robolectric native graphics with `mainClock` control for transition frames.
