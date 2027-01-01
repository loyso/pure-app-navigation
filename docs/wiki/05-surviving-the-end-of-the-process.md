# 5. Surviving the end of the process

**The idea:** don't try to keep the app alive. Keep a short description of it.
**What can be written down survives, and everything else is computed again.**

You open a photo, switch to another app to answer a message, and come back
twenty minutes later. The photo is there. It looks as if the app had been
waiting. It may well have been killed in the meantime.

## Android ends apps without asking

When memory runs low, Android ends apps in the background. There is no question
and no warning, and no last chance to save. The process stops, and every object
in it is gone.

The user never learns this. In the list of recent apps, the app still looks
open. **The user expects to continue, and the app has to start from nothing.**

It helps to see how different three everyday events are:

| Event | What is lost | What is left |
|---|---|---|
| The phone is turned | the Activity and what is drawn | view models, the saved list, the database |
| Android ends the process | everything in memory | the saved list, the database |
| The user closes the app for good | everything in memory and the saved list | the database |

Most bugs hide in the second row, because it is rare on a developer's desk. Many
apps come back on the first screen, or on a screen with nothing in it.

## Why a coroutine can't be the memory

Kotlin lets a function pause and continue later. It is tempting to write a flow
through the app as one long function: show the grid, wait for a tap, show the
photo, wait for back. The language remembers where you are.

It remembers in ordinary memory. **A paused function dies with the process,** and
there is no way to save it and load it again.

So the app writes down by hand what a paused function would have remembered:

| A paused function has | This app has |
|---|---|
| the line it stopped at | the route on top of the stack |
| which call this is | the id inside the route |
| its local variables | rows in the database |

An unfinished edit adds a local variable that isn't a photo. [Chapter 16](16-an-edit-waits-in-the-database.md) tells
where it goes.

These are plain values. They can be written to storage and read back by a
process that has never seen them before.

## Nothing is resumed

When the user returns, these steps run:

1. Android starts a new process and hands back what was saved.
2. The back stack is read from it: `[Grid, Viewer(42)]`.
3. The display shows the last item and creates a new view model for photo 42.
4. The view model asks the database. The row is there from last time, so it
   answers at once, without waiting for the gallery.
5. The photo screen is drawn. The grid is under it, ready for back.

Steps 3 to 5 are the same as after an ordinary tap. **There is no restore code,
because restoring is just opening.** A path that runs every day is a path that
works. A special path that runs only after a kill would be the least tested
code in the app.

This gives a simple test for what may go into a route: **throw away every object
and keep only the route. Can you get the same screen back?** With a photo's id,
yes. With the photo itself, there is nothing left to put in.

## The app treats its state like a database

Databases have had to survive sudden death for decades, and their rules fit
here:

- **All or nothing.** A new list of photos replaces the old one in a single
  transaction. A link replaces the back stack in a single step. A kill in the
  middle leaves the old state, not half of the new one.
- **Only finished work is visible.** Screens read the database, so they never see
  a list that is still being written.
- **Each on its own.** Every open screen has its own view model and its own saved
  details. One can't spoil another.
- **It lasts.** The back stack is saved by Android, the photos are on the
  phone's storage.

## Small things that also come back

Some details belong to one screen and are too small for a route. The grid's
scroll position is one. Compose can save such values, and it saves this one with
the app's own state.

That is what makes going back feel right. While a photo is open, the grid isn't
drawn at all. On the way back it is built again and starts where it was.

The position used to be kept by the grid itself. It moved up to the app, because
the photo screen has a say in it as well: when a link leads to a photo far down the
gallery, the hidden grid moves to its cell, so that going back finds it.

This was already working before anyone wrote code for it. What was added is a
test that scrolls far down, opens a photo, goes back, and checks that the same
photos are on the screen. When the position was deliberately made forgettable,
the test failed. **A feature you get for free still needs a test, because it can
be lost for free too.**

## What Android saves, and when

The saved list isn't a file the app writes. Android asks for it when the app
goes to the background, and it has to be small: the space is shared and limited
to about one megabyte. A list of ids takes a few dozen bytes. A list of photos
would have broken it.

It is also only kept while the app is in the recent list. Someone who closes the
app there gets a fresh start on the grid. The photos are still in the database,
so the grid can be shown before the gallery is read again.

## The check that needs a real phone

Tests on a computer can rebuild an Activity, and that catches many mistakes. But
it happens inside one living process, so an object that wrongly stayed in memory
would still be there, and the test would pass.

**Only a real kill proves the claim.** A script does it on a connected phone:

1. Open a photo by its link, and swipe to the one beside it.
2. Send the app to the background and have Android end it, the way it would when
   memory is low.
3. Start the app again, and check that it is a new process.
4. Check that the photo from the swipe is on the screen, and not the one from the link.
5. Press back, and check that the grid is under it.

It prints `OK`, or the step that failed.

## How it was checked

- Routes are written to text and read back, and come out equal.
- In the real app on a simulated Android, an open photo survives a rebuilt
  Activity, and the grid keeps its place after a visit to a photo.
- The script was run against a program that plays the part of a phone. It passes
  when the photo comes back. It stops with the right message when the list is
  lost, when the wrong photo comes back, and when the process survives the kill.
- **Not checked yet: the script on a real phone.** Until it has run, the central
  promise of this chapter is well supported but not proved.

## Where it lives

| Piece | File |
|---|---|
| What is saved | `core/nav/.../Route.kt` |
| The saved list and each screen's own details | `app/.../App.kt` |
| How far a video has played | `app/.../viewer/PlaybackViewModel.kt` |
| Rows that outlive the process | `core/db/.../MediaRow.kt` |
| A stored photo is answered at once | `core/data/.../MediaRepository.kt` |
| Writing and reading routes | `core/nav/.../RouteSerializationTest.kt` |
| Rebuilding and scrolling | `app/.../AppTest.kt` |
| The real kill | `scripts/process_death.sh` |
