# 9. Who lives how long

**The idea:** for every object, ask one question: who owns it? There are only a few
good answers in this app, **the process, one screen on the back stack, and one photo in it** among them. The
Activity, which looks like the obvious owner, owns almost nothing.

Many bugs in Android apps are questions of lifetime. An object lives too long and
holds on to a screen that is gone. Or it dies too early, and a list has to load
again each time the phone is turned. The usual cause is that nobody decided.

## Four lifetimes

| Lives as long as | What lives there | Why |
|---|---|---|
| the process | the database, the indexer, the repository, the image loader | there must be exactly one of each |
| the interface as a whole | the back stack, the grid's scroll position | more than one screen has a say in them |
| an item on the back stack | the grid's view model | it belongs to that visit and to nothing else |
| one photo inside the photo screen | its view model | it knows one photo and never another |

Another kind of thing has no lifetime at all. The functions that draw the screen
hold nothing important. They run, draw and forget.

The same thing along one visit. A bar is one object, and where a bar ends and another begins, it was created again:

![Bars along a time line for the photos in the database, the back stack, the shared parts, the Activity, and the view models of the grid and of three photos](pictures/lifetimes.svg)

*From left to right: turning the phone replaces the Activity and nothing else. Photo 42 gets its view model at the tap,
and loses it when the user is two photos further. Photos 43 and 44 get theirs one step early, as neighbours. Then
Android ends the process, and only the two dark bars go on. When the user returns, photo 44 is
built from them. The grid's view model waits until Back needs it.*

**The red column is the test of the whole design.** What crosses it was written down. What doesn't can be made again.
The neighbours further along, such as photo 45, are left out of the picture.

## Why the Activity isn't on the list

The Activity is the window. Android destroys it and builds a new one when the phone
is turned, when the language changes and on many other occasions. **Whatever it
owns is lost at moments that mean nothing to the user.**

So it is given very little to do. It sets up the interface, and it passes links on.
The only thing it holds is a small queue for links that arrive while the app runs.
With so little to lose, rebuilding it is harmless.

## One view model for each photo

The grid has a view model that lives as long as its place on the back stack. In the photo
screen, every photo gets one of its own. Opening photo 42 creates it, and going back
destroys it.

It is tempting to share a single view model between photos and tell it which one to
show. Then it needs a function to change the photo, a state for "no photo yet", and
an answer to the question of what happens when a new photo is set while the old one
is still loading. **All of that disappears when the view model is born knowing its
photo and never changes its mind.**

Two pieces make this work. Navigation 3 can keep a separate store of view models for
each item, if it is asked to. And the view model receives its route through its
constructor:

```kotlin
class ViewerViewModel @AssistedInject constructor(
    @Assisted val route: Route.Viewer,
    repository: MediaRepository,
    ...
)
```

Most of what it needs is the same for all photos and comes from the shared parts of
the app. The route is different each time and is handed over at the moment of birth.
There is no moment when a view model exists without knowing its photo, so there is
nothing to check.

## One screen for the whole visit

A link can arrive while a photo is open, and then the back stack names another photo.
Navigation 3 would normally treat that as another screen: it builds a new one and fades
from the old to the new. For a link that is harmless. For swiping
it would be wrong: every swipe would throw the screen away.

So all photos share one name, "viewer". **Navigation 3 compares names, sees the same screen,
and only hands it the new photo.** Inside, the photo's part of the screen is thrown away
and built again, with a store of its own for its view model. The frame stays, and the picture
in it changes.

Each photo in the swipe is a page, and each page has its own view model. The photos
on both sides of the one in view are pages already, so they are ready before the finger moves. A
page further away doesn't exist, and its view model has ended.

A visit ends when the user goes back. If they tap another photo while the last one is still
fading away, the same screen simply turns to the new photo.

## One player at a time

A video needs a player, and a player holds a decoder: a piece of hardware of which a phone has only a few. An app that
forgets to give one back can stop playback in other apps, too. So the question "who owns it?" has to have a strict answer.

The obvious owner is the page, since each page has a view model. But the pages on both sides of the current one are
alive, so three decoders would be busy for one video.

So the players belong to nobody who shows a video. **`Players` owns them and lends them out, and it has a limit, which is one.** The
grid borrows a player for the cell that plays. The visit to the photo screen borrows it and hands it to the page in the middle. Three rules keep this honest:

- **At the limit, a new borrower gets the player that was lent first.** It is the same object with another video in it, so no second
  player is made. The old borrower hears about it, with the position, before the video changes.
- **A video that is already playing goes on.** If the next borrower asks for the same video, the player moves with everything in it: the place,
  the frame on the screen, and whether it was playing. So a video goes from its cell to the photo screen and back without a second player.
- **A borrower has one player at most.**

`Players` lives as long as the Activity and its rebuilt versions, and whoever needs it gets it through the constructor. It isn't a
global object. The limit is a number in one place, so two players at once are a change of that number.

The visit gives its player back, and the player is released, when:

- the swipe stops on another photo or video,
- the user goes back and the grid doesn't play videos. The video pauses at once, and the player goes after the flight, because releasing
  it takes time on the thread that draws. If the grid plays videos, it takes the player at the start of the flight instead,
- the app goes to the background,
- the video is deleted, or the access to it is taken away.

Turning the phone isn't on the list. The Activity is replaced and the visit isn't, so the video plays on.

**What has to survive is a fact, not the player:** which video, and how far. It is kept in the saved state of the visit.
After the background, or after the end of the process, a new player starts there, paused. That it was playing
is forgotten on purpose. A phone that starts to talk by itself is worse than one more tap.

## Putting the parts together

The core classes have ordinary constructors and don't know how they are created.
Something has to create them in the right order, once, and give each one what it
needs. That is the work of Hilt, a library for dependency injection.

Its instructions are short functions in one folder: how to make the database, the
gallery source, the permission status, the indexer, the repository, the image loader.
**It is the only place where the pure parts and the Android parts are named
together.** Read it, and you know what the app is made of.

The library offers a shorter way, with annotations on the classes themselves. It was
turned down, because the core would then carry marks that only make sense in the app.
A few more lines in one folder keep the core plain.

Hilt also checks the instructions while the app is being built. If something is
missing, the build stops. The alternative is to find out when a user opens the fourth
screen.

## Creating isn't working

Asking for one object can start a small avalanche. A screen needs a view model, which
needs the repository, which needs the indexer, which needs the database. All of them
are created right there, before the first picture is drawn, on the thread that draws.

That is fine as long as creating is cheap. So there is a rule: **a constructor only
stores what it is given.** It opens no file, asks no question and starts no work. The
database object is created early, but its file is opened by the first question. The
indexer is created early, but it starts when somebody reads.

A rule like this breaks silently, one harmless line at a time, and the app starts a
little slower each month. So there is a test for it. It creates every part of the app,
and then checks that no database file exists.

## Work that outlives a screen

A view model's work stops when the view model goes away. For loading a photo that is
right, since nobody is looking any more.

For copying the gallery it would be wrong. The user opens a photo, goes back, opens
another, and the copy would be cut off each time. So the indexer runs in a scope that
belongs to the process. No screen can stop it, because no screen owns it.

That scope is set up so that one failed job doesn't take the others down. With the
ordinary kind, a single failure ends the scope for good. Everything started later is
silently ignored, and you would see a gallery that stopped updating last Tuesday.

**There is a limit to this protection.** It keeps the scope usable, but it doesn't catch
the failure. On Android, a failure that nobody catches ends the app. So a job in this
scope has to deal with the failures it can expect. For the indexer that means a gallery
that can't be read, and it is dealt with where the reading happens. It also means a list
that can't be stored, because the phone is full, and the indexer catches that itself.

## Five seconds of patience

A view model watches the database only while its screen is watching the view model.
There is no reason to do work for nobody.

But when the phone is turned, the screen goes away for a moment and comes back.
Stopping and starting again would make it flash "loading". So the view model waits
five seconds before it stops. **Turning the phone takes less than that. Leaving the app
takes longer.** One number tells the two apart.

## How it was checked

- The real set of parts is put together on a simulated Android: the real gallery and
  permission parts are in it, there is one repository and one image loader, and no
  database file is opened.
- One failed job leaves the shared scope usable. The test was checked to fail with the
  ordinary kind of scope. It catches the failure itself, which the app doesn't.
- An open photo survives a rebuilt Activity, with the same view model.
- Each photo of a visit gets one view model, and the one before it has stopped working by then.
  After going back, none is left.
- The player, with a stand-in for it: made for a video and not for a photo, released in each case above, one at a
  time, still playing after a rebuild, and paused at the same place after the background. On the way from the grid and back it stays the same player.
- The owner of the players, with limits of one and two: who gets a player, who loses one, and what goes on playing.
- The bars of the time line were measured once, in the real app on a simulated Android. Every view
  model reported its birth and its end during that visit.
- The view models are created by hand in their tests, in one line, without Hilt.
- **Not checked:** how long the app takes to start on a real phone.

## Where it lives

| Piece | File |
|---|---|
| All the instructions | `app/.../di/` |
| The shared scope | `app/.../di/CoroutinesModule.kt` |
| One store for each item on the stack | `app/.../App.kt` |
| One name for all photos, one store for each | `app/.../gallery/GalleryEntries.kt`, `app/.../viewer/ViewerScreen.kt` |
| Handing over the route | `app/.../viewer/ViewerScreen.kt`, `app/.../viewer/ViewerViewModel.kt` |
| The owner of the players | `app/.../playback/Players.kt`, `app/.../di/PlayersModule.kt` |
| What the visit remembers of a video | `app/.../viewer/PlaybackViewModel.kt` |
| When a page gets the player | `app/.../viewer/ShowingOf.kt` |
| A video with its player, its last frame, and whether it goes on after a flight | `app/.../playback/Playback.kt` |
| How a player is made | `app/.../di/PlayerModule.kt` |
| The window | `app/.../MainActivity.kt` |
| The test of the whole set | `app/.../di/AppGraphTest.kt` |
| The test of the scope | `app/.../di/CoroutinesModuleTest.kt` |
