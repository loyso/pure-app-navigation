# 12. How we know it works

**The idea:** a test is worth as much as the mistake it would catch. So the question
isn't "how many tests are there?" It is **"what could break without any of them
noticing?"**

There are 220 tests, and they all run before a change is accepted. This chapter
is about what they prove, and just as much about what they don't.

## Each fact is checked at the cheapest place

A test on a phone sees everything and costs minutes. A test of a plain function sees one
thing and costs almost nothing. So each fact is checked at the lowest place where it is
still true:

| Question | Where it is asked |
|---|---|
| Does a link become the right back stack? | a plain function, no Android |
| Does a deleted photo leave the database? | a real SQLite database in memory, no Android |
| Does a tap open the photo? | the real app on a computer that simulates Android |
| Does the app work with Android's own gallery? | an emulator |

More than a third of the tests are in the first two rows, and they finish in seconds. That is
the reward for keeping Android out of the core: most of the rules can be asked about
without it.

**Every step down the table is slower and closer to the truth.** Skipping the bottom
makes a project fast and wrong. Doing everything at the bottom makes it slow, and then
people stop running the tests.

## Stand-ins, but only at the edges

A test can't take the user's gallery, so it gets a stand-in: a list that behaves like a
gallery. The core has them for the gallery, the pictures that the app writes, the permission, the settings
and the back stack. One more, in the app, delivers pictures.

The stand-ins are ordinary small classes with real behaviour. Add a photo to the
stand-in gallery, and everyone who watches it hears about it. They have tests of their
own, because **a stand-in that lies makes every test above it lie too.**

Everything between the edges is real. When a test taps a photo, the real view models,
the real repository, the real copying and the real navigation all run. Only the outer
ends are replaced.

Where the real thing is cheap, it is used instead of a stand-in. Every test that needs the
database runs real SQLite in memory. A stand-in would have to repeat what the queries do, and then a test could pass
while the query is wrong. Only a failure has to be staged: a thin layer around SQLite refuses the statements that a test
names, as a full storage does. The back stack is tested with the real Navigation 3 class.

## A test must be seen to fail

A passing test says one of two things: the code is right, or the test can't tell. They
look the same.

So the important tests were broken on purpose. Take the fix out, run the test, and it has
to fail. Put the fix back, and it has to pass. **Until a test has failed once, it is only
a hope.**

Two examples show why this isn't a formality:

- **The flight.** If the layer that photos fly in went missing, photos would simply
  appear at full size. No crash, no wrong words, and every test passed. Now one test taps
  a photo, stops the clock three frames later, and checks that the photo is still smaller
  than the screen. With the layer removed, it is at full width, and the test fails.
- **The scroll position.** It worked before anyone wrote code for it. A test was added
  anyway, and the position was made forgettable to see whether the test would notice. It
  did.

The flight test also has a lesson about timing. The first idea was to look halfway
through. By then the photo already covers three quarters of the width, because the
movement starts fast. The early frames are where the difference is.

## Words first, pictures second

Most screen tests read the screen the way a screen reader does: is there a photo called
"Photo 42", is there a button that says "Allow access"? Such a test survives a new colour
or a new font, and fails when something a person needs is gone.

Saved pictures catch the rest. Every state of the screens has one, and so do eight
moments of the flight. The build draws them again and compares. **A picture test can't
say what is right. It says that something changed,** and a person decides whether that
was the plan.

Pictures have to be the same on every machine. The size of the screen is fixed, and
photos are replaced by plain coloured boxes.

## The clock belongs to the test

Anything that takes time makes tests slow and unreliable, if they wait for real time.
Here the tests own the clock. A test of an animation says "move on by one frame", and a
test of background work says "run everything that is waiting".

Not a single test on the computer sleeps and hopes that a second was enough. The test on
the emulator has to wait for a real gallery, so it waits for the photo to appear, with an
upper limit.

## The walls are checked too

Some rules are about what the code must not know. The core must not know Android. Each
core module except the stand-ins has a tiny test that asks for an Android class and
expects not to find one. If someone adds such a dependency, the test fails with the reason
in its name.

## One trip through the real thing

After every merge that touches code, one test runs on an emulator with the real Android
14, the real gallery and the real database. It puts two photos into the gallery, starts
the app, picks large thumbnails in the menu, closes it with the phone's own Back, pinches
them smaller, opens a photo from the grid, swipes to the other, and goes back to its cell.

It is a single path, on purpose. It exists for what no simulation can show: that the
pieces work with the real Android. The simulated Android can't even open the app's real
database file, because the library brings the database for phones, not for the computer.
**This one test is the only place where the finished app opens it.**

It takes eight or nine minutes, against four for all the others, so it runs after a merge
and not before.

## What slipped through

Tests were green while each of these was wrong:

- **A blank photo screen.** The user took away the access, and the screen stayed empty. A
  test checked that the state was "ready", which was true. Nobody had checked the picture.
- **A gallery that fails.** The stand-in gallery always answered. The real one may refuse
  or give no answer, and then the app could end or forget its photos.
- **"No photos yet" on a full gallery.** The stand-in gallery always answered at once, so no
  test ever saw the grid while the first read was still going on.
- **A dead button.** After two refusals Android stops showing its permission dialog. No test
  had ever refused twice.
- **A damaged picture.** The screen stayed empty. In the tests of the whole app no picture
  had ever loaded, and nothing said so.
- **A test link in the released app.** Links meant only for testing were open to
  everyone. The tests checked that they work, and none checked where they shouldn't.

None was found by a test. **They were found by explaining the code in writing,** asking
at each claim whether it was true, and by going through every state of a screen and asking
what the user would see. The pattern is the same each time: the tests followed the path the
author had in mind. Each now has a test that failed before its fix.

## What has no proof yet

- **How it feels.** An early version ran on a real phone and worked, but that was before
  the flight and the swipe. Whether they are smooth, and whether big photos arrive in time,
  can only be judged by a person with a phone.
- **The menu under a thumb.** Whether the button gets hit by mistake while scrolling, and whether
  the dark colors are comfortable at night.
- **A screen reader.** The tests press its actions. Nobody has listened to it.
- **A real kill.** The script that ends the process and checks that the photo comes back
  has only met a stand-in for a phone.
- **The real permission dialog.** The emulator test gets its access in advance, and the
  tests of refusals imitate Android's answers.
- **A really damaged file.** The tests replace the image loader's answer.
- **Size.** Nobody has opened a gallery with tens of thousands of photos.
- **Other phones.** Makers change Android. One emulator with one version says little
  about them.

This list is part of the result. **A project that can't name what it hasn't checked
hasn't looked.**

## Where it lives

| Piece | File |
|---|---|
| The stand-ins | `core/testing/src/main/` |
| A database that fails when asked to | `core/testing/.../FailingDriver.kt` |
| The wall against Android | `PurityTest.kt` in `core/model`, `core/nav`, `core/data` and `core/db` |
| The real app on a simulated Android | `app/.../AppTest.kt`, `app/.../DeepLinkTest.kt`, `app/.../GalleryReadTest.kt` |
| Pictures of the screens | `app/.../GridContentScreenshotTest.kt`, `app/.../ViewerContentScreenshotTest.kt` |
| Pictures of the flight | `app/.../transition/TransitionGoldenTest.kt` |
| The saved pictures | `app/src/test/screenshots/` |
| The trip on an emulator | `app/src/androidTest/.../PhoneTest.kt` |
| The real kill | `scripts/process_death.sh` |
