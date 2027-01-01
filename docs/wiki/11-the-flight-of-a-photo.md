# 11. The flight of a photo

**The idea:** a flying photo is a moving window. The window starts as the
square grid cell and ends as the photo's own shape. **Only the window
changes.** The photo always fills it.

Tap a photo in the grid and it grows out of its cell until it fills the
width of the screen. Go back and it shrinks into the same cell. It looks like
one object that moved. Underneath, there are two pictures on two screens, and
the work is in hiding that.

## Two screens that never meet

The grid and the photo screen know nothing about each other. Each one draws
its own image from its own state. The flight comes from a layer above both.

Compose calls it a `SharedTransitionLayout`. Wrap it around two screens and
give one element on each the same key. While one screen leaves and the other
enters, the layout lifts the element above both and moves it from the first
position to the second.

**This works only inside one composition.** It is one of the reasons the app
has a single Activity: two Activities are two separate trees, with nothing
above both.

The app has exactly one of these layouts, around the whole navigation display:

```
App
└── SharedTransitionLayout      the layer the photo flies in
    └── NavDisplay              shows the top of the back stack
        ├── grid entry          photo 42, small and square
        └── photo entry         photo 42, large and whole
```

## The key is a value

The key is the photo's `MediaId`, a plain value from the pure
core. Two ids are equal when their numbers are equal, so photo 42 in the grid
matches photo 42 on the photo screen, and never photo 43. Nobody passes a
reference from one screen to the other. **They agree because they hold
the same id.**

## Screens don't carry the machinery

A shared element needs two things from its surroundings: the layer to fly in,
and the news of who is entering and who is leaving. Passing both through every
screen would put animation into the signature of functions that only draw
photos.

So they travel through composition locals, and one modifier picks them up:

```kotlin
AsyncImage(
    ...
    modifier = Modifier
        ...
        .aspectRatio(1f)
        .sharedMedia(media.id, FlightLayer.Thumbnail),
)
```

A grid cell says "this is photo 42", and that is all it says about flying. If
there is no shared layer above it, `sharedMedia` does nothing and the photo is
drawn in place. The screenshot tests of single screens rely on that.

## The hard part: a square becomes a rectangle

The grid shows a square cut from the photo. The photo screen shows the whole
photo. Somewhere on the way, the missing edges have to appear. There were
three ready-made answers, and each one shows its seam:

![Three ready-made ways to fly a photo, at four moments each](../content-scale/options.png)

- **Let it jump (a).** The photo turns from square to whole in the first frame,
  and the flight is clean after that. The jump is still there, and going back
  it comes at the end, where the eye is resting.
- **Scale to the new bounds (b), or lay out again at every size (c).** There is
  no jump, but both pictures are drawn at once while one fades into the other.
  Halfway, you see a large pale photo behind a small one.

The fourth answer is the one in the app. **Make both sides draw the same
picture, so nothing needs to be blended.**

- Both sides crop. A cropped photo always fills its frame, so what you see is
  exactly the frame.
- On the photo screen, the frame has the photo's own shape. A crop in a frame
  of the same shape cuts nothing off, so at rest the whole photo shows.
- In flight, the photo is laid out again in every frame of the animation, to
  fit the moving window. As the window widens from square to 4:3, the edges
  come into view.
- Neither side fades. At every moment both draw the same crop in the same
  window, so it doesn't matter which one is on top.

![The finished flight: opening, going back, and a back swipe that is cancelled](../content-scale/flight.png)

## Two attempts that taught the rule

**Animating the crop.** The first attempt kept the photo screen's frame as tall
as the screen and animated the amount of cropping inside it. Opening looked
right. Going back, the photo became narrower than the square it was about to
land on. The frame had the screen's shape, the crop was heading for a square,
and between them they made a shape that was neither.

**Setting the shape too late.** The second attempt put `sharedMedia` before
`aspectRatio`. Modifiers apply from the outside in, so the shared window ended
up outside the shape. The photo stayed square for the whole flight and jumped
to 4:3 at the end.

Both failures have the same lesson: **the frame that moves must be the frame
you see.** That is why `sharedMedia` comes after the size on both sides. What
should stay behind in the cell, like its padding, its tap area and its grey
background, comes before.

## A cell to land on

A photo can only fly home if its cell is on the screen. After a tap it is. After a link to
a photo from three years ago it isn't: the grid is still at the top.

Scrolling the grid when it appears would be too late. The flight starts in its first frame,
and the cell has to be there in that frame. So **the grid is moved while nobody sees it.** As
soon as the photo screen has come to rest, it tells the grid the photo's place in the list.

- **The cell is fully visible:** the grid doesn't move. The user finds it as they left it.
- **It is cut off, or partly under a bar:** the grid moves just enough to free it.
- **It is far away:** it lands in the middle, with its neighbours around it.

The same happens after every swipe, so the photo that flies home is the one the user ended on.

![The grid at photo 100, photo 90 open, photo 42 open after 48 swipes, photo 42 flying back, and the grid around photo 42](pictures/landing-after-swipes.png)

*From frame to frame: the grid is at the top, and photo 90 is opened from it. After 48 swipes photo 42 is open. On the
way back, the grid behind it has already moved. The photo lands in its cell, among neighbours that weren't on the first screen.*

In the middle of a swipe two photos are on the screen, and both may have a cell. **Only the photo
that the back stack names may fly.** The other one fades with its screen.

The photos on both sides are loaded as well, but only after the photo has arrived. Loading them
during the flight would take frames away from it.

"At rest" matters. During the flight out, the grid is still fading, and a jump would be seen.

## No empty box

A shared element flies whatever the screen draws. The full photo takes a
moment to load, and until then the photo screen would draw nothing, so an
empty box would fly.

The grid already has a small version of the photo in memory. It stores it
under a name that can be worked out from the id, `grid-42`, and the photo
screen asks for that name as its placeholder. The flight starts on the
thumbnail, and the full photo replaces it when it is ready.

**The photo screen knows the photo before it asks.** Its size and address are in the list the grid was drawn from, and
the repository remembers that list. If the screen waited for the database, the first frames would have nothing to fly.

Two details hold this up:

- **There is one image loader in the app.** With two loaders there would be
  two caches, and the photo screen would look in the wrong one.
- **The photo screen never saves its photo under the grid's name.** Otherwise
  it would later be handed the thumbnail as if it were the full photo.

## Going back is the same flight

The screens themselves only fade. **The photo carries the motion, so the screens stay out of its
way.** The photo moves on a spring of Material 3 Expressive, the one for large movements.
The library sets its speed, and the app doesn't change it.

**The flight is over when the photo arrives.** A spring slows down forever, and this one swings a little past its goal
first. The flight stops when it reaches the goal for the first time. The photo is still moving then and exactly in
place, so it neither creeps nor jumps. The time follows from the spring, and nobody chose a duration.

**One clock drives everything.** The photo, the fade of the grid and the lock on swiping take the same time. Once each
had a spring of its own. In a build slowed down four times, the photo looked landed after 1.2 seconds, the grid faded until 2.9, and the app looked ready
for 1.7 seconds in which it wasn't. Going back in that time began with a half faded grid. A back swipe moves through the
time of an animation, so it ran through the short visible part at once and left the finger with an invisible tail.

**The grid fades evenly.** An even fade is its own mirror, so the grid comes back as it went out. Quicker fades were
tried before. With a quick fade out, an opening photo flew over the bare background. With a quick fade in, the grid was
there before anybody saw it come. Going back in the middle of an opening, the grid goes on from the strength it has: a
cut to the background would be a flash.

**On the way back only the photo is drawn.** The grid's small picture flies under it, and the library lays that one out a frame
late, so it would stick out along the edge. It is hidden until the flight ends. In slow motion this was a few pixels. At normal
speed, with four times the way in every frame, it was a visible strip.

**A cancelled opening plays in reverse.** It starts from the frame it has reached and takes the time it has used. A
back swipe can't do that by itself. It moves through the way back from its start, and in the middle of an opening the
library still counts the grid as the current screen, so the grid would be whole at once. A swipe that starts before the
photo has arrived therefore counts as a press of Back, and the finger gets no preview for that moment.

![Photo 42 opening from its cell and going back into it, six moments each, with the grid fading behind it](pictures/opening-and-going-back.png)

*From frame to frame, top row: photo 42 grows out of its cell, and its left and right edges come into view as the
square opens. The grid fades evenly behind it, and the last of it goes when the photo arrives, after 0.3 seconds.
Bottom row: the same in reverse. The photo shrinks into its cell, and the grid has its full color when it lands.*

The navigation library's own default was a 700 millisecond
fade, and its back swipe also shrank the whole screen, which would fight with
a photo that is already moving.

During a back swipe the finger drives the animation. Halfway through, both
screens exist and the photo sits between the cell and full size. Let go and it
lands in the cell. Change your mind and it returns to full screen.

Back works without any code of its own, because the back stack is only a list.
Removing the last item makes one screen leave and the other enter, and that is
all the shared layer needs to know.

**The leaving screen lets go of the touch.** It is drawn on top until the flight is over. A finger that comes down
before that means the grid. So from the start of its way
out, the photo screen has no area to touch. A test once pressed a photo at that moment and passed, because it pressed
like a screen reader does, past everything on top. A phone showed the lost taps, and the test now uses a real touch.

**The sharp photo is on top.** Two pictures share the place of a flying photo: the thumbnail of the grid and the large
picture. The order is thumbnail, photo, buttons, and it has to be said. Without it the screen that arrives last wins,
and going back began with a stretched thumbnail, which looked like a shift by a pixel. The thumbnail takes over when the
photo rests in its cell, at the size it was made for.

**No swiping during a flight.** The photo that the back stack names is the one that may fly, and a swipe names another
one. In the middle of an opening the next photo would take off from its own cell. So the pager waits until the screen
is at rest, which is the moment the photo arrives.

**At rest is a question for the whole display.** After a back swipe that the user cancels, the library leaves the photo
screen's own transition unfinished, although nothing moves any more. Asking only the screen locked the pager until the
photo was closed. So the app also asks the transition above it, the one between the screens.

## How it was checked

- **Every frame was measured once.** A stand-in photo got the same modifiers as
  the two screens, and 190 frames were recorded each for
  a landscape and a portrait photo: opening, going back, a back swipe and its
  cancel. The landscape photo's shape goes from 1.00 to 1.33 and back,
  the portrait's from 1.00 to 0.75 and back. Neither leaves its range, so
  nothing pinches.
- **Twelve pictures guard it on every build:** four moments of opening, four of
  going back, and four of going back from a photo that was reached by a swipe,
  compared with saved images.
- **After a cold start by link the photo flies as well.** The grid has to read its photos
  first, so its cell appears a frame or two late. Measured on the simulated Android, the
  flight then starts a frame later and is otherwise the same.
- **One test watches the real app.** Three frames after a tap, the photo must
  still be narrower than the screen. Without the shared layer the photo appears
  at full width at once, and this test fails.
- **Not checked yet: a real phone.** These tests draw on a computer that
  simulates Android. How smooth the flight feels, and how the back swipe feels
  under a finger, are still unknown.

## Where it lives

The database, the photos and the back stack have no idea that anything flies.
The whole flight is in the app module.

| Piece | File |
|---|---|
| The key | `core/model/.../MediaId.kt` |
| The one shared layer | `app/.../App.kt` |
| The modifier both sides use | `app/.../transition/SharedMedia.kt` |
| The motion and its one clock | `app/.../transition/Motion.kt` |
| The thumbnail's name and the placeholder | `app/.../transition/PhotoRequests.kt` |
| The two sides | `app/.../gallery/GridContent.kt`, `app/.../viewer/ViewerContent.kt` |
| The twelve pictures | `app/.../transition/TransitionGoldenTest.kt` |
| The strips in this chapter | `app/.../wiki/WikiPicturesTest.kt` |
| The guard in the real app | `app/.../AppTest.kt` |
