# 10. A screen is a function of its state

**The idea:** a screen gets one value that says everything about it, and draws it.
**The same value always gives the same picture.** Anything that can be on the screen
has to be in the value, and what isn't in the value can't happen.

## One value, not five

A screen usually starts with a few loose facts: is it loading, is there an error, the
list, does it have permission. Each is a separate variable, and each changes at its
own time.

Four yes-or-no variables make sixteen combinations, and only a handful make sense.
What does the screen show when it is loading and has an error and a list? Nobody
decided, so it shows whatever the code happens to do.

Here each screen has one state, and the photo screen's can be read aloud:

```kotlin
sealed interface ViewerUiState {
    data object Loading : ViewerUiState
    data class Ready(val media: MediaData) : ViewerUiState
    data object Unopenable : ViewerUiState
    data object NotFound : ViewerUiState
    data object NotAmongPicked : ViewerUiState
    data class Failed(val failure: IndexFailure) : ViewerUiState
    data class NeedsAccess(val dialog: AccessDialog) : ViewerUiState
}
```

It is one of seven, never two at once. "Ready" carries a photo, and the others have
none, so nobody can ask for the photo of a screen that hasn't got one. When an eighth
state is added, the compiler points to the places that draw this value and don't
handle it yet.

## Nothing, not yet, and couldn't

The grid's state is mostly two facts side by side: the access, and what is known about
the photos. The third says whether Android will still show its permission dialog.

```kotlin
data class GridUiState(
    val access: Access,
    val photos: GridPhotos,
    val dialog: AccessDialog = AccessDialog.Expected,
)

sealed interface GridPhotos {
    data object Starting : GridPhotos
    data object Loading : GridPhotos
    data class Failed(val failure: IndexFailure) : GridPhotos
    data class Ready(val items: List<MediaData>) : GridPhotos
}
```

An empty screen can have four reasons, and each needs its own words:

- **There are no photos.** The gallery has been read and is empty: "No photos yet".
- **Nobody knows yet.** The gallery is still being read: "Loading photos".
- **It couldn't be found out.** The read failed: "Couldn't read your gallery", and a
  button to try again.
- **It couldn't be kept.** The gallery was read, but the list couldn't be stored: "Couldn't
  save your list of photos. Your storage may be full", with the same button. It says "may",
  because a database can fail for other reasons, too.

The grid once said "No photos yet" for the first three. On a fresh install that was false for
almost everyone, and it stayed false for as long as the first read took. The database had
answered "nothing", truthfully, and nobody had asked whether it had been filled.

Now an empty list counts as "no photos" only if it was read with the access that the app
has at this moment. Someone who first picked no photos and then allows all of them sees
"Loading photos", because the empty list says nothing about the rest.

**Stored photos always win.** If there is something to show, it is shown at once, whether
the gallery is being read, was read, or refuses.

The access is part of the state because the screen has to say different things about the
same list. Twelve photos may be all there are, or all the user picked.

## Words that wait

Most first reads are over in a moment. "Loading photos" would flash up and vanish before
anyone could read it, and a flash feels like a fault.

So the view model holds the word "loading" back for 300 milliseconds. Until then the
screen keeps what it had, and at the start that is nothing: that is what `Starting` is
for. If the answer comes in time, nobody ever learns that there was a wait.

This isn't a guess about the answer. "No photos yet" never appears because time has
passed, only because a read was completed. **Time may decide when to speak, never what is
true.** And the wait lives in the view model, not in the drawing, so the same value still
gives the same picture, and a test can move the clock.

## Every screen comes in two halves

**`GridScreen`** knows where things come from. It has the view model, watches the
state, opens the permission dialog, and notices when the user comes back.

**`GridContent`** knows only how things look. It gets the state and four functions to
call: "the user wants to give access", "open the settings", "try again" and "the user
tapped this photo". It doesn't know who is listening.

The photo screen is split in the same way. **The line between the halves is the line
between what is easy to test and what isn't.** The drawing half needs no database, no
permission and no navigation. A test hands it a state and looks at the result, so even
rare states are one line away. Nobody has to delete a photo at the right moment to see
what "This photo is no longer in your gallery" looks like.

That is why every state of every screen has a saved picture. The build draws each one
again and compares. A change that nobody intended shows up as a changed picture.

## Where the state is made

A view model turns what the app knows into the one value the screen needs. For the
grid, it combines the current access with the list from the database. Whenever either
of them changes, a new state comes out.

One rule is added on the way: without access, the list is empty, even if the database
still has rows. The user has said that the app shouldn't see the photos, and the
screen has to follow.

The photo screen's view model follows the same rule: without access it asks for access,
whatever the database knows about the photo. With access, the answer from the data layer
becomes the state. "Found" is "ready". "Missing" is "not found", or "not among the picked
ones" if the app was allowed to see only some photos. "Waiting for the gallery" is
"loading", because the photo may arrive at any moment. If the last read failed, none of
these can be trusted except "found", and the screen says that it couldn't read the
gallery. It is the same when the last list couldn't be stored. A photo that is only
missing from an old list isn't gone. **The data says what is known. The view model says
what it means for this screen.**

The view models have very little code, and that is a good sign. The rules about photos,
access and the back stack have all been settled below.

## Events go up as plain calls

When the user taps, the drawing half calls the function it was given. No message is
sent and no event object is created. The state then changes somewhere, and comes back
down as a new value.

The screen never changes what it shows on its own. A tap on a photo doesn't make the
grid hide itself. The back stack changes, and the display draws something else.

## One image loader for everybody

Pictures are loaded by Coil, a library. The app gives it one loader for the whole
process and makes sure that every picture uses it.

It could be left alone, since the library creates a loader when it needs one. But the
loader owns the memory where decoded pictures are kept. With two loaders there would
be two such memories, and the photo screen couldn't find the small picture that the
grid has just drawn. That one is needed for the moment when a photo opens.

## Three sizes of cells

A thumbnail is small, medium or large. **That is a name, not a number of columns:** the grid fits as many
cells of that size as the screen allows, which is four, three or two on a phone.

The image loader measures a cell once and keeps the answer. A cell that merely grew would go on showing
its tiny picture. **So a new size makes new cells.** Each asks for a picture of its own size, and shows the
old one until the sharper one arrives.

**The photo in the middle holds still.** A grid left alone starts the new layout at its first photo and rounds
to a full row, so trying the sizes would creep up the gallery. The app notes the photo in the middle and its
height, and starts the new grid so that it stands there again. It is held until the user scrolls, or until it is no longer on the screen.

![The same grid with small, medium, large and again small thumbnails, with photo 42 marked in orange](pictures/thumbnail-sizes.png)

*From frame to frame: the grid goes from four photos in a row to three, to two, and back to four. Everything around
photo 42 moves. Photo 42 changes its size and its column, and stays at the same height. The last screen is the first one again.*

**Every photo flies to its new cell.** There is only one grid, and it takes its new layout at once. A layer in front of
it draws the way there. The place of a cell follows from the photo's position in the list, so the layer knows where each
photo was and where it will be, also outside the screen. That is why nothing fades: photos leave and arrive over the edge.
Two grids that share their photos would do the same with two owners for every photo, and with a new layout on every frame.

![Three changes of size, six moments each: the photos move past each other from their old cells to their new ones](pictures/changing-the-size.png)

*Each row is one change. The first screen is still the old grid, and the last is the new one. Rows cross, since a photo that was
third in a row of four has to become the first in a row of two. Another size in the middle of this would start from the
places that the photos have.*

**What is seen can be touched.** During a flight the cells are already at their new places, so they can't take the taps. The
layer looks for the photo under the finger and opens that one, from the place where it is drawn. A scroll moves the old places
and the new ones together, so the whole flight follows the finger.

**Two fingers change the size, too.** A pinch goes through the same three sizes. The next one is chosen when the fingers have
spread as much as the photos will grow, and from then on the photos fly there by themselves. The way back takes the same distance,
so a trembling hand doesn't flip the size. The photo between the fingers holds still, and not the one in the middle of the screen.
The menu shows the new size, and it stays the way for everybody who can't pinch.

A pinch and a scroll can begin alike, since the fingers never land together. So a second finger stops everything for a moment. If the
fingers then move apart or together, it is a pinch until the last one is lifted. If they move side by side, the grid scrolls on. Photos
under them don't open.

**The choice is stored, and the grid waits for it.** Reading a file takes a moment. A grid that didn't wait would
start small and jump to large at every start. If the choice can't be saved, it holds until the app ends.

**One button at the bottom opens the menu,** and the menu holds the sizes, the themes, autoplay, the languages and the way to the About page. It stays open while
you compare. It is not a place in the app: no link leads there, Back closes it first, and it is closed after a restart.
The button is there only with photos, the last row can be scrolled clear of it, and a flying photo passes under it.

## The icon is drawn by somebody else

The icon shows a ship that leaves port. You stand on its starboard side, and a red buoy is ahead. Buoys have rules: in IALA region A,
which includes Europe and Australia, a ship leaving port passes the red ones on its starboard side.

The app gives Android three drawings, and the launcher puts them together and cuts the shape:

- **The background** is the sky and the sea.
- **The foreground** is the ship and the buoy.
- **The one-color version** is a drawing of its own. Themed icons, from Android 13, replace every color with one tint, so it keeps only
  the outlines and leaves gaps between the parts.

They are vectors, so one file is sharp on every screen. Day and night share the drawings, and only the colors in `icon_colors.xml` change.

**The launcher decides when the icon changes.** It may load the night colors late or never, so the day version has to look right on a dark
screen too. The theme in the app's menu doesn't change the icon.

The About page shows the same ship and buoy from above. This picture has to follow the app's own theme, and a color in the resources follows
the phone's. Before Android 12 the two can differ. **So `themedVector()` loads the drawing with the night setting of the app's theme.**

## Descriptions do double duty

Every photo has a description for people who use a screen reader: "Photo 42" in the
grid, "Photo 42, 3 versions" if it has edits, "Video 43, 1 minute, 5 seconds" for a video, and "Photo 42, 4000 × 3000" on the photo screen. The tests find photos by the same
words, and so does the script that runs on a phone.

There are no hidden marks in the app that exist only for tests. **If a test can find
something, so can a person who can't see the screen.** The words could be better, though.
A number says little about a photo to someone who can't see it.

A screen reader takes over the swipe: the same finger movement jumps from one thing on the screen
to the next. So **the photo says where it stands, "3 of 60", and offers "Next" and "Previous" as actions of its own.** The first and the last photo offer only one. A page that shows a
message instead of a photo has them too, or a damaged photo would be a dead end. An action calls
the same function as a swipe, and the pager follows the back stack.

## Videos that play by themselves

**The grid plays its visible videos one after another, in the order of the grid, one at a time.** After the last one the first starts
again. The menu switches this off.

One pure function picks the next video, and another says whether the current one may stay. They know only which share of each cell can be seen:

- **The topmost video starts of which two thirds can be seen,** once the grid stands still. The part under the clock doesn't count. A row that
  is cut off a little at the top still comes before the row below it.
- **It stays while a third of the cell can be seen.** Between these two limits nothing changes, so a small movement never switches back and forth.
- **Out of sight, it has one second to come back.** A quick look further down doesn't stop it. Until then its cell is pinned: the grid keeps
  it, with the surface the video is drawn on, though it is off the screen. So nothing flashes when it returns.
- **After a longer look elsewhere it wins again.** If it can start when the grid comes to rest, it goes on from its place, before any video above it.

A video that can't be played is skipped until the grid is opened again, because the cause may be gone by then, like
another app that held the decoder. A screen on top pauses the grid, and the background takes the player away.

**The playing cell has a mute button, and it is the same switch as on the photo screen.** It starts muted. The button looks small, but it
takes touches on the 48 dp that Material asks for, and the rest of the cell still opens the video.

With sound on, the grid may be interrupted: another app starts its music, a call comes, or the headphones are pulled out. A paused cell without a
play button would be stuck, and a loud phone would be rude. So the sound is switched off and the video goes on. After a short interruption, like a
message that is read out, the sound comes back by itself.

**Some people asked the phone for quiet already.** With battery saver, with animations turned off or with a screen reader nothing plays by
itself, whatever the menu says.

In the cell the video is drawn on a `TextureView`, not on the `SurfaceView` of the photo screen. It is part of the window, so it can be cut to a
square and covered by the badge. The price is more battery and no real HDR, which a small cell can bear better than the photo screen.

## Controls that somebody else drew

The buttons and the slider over a video come from Media3, the library that plays it. Its `Player` composable takes a
player and shows the video with Material 3 controls. The colors come from the app's theme, and the words are translated.

The app adds what the library leaves open:

- **When the controls are there.** The library asks for a yes or no. A tap on the video switches it. While the video
  plays, they leave after three seconds, or later if the user's accessibility settings ask for more time. They stay while a finger is down,
  while the video is paused, and for a screen reader.
- **Two empty places.** The library's "previous" and "next" mean entries of a playlist. Next to a swipe that means the
  next photo, they would only confuse.
- **The sound.** The library's mute button changes one player. In the app it changes a stored setting, and every player follows that. So
  the choice holds for the next video and after a restart.
- **The direction.** Time runs from left to right in a player, in Arabic too.
- **Two descriptions.** Version 1.11.2 of the library says "Skip back %d seconds" to a screen reader and forgets to fill in the number. The app replaces
  both texts with ones that need no number.

**A muted video doesn't stop the user's music.** ExoPlayer asks Android for the audio focus even when its volume is zero, and the music from
another app would stop for a silent video. So mute gives the focus back too, and unmute asks for it again.

A video is drawn on a surface of its own, behind the window. That is cheap and shows HDR, but the surface can't fade or
fly. **So the surface never takes part in a movement between screens.** Until the first frame is ready, the picture from the grid covers
it. When the user goes back, the surface is taken away first and a picture flies.

That picture has to show what the surface showed, or the video would jump to its first frame. So just before the surface goes, the app
**copies the frame on the screen with `PixelCopy`** and lays it over the picture from the grid. During the flight the copy fades, and the
video lands in its cell as the first frame that the cell shows. If the user changes their mind in the middle of a back swipe, the copy covers
the new surface until it has a frame.

**A video that plays in the grid doesn't fade, because it goes on at the other end.** A tap copies the frame from the cell's `TextureView`,
in the size of the screen. The video pauses, the copy flies, and the photo screen plays on from that frame, with sound if the sound is on.
Back is the same in the other direction. The flight between two sizes of the grid carries the frame too. So every flight holds the video for a moment,
and the copy stays until the new surface has a frame of its own.

The copy from the photo screen needs an answer at once, because the surface is gone in the next step. The app waits for it for at most 100 milliseconds. Without
an answer the first frame flies.

The `Player` composable is marked as experimental. It is called in one file, `VideoPlayer.kt`.

## A state can be right and the screen still empty

The rule says that whatever can happen must be in the value. It was broken once without
anyone noticing.

The photo screen used to be "ready" as soon as the photo's facts were in the database,
even when the user had taken away the access to the gallery. The facts were there, so
the state was true. The picture couldn't be read, so the screen was blank. A test
checked the state and was satisfied. **A state is only as good as the picture it leads
to.**

A second gap of the same kind took longer to find. A photo that is allowed may still not
open, for example because the file is damaged. The state was "ready", and the picture
stayed empty. The tests of the whole app never noticed that no picture was loaded in them.

Only the image loader knows that a file can't be opened, and it works inside the drawing.
So the drawing reports it with a plain call, like a tap, and the view model makes it a
state: "Couldn't open this photo". **The screen doesn't decide on its own what to show, not
even when it is the first to know.**

The view model remembers which photo failed, with all its facts. When the gallery reports
a change to it, the facts no longer match, and the picture is tried again.

In the grid, such a picture is an empty square, and a tap explains it.

There is a way to find such gaps. **Look for what a screen can show that its state
can't say.**

## A row of photos that may change

Swiping needs an answer to one question: which photo lies left and right of the one on the
screen? Usually that is the grid's order. The hard part is a list
that changes while somebody looks at it.

- **A new photo arrives:** it joins the row, and the photo on the screen stays.
- **The photo on the screen is deleted:** it keeps its place between its old neighbours and says
  that it is gone. It leaves the row when the user moves on.
- **The list isn't there yet, access is missing, or the photo was never in the list:** the row is
  this one photo.

One pure function decides all this from three things: the stored photos, the photo on the screen,
and the row as it was. **The row as it was is the only way to know where a deleted photo used
to be.**

While a finger drags, two things know which photo is open: the pager, which follows the finger,
and the back stack. **The back stack wins.** The pager reports to it once, when the sliding has
stopped. If a link arrives or the row changes, the pager goes to the photo that the back stack
names, before the next frame is drawn. A swipe that was under way is lost then, and the user
swipes again. The other way round, a changed row could put a photo on the back stack that nobody
chose.

## The edge of the screen

Android draws the clock at the top and the navigation bar at the bottom, and lets the app draw
under both. Some phones have a camera there as well. **Photos may pass under all that. Nothing
that has to be read or pressed may stay there.**

- **The first row starts below the clock,** and the last row can be scrolled clear of the
  navigation bar. The room belongs to the content of the grid and not to its frame, so while
  scrolling the photos fill the whole screen.
- **A soft shade behind the clock** has the color of the window. At rest it can't be seen. Over
  a photo it keeps the clock readable.
- **The icons of the bars follow the theme:** dark by day, light at night.
- **Messages and buttons** stay inside the free area, also beside a camera in landscape.
- **With only some photos allowed,** the line and the button above the grid stay in place, so
  the photos scroll under them and not under the clock.

The free area is read once, for the whole app, and handed down. That matters for the way back
from a photo: the grid is built anew, and it must know its first row's place in its first frame,
or the photo would fly to a cell that then moves. It also lets a test invent a camera.

## One theme for everything

No screen names a color. They ask the theme, and the theme wraps the whole app once, at its root.

- **Every color comes from the library,** Material 3 Expressive, by day and at night. The same goes for
  letters, shapes and the sizes of buttons. What it doesn't offer, such as the gap between photos, has a
  name in one place.
- **There is one background,** under all screens. A photo flies over a surface that doesn't change.
- **The window is painted before the app draws anything,** and the library can't reach it there. It takes
  Android's own white or black, so a start in the dark doesn't flash white.
- **The phone decides between light and dark, until the user does.** The menu offers System, Light and Dark, and System is
  what the app starts with. The choice is stored next to the thumbnail size.
- **A new theme repaints the screen and rebuilds nothing.** The app tells Android that it handles this change itself. Otherwise
  the Activity would start again, and the open menu would close under the finger that chose the theme.
- **Nothing is drawn until the stored choices are known.** The app would rather show an empty window for a moment than the wrong
  colors. That window is painted by Android before any code of the app runs, so from Android 12 on the app also tells
  Android which theme was chosen. On older versions, the empty window still has the phone's color.
- **Messages and buttons exist once.** A new look is an edit in three small files, not in every screen.

## Any language, both directions

**Every text is in `strings.xml`,** also the words that only a screen reader says. A sentence is one entry with places for its
numbers. Code that glues a sentence together from pieces has already decided the order of the words, and another language
has a different one.

**The app speaks English and Russian,** and follows the phone until someone picks "en" or "ru" in the menu. The menu marks the
language in use, and it asks the texts themselves: one entry of `strings.xml` holds the name of its own language. So the mark
is right as well when the choice was made in the settings of the phone.

**The language changes while the app is running.** The Activity handles this change itself, as it does for the theme. The texts
are read again, and the back stack, the scroll position and the open menu stay. Android 14 reports such a change as a new
screen layout, too. The manifest has to name both, or the Activity is rebuilt after all. Who keeps the choice depends on the version:

- **From Android 13,** Android does. The app only passes the choice on, and the phone's settings offer the same two languages.
- **Before that,** the app stores it next to the theme and changes the language of its own resources. A change from
  Android, such as a dark evening, brings the phone's language back with it, so the app sets its own again.

**Arabic and Hebrew start at the right edge, and so does the app.** The newest photo is at the top right, the menu button is at
the bottom left, and the next photo comes from the left. Compose does nearly all of this once the manifest says
`supportsRtl`. Arrows for back, undo and redo turn around. Photos never do: a mirrored photo is a wrong photo. The Rotate button
doesn't either, because clockwise is the same everywhere.

**Code that does its own geometry has to know the direction.** The layer that flies the photos between two sizes finds a cell
from its place in the list. It counted the columns from the left, so in Hebrew each photo would have landed in the mirrored cell
and then jumped. Now it counts from the side where the row starts.

A debug build contains two languages that Android makes up. One puts brackets around every text, so a text without brackets is
one that somebody left in the code. The other writes from right to left. **Mistakes show up without a translator.**

## How it was checked

- Each state of every screen has a test for its words and buttons, and a saved picture.
- The grid's view model, with the clock in the test's hands: a first read that is quick,
  slow, empty or fails, trying again, stored photos during all of that, no access with
  rows in the database, and access that grows.
- The photo screen's view model: every state, and the order in which they appear. On a
  fresh install it goes from "loading" to the photo and never says "gone" in between.
  After a failed read it says so, and trying again brings the photo without leaving the
  screen.
- A picture that can't be opened: in the real app with a stand-in for the image loader, and
  tried again when the photo changes or the user comes back.
- Autoplay: the rules in a table, the sound in the next video and on the photo screen, headphones and music from another app, and the whole app with a stand-in for the player: in turn, scrolled away for a moment and for good, a photo
  on top, the background, a damaged video, and each of the three wishes of the phone. The emulator compares pictures of two cells while real videos play.
  **Not checked:** how smoothly a grid full of videos scrolls on a phone.
- A playing video in flight: its frame in every picture on the way to the photo screen and back, one player all the time, a back swipe that is
  cancelled, back in the middle of the opening, and another size of the grid. **Not checked:** HDR video, whose copy may look paler than the surface.
- The controls of a video: they leave, stay under a finger and for a screen reader, and come back at the end. The emulator plays a
  three-second video to its end and goes back in slow motion: the flying picture is closer to the last frame than to the first.
- The theme: a choice against the phone's own theme, in the menu, after a rebuild and before Android 12. No test sees the window that Android
  paints before the app starts.
- Every screen in every state, in the language with brackets: no text without them, except the names of libraries.
- The language: chosen under an open menu with the grid scrolled, after a rebuild, at nightfall, and on a Russian and a German phone. The
  emulator changes it with the real Android. The menu fits a narrow screen in Russian, and a low one.
- From right to left: a swipe, the flight between sizes and a tap in the middle of it, and pictures of the menu and the edit bar. Nobody who
  reads Arabic or Hebrew has seen the app.
- A pinch: through all sizes and back, upright, with one finger at rest, out of a scroll, in the middle of a flight and from right to left.
  Two fingers side by side still scroll. The emulator pinches once. How it feels on a phone, no test can tell.
- Bars and a camera that the test makes up: at rest, scrolled, at the end, in landscape, and
  with some photos allowed. In the whole app, the first row doesn't move in any frame while a
  photo flies back.
- **Not checked yet:** a really damaged file, whether the clock is readable over real photos, how the icon looks in a launcher, and how the screens look on a real phone,
  with real photos and a screen reader.

## Where it lives

| Piece | File |
|---|---|
| The two states | `app/.../gallery/GridUiState.kt`, `app/.../viewer/ViewerUiState.kt` |
| Making the state | `app/.../gallery/GridViewModel.kt`, `app/.../viewer/ViewerViewModel.kt` |
| The half that knows where things come from | `app/.../gallery/GridScreen.kt`, `app/.../viewer/ViewerScreen.kt` |
| The half that draws | `app/.../gallery/GridContent.kt`, `app/.../viewer/ViewerContent.kt` |
| The theme, messages and buttons | `app/.../ui/` |
| The chosen theme | `app/.../AppViewModel.kt`, `app/.../settings/StoredSettings.kt` |
| Mute, and who may be heard | `app/.../playback/Sound.kt`, `app/.../settings/StoredSettings.kt` |
| The texts | `app/src/main/res/values/strings.xml`, `app/src/main/res/values-ru/strings.xml` |
| The icon | `app/src/main/res/mipmap-anydpi/ic_launcher.xml`, `app/src/main/res/values/icon_colors.xml` |
| The language | `app/.../ui/Speak.kt`, `app/.../settings/AndroidLanguage.kt`, `app/.../settings/StoredSettings.kt` |
| The menu | `app/.../gallery/GridMenu.kt` |
| Which video plays | `core/data/.../Autoplay.kt`, `app/.../gallery/Autoplay.kt` |
| The frame that flies | `app/.../gallery/PlayingVideo.kt`, `app/.../viewer/LastFrame.kt` |
| When nothing plays by itself | `app/.../playback/AutoplayCondition.kt` |
| The photo that holds still, and the flight between sizes | `app/.../gallery/GridAnchor.kt`, `app/.../gallery/GridFlight.kt` |
| The pinch | `app/.../gallery/Pinch.kt` |
| The free area and the shade | `app/.../insets/SafeArea.kt`, `app/.../gallery/StatusBarShade.kt` |
| The one image loader | `app/.../di/ImageModule.kt`, `app/.../PureApplication.kt` |
| The saved pictures | `app/src/test/screenshots/` |
