# AGENTS.md

What you need to know before you change this repository. The [README](README.md) describes the app and its modules.

## Build and test

- `gradle check` compiles everything and runs the JVM, Robolectric and screenshot tests. Run it before you push. It needs
  Gradle 9.9.4, JDK 21 and the Android SDK with platform 37.2 (`ANDROID_HOME`). There is no Gradle wrapper.
- `scripts/setup-linux.sh` installs these tools on x86_64 Linux and WSL2.
- `gradle :app:recordRoborazziDebug` records the screenshots again after an intended change of a screen.
- `gradle :app:transitionGoldens -Proborazzi.test.record=true` does the same for the photo transition.
- `gradle :app:wikiPictures` takes the pictures in `docs/wiki/pictures/` again. Run it after a change to a motion they show.

## Design rules

- The `core` modules are Kotlin/JVM modules without the Android SDK. Code that needs `android.*` goes into `app`.
- The back stack is the only source of truth for navigation. Only `Navigator` changes it. Screens get functions such as
  `onOpenViewer`, never the navigator or the stack.
- A `Route` holds ids only, never a photo or other data.
- Screens read photos from the database through `MediaRepository`, never from `MediaStore`.
- A `ViewModel` exposes one `StateFlow`. A `*Content` composable takes only data and lambdas.
- Every text is in `strings.xml`, content descriptions too, in English and in Russian. A sentence is one entry. The app works from right to left:
  geometry in pixels has to take the layout direction into account.
- Colors, type, shapes and motion come from Material 3 Expressive: `MaterialTheme` and the `*Defaults` objects. A number
  that the library doesn't offer gets a name in one place, such as `Spacing`. The app icon has its own colors in `icon_colors.xml`.

## Code and tests

- No comments and no KDoc. Names and types carry the meaning.
- Use the hand-written fakes in `core/testing`, no mocking library. The database is never faked: use `inMemoryDatabase()`.
- Take screenshots with `captureScreenshot()`. Test single screens without `SharedTransitionLayout`. Otherwise pictures can
  come out blank in a long test run.
- Use `performClick()` where screens overlap. A semantics action skips hit testing.

## Documents

- Never edit the specification, `docs/PURE_APP_NAVIGATION.md`: it is the original design.
- When behavior changes, update the wiki chapter that describes it.

## Pull requests

Each one brings its tests. Write the description as [skills/pr-description/SKILL.md](skills/pr-description/SKILL.md) says.
