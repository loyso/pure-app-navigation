# 8. What the user lets the app see

**The idea:** permission isn't a question you ask once. It is a value that
changes, often while the app isn't looking. **The app watches it like any other
data, and the screens follow.**

A simple app asks for permission at the start, remembers the answer and carries
on. Then the user opens the system settings and takes the permission away. Or
gives it. Or, on newer phones, allows twelve photos and later adds five more. The
remembered answer is wrong, and nothing told the app.

## Three answers, not two

| Access | What it means |
|---|---|
| `NeedsPermission` | the app sees nothing |
| `Partial` | the app sees only the photos the user picked |
| `Granted` | the app sees everything |

The middle one came with Android 14, and it is easy to get wrong. **An app that
treats it as "no" ignores photos the user has just handed over. An app that treats
it as "yes" hides the fact that most photos are missing.** Here it is an answer of
its own. The picked photos are shown, with a line above them that says so and a
way to pick more.

## The rules differ by version, so the rules are plain functions

Which permission to ask for depends on the Android version:

- **Up to 12:** one permission for the phone's shared storage.
- **13:** one for images and one for videos, asked together in one dialog.
- **14 and later:** the same two, together with the one for picked photos.

Then the answers have to be read, and that depends on the version too. An old
storage permission means nothing on a new phone.

It would be natural to write this where the permission is checked, mixed with
calls to Android. Testing it would then take a phone of every version. Here it is
two functions that take the version as a number and the granted permissions as
plain text. **One table of cases covers every version from 8 to the newest,** and
it runs in milliseconds.

What remains on the Android side is one question, asked for each name on the
list: granted or not? It contains no decision, so there is little to get wrong.

## Someone who allowed photos before there were videos

The first versions asked only for images. After an update, such a phone still shows its photos, and no videos. Android
leaves them out without an error, so the grid would look complete.

`Granted` still means that the app sees the photos. If the permission for videos is missing next to it, the grid
asks for it by itself, once for each start. If the answer is no, the photos stay as they were.

## Nobody rings when it changes

Android doesn't tell a running app that the user has changed something in the
settings. So the app has to look again, and the only question is when.

There are two good moments:

- **When a screen comes back to the front.** To change a setting the user has to
  leave the app, so on the way back something may be different.
- **When the permission dialog closes.** The user has just answered.

Looking at any other time would find nothing new. In both cases the grid does two
things: it reads the access again, and it asks for the gallery to be read again.
The second is for picked photos. When the user adds five more, the access is still
"partial", so watching the access alone would miss it.

## The change travels by itself

Nothing has to be reloaded by hand once the access is known. Suppose the user
grants it while the grid is open:

1. The access value turns to `Granted`.
2. The indexer has been waiting for exactly that. It copies the gallery into the
   database.
3. The database announces new rows.
4. The grid fills.

No step knows about the one after the next. **The grid didn't ask for a reload. It
was already watching.**

## Taking it away empties the grid

If access is gone, the grid shows no photos, even though the table still holds the
rows from before. The app does have those facts. But the user has just said that
it shouldn't see the photos, and a grid full of them would say the opposite.

The rows stay in the table. If the access comes back, the grid is full again at
once.

## Asking only when asked

The app never opens the permission dialog on its own. The grid says what it needs
and shows a button. **The dialog comes after the tap,** when the user knows what it
is for. A dialog that appears before the first screen gets refused by reflex, and
after repeated refusals Android stops showing it.

## When the dialog doesn't come any more

After a second refusal, Android answers every further question with "no" by itself. The
button "Allow access" would do nothing, and the only way left is through the system
settings.

Android doesn't tell the app that this has happened. It gives one hint, a yes or no that
means "explain why you are asking". And the hint says "no" at both ends: before the first
question, and after the last refusal. **Looked at once, a new user and a blocked user are
the same.**

So the app looks twice, before and after each question:

- **No, then yes:** the first refusal. The dialog will come again, so "Allow access" stays.
- **Yes, then no:** the final refusal. The button becomes "Open settings".
- **No, then no:** two very different users. One closed the first dialog without
  answering. The other was blocked before the app was last started. Both get both buttons.
  If the next question ends the same way, only "Open settings" is left.

**When two cases can't be told apart, offer both ways instead of guessing.** Nobody is
sent to the settings as a first step, and every tap ends in a dialog or in a changed
screen.

Writing old refusals down would spare the blocked user one tap after a restart. But a
note can be out of date, for example on a new phone that was restored from a backup, and
then it would send a new user to the settings. The app asks Android instead.

On the way back from the settings, nothing has to be tapped. Both screens look again when
they come to the front, and the photos appear.

## A link can arrive before the permission

Someone installs the app and opens a link to a photo, without ever seeing the
grid. The photo screen can't show anything, and at first it didn't say why. It
stayed on "loading", and the button that would have helped was one step back, on
a screen the user had never visited.

So the photo screen can ask too. Without access, it shows a line and a button. After
the user agrees, the indexer runs and the photo appears.

The order of events matters here. When there is access and a photo is being opened,
the button must not flash up while the database is still thinking. So the data layer
says "waiting for the gallery" in so many words, and with access that means
"loading". The screen doesn't have to guess from silence.

## A photo the app remembers

The first version asked for access only if the photo was also missing from the
database. It seemed right: if the photo is stored, its facts are known, so why ask?

**Because facts aren't a picture.** The table knows the photo's address, size and
date. The picture is in the gallery, and the gallery refuses to hand it over. The
photo screen believed it had a photo, and drew nothing: no picture, no message, no
button.

It was found by describing the rule in words, for this chapter, and noticing what it
left out. A trial with a gallery that refuses then showed an empty screen. There was
even a test for the case. It checked that the screen's state was "ready", and it was.
**The test had asked what the screen believed, and not what it showed.**

The rule is now the same as in the grid: without access, ask for access, whatever the
database knows.

## Picked photos, and an honest sentence

With picked photos, a photo can be missing for two reasons. It was deleted, or the user
hasn't allowed the app to see it. **From inside the app the two look the same,** because
Android leaves out what the app may not see and doesn't mention it.

The app used to say "This photo is no longer in your gallery" in both cases, and was
often wrong. Now that sentence appears only with access to all photos, when it is true.
With picked photos the screen says "This photo was deleted, or you haven't allowed the
app to see it", and offers to pick more. **When you can't know, say what you do know.**

If the user picks the photo, it appears on the spot. The gallery is read again after the
dialog closes, and also when the user returns from the system settings.

One moment needed extra care. The user has picked a few photos and then allows all of
them. The access is complete at once, but the app's list is still the short one, until
the gallery has been read again. Judged by the new access, the photo would be "gone" for
a moment. So the answer "missing" carries the access that the list was read with. **A list
is only as complete as the access behind it.**

## How it was checked

- The rules: a table of versions and permissions, and one rule for all versions:
  granting everything the app asks for gives full access.
- Someone who allowed only photos is asked for videos once.
- The Android side, on a simulated Android: nothing, all, picked photos, and a
  later grant and withdrawal noticed after looking again.
- The grid: no photos without access even with rows in the table, picked photos,
  and access granted while it is open.
- The photo screen: asks whenever there is no access, also for a stored photo and
  when access is lost while it is open. It shows the photo once access is back, and
  never says "gone" on the way.
- Picked photos: both reasons are named, a photo picked later appears, and allowing all
  photos never makes the app say "gone" too early.
- The dialog: a table of refusals in the core, and in the real app on a simulated Android
  the whole way from two refusals through the settings to the photos.
- **Not checked yet:** picking photos on a real phone, and the real permission
  dialog, also how it behaves when it is closed without an answer. The emulator test is
  given access in advance.

## Where it lives

| Piece | File |
|---|---|
| The rules | `core/data/.../Access.kt` |
| Access as a value to watch | `core/data/.../PermissionStatus.kt` |
| Asking Android | `app/.../permission/AndroidPermissionStatus.kt` |
| Will the dialog still come? | `core/data/.../AccessDialog.kt` |
| Asking, and opening the settings | `app/.../permission/AccessRequest.kt` |
| Asking for videos after an update | `app/.../permission/AskForVideosOnce.kt` |
| The buttons | `app/.../permission/AccessNeeded.kt` |
| Looking again | `app/.../gallery/GridScreen.kt`, `app/.../viewer/ViewerScreen.kt` |
| What the grid shows | `app/.../gallery/GridViewModel.kt`, `app/.../gallery/GridContent.kt` |
| When the photo screen asks, and what it says | `app/.../viewer/ViewerViewModel.kt`, `app/.../viewer/ViewerContent.kt` |
| The permissions | `app/src/main/AndroidManifest.xml` |
