# 1. One picture of the whole app

**The idea:** the app keeps two kinds of data, where you are and which photos
exist. **Every screen is computed from those two.** Nothing else has to be
remembered, so nothing else can be lost.

The app does very little. It shows the photos on the phone as a grid. Tap one
and it opens full screen; go back and you are in the grid again, in the same
place. A link can open one photo directly. That is all of it.

It is small so that the hard parts can be seen clearly. Android may kill the
app at any moment. The user may take away its access to the photos. A link may
arrive before the first photo was ever read. Most apps handle these as special
cases. Here they mostly take care of themselves, and this chapter shows the
shape that makes it so.

## Two flows that meet on the screen

```
the phone's gallery
      │  copied by the indexer
      ▼
the database ──► repository ──► view model ──► screen      what you see

the back stack ───────────────────────────────► display     where you are
```

**What you see** flows from the database. The app copies the list of photos
from the phone's gallery into its own table. It copies the facts about each
photo, such as its address, size and date, and never the picture itself. From
the table, the facts travel up to the screen.

**Where you are** is the back stack, a list such as `[Grid, Viewer(42)]`. The
last item is the screen you see. The item before it is where back takes you.

The two flows know nothing about each other. The photos don't know which
screen is open, and the back stack holds the number 42 without knowing whether
photo 42 exists. **They meet only when a screen is drawn.** That is why either
one can change without breaking the other.

## Everything moves one way

Information flows toward the screen. What the user does travels the other way,
as a plain function call to whoever owns the data:

- **A tap** calls the navigator, which adds an item to the back stack. The
  display sees a longer list and shows the photo.
- **A new photo** taken with the camera changes the gallery. The indexer
  copies the list again, the database announces the change, and the grid
  draws one more cell.

In both cases nobody tells the screen to update. **"Refresh the screen" is not
an operation in this app.** Change the data, and the screen follows.

The screen never reads the gallery directly, even though that would be shorter.
A gallery query can be slow, and without permission it comes back empty. The
database is on the app's own side: always there, already sorted, and it gives
the grid and the photo screen the same answer.

## What happens when you tap a photo

One tap goes through most of the app:

1. The grid cell calls `openViewer(42)`. It does not know what that does.
2. The navigator adds `Viewer(42)` to the back stack, unless that photo is
   already on top. A double tap opens it once.
3. The display sees a new last item and creates an entry for it, with a view
   model of its own. The view model is given the number 42 at birth.
4. The view model asks the repository for photo 42. The database answers, and
   the state turns from "loading" to "ready".
5. The photo screen draws that state, while the photo flies out of its cell.

Going back is shorter: the last item is removed, its entry and view model go
with it, and the grid is there as you left it.

## What happens when Android kills the app

Android ends background processes to free memory, without asking. Everything in
memory is gone: view models, pictures, running work.

Two things are left. **The back stack was saved, because it is a list of small
values. The photos are in the database, because that is where they always
were.** Small screen details, such as how far the grid was scrolled, are saved
next to the back stack. When the user returns, the app reads both and computes the same screen.
There is no special code to restore a screen, because building it the second
time is the same as building it the first time.

This is the reason for the whole design. A photo, a view model or a half-done
operation can't be saved. A number can.

## The six modules

The code is split so that each part can see only what it needs:

| Module | Holds | Knows about |
|---|---|---|
| `core:model` | the shapes of a photo, its id | nothing |
| `core:nav` | routes, the back stack, links | `core:model` |
| `core:db` | the database | `core:model` |
| `core:data` | the indexer, the repository, access rules | `core:model`, `core:db` |
| `core:testing` | stand-ins for tests | `core:nav`, `core:data` |
| `app` | screens, view models, everything that touches Android | all of them; `core:testing` only in its tests |

`core:nav` and `core:data` don't see each other. The two flows of the picture
above are two separate branches of the module graph, and the compiler keeps
them apart. **They meet in `app`, because that is where screens are drawn.**

None of the core modules can see Android. The next chapter is about that.

## Words this book uses

- **Route:** one place in the app, as a value: `Grid` or `Viewer(42)`.
- **Back stack:** the list of routes from the start to where you are.
- **Entry:** what the display keeps for one route while it is on the stack: a
  view model and saved screen state, such as the scroll position.
- **Viewer:** the name in the code for the full-screen photo screen.
- **Snapshot:** the complete list of photos at one moment.
- **Indexer:** the part that copies snapshots into the database.
- **Access:** what the user lets the app see: no photos, some, or all.

## How it was checked

- **A test on an emulator runs the whole picture.** It puts a photo into a
  real Android gallery, waits for it in the grid, opens it and goes back.
- **Tests on a simulated Android** cover the tap, back, the scroll position, a
  photo opened by a link, and the Activity being rebuilt.
- **Not checked yet: a real kill on a phone.** A script does it, step by step,
  but it has only run against a stand-in for the phone.

## Where it lives

| Piece | File |
|---|---|
| The back stack and the display | `app/.../App.kt` |
| Which screen belongs to which route | `app/.../gallery/GalleryEntries.kt` |
| What a tap does | `core/nav/.../Navigator.kt` |
| Gallery to database | `core/data/.../MediaIndexer.kt` |
| Database to screens | `core/data/.../MediaRepository.kt` |
| How the parts are put together | `app/.../di/` |
| The emulator test | `app/.../PhoneTest.kt` |
| The kill script | `scripts/process_death.sh` |
