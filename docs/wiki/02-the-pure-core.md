# 2. The pure core

**The idea:** the rules of the app are plain Kotlin, and Android is an outer
shell. **The compiler enforces the border.** Code in the core can't use Android
by accident, because for that code Android does not exist.

Ask what this app has to get right, and the answers have little to do with
Android. A double tap opens a photo once. A link to a photo leaves the grid
underneath. A photo turned on its side has its width and height swapped. A
half-copied list of photos is never shown.

Those are rules about data. If they are written inside Android classes, testing
them needs Android: an emulator, or a simulation that takes seconds to start.
Written as plain Kotlin, they are tested on any computer in milliseconds.

## A rule that can't be broken quietly

Many projects ask people to keep Android out of the core. Then one day someone
needs a small helper, adds one import, and nobody notices.

Here the core modules are ordinary Kotlin modules, not Android ones. The
Android library is not on the list of things the compiler looks at. Add
`import android.os.Bundle` to a core file and the build stops:

```
Unresolved reference 'android'.
```

**A rule kept by the compiler needs no reviewer.** A small test guards the
other way in, through a dependency that brings Android along. It asks for an
Android class by name while the tests run, and passes only if there is none:

```kotlin
assertFailsWith<ClassNotFoundException> {
    Class.forName("android.os.Bundle")
}
```

Each of the four core modules that ship in the app has this test.

## Four levels, and code sinks

Every piece of code sits on one of four levels, by what it needs in order to
run:

| Level | Needs | Tested with | Example |
|---|---|---|---|
| 0 | only Kotlin | a plain test | turning a link into a list of routes |
| 1 | also coroutines | a plain test with a fake clock | copying the gallery into the database |
| 2 | Android's classes | a simulated Android, in seconds | drawing the grid |
| 3 | a real device | an emulator or a phone | the real gallery |

**If a piece can live one level lower, it moves down.** Gallery permissions
show how. Asking Android "is this granted?" needs Android. Deciding what the
answer means does not, although the rules differ by Android version:

- **In the core:** `requiredPermissions(sdkInt)` lists what to ask for, and
  `interpretAccess(sdkInt, granted)` says whether that means all photos, some
  or none. The Android version is just a number, so one test covers versions
  that nobody has to install.
- **In the shell:** `AndroidPermissionStatus` asks the system about each name on
  the list and passes on the answers. It makes no decision.

## The shell is thin on purpose

The code that touches the phone is the hardest to test, so it is given the
least to do. `MediaStoreSource` reads the gallery's columns and turns them into
a plain Kotlin object. It doesn't sort, doesn't turn photos and doesn't check
permissions. Sorting happens in the database, rotation in a small function,
and permission in the indexer, all in the core.

**A thin adapter can still be wrong, but there are few ways to be wrong.**

## The core asks, the shell answers

The indexer in the core needs a gallery, and the real gallery is Android. So
the core describes what it needs, and the shell supplies it:

```kotlin
interface MediaSource {
    fun observe(): Flow<GalleryRead>
    fun refresh()
}
```

A `GalleryRead` is either the complete list of photos or the news that reading failed.
There are three such openings between the core and the outside:

| The core asks for | In the app | In tests |
|---|---|---|
| `MediaSource`, a gallery | the phone's gallery | a list you hand it |
| `PermissionStatus`, the current access | Android's answer | a value you set |
| `RouteStack`, a back stack | Navigation 3's back stack | a plain list |

The test versions are written by hand, as small working classes. There is no
mocking library. A fake gallery behaves like a gallery: publish a new list and
everyone watching sees it. **A fake is used by many tests, so it has tests of
its own.**

The core classes also don't know how they are put together. They take what they
need through their constructors, with no annotations from the dependency
injection library. Putting them together is the shell's job. The price is a
few lines of wiring for each class. The gain is that a test builds the same
class with one line.

## The surprise: two Android libraries fit in the core

Navigation 3 and Room are libraries from Android's own toolkit, so they might be
expected to stay in the shell. Both can be used without Android.

- **Navigation 3** comes in two parts. The part with the back stack also has a
  version for desktop programs, and Gradle picks that one for a plain Kotlin
  module. Only the part that draws needs Android.
- **Room 3** runs on plain Kotlin, with its own copy of SQLite. The database
  tests use a real database in memory. Tests of other parts swap in a simple
  fake, because they are not about the database.

So the core isn't a model of the back stack and the database. It uses the real
ones. **Pure means "without Android", not "without libraries".**

## Where the wall has a gap

The lowest level is meant to have no coroutines, since a plain function is
easier to follow than one that can pause. For `core:model` the compiler
enforces this. For `core:nav` it can't: Navigation 3 brings coroutines along.
Nothing in that module uses them, but that is kept by review, not by the
compiler. A rule like this is weaker, and it helps to know which rules are of
which kind.

## What it costs

- **More modules.** An app this small could be one. Five core modules mean five
  build files, though each is short.
- **More shapes and interfaces.** The gallery's photo and the screen's photo are
  different classes, with a function between them.
- **It doesn't make the shell correct.** Screens, animation and the real
  gallery still need slower tests, and in the end a phone.

What it buys: about half of all tests here are in the core. They run without
any Android at all, and all of them together take about a second.

## How it was checked

- The compile error above comes from trying it: one Android import added to
  `core:nav`, then removed.
- The missing Android class is checked on every build, in each of the four
  modules.
- **Not covered by the wall:** the core can be right and the phone can still
  surprise it. The thin adapters are tested against a stand-in for the gallery,
  and one emulator test goes through the real one with a single photo.

## Where it lives

| Piece | File |
|---|---|
| What a core module is built from | `core/nav/build.gradle.kts` and its neighbours |
| The guard | `PurityTest.kt` in `core/model`, `core/nav`, `core/db`, `core/data` |
| The three openings | `core/data/.../MediaSource.kt`, `core/data/.../PermissionStatus.kt`, `core/nav/.../RouteStack.kt` |
| Their Android side | `app/.../media/MediaStoreSource.kt`, `app/.../permission/AndroidPermissionStatus.kt` |
| Navigation 3 behind the back stack | `core/nav/.../NavBackStackAdapter.kt` |
| The fakes and their tests | `core/testing/` |
| The permission rules | `core/data/.../Access.kt` |
| The wiring | `app/.../di/` |
