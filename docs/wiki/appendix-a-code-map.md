# Appendix A. Code map

**The idea:** start from any file and find its explanation. The chapters follow ideas, and
this page follows the source tree.

`...` stands for the package folders between `kotlin/` and the file. The number is the
chapter that explains the file best. A second number helps, too.

## The pure core

Four modules hold the app's rules, and a fifth holds stand-ins for tests. None of them can
see Android.

### `core/model`: what a photo is

| File | What it is | Chapter |
|---|---|---|
| `MediaId.kt` | the id of a photo, with a type of its own | 3 |
| `MediaWire.kt` | a photo as the gallery delivers it | 6 |
| `MediaData.kt` | a photo as the screens want it | 6 |
| `EditOperation.kt` | the kinds of edits: a crop or a rotation | 16 |
| `CropFrame.kt` | the kept part of a photo, and how a finger changes it | 16 |
| `PhotoName.kt` | the name of a file, split into the original's name and the number of the edit | 7 |
| `ThumbnailSize.kt` | small, medium or large | 10 |
| `Language.kt` | English or Russian | 10 |
| `ThemeChoice.kt` | light, dark, or whatever the phone has | 10 |

### `core/nav`: where the user is

| File | What it is | Chapter |
|---|---|---|
| `Route.kt` | the four places in the app, as values | 3, 5 |
| `RouteStack.kt` | what the rules need from a back stack | 3 |
| `Navigator.kt` | the only writer of the back stack | 3 |
| `NavBackStackAdapter.kt` | Navigation 3's list behind that interface | 3 |
| `ParseRoute.kt` | a web address turned into a list of routes | 4 |

### `core/db`: what is remembered

| File | What it is | Chapter |
|---|---|---|
| `MediaRow.kt` | a photo as a row of the table | 6 |
| `StackRow.kt` | a photo and its edits as one row, the version to show on top | 7 |
| `Mappers.kt` | the two translations, and the place where rotation is fixed | 6 |
| `MediaDao.kt` | the queries, and replacing the whole snapshot at once | 7 |
| `EditDraftRow.kt`, `EditDraftDao.kt` | the table of unfinished edits | 16 |
| `ShownVersionRow.kt`, `ShownVersionDao.kt` | the version to show after an undo | 16 |
| `PureDatabase.kt` | the database and its version | 6 |
| `schemas/.../8.json` | the written layout of the database | 6 |

### `core/data`: how photos get in and out

| File | What it is | Chapter |
|---|---|---|
| `MediaSource.kt` | what the app needs from any gallery | 7 |
| `GalleryRead.kt` | one read: complete, or failed | 7 |
| `IndexFailure.kt` | which half of the copying failed: reading or storing | 7, 10 |
| `Gallery.kt` | what every screen needs to know about the gallery: the access, the dialog, the last failure | 7, 10 |
| `MediaIndexer.kt` | copies the gallery into the database | 7 |
| `DatabaseErrors.kt` | what to do when the database fails | 7 |
| `MediaRepository.kt` | the only door through which screens get photos | 7 |
| `PhotoLookup.kt` | one photo: found, waiting, missing | 7, 4 |
| `ContinuationStore.kt`, `EditDraft.kt` | an unfinished edit, stored until its editor leaves the back stack | 16 |
| `EditSaver.kt` | saves an edit in steps, and finds out how far an earlier save got | 16 |
| `EditHistory.kt` | undo and redo | 16 |
| `PhotoCopies.kt` | what the app needs to write and delete its own pictures | 16 |
| `EditStack.kt` | which photos are edits of which original, and what undo steps through | 7 |
| `StoredPhotos.kt` | all photos, and the access they were read with | 7 |
| `Autoplay.kt` | which video plays next, and whether one may go on | 10 |
| `PhotoStrip.kt` | which photos lie side by side for swiping, also when one is deleted | 10 |
| `Access.kt` | which permissions to ask for, and what the answer means | 8 |
| `PermissionStatus.kt` | access as a value that can be watched | 8 |
| `Settings.kt` | the chosen size, theme, language, sound and autoplay, and the promise to keep them | 10 |
| `AccessDialog.kt` | whether Android will still show its dialog | 8 |

### `core/testing`: stand-ins

| File | Stands in for | Chapter |
|---|---|---|
| `FakeRouteStack.kt` | the back stack | 3, 12 |
| `FailingDriver.kt` | a database that refuses to work | 12 |
| `FakeMediaSource.kt` | the gallery | 12 |
| `FakePhotoCopies.kt` | the pictures that the app writes | 12 |
| `FakePermissionStatus.kt` | Android's permissions | 12 |
| `FakeSettingsStore.kt` | the chosen size, theme and language | 12 |

## The app

Everything in this module may touch Android. Paths start at `app/src/main/kotlin/purenav/app`.

### The frame

| File | What it is | Chapter |
|---|---|---|
| `App.kt` | the back stack, the shared layer, and the display | 1, 3, 11 |
| `AppViewModel.kt` | the chosen theme and language, for the whole app | 10 |
| `MainActivity.kt` | the window, and the door for links | 4, 9 |
| `PureApplication.kt` | the process: it gives Coil the one image loader | 9, 10 |
| `AndroidManifest.xml` in `app/src/main` | permissions, and the addresses that open the app | 4, 8 |
| `themes.xml` in `app/src/main/res/values` and `values-night` | the window's color before the app draws, by day and at night | 10 |
| `strings.xml` in `app/src/main/res/values` and `values-ru` | every text of the app, in English and in Russian | 10 |
| `languages.xml` in `app/src/main/res/xml` | the languages that the phone's settings offer for the app | 10 |
| `ic_launcher.xml` in `app/src/main/res/mipmap-anydpi` | the app icon, made of the three `icon_*.xml` drawings in `drawable` | 10 |
| `icon_colors.xml` in `app/src/main/res/values` and `values-night` | the colors of the icon and of the picture on the About page, by day and at night | 10 |
| `about_picture.xml` in `app/src/main/res/drawable` | the picture on the About page | 10 |
| `AndroidManifest.xml` in `app/src/debug` | the test address, in debug builds only | 4 |

### `di`: how things are built

| File | What it builds | Chapter |
|---|---|---|
| `CoroutinesModule.kt` | the dispatchers, and the scope that lives as long as the process | 9 |
| `DatabaseModule.kt` | the database | 9 |
| `DaoModule.kt` | the queries of its tables | 9 |
| `CopiesModule.kt` | what writes new pictures, or nothing before Android 10 | 9, 16 |
| `SettingsModule.kt` | the store for settings | 9 |
| `SourceModule.kt` | the real gallery | 9 |
| `PlayerModule.kt` | how a video player is made | 9 |
| `PlayersModule.kt` | how many players there may be | 9 |
| `PermissionModule.kt` | the real permissions | 9 |
| `RepositoryModule.kt` | the indexer and the repository | 9 |
| `ImageModule.kt` | the one image loader | 9, 10 |

### `about`: the About page

| File | What it is | Chapter |
|---|---|---|
| `AboutEntry.kt` | registers the page for its route | 3 |
| `AboutScreen.kt` | gives the page its version, and opens a license in the browser | 3 |
| `AboutContent.kt` | draws | 10 |
| `Library.kt` | the libraries in the app and their licenses. A test compares the list with the release build | 12 |

### `gallery`: the grid

| File | What it is | Chapter |
|---|---|---|
| `GalleryEntries.kt` | which screen belongs to which route | 3, 9 |
| `GridUiState.kt` | everything that the grid can show | 10 |
| `GridViewModel.kt` | makes that state | 10, 8 |
| `GridScreen.kt` | connects the state to the drawing | 10, 8 |
| `GridContent.kt` | draws | 10, 11 |
| `GridReveal.kt` | moves the hidden grid to a photo's cell | 11 |
| `Autoplay.kt` | follows the grid and decides which video plays | 10 |
| `AutoplayViewModel.kt` | borrows the player for the grid | 10, 9 |
| `PlayingVideo.kt` | draws the playing video in its cell, keeps the cell, and copies the frame for a flight | 10 |
| `VideoLength.kt` | the length of a video, on its cell and in words | 10 |
| `GridMenu.kt` | the button and the menu with the sizes, the themes, autoplay and the languages | 10 |
| `GridAnchor.kt` | keeps the middle photo, or the one between two fingers, in place when the thumbnails change size | 10 |
| `Pinch.kt` | tells a pinch from a scroll and turns it into a size | 10 |
| `GridFlight.kt` | draws the photos on their way to their new cells when the thumbnails change size, and takes the taps meanwhile | 10 |
| `StatusBarShade.kt` | keeps the clock readable over photos | 10 |

### `viewer`: one photo

| File | What it is | Chapter |
|---|---|---|
| `ViewerUiState.kt` | everything that the photo screen can show | 10 |
| `ViewerViewModel.kt` | makes that state, for one route | 10, 9 |
| `PhotoStripUiState.kt`, `PhotoStripViewModel.kt` | the row of photos for one visit | 10 |
| `EditBar.kt` | undo, redo, and the button that opens the editor | 16 |
| `ViewerScreen.kt` | lets the user swipe from photo to photo, and connects the state to the drawing | 10, 8 |
| `PlaybackViewModel.kt` | borrows the player for a visit, and remembers how far the video has played | 9 |
| `ShowingOf.kt` | gives the player to the page in the middle, holds it during a flight, and takes it back | 9 |
| `LastFrame.kt` | copies the frame on the screen before the video gives up its surface | 10 |
| `VideoPlayer.kt` | Media3's player, and when its controls are shown | 10 |
| `ViewerContent.kt` | draws | 10, 11 |
| `PhotoSteps.kt` | position, next and previous for a screen reader | 10 |

### `playback`: players for whoever shows a video

| File | What it is | Chapter |
|---|---|---|
| `Playback.kt` | a video, its player and its last frame. It can be held during a flight and go on | 9, 10 |
| `Showing.kt` | what a screen needs to draw a video: the player if it may use it, and the last frame | 10 |
| `AutoplayCondition.kt` | battery saver, animations and a screen reader, as one yes or no | 10 |
| `Players.kt` | owns the players, lends them out, and keeps to the limit | 9 |
| `Sound.kt` | turns the sound of a player on and off, together with the audio focus | 10 |

### `editor`: cropping and rotating

| File | What it is | Chapter |
|---|---|---|
| `EditorUiState.kt` | everything that the editor can show | 16 |
| `EditorViewModel.kt` | begins a draft or finds one, and stores each change | 16 |
| `EditorScreen.kt` | connects the state to the drawing | 16 |
| `EditorContent.kt` | draws the photo and the buttons | 16 |
| `Consent.kt` | shows Android's dialog and waits for the answer | 16 |
| `Turned.kt` | shows the photo turned, before anything is saved | 16 |
| `CropFrameLayer.kt` | draws the frame and follows the finger | 16 |

### `media` and `permission`: where Android is asked

| File | What it is | Chapter |
|---|---|---|
| `media/MediaStoreSource.kt` | reads the phone's gallery | 7, 6 |
| `media/MediaStorePhotoCopies.kt` | crops or rotates a photo, writes the copy, and deletes undone ones | 16 |
| `media/ConsentDialog.kt` | Android's dialog, as a value that the core can pass on | 16 |
| `media/NoPhotoCopies.kt` | the same before Android 10: no copies | 16 |
| `permission/AndroidPermissionStatus.kt` | asks Android what is allowed | 8 |
| `permission/AccessRequest.kt` | shows the dialog, or opens the settings | 8 |
| `permission/AskForVideosOnce.kt` | asks for videos when only photos were allowed | 8 |
| `permission/AccessNeeded.kt` | the text and the buttons for it | 8 |

### `ui`: parts that several screens share

| File | What it does | Chapter |
|---|---|---|
| `ui/PureTheme.kt` | colors, letters and shapes for the whole app | 10 |
| `ui/ThemedVector.kt` | a drawing in the colors of the chosen theme | 10 |
| `ui/WindowFollows.kt` | the icons of the bars, and the next start, in the chosen theme | 10 |
| `ui/Speak.kt` | the language in use, and changing it before Android 13 | 10 |
| `ui/Spacing.kt` | the three distances that the library doesn't give | 10 |
| `ui/Message.kt` | one text in the middle of the screen | 10 |
| `ui/MessageWithActions.kt` | a text with something to tap under it | 10 |
| `ui/GalleryFailed.kt` | the message after a failed read or a full storage | 10 |
| `ui/Action.kt` | the thing to tap | 10 |

### `state`: how long a screen's data lives

| File | What it is | Chapter |
|---|---|---|
| `WhileOnScreen.kt` | five more seconds after the screen is gone, for a rebuild | 9 |

### `settings`: what the user chose

| File | What it is | Chapter |
|---|---|---|
| `StoredSettings.kt` | the settings, kept in DataStore | 10 |
| `AndroidLanguage.kt` | the language from Android 13 on, kept by Android | 10 |

### `insets`: the edge of the screen

| File | What it is | Chapter |
|---|---|---|
| `SafeArea.kt` | the area free of bars and cameras | 10 |

### `transition`: the flight

| File | What it is | Chapter |
|---|---|---|
| `SharedMedia.kt` | the modifier on both ends of the flight | 11, 13 |
| `AtRest.kt` | tells whether a screen has arrived and nothing flies | 11 |
| `Visit.kt` | what every screen above the grid does while it arrives or leaves | 11 |
| `Touchable.kt` | takes the touch away from a screen that is leaving | 11 |
| `AbovePhotos.kt` | keeps a button above a photo that flies | 10 |
| `FadingInFlight.kt` | fades something in or out for as long as a flight lasts | 10 |
| `Motion.kt` | one fade for opening, back, and the back swipe | 11 |
| `PhotoRequests.kt` | asks for the thumbnail and for the full picture | 11, 10 |

## Tests

A test sits in the same package as the code it tests, and it has the same name with `Test`
at the end. `Navigator.kt` is tested by `NavigatorTest.kt`, and so on. This table lists only
the tests that don't follow that rule. Chapter 12 explains all of them together.

| File | What it proves | Chapter |
|---|---|---|
| `PurityTest.kt`, in four core modules | Android can't be reached from there | 2, 12 |
| `RouteSerializationTest.kt` | routes survive being written and read | 5 |
| `OlderVersionsTest.kt` | a database from before version 8 starts empty, and one of version 8 is kept | 6 |
| `AppTest.kt` | the real app: tap, back, rotation, scrolling, and the start of the flight | 5, 12, 13 |
| `DeepLinkTest.kt` | links, before the start and while running | 4 |
| `GalleryReadTest.kt` | a gallery that is slow or can't be read, and a full storage | 7, 10 |
| `EditorVisitTest.kt` | an unfinished crop: it survives a rebuilt app, and each way out deletes it | 16 |
| `ThemeTest.kt` | a chosen theme against the phone's, in the real app | 10 |
| `AppIconTest.kt` | the icon looks different at night, and has a one-color version | 10 |
| `LanguageTest.kt` | a change of the language in the running app | 10 |
| `StoredSettingsTest.kt`, `AndroidLanguageTest.kt` | choices that come back, and one that is Android's to keep | 10 |
| `TextsTest.kt` | no text is fixed in the code | 10 |
| `LibrariesTest.kt` | the About page names every library that the release contains | 12 |
| `AccessFlowTest.kt` | the way from a refusal to the settings | 8 |
| `AppGraphTest.kt` | everything can be built from the instructions | 9 |
| `GridContentScreenshotTest.kt`, `ViewerContentScreenshotTest.kt`, `EditorContentScreenshotTest.kt`, `AboutContentScreenshotTest.kt` | each state looks as it did | 12, 13 |
| `TransitionGoldenTest.kt` | the flight looks as it did, at eight moments | 11, 12 |
| `WikiPicturesTest.kt` | the strips of screens in this book, taken again on demand | 10, 11 |
| `PhoneTest.kt`, in `app/src/androidTest` | a real photo on an emulated phone | 12 |
| `VideoFlightTest.kt` | the way back starts with the frame on the screen and ends with the first one | 10 |
| `PlayingFlightTest.kt` | a playing video goes on through every flight, and its frame is on the way | 10 |
| `VideoPhoneTest.kt` | a video from the grid to its end and back, on an emulator | 12 |

A few files help the app's tests: `TestPhotos.kt` and `FakePhotos.kt` make photos, and
`PicturesRule.kt` decides whether a picture can be opened. `SurfaceCopies.kt` and `CellCopies.kt` decide what a copy of a video's surface shows. `PermissionAnswers.kt` refuses a permission as the user would. `InMemoryDatabase.kt`, here and in `core/data`, makes the database. For this book, `PaintedPhoto.kt` paints numbered
photos and `Strip.kt` lays screens side by side.

## Around the code

| File | What it is | Chapter |
|---|---|---|
| `settings.gradle.kts` | the list of modules, and where libraries come from | 14 |
| `gradle/libs.versions.toml` | every version, once | 14 |
| `build.gradle.kts`, `gradle.properties` | settings for the whole build | 14 |
| `app/build.gradle.kts` | the app's build, and a process of their own for the flight's pictures | 14, 13 |
| `core/*/build.gradle.kts` | plain Kotlin modules, which is why Android can't get in | 2 |
| `.github/workflows/check.yml` | the checks on the server | 14 |
| `scripts/setup-linux.sh` | prepares a new machine | 14 |
| `scripts/process_death.sh` | ends the app on a phone, and looks for the same photo | 5, 12 |
| `AGENTS.md` | the rules for working here | |
| `skills/` | how to describe a pull request, for any project | |
