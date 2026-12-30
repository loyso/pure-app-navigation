---
name: pr-description
description: Write a short pull request description. Use when opening a PR or rewriting a PR description.
---

# PR description

Say what the diff can't. The reader is an Android developer who is about to read the code.

- **Title:** what changes for the user or the developer.
- **Text:** a few sentences. What is different now, why, and what nobody has checked.
- Explain a decision only if a reviewer would ask about it.
- Leave out what the diff shows: files, code, tests, how it works step by step.
- Use simple English and exact names. No fillers, no story of the work.
- It stands alone: no other document or PR is needed to understand it.
- One PR, one thing. If the text needs headings, the PR is probably too big.

## Example

    Install the release build with one command

    `gradle :app:installRelease` now works. The release build had no signing key, so Gradle didn't offer the command.
    It uses the local debug key, so don't publish it.

    Not run on a device yet.
