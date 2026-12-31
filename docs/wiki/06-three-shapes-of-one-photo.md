# 6. Three shapes of one photo

**The idea:** the same photo has three classes in this app, because three
different things can force it to change. **Each class changes for one reason,
and small functions translate between them.**

At first sight it looks like a mistake. `MediaWire`, `MediaRow` and `MediaData`
have nearly the same fields. Why not write one class and use it everywhere?

Because they belong to three different owners.

| Shape | Whose shape it is | Changes when |
|---|---|---|
| `MediaWire` | the phone's gallery | Android changes its gallery |
| `MediaRow` | the app's database | we change our table |
| `MediaData` | the app's screens | a screen needs something new |

## What goes wrong with one class

Suppose there were one class. It is saved in the database, so every field is a
column. A screen wants a new value that can be worked out from the others, and
the table on every user's phone has to change for it. Android adds a gallery
column, and a class used by every screen changes with it.

**A shared class ties together things that have no reason to move together.**
With three, a change stops at the function between two shapes. That function is
usually the only thing to edit.

## The three, one by one

**`MediaWire` is what the gallery said.** "Wire" is a common name for data as it
arrives from outside. Nothing is corrected here. If the gallery doesn't know a
photo's width, the width is 0.

**`MediaRow` is what we wrote down.** It has the gallery's fields and two more: the id of
the photo it is an edit of, and the number of that edit. Only the database needs them, to put a
photo and its edits into one stack ([chapter 7](07-from-the-gallery-to-the-database.md)), so only the row has them.

Videos have the same three shapes, with one more field: the length. A photo has none, and that is how the app tells them apart.

**`MediaData` is what a screen wants.** It is the smallest of the three. The
rotation, the file type, the name and the folder are not there, because no screen
asks for them. It has something the others don't: the photo's shape, ready to
use, as width divided by height.

A screen can't see a row, because the repository hands out only `MediaData`. The
table can change without a single screen noticing.

## Rotation is fixed once

Hold a phone upright and take a picture. Many cameras store it lying on its side,
with a note: "turn this by 90 degrees". The stored size is 4000 by 3000, while
everyone who looks at it sees 3000 by 4000.

An app that forgets the note gets the shape wrong, and it is easy to forget in
one place out of five. So here it is handled in exactly one, the function that
turns a row into `MediaData`:

```kotlin
val rotated = orientation == 90 || orientation == 270
width = if (rotated) height else width
height = if (rotated) width else height
```

After that, there is no rotation left to forget. **Every screen gets a width and
a height that mean what they say.**

The row keeps the original numbers and the note. That is on purpose: the
database stores what the gallery said, and the interpretation comes on the way
out. If the interpretation is ever wrong, the function can be fixed and the
stored rows are still good.

## When the size is unknown

Some photos come without a size. Dividing by zero would give a nonsense shape,
and the layout would fail in a way that is hard to trace. So an unknown size
counts as a square. A square is a poor guess, but it can always be drawn, and
the grid shows squares anyway.

## The date has a fallback too

The grid shows the newest photos first, by the date they were taken. Pictures
saved from a message or a website often have no such date. For those the app
uses the date they were added to the phone.

There is a trap in it: the gallery counts one of these dates in milliseconds and
the other in seconds. Without the conversion, every saved picture would seem to
come from 1970 and sink to the bottom of the grid. The conversion happens right
where the gallery is read, so the difference never gets further in.

## A table is a promise to the past

The other two classes live only in memory. Change them, and the next version of
the app simply uses the new ones.

The row is different. It is already written on people's phones. A new version of
the app opens a table made by an old one, and if they don't match, the app
crashes on start for exactly the people who already use it.

So the table's layout has a version number, and a description of the layout is kept as a file in the project.
When the row changes, the number goes up and the new description joins the old one. Room compares the two and
can write the migration itself, for example for a new column. It asks for help when it can't know what the old
rows should hold.

**The history starts at version 8.** Version 9 added the length of a video, and Room wrote that migration. The versions before it were never released, so there is no code that reads
them. The app deletes such a database and fills a new one from the gallery. Only versions 1 to 7 are deleted.
A later version without a migration fails on start, and doesn't lose anybody's data in silence.

**This guard has a hole, and it is worth knowing.** The build tool rewrites the
description file whenever the row changes and the version number doesn't. Someone
who changes the row and forgets the number gets a new file and a green build.
What gives it away is the changed file in the review.

## How it was checked

- The two translations: every field, quarter turns, a half turn, an unknown size.
- The shape: normal, unknown width, unknown height.
- The gallery side, against a stand-in gallery: every column, a missing date with
  its conversion, a missing size.
- A database of each version from 1 to 7 starts empty and works, one of version 8 keeps its rows and its undo, and a newer one is refused.
- **Not checked yet:** a photo from a real camera with a rotation note, on a real
  phone.

## Where it lives

| Piece | File |
|---|---|
| The gallery's shape | `core/model/.../MediaWire.kt` |
| The table's shape | `core/db/.../MediaRow.kt` |
| The screens' shape | `core/model/.../MediaData.kt` |
| The two translations, with rotation | `core/db/.../Mappers.kt` |
| Dates and sizes from the gallery | `app/.../media/MediaStoreSource.kt` |
| The layout of each version | `core/db/schemas/` |
| The test with older databases | `core/db/.../OlderVersionsTest.kt` |
