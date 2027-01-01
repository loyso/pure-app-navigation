# Appendix B. Decisions

These are the decisions that give the app its shape. Each one says what we chose, what we turned down, and
why. Library choices, timings and test techniques are not here. The chapters explain those.

## Where the user is

### One Activity, no Fragments

The app has one Activity, and every screen is a Compose function. The Activity holds the window and receives
links. It keeps no app state.

We turned down several Activities, and Fragments with XML layouts. Each of them brings a lifecycle of its own,
and every lifecycle is one more place where state can get lost. Also, a photo can fly from one screen to
another only when both are drawn in the same composition.

More in [chapter 1](01-one-picture-of-the-whole-app.md) and [chapter 11](11-the-flight-of-a-photo.md).

### The back stack is a list that the app owns

The place where the user is, is a list of routes. The last route is the screen on top. Going back removes it.
The display observes the list and draws it.

We turned down a navigation controller that keeps the stack inside and takes commands. Then the app has two
answers to "where is the user?", the controller's and its own, and they drift apart. With a list there is one
answer, and you can print it.

We also considered a pure function from the old list to the new one. Navigation 3 already owns a mutable list,
so a small interface over that list was simpler. The rules are still plain Kotlin and run in plain tests.

More in [chapter 3](03-the-back-stack-is-a-list.md).

### A route is data, and holds only what names the place

A route is a small serializable value, such as `Grid` or `Viewer(mediaId)`. The test for a field: delete every
object and keep only the routes. Can the app show the same place again?

We turned down passing the photo itself. A copy gets old, and saved state has little room.

More in [chapter 5](05-surviving-the-end-of-the-process.md).

### A link names the whole stack

A link to a photo becomes `[Grid, Viewer(id)]`. It replaces the whole list in one step, so nobody sees half of
the change. A pure function turns the address into the list.

We turned down putting the linked photo on top of whatever is open. Then Back would lead to a different place
each time. Now the same link always gives the same stack, whether the app was running or not.

More in [chapter 4](04-a-link-is-a-whole-place.md).

### Screens don't know about navigation

A screen gets functions, such as "open this photo" and "go back". It never sees the navigator or the stack.

We turned down passing the navigator to screens. A screen could then do more than its job needs, and it would
be harder to test and to reuse.

More in [chapter 3](03-the-back-stack-is-a-list.md).

## What the user sees

### The database is the only source for the screens

An indexer copies the phone's gallery into the app's database. Screens take the list of photos only from
there. When it changes, they update by themselves, so there is no "refresh the screen" operation.

We turned down reading the gallery directly from the screens. It is simpler for one source, but each new
source would change the screens too. The price is a copy that must be kept in step with the gallery.

More in [chapter 7](07-from-the-gallery-to-the-database.md).

### Data flows one way

Photos go from the gallery to the database, to a view model, and to the screen. Events go the other way, as
function calls to the owner of the state. The back stack and the photo data don't know about each other. They
meet only where the screen is drawn.

A screen is a function of its state. We turned down several separate values for one screen, because they can
contradict each other.

More in [chapter 10](10-a-screen-is-a-function-of-its-state.md).

### A change is complete, or it didn't happen

A new gallery list replaces the old one in one database transaction. A failed read is a value with a name, and
it leaves the old list alone.

We turned down saving photo by photo, and treating a failed read as an empty list. The first shows a
half-copied gallery. The second tells users that their photos are gone.

More in [chapter 7](07-from-the-gallery-to-the-database.md).

### An edit is a new file on top of its original

The app never changes a photo. An edit is a copy next to it, and the names say which files belong together. The
screens get one photo with several versions. Undo and redo only choose which one is shown.

We turned down changing the original, because then nobody can go back. We also turned down keeping the edit as numbers
in the database. Other gallery apps couldn't show it, and a new installation would lose it.

More in [chapter 7](07-from-the-gallery-to-the-database.md).

### Three shapes of one photo

The gallery's photo, the database's photo and the app's photo are three classes. Small pure functions
translate between them.

We turned down one class for everything. Android changes the first shape, our database migrations change the
second, and our screens change the third. One class would tie the three together.

More in [chapter 6](06-three-shapes-of-one-photo.md).

## What lives, and for how long

### The process may end at any time

What must survive is written down as data: the routes in the saved state and the photos in the database.
Everything else can go. After a restart nothing resumes. The app builds its screens again from the routes and
the database.

We turned down saving the screens' objects, or a paused function that waits for an answer. In Kotlin, a paused
function ends with the process.

More in [chapter 5](05-surviving-the-end-of-the-process.md).

### The back stack owns an unfinished edit

An unfinished edit is a row in the database. It lives as long as its editor is on the back stack. The app watches the
list and deletes the rest.

We turned down deleting it in each way out, such as Cancel, Back, a link or the end of the app. One of them is always
forgotten, and an app removed from recents can't run code.

More in [chapter 16](16-an-edit-waits-in-the-database.md).

### Saving an edit is a log of small steps

A file can't take part in a database transaction. So the copy is created hidden, noted in the draft, written, and then
published. After a restart, the app asks whether the copy is published. The answer says whether to finish or to start over.

We turned down writing the picture first and noting it later. A process that ends in between would leave a picture that
nobody knows.

More in [chapter 16](16-an-edit-waits-in-the-database.md).

### Lifetimes follow the process and the back stack

The database and the repository live as long as the process. A view model lives as long as its place in the
back stack. When the place leaves the list, its view model goes too.

We turned down tying anything to the Activity. Android replaces it when the user turns the phone.

More in [chapter 9](09-who-lives-how-long.md).

### One visit to the viewer is one entry

The user can swipe from photo to photo. The route on top changes with each swipe, but the visit stays one
entry in the display, and each page inside it has its own view model.

We turned down an entry for each route. Then every swipe would start a new screen, with its transition.

More in [chapter 9](09-who-lives-how-long.md).

### Players are lent, and there is a limit

One object owns the video players and lends them to whoever shows a video. The limit is one. The player is passed on by reference and is
never looked up in a global place. How far a video has played is saved, and the player isn't.

We turned down a player for each page. The neighbours of the current page are alive as well, and each player would
hold one of the phone's few decoders.

More in [chapter 9](09-who-lives-how-long.md).

## How the code is divided

### The core can't see Android

The rules live in plain Kotlin modules: how the stack changes, what a link means, how photos are copied.
Android is a thin layer around them. The compiler guards the border, because Android isn't on the core's
classpath.

We turned down a rule that asks people not to import Android. People forget rules. And we split by what code
needs in order to run, not by feature, because four screens don't need feature modules.

More in [chapter 2](02-the-pure-core.md).
