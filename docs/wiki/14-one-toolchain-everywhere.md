# 14. One toolchain everywhere

**The idea:** "it works on my machine" is a sentence about the machine. **If every machine
has the same tools in the same versions, it becomes a sentence about the code.**

Three kinds of machine build this app: a laptop, a server that checks every change, and
temporary machines in the cloud. They run the same command, `gradle check`, and it has
to mean the same thing on all of them.

## One command

`gradle check` compiles everything, the release build included, and stops at any Kotlin warning. It runs all the fast tests, compares the saved pictures
and lets Android's code checker look for mistakes. There is no second, longer list of
things to remember before a change is sent. **A check that has to be remembered will be
forgotten.**

The only thing it leaves out is the test on an emulator, which needs special hardware and
twice the time.

## Few files, and each one earned

A new Android project usually starts with a template: dozens of files, most of them never
read. Here the build started with one module, one build file and a handful of lines. The
rest came when something needed it. The list of versions, for example, arrived together
with the second module, because one module has nothing to share.

The Gradle wrapper is missing on purpose. It is a small program that most projects carry
along, and it downloads the right version of Gradle. That is useful, and it is also a
binary file and two long scripts in every project. Here the version is written down in the
setup script, in the server's settings and in the rules for contributors, and everyone
installs it once.

**That choice has a price:** three places have to change together when Gradle is updated.
For one project with few people it is a fair trade. For a large team the wrapper is the
better answer.

## One script for a new machine

A script turns a fresh Linux into a machine that can build the app. It installs Gradle
and the Android tools, and its rules are worth copying:

- **Check first, then touch.** If the processor or a missing package makes it hopeless, it
  stops before the first download.
- **Trust nothing that was downloaded.** Every file is compared with a known fingerprint.
- **Running it twice changes nothing.** So nobody has to know whether it ran before.
- **Clean up after yourself.** Each run removes what older versions of the script had
  written.

On Windows, the Linux inside it (WSL2) does all the building, and Android Studio is only
the editor. The other choice was to let Studio build on Windows. Then there would be two
toolchains to keep equal, and one day they wouldn't be.

## The terminal that didn't know Gradle

The first real run of that script installed everything and reported success. Then the
terminal said that it had never heard of `gradle`.

A shell reads one file when you log in, and another when you just open a window. The
script had written to the first. The editor's terminal reads the second.

**The script had been tested, but only in the kind of shell its author had thought of.**
Now the settings are in one file that both startup files load. It was tested again with
every kind of shell, including a home folder in the exact broken state.

## The checking server

Every proposed change is checked before it is merged, and the main branch is checked again
after the merge. The second run looks unnecessary, and it isn't:

- Two changes can each be fine and still break something together.
- A change may be merged before its own check has finished. Then the run on the main branch
  is the one that tells.

A change that touches only text runs no check at all, because there is nothing to build.
The emulator runs only after a merge. It takes twice as long as all the other tests together,
and a merge is where it tells the most.

**When a check fails, it has to leave something to look at.** A failed run keeps its reports
and pictures for a week. Chapter 13 shows why.

## Traps on the way

Versions of libraries work together until they don't. These cost the most time, and most
error messages pointed somewhere else:

| What happened | Why | What helped |
|---|---|---|
| Downloads failed on the server, again and again, for one file | the file has 165 MB, and Maven Central limits downloads per address; servers in the cloud share addresses | a mirror for this one file, and no fallback |
| Hilt couldn't read the compiled Kotlin code | Kotlin was one version newer than Hilt could read | a newer copy of the reader beside it |
| Compose refused the Android version | it wanted Android 37.1, and "37" means 37.0 | asking for the smaller number too |
| `kotlin("test")` worked in one kind of module only | plain modules choose the test library themselves, Android modules don't | naming the library |
| The build ran out of memory | the default for the part that holds classes was too small | a larger limit in one line |
| The emulator "couldn't start", without a reason | the server's disk was full of unused tools | deleting them first |
| Android's code checker crashes now and then | a mistake in the tool, not in the app | running it again |

The emulator's case is typical. The message was empty, and the real one was three levels
down, in the emulator's own log. **Before looking for a solution, find the first program
that complained.**

## How it was checked

- The setup script ran in empty home folders with different shells, after an older version
  of itself, twice in a row, and on machines it has to refuse. It has also set up one real
  laptop.
- The mirror was tried with an empty cache, so nothing could come from an old copy.
- The emulator run was tried twice before it was switched on.
- **Not checked:** Linux systems other than Ubuntu.

## Where it lives

| Piece | File |
|---|---|
| Every version, once | `gradle/libs.versions.toml` |
| The modules, and where libraries come from | `settings.gradle.kts` |
| The app's build, and the pictures' own process | `app/build.gradle.kts` |
| A new machine | `scripts/setup-linux.sh`, `docs/dev-setup.md` |
| The checking server | `.github/workflows/check.yml` |
