# 4. A link is a whole place

**The idea:** a link doesn't open a screen. **It names a complete back stack.**
A link to photo 42 means "the grid, with photo 42 on top", so back works as if
you had tapped your way there.

Someone sends you a link to a photo. You open it, look at it and press back.
Where should you land? If the app opened only the photo, there is nothing under
it, and back throws you out. You never see the rest of the app.

The usual fix is a special case: when a photo was opened from a link, make back
go to the grid. Now the photo screen has to know how it was opened.

Here the back stack is a list, so the link can simply describe the whole list:

```
https://pureapp.example/photo/42   →   [Grid, Viewer(42)]
https://pureapp.example/about      →   [Grid, About]
https://pureapp.example            →   [Grid]
anything else                      →   nothing
```

The photo screen is the same screen, and back is the same back. **There is no
"opened from a link" state anywhere in the app.**

## Reading a link is a plain function

`parseRoute` takes text and returns a list of routes, or nothing. It uses Java's
own address parser rather than Android's, so it lives in the pure core and its
tests are a table of texts and answers.

**It is strict.** The word `photo` followed by a number is a photo, and `about` alone is the About page. A name
instead of a number, a missing number, an extra part at the end, another site
or a plain `http` address are all "nothing". A link comes from outside, and
anyone can write one. The app acts only on links it fully understands.

The function doesn't check whether photo 42 exists. That question belongs to
the photos, not to navigation. The photo screen asks it, and shows a message if
the photo is gone.

## Two doors into the app

A link can arrive at two moments, and Android delivers them differently.

**Before the app starts.** Android starts the app and hands it the link. The app
reads it before drawing anything and begins with that list. The photo is there
from the first frame. The grid never flashes by first.

**While the app is running.** Android hands the link to the screen that is
already open. This has to be asked for: the Activity is marked `singleTask`,
which means "one copy only". Otherwise a second copy of the app could open on
top of the first.

A running link **replaces** the list. If photo 1 is open and a link to photo 3
arrives, the result is the grid and photo 3. Back goes to the grid, not to photo
1. Adding on top would have been easier, but then the same link would lead to a
different place depending on what was open before. **A place shouldn't depend on
the road that led there.** A link the app can't read changes nothing.

## Once means once

A running link must be applied exactly one time, and there are two ways to get
that wrong.

**The state holder.** Android delivers the link to the Activity, and the back
stack lives in the interface, so the link has to be carried across. The obvious
carrier is a value that holds the latest link. But such a value gives its
content to everyone who starts watching, and the interface may start watching
again. The user goes back to the grid, something restarts, and the old link
opens again.

So the link travels through a channel. A channel is a queue: each item is taken
out by one receiver and is then gone. **State is for what is true. A queue is
for what happened.**

**The rebuilt Activity.** When the phone is turned, Android rebuilds the Activity
and hands it the same starting link again. If the app obeyed, turning the phone
would throw you back to a photo you had already left.

This needed no code. The saved back stack wins, because the starting list is
used only when there is nothing to restore. The rule comes with the way the
list is created, and a test makes sure it stays true.

## The link that says "gone" too early

There was one real bug here, and it had nothing to do with links.

On a fresh install the app's database is empty. A link opens photo 42, the
screen asks the database, and the database answers at once: no such photo. The
screen said the photo was no longer in the gallery, a moment before it arrived.

**An empty table can't tell "not read yet" from "deleted".** The link only made
it visible, because it was the first way to reach a photo before the grid had
loaded. The fix is in the data part of the app: a missing photo counts as gone
only after the gallery has been read once. If the app has no access to the
gallery yet, the photo screen asks for it there.

## Two kinds of address

The app knows two forms:

- **`https://pureapp.example/photo/42`** is what a real product would use. It
  works as a web page when the app isn't installed. Android lets an app open
  such links directly only when the site confirms the app, and this example
  site can't. On a phone, this link will usually open the browser.
- **`pureapp-test://photo/42`** or `pureapp-test://about` goes straight to the app, and is there for
  testing. Any app may claim such an address, so **it works only in debug
  builds.** The released app doesn't know it.

Keeping the second form out takes two locks. The debug build has a small
manifest of its own, and only that one tells Android about the test address. So
nothing sends such a link to a released app.

But a program can also name the app directly and hand it any text at all. So the
reader has to refuse as well. It lives in the core, and the core doesn't know what
a debug build is. **It is told:** `parseRoute` takes a yes or no, "are test links
allowed?", and the answer is no unless someone says otherwise. The Activity is the
only place that knows the kind of build, and it passes the answer in. A released
app that is handed a test link opens the grid, or stays where it is.

## How it was checked

- The reader: good links, the bare site, the test form when it is allowed and
  when it isn't, the About page, and eleven kinds of bad link.
- In the real app on a simulated Android, ten tests of links that work or
  fail, before the start and while running. They cover back from a link, a link
  over an open photo, an Activity rebuilt after each kind of link, and
  unreadable links. One more covers a link before gallery access.
- With the line that forwards a running link removed, the tests that expect such
  a link to do something fail.
- Both apps were built and their manifests read: the debug one lists the test
  address, the release one doesn't.
- **Not checked yet:** a link tapped in another app on a real phone.

## Where it lives

| Piece | File |
|---|---|
| Text to routes | `core/nav/.../ParseRoute.kt` |
| Replacing the list | `core/nav/.../Navigator.kt` |
| The two doors | `app/.../MainActivity.kt` |
| Starting list and running links | `app/.../App.kt` |
| Which addresses Android sends here | `app/src/main/AndroidManifest.xml` |
| The test address, in debug builds | `app/src/debug/AndroidManifest.xml` |
| "Not read yet" and "gone" | `core/data/.../PhotoLookup.kt`, `core/data/.../MediaRepository.kt` |
| The link tests | `app/.../DeepLinkTest.kt` |
