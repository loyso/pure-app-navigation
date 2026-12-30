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

The source watches the gallery. Whenever anything changes there, it reads the
**complete** list and passes it on. It doesn't try to find out what changed.

That sounds wasteful, and a list of changes would be smaller. But the gallery
only says "something is different". Working out what is different means keeping
the old list, comparing, and getting every case right: added, edited, deleted,
and all three at once. **A complete list has no cases.** It is simply how things
are now.

Many changes can come in a burst, for example when fifty pictures are downloaded.
While one read is running, new signals collapse into a single one. Fifty signals
lead to a few reads, not fifty.

The source can also be told to look again. That exists because on newer versions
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

The indexer takes each complete list and writes it into the table. It does this
for as long as the app's process lives, whichever screen is open.

Before the first copy, **it waits until the app may see at least some photos.**
This matters more than it seems. Without permission, a current Android answers with an
empty list, not with an error. The indexer would believe it and empty the table.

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

So each copy gets a number, one higher than the last. Every photo in the new
list is written with the new number. Then one short command finishes the job:
delete everything with a lower number. **The command is the same size for ten
photos and for a hundred thousand.**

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

Any other error still passes through.

## Where the work runs

The indexer and the source don't choose their own threads. They are given one for
slow work, and the indexer is given an owner that lives as long as the process.
Tests give them a fake clock instead, so a test about waiting takes no time.

## How it was checked

- The database, with real SQLite in memory: order, one photo, deleted photos,
  5,000 rows, and nobody seeing half a list.
- The indexer: nothing without access, partial access, added, edited and deleted
  photos, starting twice.
- A list that is too big for a tiny database: storing it fails, the old list stays, and the
  next one that fits is stored.
- The indexer and a full database: the failure is remembered, the next list is stored, and
  an error that isn't the database's still passes through.
- The repository: a photo reached without any grid, and each of the three answers,
  in order.
- The source, against a stand-in gallery: every change is noticed, a failed read is
  followed by a good one, and it stops watching when nobody listens.
- In the real app on a simulated Android: a refused read keeps the stored photo on the
  screen, and the next change is shown. With nothing stored, the grid says that it
  couldn't read the gallery, and trying again brings the photo. The same holds for a first
  start with a database that can neither be read nor written.
- **Not checked yet:** a real phone with full storage.
- On an emulator: one real photo goes from Android's gallery to the grid.
- **Not checked yet:** a gallery with thousands of photos on a real phone. The
  copy should take longer there, and nobody has measured how long.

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
| What a database error looks like on Android | `app/.../di/RepositoryModule.kt` |
| Found, waiting, missing | `core/data/.../PhotoLookup.kt` |
| All photos, and the access they were read with | `core/data/.../StoredPhotos.kt` |
