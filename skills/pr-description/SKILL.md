---
name: pr-description
description: Write a pull request description in the style of an Android developer blog post, short and in simple English. Use when opening a PR or rewriting a PR description.
---

# PR description

Write the description like a short post on an Android developer blog. The reader is a developer who knows the platform but
not this change. They read it once, before the diff.

## Structure

Use these parts in this order. **Leave out every part that has nothing to say.** A small PR needs only the first two or
three.

| Part | What it says |
|---|---|
| Title | What changes for the user of the app or for its developer |
| Opening | One to three sentences: what this PR does, and why anyone would want it |
| Problem | What went wrong or was missing, and what the user or developer saw |
| Cause | Why it happened, and how you found it if that teaches something |
| Change | What is different now, and why this way. Name a rejected option only if a reader would ask about it |
| Testing | What was run, what it proves, and whether the new test fails without the change |
| Limits | What it costs, what is still open, what nobody has checked |
| Takeaway | One sentence that helps in other projects. Only if there is a real one |

- **Short description:** plain paragraphs, no headings.
- **More than about 150 words:** a `##` heading for each part. A heading can name the subject, such as "Why the tap was
  lost", instead of the part.
- **Usual length:** 50 to 300 words.

## Language

- Use short sentences and common words. Write "we" for the people who made the change.
- Use exact names for APIs, classes and commands, in backticks: `NavDisplay`, `performClick()`.
- Give numbers with units: "for about one second", not "for a while".
- Show code when it is faster than words: one snippet, up to about ten lines.
- Use a table to compare cases, and a picture or a recording when the change is about motion or layout.
- No jokes, no metaphors, no slogans. Use bold only for names in a list or for one key fact.
- Say what you know and what you assume. "Not tested on a device" is useful.

## Rules

- **It stands alone.** The reader needs no other document, no section number and no earlier PR. A link can add detail, but
  the text must work without it.
- **No questions to the reader** and no homework.
- **No list of changed files.** The diff shows them.
- **No story of the work,** such as retries or tool problems. Keep an investigation only when it explains the cause.

If the repository has a title format or a PR template, keep it and use this structure inside it.

## Example: a small change

```
Install the release build with one command

`gradle :app:installRelease` now works. Before, the release build had no signing key, so Gradle didn't offer the command.

A debug build of Compose drops frames that a release build doesn't, so you need the release build to judge how smooth the
app is. It is signed with the local debug key. Don't publish it with that key.

The release build compiles and carries the debug key. We haven't run it on a device yet.
```

## Example: a bug fix, before and after

Before:

```
**Idea:** a screen that is leaving is still in the way. After Back, the photo screen kept lying over the grid and caught
every touch. Now it lets go as soon as it starts to leave.

**The fix.** A leaving photo screen has no area to touch. Its layer is clipped to nothing, and a finger can't hit what is
clipped away.
```

The reader learns the idea, but not which API is involved, how long the bug lasts or why the tests passed.

After:

```
Fix lost taps on the grid after going back from a photo

A tap on the grid right after Back did nothing. Now it opens the photo.

## Why the tap was lost

`NavDisplay` keeps the leaving screen on top until its animation has settled. The photo reaches its cell in about 0.3
seconds, but the springs keep settling for almost a second more. During that time the viewer is invisible, and its
`HorizontalPager` takes every touch.

## The change

The viewer is clipped to an empty shape while it leaves, so it can't be hit:

    Modifier.graphicsLayer {
        clip = !touchable
        shape = Nowhere
    }

The photo is still drawn, because it is in the overlay of `SharedTransitionLayout`.

## Testing

The old test used `performSemanticsAction(OnClick)`, which skips hit testing, so it passed with the bug. It now uses
`performClick()` and fails without the fix. We haven't checked the fix on a device yet.

## Limits

An error message in the viewer now disappears at once on Back instead of fading out.

**Takeaway:** use real touch input in tests when screens overlap.
```

## Before you publish

1. Read only the title and the opening. They should be enough to decide whether to read on.
2. Remove each sentence that the reader wouldn't miss.
3. Check every name, number and command against the code.
