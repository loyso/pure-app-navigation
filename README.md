# Pure App Navigation

A technical demo of how a modern Android app can be structured, with one simple idea of navigation between screens:
**the back stack is a list of values that the app owns.**

The app is a photo viewer: a grid of the phone's photos and a full-screen viewer, with the photo animated between them.
It is small on purpose. The subject is the structure: Kotlin, Jetpack Compose, Navigation 3 and Room, one Activity,
no Fragments, and logic that compiles without the Android SDK.

![Photo 42 opens from its grid cell and returns to it, six moments each](docs/wiki/pictures/opening-and-going-back.png)

*Taken by the app's own tests, with numbered test photos.*

## Navigation in one minute

A screen is described by a route. A route holds ids only:

```kotlin
@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Grid : Route

    @Serializable
    data class Viewer(val mediaId: MediaId) : Route
}
```

Every navigation action is an edit of the list:

| Action | Call | Stack after it |
|---|---|---|
| Start the app | | `[Grid]` |
| Tap photo 42 | `openViewer(42)` | `[Grid, Viewer(42)]` |
| Swipe to photo 43 | `showPhoto(43)` | `[Grid, Viewer(43)]` |
| Open a link to photo 7 | `openDeepLink(".../photo/7")` | `[Grid, Viewer(7)]` |
| Back | `back()` | `[Grid]` |

Navigation 3's `NavDisplay` draws the list. Screens never see it. They receive functions such as `onOpenViewer`.

## Six problems and how the demo solves them

### 1. The process dies and state is lost

**Problem.** Android kills background processes when memory is low. A `ViewModel` survives rotation, but not process
death. When each screen saves and restores its own state, mistakes stay hidden, because the process rarely dies during
development.

**Solution.** What must survive is data:

| State | Where it lives | Who keeps it |
|---|---|---|
| Where the user is | the list of routes | Android, as saved instance state |
| The photos | a Room table | the database file |
| The version shown after an undo | a Room table | the database file |
| An unfinished edit | a Room table | the database file, while the editor is on the back stack |

Screens are not saved. They are built again from the route and the database. `rememberNavBackStack` serializes the
routes and gives them to Android.

### 2. The back stack is hidden in a library

**Problem.** `FragmentManager` and `NavController` own the stack. The app sends commands and observes the result. The
library has one state, the app has another, and the two can disagree.

**Solution.** The app owns the list, and there is no second copy. `Navigator` is a small class with no Android SDK in
it, so every navigation rule has a plain unit test.

### 3. A deep link takes its own path into the app

**Problem.** Links are often handled by separate code. The screen opens in a different state than after a tap, and Back
leaves the app at once.

**Solution.** The path of a link names the whole stack:

| Path | Stack |
|---|---|
| `/` | `[Grid]` |
| `/photo/42` | `[Grid, Viewer(42)]` |

`parseRoute` is a pure function from a string to a list of routes. The result replaces the current stack in one step, so
Back leads to the grid. A link that doesn't parse changes nothing. Here `42` is the photo's id in the phone's gallery.
In another app it can be a UUID.

The manifest accepts only `/photo/...` links. `pureapp.example` is a placeholder domain, so the demo has no verified App
Links. Debug builds also accept `pureapp-test://photo/42`.

### 4. Many Activities and Fragments, many lifecycles

**Problem.** The process, the Activity, the Fragment and the Fragment's view all live for different times, and code has
to handle the combinations. A shared element animation between two windows is hard to get right.

**Solution.** No Fragments. One Activity of about 30 lines opens the window and receives links. Screens are composable
functions. State has a clear owner:

| Owner | What it holds | Ends when |
|---|---|---|
| Process | database, repository, image loader | the process dies |
| Back stack entry | the screen's `ViewModel` | the entry leaves the stack |
| Page in the viewer | the `ViewModel` of one photo | the pager drops the page |

Swiping replaces the top route, but the viewer's entry stays the same, so the pager is not rebuilt.

Both screens are in one composition, so a photo can move from its grid cell to full screen and back, also with the
predictive back gesture.

### 5. Data is updated halfway

**Problem.** The app copies the gallery's list of photos into its database. If the process dies in the middle, half of
the new list stays. If the gallery can't be read and the app takes that for an empty gallery, it deletes everything.

**Solution.**

- **One transaction.** A new snapshot of the gallery replaces the old one whole. Readers see the old list or the new
  one, never a mix.
- **Failure is a type.** A read returns `GalleryRead.Complete(photos)` or `GalleryRead.Failed`. A failed read leaves
  the table as it was.
- **One source of truth.** Screens get photos from the database, never from the gallery directly.
- **Three models.** `MediaWire` comes from the gallery, `MediaRow` is the table, `MediaData` goes to the screens. Small
  mapping functions connect them, so the table can change without changes in the screens.

### 6. Logic needs a device to test, and layers blur

**Problem.** Business logic that imports `android.*` needs an emulator or Robolectric for its tests. "No Android in the
core" is a rule that reviewers have to remember.

**Solution.** Routes, link parsing, models, the database and repositories are in Kotlin/JVM modules. The Android SDK is
not on their classpath, so an `android.*` import doesn't compile. Their tests run on a plain JVM. The libraries they use,
such as Navigation 3 and Room, ship JVM artifacts.

Features are built from the same few parts: route, source, repository, `ViewModel`, screen. Each has an example and a
test to follow. That helps people, and coding agents too.

## Modules

| Module | Contents | Android SDK |
|---|---|---|
| [`core/model`](core/model) | ids and data classes | no |
| [`core/nav`](core/nav) | routes, `Navigator`, `parseRoute` | no |
| [`core/db`](core/db) | Room database | no |
| [`core/data`](core/data) | gallery indexer, repository, access rules | no |
| [`core/testing`](core/testing) | hand-written fakes for tests | no |
| [`app`](app) | Activity, Hilt setup, ViewModels, Compose screens, MediaStore access | yes |

Good places to start reading:

- [Navigator.kt](core/nav/src/main/kotlin/purenav/core/nav/Navigator.kt) and
  [ParseRoute.kt](core/nav/src/main/kotlin/purenav/core/nav/ParseRoute.kt): all the navigation rules
- [App.kt](app/src/main/kotlin/purenav/app/App.kt): the back stack meets `NavDisplay`
- [MainActivity.kt](app/src/main/kotlin/purenav/app/MainActivity.kt): the only Activity
- [MediaIndexer.kt](core/data/src/main/kotlin/purenav/core/data/MediaIndexer.kt): from the gallery to the database

## Build, run, test

You need JDK 21, Gradle 9.9.4 and the Android SDK with platform 37.2, with `ANDROID_HOME` set. There is no Gradle
wrapper. The app runs on Android 8.0 (API 26) and later.

On x86_64 Linux, WSL2 included, a script installs all of it. Open a new terminal afterwards:

```
scripts/setup-linux.sh
```

| Command | What it does |
|---|---|
| `gradle check` | compiles everything and runs the fast tests: JVM, Robolectric, screenshots |
| `gradle :app:installDebug` | installs the debug build on a connected phone |
| `gradle :app:installRelease` | installs the release build, signed with your local debug key; use it to judge how smooth the app is |
| `gradle :app:pixel6api34DebugAndroidTest` | runs the emulator test; needs KVM |
| `scripts/process_death.sh` | on a phone with the debug build and full photo access, kills the process and checks that the same photo comes back |

Open a photo by link in the debug build, with the id of a photo on your phone:

```
adb shell am start -a android.intent.action.VIEW -d "pureapp-test://photo/42"
```

[docs/dev-setup.md](docs/dev-setup.md) covers Android Studio, WSL2 and connecting a phone.

## Limits

- **Cropping and rotating are the only edits,** and they need Android 10. More ideas are on the list of
  [possible future developments](docs/potential-future-developments.md).
- **Process death is not yet checked on a real phone.** Automated tests cover saving and restoring. The script above is
  written, but has not been run on a device.
- **Removing the app from recents clears the back stack.** The app then opens on the grid. The database stays.

The app has been used on a real phone.

## Read more

- [The wiki](docs/wiki/README.md): each part of the app explained, one short chapter at a time. Start with
  [the back stack](docs/wiki/03-the-back-stack-is-a-list.md), [links](docs/wiki/04-a-link-is-a-whole-place.md) or
  [process death](docs/wiki/05-surviving-the-end-of-the-process.md).
- [The making of](docs/wiki/making-of.md): how we built the app, what broke and what we learned
- [The specification](docs/PURE_APP_NAVIGATION.md): the original design. The code and the wiki show how the app
  works now.
- [Possible future developments](docs/potential-future-developments.md)
- [AGENTS.md](AGENTS.md): the rules for changing the code
- [Activity, Fragment, Compose, List](https://loyso.github.io/activity-fragment-compose-list/): how Android came to an
  open back stack

Android documentation: [Navigation 3](https://developer.android.com/guide/navigation/navigation-3),
[app architecture](https://developer.android.com/topic/architecture),
[saving UI state](https://developer.android.com/topic/libraries/architecture/saving-states),
[processes and app lifecycle](https://developer.android.com/guide/components/activities/process-lifecycle),
[shared elements in Compose](https://developer.android.com/develop/ui/compose/animation/shared-elements),
[predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture),
[Room](https://developer.android.com/training/data-storage/room).

## License

MIT, see [LICENSE](LICENSE).
