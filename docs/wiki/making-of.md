# The making of

How we built Pure App Navigation, stage by stage: what we added, what broke, how we found it and what we changed.
The [README](../../README.md) describes the result. This page is about the way there.

## 1. Routes first, no UI

We started with four small pieces in a Kotlin/JVM module: `MediaId`, `Route`, `Navigator` and `parseRoute`. There was no
Activity and no screen yet.

We expected to need Android for the next piece, the adapter to the real Navigation 3 back stack. We didn't.
`navigation3-runtime` also ships a JVM artifact. The adapter and its tests stayed in the same module, off the Android SDK.

When the first screen arrived, tapping a photo called code that was already tested.

**Takeaway:** check whether a Jetpack library has a JVM artifact before you put its code in an Android module.

## 2. The database, still no UI

Room 3 builds in a plain JVM module too, so the whole path from the gallery to the database was tested without a device.

The first design question was how to remove photos that were deleted on the phone. `DELETE ... WHERE id NOT IN (...)` needs
one SQL parameter per photo, and SQLite limits their number. We gave each row a generation instead:

```kotlin
@Transaction
suspend fun replaceSnapshot(rows: List<MediaRow>) {
    val generation = (maxGeneration() ?: 0L) + 1
    upsertAll(rows.map { it.copy(generation = generation) })
    deleteOlderThan(generation)
}
```

One test checks that observers never see a half-applied snapshot. We removed `@Transaction` to see whether the test
would notice. It failed, so it does its job.

The generation didn't stay. It changed every row on every read, even when the gallery was the same, and Room told all
observers to read the table again. Now the app compares the new list with the stored rows and writes only the difference.

**Takeaway:** break the code on purpose once, to prove that the test can fail.

## 3. The screens, and a link on a fresh install

`MainActivity` hosts one composable, `App`. Each screen has a `ViewModel` with one `StateFlow`, and a `*Content`
composable that takes only data and lambdas.

Then we opened a link on a fresh install. The viewer said "This photo is no longer in your gallery". The photo was there,
but the app had not read the gallery yet. An empty table can mean "deleted" or "not loaded", and our code treated both as
"deleted".

The repository now returns one of three answers: `Found`, `Missing` or `WaitingForIndex`.

**Takeaway:** a link can open any screen first. Test each screen with an empty database.

## 4. The shared element transition

`NavDisplay` runs inside one `SharedTransitionLayout`, and the photo has the same key in the grid and in the viewer. Three
things needed work:

- **Predictive back.** By default, `NavDisplay` also scaled the leaving screen down to 70%. Together with a moving
  photo it looked broken. We passed our own fade to `transitionSpec`, `popTransitionSpec` and
  `predictivePopTransitionSpec`.
- **An empty first frame.** The full image takes time to decode. The viewer now uses the grid's thumbnail as a
  placeholder, through Coil's `placeholderMemoryCacheKey`.
- **Crop to fit.** The grid shows a square crop and the viewer shows the whole photo, so the photo jumped between the
  two. We gave the viewer's image the photo's own aspect ratio and used `sharedBounds` with `RemeasureToBounds`. Both
  sides now crop to the same moving frame.

**Takeaway:** make the shared bounds the bounds of the visible photo, not of the space around it.

## 5. Screenshot tests that came out blank

After the transition arrived, a screenshot test failed now and then in CI. It passed locally 25 times out of 25.

Our first two fixes were guesses: a restarted animation, then a slow machine. Both sounded right and both were wrong. So we
stopped fixing and measured. One test took the same picture 100 times with `SharedTransitionLayout` and 100 times
without, and we ran it four times.

| | Blank pictures |
|---|---|
| With the layout | 58, 4, 1 and 5 of 100 |
| Without the layout | 0 of 400 |

We took the layout out of the single-screen tests. Later a grid without the layout came out blank as well. The picture
was made from what the view had drawn before, and late in a long test process that can be empty. Calling
`view.invalidate()` before each capture took the grid from 86 blank pictures of 100 to 0.

We still don't know why the earlier drawing goes missing under Robolectric.

**Takeaway:** make a rare failure frequent before you fix it. A few green runs prove nothing.

## 6. Writing the documentation found bugs

The planned features were done and the tests were green. Then we described each part in this wiki and checked every
sentence against the code. Some things we took for granted were not true:

| What we expected | What the app did |
|---|---|
| A failed gallery read changes nothing | When `ContentResolver.query()` returned `null`, the app took it for an empty gallery and deleted every stored photo |
| The grid says "No photos yet" when there are none | It also said so while the first read was still running |
| Without access, the viewer asks for it | If the photo was already in the database, the viewer was blank |
| "Allow access" opens the permission dialog | After a second refusal Android doesn't show it, so the button did nothing |

The first one could empty the grid for no visible reason. A gallery read now returns `GalleryRead.Complete` or
`GalleryRead.Failed`, and a failed read never touches the table.

The tests had missed these cases because our fake gallery always answered, at once and without errors.

**Takeaway:** give fakes a way to fail and a way to be slow.

## 7. Swiping between photos

A swipe changes the photo, but it is not a step deeper. So `showPhoto` replaces the top route and doesn't add one. After
thirty swipes, one Back still returns to the grid, and the stack that Android saves names the last photo.

This caused a problem. By default, Navigation 3 tells entries apart by their route. `Viewer(42)` and `Viewer(43)` were
two entries, so a swipe would have rebuilt the screen and the pager with it. We gave all viewer routes one content key:

```kotlin
entry<Route.Viewer>(clazzContentKey = { ONE_VISIT }) { route -> /* ... */ }
```

The `ViewModel` moved from the entry to the page, so each photo still has its own.

The way back needed one more step. The photo must fly to its own cell, and after many swipes that cell is off screen.
Scrolling when the grid appears is one frame too late. The grid now scrolls while the viewer covers it.

![Photo 90 opens, 48 swipes lead to photo 42, and photo 42 flies back to its own cell](pictures/landing-after-swipes.png)

**Takeaway:** decide what a gesture does to the back stack before you build the gesture.

## 8. A real phone loses taps

The first phone run with the finished transition showed a bug that no test had caught. Not every tap on the grid opened a
photo.

After Back, the photo reached its cell in about a third of a second. The springs kept settling for almost a second more,
too little to see. During that time the leaving viewer was still composed on top of the grid, invisible, and its pager took
every touch.

Our test tapped during the way back and passed. It used `performSemanticsAction(OnClick)`, which calls the cell directly and
skips hit testing. With `performClick()`, which sends a real touch, it failed.

The leaving screen is now clipped to an empty shape, so it can't be hit. The photo is still drawn, because it is in the
overlay of the `SharedTransitionLayout`.

Another fake hid a second bug. On the phone, opening a photo flickered. The most likely cause was the database: for a few
milliseconds the viewer showed its loading state. The fake database answered at once, so tests never drew that frame.

**Takeaway:** for anything that overlaps, test with real touch input.

## 9. One clock for every animation

More phone runs showed more problems, and most had one cause. The photo, the grid's fade and the swipe lock each had an
animation of its own, and each ended at a different time.

To see it, we ran the flights four times slower. The photo looked landed after 1.2 seconds. The grid faded until
2.9 seconds, and swiping stayed locked until then. The app looked ready and wasn't.

We gave all of them one duration:

```kotlin
fun <T> MotionScheme.flightBounds(): FiniteAnimationSpec<T> =
    lasting(flightTime(), easing = libraryMotion().untilArrival())

fun <T> MotionScheme.flightFade(): FiniteAnimationSpec<T> =
    lasting(flightTime(), LinearEasing)
```

`flightTime()` is not a number we picked. It is the time that the slow spatial spring of Material 3 Expressive needs to reach its
target for the first time. It is about 0.3 seconds. The price is the small bounce at the end, which is gone.

Slow motion hid a bug as well. On the way back, the thumbnail under the photo was laid out one frame late. In slow
motion it stuck out by a few pixels. At normal speed it was about 15.

**Takeaway:** end everything in a transition at the same moment. Use slow motion to find problems, then measure again at
normal speed.

## 10. Every photo flies when the grid changes size

The last feature was a change of thumbnail size in which every photo moves from its old cell to its new one.

Shared elements would have needed two grids at once and dozens of shared photos, measured on every frame. We kept one
grid. It takes the new layout at once, and one layer in front draws each photo on a line from its old place to its new one.

![Three changes of thumbnail size, six moments each: every photo moves from its old cell to its new one](pictures/changing-the-size.png)

This brought back the problem from stage 8 in another form. The layer showed a photo in one place, while the grid behind it
took the touch in another. The layer knows where each photo is drawn, so it now handles the tap.

We judged the motion on a release build. A debug build of Compose drops frames that a release build doesn't, and on the
phone the difference was easy to see.

**Takeaway:** judge smoothness only on a release build.

## What we would do the same way

- **Start with the pure core.** Swiping, the thumbnail sizes and every animation came later, and `Navigator` needed
  only one new function and one property for them.
- **Keep the back stack as the source of truth.** When the pager and the stack disagree, the stack wins. That settled every
  case with links and swipes.
- **Work in small steps.** When something broke, there was little code to suspect.
- **Write the documentation before calling it finished.** It found bugs that the tests had not.

## What we would do differently

- **Try animations on a phone earlier.** We built swiping on top of the transition before we saw either of them on a device.
- **Use real touch in UI tests from the start,** at least where screens overlap.
- **Build fakes that can fail and can be slow** together with the first fake.
- **Keep the pictures of failed screenshot tests from the first CI run.** Our first guess was made without seeing the
  picture.
- **Give a transition one duration from the start.** We tuned the parts separately, and then replaced them all.

## Still open

The script that checks process death on a phone is written but has not been run on one. Saving and restoring the back
stack is covered by Robolectric tests.
