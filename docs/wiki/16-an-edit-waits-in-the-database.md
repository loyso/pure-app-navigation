# 16. An edit waits in the database

**The idea:** an unfinished edit is data, like everything else that must survive. **The back stack says that an edit is
going on, and the database says how far it got.**

A button on the photo opens the editor. The user drags a frame over the photo, by its corners, its edges or its
middle, or turns the photo with a button. Until now the app only showed things, so a lost process cost nothing. A half-finished crop is the first thing
in this app that a user can lose.

## The other half of a paused function

Chapter 5 compares the back stack with a paused function. The stack holds the line it stopped at, and the id says which
call it was. Its local variables were always photos, and those are in the database anyway.

The editor has a local variable of its own, the frame or the turn. It is stored in a table called `edit_draft`, through a class
called `ContinuationStore`:

| Step | When |
|---|---|
| create | the editor opens and there is no draft |
| read | the editor opens and there is one |
| update | the finger leaves the screen, or the photo is turned |
| delete | the editor is no longer on the back stack |

The route holds only the photo's id. A frame in the route would work for a crop. It would change the back stack with every
drag, and the next kind of edit might not fit into saved state at all.

**Drafts have a table of their own,** because a row of photos belongs to the gallery. Each read may change or delete it, and a draft belongs to the user.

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

A draft names the picture it started from and holds one `EditOperation`: a crop, or a rotation by quarter turns. The
operation is stored as a line of JSON, so another kind of edit needs no new column.

**A draft holds one operation, because a version is one operation.** The Rotate button is off once a crop has begun, or a
tap would throw the crop away. A turned photo has no frame. To do both, the user saves one and then starts the other, and undo
takes them back one by one. The fourth turn brings the photo back upright, and nothing is left to save.

**The frame is stored in fractions of the photo,** from 0 to 1. It doesn't depend on the size of the screen, so it is
right after a rotation, too. The rules for dragging it are plain Kotlin: which edge a finger takes, where an edge stops, and how
small a frame may get.

If the phone's storage is full, the draft can't be written. The user can go on cropping and only loses the safety.

## A save that can stop anywhere

Save writes the kept part as a new picture beside the original. Chapter 7 explains the name and why the grid shows both
as one photo. The hard part is the end of the process in the middle. The picture is a file and the draft is a row, and no
transaction covers both.

So the app saves in steps that can each be checked later, as a database does with its log:

1. Create the copy as **pending**. Android hides a pending picture from every other app.
2. Write its address into the draft.
3. Write the picture.
4. Publish it: it is no longer pending. **This single step decides whether the photo is saved.**
5. Leave the editor. The draft goes with it, by the rule above.

When the editor opens and finds a draft with an address in it, it asks Android about that copy:

| The process ended | The copy is | The editor |
|---|---|---|
| before step 4 | pending | deletes it, and shows the same frame again |
| after step 4 | published | leaves, because the photo is saved |

There is never half a picture and never a second one. Between steps 1 and 2 nobody knows the address, so a hidden
picture can stay behind. Android deletes pending pictures after a week.

Cancel works during a save, too. It takes the editor off the back stack, so the draft goes, and a pending copy goes with it.

After publishing, the editor waits until the new picture is in the app's table. Without that, the photo would come
back uncropped and change a moment later.

## Undo and redo

Every version of an edited photo is still a file. So **undo deletes nothing. It only shows the version below,** and
redo shows the one above. The buttons appear when a photo has more than one version.

The app stores which version is shown in a table called `shown_version`. It has a row only for a photo with something
undone. Without a row, the newest version is shown. The row is the app's own memory: other galleries show every file, and
after a new installation the newest version is back.

A new edit after an undo replaces the undone versions, as in any editor. Their files are deleted, but **only after the
new copy is published**. These steps belong to the end of a save. If the process ends between them, the editor finds a
published copy at the next start and does them again.

| Undone version | After a new edit |
|---|---|
| written by this installation of the app | deleted |
| written before the app was installed again | Android asks the user |

Android remembers which installation wrote a file. After a new installation the app is a stranger to its own edits, and
Android refuses to delete them. Then the app shows Android's own dialog for exactly these files, once the new copy is
safe. Android 10 asks for each file, and later versions ask once for all.

**A no costs nothing.** The old edits stay below the new one, which is still the version shown. They count on the cell, and
undo steps through them. If the process ends while the dialog is open, the answer still counts when it arrives.
The editor remembers that the dialog is open, so it waits for that answer and doesn't show a second dialog.

We turned down the permission to manage all media. It needs no dialogs, but it covers the whole gallery, and the user has to
find it in the settings.

The original isn't an edit, so it is never deleted.

## What the copy is made of

- **A second crop starts from the version on the screen.** Each version is the one it started from plus one operation.
- **The edit follows what people see.** Android's decoder turns the photo upright first, whatever the camera noted.
- **A rotation is a note in the file.** The pixels are written upright, and the note says how to turn them, as cameras do.
  Turning the pixels would need the photo in memory twice.
- **The date moves with the picture,** so other galleries sort the copy beside its original. The place where it was taken
  doesn't: an app needs one more permission to read it.
- **It is a JPEG with quality 95.** Each further edit loses a little. A transparent background becomes black.
- **The whole photo is decoded for it.** For 12 megapixels that takes about 50 MB for a moment. If the memory isn't enough,
  the app says that it couldn't save.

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
- Saving: each step fails once, the process ends before and after publishing, and Cancel comes in the middle.
- The turns: four of them are no edit, a crop isn't lost to a turn, and a turned photo comes back after a restart.
- The copy itself, with Android's real decoder on a computer: the right half, the date, a photo that lies on its side, and
  a turned one.
- Undo and redo: both ends of the stack, a full database, a new edit after an undo, and a process that ends before the
  undone files are deleted. The dialog: a yes, a no, a rotation, and an answer that arrives in a new process.
- **Not checked yet, all on a phone:** a real kill during a save, the sorting in other galleries, very large
  photos, a rotated copy in other galleries, a drag beside the back swipe, and Android's real dialog.
- **Missing:** the frame can't be moved with a screen reader. It only says how large the kept part is.

## Where it lives

| Piece | File |
|---|---|
| Reading and writing drafts | `core/data/.../ContinuationStore.kt`, `core/data/.../EditDraft.kt` |
| The table | `core/db/.../EditDraftRow.kt`, `core/db/.../EditDraftDao.kt` |
| Saving in steps | `core/data/.../EditSaver.kt`, `core/data/.../PhotoCopies.kt` |
| Undo and redo | `core/data/.../EditHistory.kt`, `core/data/.../EditStack.kt` |
| Android's dialog | `app/.../editor/Consent.kt`, `app/.../media/ConsentDialog.kt` |
| The version to show | `core/db/.../ShownVersionRow.kt`, `core/db/.../ShownVersionDao.kt` |
| Writing the picture | `app/.../media/MediaStorePhotoCopies.kt` |
| The kinds of edits | `core/model/.../EditOperation.kt` |
| The frame and its rules | `core/model/.../CropFrame.kt` |
| Watching the back stack | `app/.../App.kt`, `app/.../MainActivity.kt` |
| The editor | `app/.../editor/` |
| The buttons on the photo | `app/.../viewer/EditBar.kt` |
