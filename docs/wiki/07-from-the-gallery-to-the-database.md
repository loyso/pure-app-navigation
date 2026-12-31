# 7. From the gallery to the database

**The idea:** the gallery writes the database, and the database feeds the
screens. **The copying starts because somebody reads.** No screen has to
remember to start it.

```
gallery ──► source ──► indexer ──► database ──► repository ──► screens
            (reads)    (copies)                 (hands out)
```

Each part in this row does one thing and knows only its neighbour. This chapter
walks along it, and stops where a simpler design would have failed.

## Why copy at all

The photos are already on the phone, with a database of their own. Copying the
list looks like extra work. It pays off in three ways:

- **It is there at once.** After a restart, a photo's facts come from the app's own
  table, before the gallery has been asked anything.
- **It announces changes.** The screens watch the table. When a row changes, the
  grid and the photo screen both get the new value, without asking.
- **It makes room for other sources.** If photos ever come from a server too, the
  server writes the same table and no screen changes.

The cost is that the copy can be out of date. The rest of the design is about
keeping that time short.

## The source: always the whole list

The source does two things: it says that something in the gallery has changed, and it reads the
**complete** list when asked. It doesn't try to find out what changed.

That sounds wasteful, and a list of changes would be smaller. But the gallery
only says "something is different". Working out what is different means keeping
the old list, comparing, and getting every case right: added, edited, deleted,
and all three at once. **A complete list has no cases.** It is simply how things
are now.

Android keeps photos and videos in two lists, so one read asks twice. If one of the two fails, the whole read has
failed. Half a list would look like deleted files.

Many changes can come in a burst, for example when fifty pictures are downloaded.
While one read is running, new signals collapse into a single one. Fifty signals
lead to a few reads, not fifty.

The app also reads without a signal, for example on every return to the grid. On newer versions
of Android, the user can change which photos the app may see, and the gallery may
not announce it.

## When the gallery can't be read

A read can fail. The access may be gone at that moment, the gallery's own database may
report an error, or the program behind the gallery may have just died, and then there is
no answer at all.

The first version handled none of these. An error went straight through and would have
ended the app. No answer was worse: the code treated it as an empty list, so the app
deleted all its photos and said there were none. **"I couldn't read" and "there is
nothing" are different answers, and mixing them up destroys data.**

Now the source gives one of two answers: the complete list, or "failed". A failed read
leaves the table alone, so stored photos stay on the screen. The next change in the
gallery brings a new read, and so does returning to the grid.

For a short time the source said nothing at all when a read failed. That kept the photos
safe, but it left the grid with nothing to say when no photo was stored yet. **A failure
that nobody reports can't be explained to the user.** Now the indexer remembers that the
last read failed, and the grid can offer to try again.

Only these three failures are caught. A mistake in the app's own question to the gallery
still fails loudly, because hiding it would help nobody.

## The indexer: wait, then copy

The indexer reads the complete list after each signal and writes it into the table. It does this
for as long as the app's process lives, whichever screen is open.

Only one read runs at a time, so an older list can't replace a newer one. A save uses this, too: it asks for a read
and waits until that list is stored.

Before the first copy, **it waits until the app may see at least some photos.**
This matters more than it seems. Without permission, a current Android answers with an
empty list, not with an error. The indexer would believe it and empty the table. So without access it never reads.

It can be started many times, and it runs once. The grid asks for it, the photo
screen asks for it, and whoever comes second gets the one that is already
running.

## Replacing a thousand rows at once

The new list has to replace the old one completely, and nobody may ever see a
mixture. Both are harder than they look.

**Removing what is gone.** The obvious command is "delete every photo that isn't
in this list", with the list in the command. A database limits how many values
one command may carry, and a gallery with thousands of photos goes past it. It
works on the developer's phone and fails for the people with the most pictures.

So the table is compared with the new list first. The app reads the stored rows, writes
those that are new or different, and deletes those that are gone, one command for each
row. No command grows with the gallery.

**Writing only what is different.** Every return to the grid reads the gallery again, and
most of the time nothing has changed. Then nothing is written, and the screens hear
nothing. An earlier version gave each copy a number, wrote the number into every row, and
deleted the rows with an older one. It was correct, and it changed every row each time. So the
database wrote the whole table, told all its readers, and they read it all again to find
the same photos. For 30,000 photos on a computer, that took about 450
milliseconds, and the comparison takes about a tenth of it. **A write that changes nothing is not
free: everyone who watches pays for it.**

**Never showing a mixture.** Writing and deleting happen in one transaction. The
grid sees the old list, and then the new one. Without the transaction there would
be a moment with both, and the grid would flicker. The test for this was checked
to fail when the transaction is taken away.

## The repository: the only door

Screens get photos from one class, `MediaRepository`, and from nowhere else. It
offers two things: all photos, or one photo by its id.

**Both start the indexer as soon as someone listens.** This is the most useful
decision in the chapter. The usual place to start such work is the first screen,
and it works until someone arrives another way. Here a link can open a photo
directly, and the grid has never been drawn. If the grid started the copying,
nothing would ever be copied.

Indexing is a consequence of reading. Whoever reads, starts it, so there is no
list of places to remember.

## A photo and its edits are one photo

An edit is a file of its own. The original stays as it is, and the edited copy lies next to it. Without help, the
grid would fill up with near twins. So the repository hands out a photo and its edits as **one photo with several
versions**. People see the newest version, or an older one after an undo
([chapter 16](16-an-edit-waits-in-the-database.md)). The grid puts the number of versions on the cell, the undone ones
included.

**The file names say what belongs together.** `IMG_1_edit1.jpg` is the first edit of `IMG_1.jpg` in the same folder,
and `IMG_1_edit2.jpg` is the second. We turned down a table that remembers the pairs. After a new installation the
table would be empty, and the files would still be there. We also turned down an id inside the files: many cameras
don't write one, and the app doesn't touch the original.

The rule, in full:

- An edit belongs to the **one** photo that has the first part of its name, whatever its file type is.
- A video is never an edit, and never has edits.
- If two photos fit, for example a JPEG and a raw file from the same shot, the app doesn't guess. The edit stays an
  ordinary photo.
- If the original is gone, its edits are ordinary photos, too.
- Android lets an app write pictures only into `DCIM` and `Pictures`. For a photo in `Download`, the edits belong into
  `Pictures/Download`, and the rule looks there.

**The stack has the id of the original.** A new edit changes the picture and the shape, and never the id. So an open
photo stays open and shows the new version, the back stack doesn't change, and the photo flies back to the same cell.
The stack also has the date of the original, or an edit could jump to the top of the grid. The thumbnail in memory is
stored under the address of the picture and not under the id, because the new version needs a new one.

The names are compared once, when the gallery has been read, in plain Kotlin. The table keeps every file as a row of
its own, with the id of its original and the number of the edit.

**The database puts the stacks together.** `stack` is a view, a query with a name that reads like a table. It has one
row for each cell of the grid: the id and the date of the original, the picture of the version to show, and the number of
versions. An undo changes what the view gives, so all screens hear of it.

An earlier version read all files and built the stacks in Kotlin, every time a screen asked. For one open photo, it
searched the whole table for names that begin the same. Now that is a lookup by id, and it takes as long with a
hundred thousand photos as with a thousand.

Android tells apps the folder of a photo only since Android 10. On older versions there are no stacks.

## "Not there" has two meanings

Ask an empty table for photo 42, and the answer is "no such photo". On a fresh
install that is true and misleading: the photo is in the gallery, and nobody has
looked yet.

So the repository gives one of three answers:

- **Found:** here it is. This comes at once if the photo was stored earlier, even
  before the gallery is read.
- **Waiting:** it isn't in the table, but the gallery hasn't been read since the
  app started, so nobody can say.
- **Missing:** the gallery has been read, and the photo isn't there. The answer also says
  what the app was allowed to see at that time, because a list of picked photos proves
  little about the others.

**Only the indexer knows the difference,** because it knows whether it has finished
a first copy. That is why the rule sits in this layer. A screen could only guess,
perhaps by waiting two seconds, and guesses about time fail on slow phones.

It took two steps to get here. In the first version, "waiting" was silence: the
repository just didn't answer yet. That fixed the wrong message, but a screen
couldn't tell "the table hasn't answered" from "we are waiting for the gallery".
The photo screen needs an answer it can act on: with no access to the gallery,
waiting would never end. **Silence isn't a state. If someone has to act on it, give
it a name.**

When the first copy is finished, the repository asks the table a second time instead of
using the answer it already had. The old answer was "no such photo", and passing it on
would show "gone" for a moment before the photo appears. It does the same whenever the
gallery has been read with a different access than before.

The list of all photos has the same problem: an empty table can mean an empty gallery or
an unread one. So the list also travels with the access it was read with, or with nothing
if there was no read yet.

## When the list can't be stored

The other half of the copying can fail, too. The phone's storage may be full, and then the
database refuses to write.

The table itself is safe. A list that doesn't fit is undone as a whole, so the old photos
are still there. But for a long time nobody caught the error, and on Android an error that
nobody catches ends the app.

A first start with a full phone is worse. The database file can't even be created, so
asking for photos fails before anything has been written. **A database can fail when you
read it, too.** The repository treats such a database as one that holds nothing yet. As
soon as a list has been stored, it asks again.

The indexer remembers which half failed, because the user needs to know: "couldn't read
your gallery" and "couldn't save the list" have different cures.

There was a trap on the way. The database library has an error type of its own, and the
core can name it. On Android, that name only stands for Android's own error, which the core
can't see. Code that catches it would compile, pass the core's tests, and break on a phone.
So the core is handed a small function that says "yes, this is a database error", and the
app module, which knows Android, provides it. **What only the platform knows comes in from
outside, even if it is a single question.**

One small class, `DatabaseErrors`, asks that question for the indexer, the repository, the drafts and the undo.

Any other error still passes through.

## Where the work runs

The indexer and the source don't choose their own threads. They are given one for
slow work, and the indexer is given an owner that lives as long as the process.
Tests give them a fake clock instead, so a test about waiting takes no time.

The repository is given a thread for its own work, too. Turning rows into photos takes longer
with every photo, and a screen would otherwise do it on the thread that draws. The screens
get a finished list.

## How it was checked

- The database, with real SQLite in memory: order, one photo, deleted photos,
  5,000 rows, and nobody seeing half a list. The number of written rows is counted: none for
  the same list again, and only the different ones for a new list.
- The indexer: nothing without access, partial access, added, edited and deleted
  photos, starting twice.
- A list that is too big for a tiny database: storing it fails, the old list stays, and the
  next one that fits is stored.
- The indexer and a full database: the failure is remembered, the next list is stored, and
  an error that isn't the database's still passes through.
- The repository: a photo reached without any grid, and each of the three answers,
  in order. No list is made on the thread of the one who listens.
- The stacks: a missing original, two originals, other folders, and a photo in `Download`. With real SQLite: the order
  of the edits, every step of an undo, and a deleted version. In the whole app, an open photo gets an edit, shows it, and stays one page and one cell.
- The source, against a stand-in gallery: every change is noticed, a failed read is
  followed by a good one, and it stops watching when nobody listens.
- In the real app on a simulated Android: a refused read keeps the stored photo on the
  screen, and the next change is shown. With nothing stored, the grid says that it
  couldn't read the gallery, and trying again brings the photo. The same holds for a first
  start with a database that can neither be read nor written.
- **Not checked yet:** a real phone with full storage.
- Videos, against the same gallery: both lists are read, and one that fails fails the read.
- On an emulator: one real photo goes from Android's gallery to the grid.
- **Not checked yet:** a gallery with thousands of photos on a real phone. The
  comparison has been timed with 100,000 made-up rows, but only on a computer.

## Where it lives

| Piece | File |
|---|---|
| What the core needs from a gallery | `core/data/.../MediaSource.kt` |
| The real gallery | `app/.../media/MediaStoreSource.kt` |
| The copying | `core/data/.../MediaIndexer.kt` |
| The table and the replacement | `core/db/.../MediaDao.kt` |
| The only door | `core/data/.../MediaRepository.kt` |
| Complete or failed | `core/data/.../GalleryRead.kt` |
| Which half of the copying failed | `core/data/.../IndexFailure.kt` |
| The status that the screens share | `core/data/.../Gallery.kt` |
| What happens after a database error | `core/data/.../DatabaseErrors.kt` |
| What a database error looks like on Android | `app/.../di/RepositoryModule.kt` |
| Which photo is an edit of which | `core/data/.../EditStack.kt`, `core/model/.../PhotoName.kt` |
| One row for one cell | `core/db/.../StackRow.kt` |
| Found, waiting, missing | `core/data/.../PhotoLookup.kt` |
| All photos, and the access they were read with | `core/data/.../StoredPhotos.kt` |
