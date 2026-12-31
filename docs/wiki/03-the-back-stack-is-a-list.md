# 3. The back stack is a list

**The idea:** navigation is a list and a few functions that change it. Opening
a photo adds an item. Going back removes one. **The display only shows the last
item**, and it doesn't care how the item got there.

## What a navigation framework usually hides

In many apps, the framework owns the answer to "where is the user?". You send it
commands: go there, go back, clear everything up to here. The list of open
screens exists somewhere inside, and you learn about it through callbacks.

That makes simple questions hard. What is under this screen? What happens if
two commands arrive at once? To test it, you have to start the framework and
watch what it does.

Here the app owns the list, and the list is ordinary data:

```
[Grid]                      the app has just started
[Grid, Viewer(42)]          a photo is open
[Grid]                      back
```

**A test for navigation is a test of a list.** It says what the list was, calls
a function, and compares the result. No screen is involved.

## A route is an address

Each item is a route, and there are four kinds:

```kotlin
sealed interface Route : NavKey {
    data object Grid : Route
    data object About : Route
    data class Viewer(val mediaId: MediaId) : Route
    data class Editor(val mediaId: MediaId) : Route
}
```

A route holds **ids only**. It never holds the photo, its title or its size.
Think of a postal address: it tells you where the house is, and it stays right
when the house is painted.

There are two reasons to be strict here. The list is saved when Android ends
the app, so everything in it must be small and possible to write down. And a
copy of a photo inside a route would grow old: the photo could be edited or
deleted while the route still held yesterday's version. **An id is never out of
date. At worst, there is nothing behind it,** and the photo screen has an
answer for that.

Routes are compared by their contents. Two `Viewer(42)` values are the same
route, which is what makes the next rule a single comparison.

## A number that can't be mixed up

The id is not a plain number. It is a `MediaId`, a wrapper around one:

```kotlin
value class MediaId(val value: Long)
```

A photo has several numbers: its id, its width, the time it was taken. A
function that takes a plain number accepts any of them, and the mistake shows
up much later. With `MediaId`, the mistake doesn't compile. In most places the
wrapper disappears in the finished program, so the safety costs almost nothing.

## One writer

Only one class changes the list, and it is short:

- **`openViewer(id)`** adds a photo, unless that photo is already on top.
- **`back()`** removes the last item, and refuses when only one is left.
- **`openDeepLink(url)`** replaces the whole list, or does nothing if it can't
  read the link.
- **`showPhoto(id)`** swaps the photo on top for another one. It is
  called when a swipe has come to rest. On the grid it does nothing.
- **`openEditor(id)`** puts the editor on top of that photo, and **`leaveEditor()`** takes it off again. A second
  quick tap on Cancel does nothing, so it can't close the photo as well.
- **`openAbout()`** puts the About page on top of the grid, once.

The first rule handles a double tap. Two quick taps on one cell call the
function twice, the second call finds the photo already on top, and the user
needs one press of back instead of two. **The rule lives where the list is
changed, so no button has to protect itself.**

The second rule means the list is never empty. There is always a screen to
show. When only the grid is left, back isn't the app's business any more:
Android takes it and closes the app.

The fourth function swaps and doesn't add, for the sake of going back. If every
swipe added a photo, someone who looked at thirty photos would have to press back
thirty times. **A swipe changes where you are. It isn't a step deeper.**

Here are the first four, one after another. Read it from left to right:

![The back stack after each of six moments, drawn as a pile whose top is the screen you see](pictures/back-stack.svg)

*From frame to frame: a tap puts photo 42 on top of the grid. A swipe swaps it for photo 43, and a link swaps the
whole list, so the pile is still two high. One press of Back leaves the grid. The next one changes nothing in the
list, and Android closes the app.*

**Looking at photos never makes the pile higher.** However many someone looks at, the grid is one step away. Only the
editor is a third floor.

Screens don't get this class. The grid is given one function, "open this photo",
and that is all it can do. It can't go back, clear the list or look at what is
under it. The photo screen is given "show this photo instead" and "edit this photo", and nothing more. **A screen that can't
reach the back stack can't come to depend on it.**

## A place that isn't a photo

The About page has no id and no photo flies to it. **It needed one route and one function here,** one registration in the
app, and one line in the reader of links. The display, the saved state and Back took it as it was. That is a small test of
the design: a new kind of place didn't change the idea of a place.

## The bridge to the real thing

The list on the screen belongs to Navigation 3, a library that takes a list you
own and shows its last item. Its list is a special one: Compose watches it, and
redraws when it changes.

The navigator doesn't know that. It talks to a small interface, `RouteStack`,
with four operations: push, pop, replace the top and replace all. In the app, an adapter passes
them on to Navigation 3's list. In tests, a plain list stands in.

One of the four needs care. Replacing the list takes two steps, clear it and
fill it again. In between, the list is empty, and an empty list has no screen to
show. The adapter does both steps inside one Compose snapshot, which works like
a database transaction: **everyone else sees the old list or the new one, never
the middle.**

## A version that was turned down

There is a more purely functional way to do this. The list never changes, and
each action is a function from the old list to a new one. It is elegant.

Navigation 3, though, is built around one list that changes in place and that
Compose watches. A functional core would compute a new list, and then someone
would have to copy it into the real one. That is a second copy of the same
truth, and a step that can be forgotten. **The app keeps one list and one
writer.** The rules are still tested as plain functions, because the fake is as
simple as a list.

## How it was checked

- The navigator's rules: add, double tap, a second photo, back,
  back at the bottom, a good link, a test link, a bad link, and swapping the photo on
  top, for itself, and on the grid. The editor opens only on its photo, and leaving it twice
  stays on the photo. About opens only on the grid, and only once.
- The adapter runs against Navigation 3's real list, and one test counts the
  changes others can see during a replace. There is exactly one.
- In the real app on a simulated Android: tap, back to the grid, and back from
  the grid leaving the app.

## Where it lives

| Piece | File |
|---|---|
| The four places | `core/nav/.../Route.kt` |
| The id | `core/model/.../MediaId.kt` |
| The one writer | `core/nav/.../Navigator.kt` |
| The four operations | `core/nav/.../RouteStack.kt` |
| The bridge | `core/nav/.../NavBackStackAdapter.kt` |
| The plain list for tests | `core/testing/.../FakeRouteStack.kt` |
| Where the list is created and shown | `app/.../App.kt` |
| What each screen is given | `app/.../gallery/GalleryEntries.kt`, `app/.../about/AboutEntry.kt` |
