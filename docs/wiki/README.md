# Pure App Navigation, explained

A short book about one small Android app: a grid of the phone's photos that
opens a photo full screen. The app is small on purpose. The ideas behind it
are the subject: what a screen is, where state lives, what survives when the
system kills the process, and how to test nearly all of it without a phone.

**The one idea behind every chapter: navigation is data.** Where you are is
a list of small values. The photos are rows in a database. Every screen is
computed from those two, so any screen can be thrown away and built again.

## Contents

The chapters build on each other, and each can also be read alone.

### Part 1: The idea

1. **[One picture of the whole app](01-one-picture-of-the-whole-app.md).** What are the pieces, and which way does
   information flow between them?
2. **[The pure core](02-the-pure-core.md).** Why does most of the code not know that Android exists,
   and what stops it from finding out?

### Part 2: Where you are is data

3. **[The back stack is a list](03-the-back-stack-is-a-list.md).** What is navigation, once you take the
   framework away?
4. **[A link is a whole place](04-a-link-is-a-whole-place.md).** What happens when someone arrives from
   outside, before the app starts or while it is running?
5. **[Surviving the end of the process](05-surviving-the-end-of-the-process.md).** Android kills the app in the
   background. Why does the same photo come back?

### Part 3: Photos are data too

6. **[Three shapes of one photo](06-three-shapes-of-one-photo.md).** Why does one photo have three classes, and
   where does rotation get fixed?
7. **[From the gallery to the database](07-from-the-gallery-to-the-database.md).** How do photos get in, and why does
   reading them start the work?
8. **[What the user lets the app see](08-what-the-user-lets-the-app-see.md).** How does the app live with access that
   can change behind its back?

### Part 4: Screens

9. **[Who lives how long](09-who-lives-how-long.md).** What belongs to the process, what belongs to one
   screen, and what does the Activity own?
10. **[A screen is a function of its state](10-a-screen-is-a-function-of-its-state.md).** Why does every screen get one
    value, and why is "still loading" different from "nothing there"?
11. **[The flight of a photo](11-the-flight-of-a-photo.md).** How does a small
    square become a full-screen photo without a jump, a blink or a double
    image?

### Part 5: Proof

12. **[How we know it works](12-how-we-know-it-works.md).** Which test proves what, and what has no test
    proved yet?
13. **[The case of the blank screenshots](13-the-case-of-the-blank-screenshots.md).** What do two wrong explanations and
    one measurement teach about debugging?

### Part 6: The workshop

14. **[One toolchain everywhere](14-one-toolchain-everywhere.md).** How do a laptop and a CI server build the
    same app, and which version traps are on the way?
15. **[What is left out, and what comes next](15-what-is-left-out-and-what-comes-next.md).** What did we leave out,
    and what is already in place for it?

### Part 7: Changing a photo

16. **[An edit waits in the database](16-an-edit-waits-in-the-database.md).** What happens to a half-finished edit when Android
    ends the app, and how does a photo get saved completely or not at all?

### The making of

- **[The making of](making-of.md).** In which order was the app built, what broke on the way, and what did each problem
  teach?

### Appendices

- **[A. Code map](appendix-a-code-map.md).** Which chapter explains this source file? One row for every
  file, in the shape of the source tree.
- **[B. Decisions](appendix-b-decisions.md).** Which decisions give the app its shape, what was turned down, and why?

## Why this order

**The two kinds of data come before the screens,** because the screens are
made from them. Part 2 is where you are, Part 3 is what you see, and Part 4
puts them together. The flight closes Part 4 because it needs everything: two
screens, one photo and a back stack that moves.

**Proof comes after the app,** because a test means little until you know what
it protects. **The workshop comes last,** because someone who came to learn
how the app works can stop before it.

## Why a book and not a mirror of the source tree

A mirror, with one page per source file, answers "what is this file?". It
can't answer "why does a photo come back after the process dies?", because
that answer runs through files in several modules. Most files here are under
50 lines, so their pages would repeat the code.

The book explains ideas, and appendix A keeps the one good thing about a
mirror: start from any file and find its explanation.

## How each chapter is written

- It opens with **the idea**, in a sentence or two.
- It tells a story: the problem, what was built, what was turned down and why.
- It stands alone. What it needs from another chapter, it says again briefly.
- It shows a picture only where the steps explain more than words. The caption says what
  changes from step to step.
- It says how each claim was checked, and names what was not.
- It ends with where the code lives.
