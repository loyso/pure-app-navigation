# 16. An edit waits in the database

**The idea:** an unfinished edit is data, like everything else that must survive. **The back stack says that an edit is
going on, and the database says how far it got.**

A button on the photo opens the editor. The user drags a frame over the photo, by its corners, its edges or its
middle. Until now the app only showed things, so a lost process cost nothing. A half-finished crop is the first thing
in this app that a user can lose.

## The other half of a paused function

Chapter 5 compares the back stack with a paused function. The stack holds the line it stopped at, and the id says which
call it was. Its local variables were always photos, and those are in the database anyway.

The editor has a local variable of its own, the frame. It is stored in a table called `edit_draft`, through a class
called `ContinuationStore`:

| Step | When |
|---|---|
| create | the editor opens and there is no draft |
| read | the editor opens and there is one |
| update | the finger leaves the screen |
| delete | the editor is no longer on the back stack |

The route holds only the photo's id. A frame in the route would work for a crop. It would change the back stack with every
drag, and the next kind of edit might not fit into saved state at all.

**Drafts have a table of their own,** because each read of the gallery replaces the table of photos.

## The back stack owns the draft

When should a draft be deleted? A first answer is "on Cancel". Then Back needs the same code, and so does the back
swipe, and so does a link that opens another photo. An app that was removed from recents can't run any code at all.

So nobody deletes a draft on the way out. There is one rule instead: **a draft lives as long as its editor is on the
back stack.** The app watches the list and deletes every draft without an editor in it.

| What happens | The stack | The draft |
|---|---|---|
| Cancel, Back or the back swipe | the editor is taken off | deleted |
| A link to another photo | replaced | deleted |
| Android ends the process | saved, and comes back with the editor | stays |
| The app is removed from recents | starts again with the grid | deleted at that start |

We turned down deleting the draft when the view model ends. That looks right, but Android also ends view models when it
destroys an Activity in the background and means to bring it back.

## What is stored

A draft names the picture it started from and holds an `EditOperation`. Cropping is the only kind so far. The operation is
stored as a line of JSON, so another kind of edit needs no new column.

**The frame is stored in fractions of the photo,** from 0 to 1. It doesn't depend on the size of the screen, so it is
right after a rotation, too. The rules for dragging it are plain Kotlin: which edge a finger takes, where an edge stops, and how
small a frame may get.

If the phone's storage is full, the draft can't be written. The user can go on cropping and only loses the safety.

## Small decisions on the screen

- **The frame can be taken from outside, too.** Each edge listens as far as Material's smallest touch target says.
- **The photo keeps away from the sides,** as far as the phone's back swipe reaches. Otherwise a drag on an edge would
  leave the editor.
- **No button on Android 8 and 9.** An app needs one more permission there to write a picture.
- **No link leads to the editor.** A link can only open a photo.

## How it was checked

- The frame's rules: corners, edges, moving, the photo's borders, and photos that are smaller than the smallest frame.
- The store: the four steps, the stored text, and a full database.
- In the whole app on a simulated Android: a crop comes back after the Activity was saved, destroyed and built again.
  Cancel, Back, a link and a fresh start each delete the draft.
- **Not checked yet:** a real kill during a crop, and a drag beside the back swipe, both on a phone.
- **Missing:** the frame can't be moved with a screen reader. It only says how large the kept part is.

## Where it lives

| Piece | File |
|---|---|
| Reading and writing drafts | `core/data/.../ContinuationStore.kt`, `core/data/.../EditDraft.kt` |
| The table | `core/db/.../EditDraftRow.kt`, `core/db/.../EditDraftDao.kt` |
| The kinds of edits | `core/model/.../EditOperation.kt` |
| The frame and its rules | `core/model/.../CropFrame.kt` |
| Watching the back stack | `app/.../App.kt`, `app/.../MainActivity.kt` |
| The editor | `app/.../editor/` |
| The button | `app/.../viewer/EditButton.kt` |
