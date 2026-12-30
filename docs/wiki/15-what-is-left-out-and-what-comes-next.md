# 15. What is left out, and what comes next

**The idea:** leaving something out is a decision, and it deserves a reason. **A good design
says where the missing part would go, without building it.**

A small app can be small because it is unfinished, or because someone chose. This chapter
is the list of choices, and of what is already in place for each of them.

## What was left out

| Left out | Why | What is already there for it |
|---|---|---|
| Loading a huge gallery in pieces | it needs a second kind of list with its own rules | the photos come from a database, which can hand them out in pages |
| Video | a phone has only a few video decoders, and each needs a strict owner | every open photo already has a view model of its own that is told when it ends |
| Cards that can be removed | a card can disappear with all its photos | each stored photo knows the storage it came from |
| A server | there is none to talk to | sources write to the database, and screens read only from it. A server would be one more source |
| Editing | showing photos came first, and an editor still needs a design | the back stack and the database both survive the end of the process |
| One module per feature | it helps large teams and long builds, and there are two screens | routes are plain values, and each feature registers its own screens |
| Two panes on a tablet | one more layout to design and test | the back stack is a list, and a wide screen could show its last two items |

**None of these needs the design to be turned over.** That was the test for each decision
in the earlier chapters. If a wish on this list had required a rewrite, the design
would have been wrong, and not the wish.

The third column is worth a warning, though. "Already there" means that nothing stands in
the way. It doesn't mean that anything has been tried.

A longer list, with an order and with what each part still needs, is kept in
[Potential future developments](../potential-future-developments.md).

## The first thing to change a photo

One missing part is interesting enough to be explained, because it would use every idea in this
book: a simple crop editor, opened by a button on the photo, with Save and Cancel.

The app only shows photos today. An editor has something to lose. Android may end the process while the
user is cropping, and a crop that lives in memory is gone.

The idea is the same as always: **what has to survive becomes data.** The back stack already remembers that the user is in
the editor. An unfinished crop would be a draft in the database, in a store called
`ContinuationStore`. The app would create it when an edit starts, keep it up to date, and delete it after Save or
Cancel. After a restart the editor would read it and go on.

**Chapter 5 says that a back stack is a paused function in the form of data.** The store would hold the
other half: the function's local variables.

None of this is designed yet, and the open questions are on the page of
[potential future developments](../potential-future-developments.md#1-a-crop-editor).

## Known and still open

Some things are in the app now and could be better:

- **Names for people who can't see the photo.** "Photo 42" says that there is a photo and
  not what is in it. The date would already help.
- **Links that open the app directly.** Android opens a web link in an app without asking
  only after the owner of the site has confirmed the connection. The address in this app is
  an example, so nobody can.
- **A key that nobody uses.** The key for flying things has a second role for a frame around
  a photo. No screen has such a frame.

## What only a phone can tell

Everything that could be proved on a computer has been tried there. These questions are
left for someone who holds a phone:

1. Does the flight look like one object that moves, and does the back swipe follow the
   finger?
2. Does the app come back to the same photo after Android has ended it? The script asks this
   question and answers it in a minute.
3. What happens after refusing access twice, and after closing the first dialog without an
   answer?
4. How long is the first start with a gallery of ten thousand photos?
5. Does anything go blank after opening and closing forty photos in a row?
6. Is a swipe to the next photo easy to tell from the back swipe at the edge of the screen?

**A list like this is a result, too.** It is short, each question has a clear answer, and
nobody has to look through the project to find out what is still unknown.

## If you build something like it

Little of this book is about photos. For another app, these are the parts to take along:

- **Write down where the user is as a list of small values.** Links, back, and survival
  after a kill all follow from it.
- **Keep one place that the screens read from,** and let everything else write to it.
- **Give each screen one value that says everything,** and different names for "nothing",
  "not yet" and "couldn't".
- **Keep the rules away from the platform,** so that they can be checked in milliseconds.
- **For every claim, ask how you know.** Where the answer is "I don't", write that down as
  well.

## Where it lives

| Piece | File |
|---|---|
| The storage that a photo came from | `core/db/.../MediaRow.kt` |
| Routes, where an editor would get its own | `core/nav/.../Route.kt` |
| The key with its second role | `core/model/.../PhotoTransitionKey.kt` |
| The questions for a phone, as far as a script can ask them | `scripts/process_death.sh` |
