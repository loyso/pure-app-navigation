# 13. The case of the blank screenshots

**The idea:** an explanation that fits is not yet a cause. **You know the cause when you
can switch the failure on and off.**

This is a detective story about one failing test. It took four attempts. The first two
explanations were sensible, fitted everything known at the time, and were wrong. The third was right about
the culprit it caught, and missed the one behind it.

## The crime

The build draws every state of every screen and compares it with a saved picture. One
day the picture of the photo screen's "Loading photo" didn't match. In another run, the
same code passed.

On a developer's machine it passed 25 times out of 25. It failed only now and then, and
only on the build server.

The report said that the picture didn't match. It didn't say what the picture looked
like, and the picture was thrown away with the machine.

## The first suspect: an animation

The photo flight had just arrived, and tests of single screens had been wrapped in the
layer that photos fly in. Inside it was a part that fades between two contents when it
thinks that the content has changed. It compared functions, and a new function never
equals the old one. So it might start a fade by itself, and a picture taken in the middle
of a fade would be wrong **sometimes, depending on timing.**

It fitted perfectly. An attempt to make it happen on purpose failed, which should have
been a warning. The wrapper was changed so that the fade couldn't start.

One more thing was changed: **from now on a failed build kept its pictures.** That turned
out to be the only useful part.

The test failed again.

## The second suspect: a slow machine

This time there was a picture to look at. It wasn't half faded. It was completely empty,
with not one pixel drawn.

That ruled out the fade at once, and suggested a better story. The picture tool started a
screen of its own and didn't wait for the first frame. On a slow server the picture was
taken too early. The tests were changed to wait until the screen had nothing left to draw.

Also sensible, and also a real improvement. **The empty pictures came back.**

## Then somebody counted

Both attempts had the same weakness. They changed the code and waited to see whether a
rare failure would stay away. When something fails only now and then, a few green
runs prove nothing.

So the third attempt changed nothing and measured. One throwaway test took the same
picture 200 times in a single run: 100 with the flying layer around the screen and 100
without, taking turns. It was run four times.

| Run | Blank with the layer | Blank without it |
|---|---|---|
| 1 | 58 of 100 | 0 of 100 |
| 2 | 4 of 100 | 0 of 100 |
| 3 | 1 of 100 | 0 of 100 |
| 4 | 5 of 100 | 0 of 100 |

**Now the failure could be switched on and off.** It happened on a fast machine, so a slow
one wasn't the cause. Waiting two more seconds didn't bring a blank picture back, so
it wasn't taken too early. The first picture in a new run was always fine, and pictures
without the layer were fine even right after a blank one.

What the numbers say is this: when many such layers are created one after another in the
same process, some of them draw nothing. Exactly what goes wrong inside the library or
the simulated Android is still unknown. It didn't have to be known to fix the tests.

## The fix removes instead of adding

The tests of single screens never needed the layer. It was there because the app crashed
without one.

So that was changed: without a layer, a photo is simply drawn in its place. Tests of
single screens show single screens again, and the wrapper is gone. The blank pictures
haven't been seen since.

**It has a price.** The crash had been useful. It told everyone when the layer was
missing. Now photos would quietly stop flying. That is why a test in the real app checks,
a few frames after a tap, that the photo is still growing. Whoever removes an alarm has to
put another one in its place.

## It came back

Two days of green builds later, the picture of a grid with three photos didn't match. **There was no flying layer
in it.** So the layer had never been the cause, only one way to get there.

The same method worked again: many pictures in one run, and two kinds of screens that differ in one point.

| Screen | Blank |
|---|---|
| a plain box, a clipped one, a half transparent one | 0 of 160 |
| anything that scrolls, even when empty | 74 of 80 |

Then the question moved from what is drawn to how the picture is taken. The screen draws itself once and keeps the
result. The picture tool asks for that kept result, and in a long test run it can be empty. **Asking the screen
to draw itself again, right before the picture, ends it.**

| Grid with three photos | Blank |
|---|---|
| as before | 86 of 100 |
| drawn again first | 0 of 100 |

Now all pictures are taken by one small function that does this. **The app was never at fault.** Why the kept result
goes missing in the simulated Android is still unknown.

## What about the flight itself?

The pictures of the flight can't do without the layer. They have a process of their own,
with one layer that lives for the whole test. That is the situation in which it always
worked, and ten runs out of ten passed.

Other tests that need the layer ask where things are, not which colour the pixels have.
That information stayed right even when the drawing was blank.

## Does it happen on a phone?

Probably not. The trouble is in how a test takes a picture, and a phone doesn't take any. **That is a conclusion, not an observation.** Opening
and closing forty photos in a row on a phone would be a cheap way to check it.

## What to keep from this

1. **Save the evidence first.** One look at the empty picture ruled out what had seemed
   the best explanation.
2. **An explanation has to predict something.** "A slow machine" predicts that a fast one
   never fails. Nobody had checked.
3. **Make a rare failure frequent.** Two hundred tries in one run said more than any
   number of green builds.
4. **Compare two things that differ in one point,** and let them take turns. Then nothing
   else can explain the difference.
5. **A plausible fix that seems to help is dangerous.** With a rare failure, everything
   seems to help for a while.
6. **Write down that you were wrong.** Both earlier explanations are recorded here,
   because the next person will think of them too.

## How it was checked

- The table is the measurement itself: 400 pictures with the layer and 400 without.
- After the fix, all saved pictures still matched without being taken again.
- With the layer removed from the app, the new alarm goes off.
- **Not known:** the exact fault inside the layer, and whether a phone can ever show it.

## Where it lives

| Piece | File |
|---|---|
| A photo without a layer is drawn in place | `app/.../transition/SharedMedia.kt` |
| Pictures of single screens, without the layer | `app/.../GridContentScreenshotTest.kt`, `app/.../ViewerContentScreenshotTest.kt` |
| Pictures of the flight | `app/.../transition/TransitionGoldenTest.kt` |
| The process of their own | `app/build.gradle.kts` |
| Drawing again before each picture | `app/.../testing/Screenshot.kt` |
| The alarm | `app/.../AppTest.kt` |
| Keeping the pictures of a failed build | `.github/workflows/check.yml` |
