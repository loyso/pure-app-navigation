# Local setup: Linux builds, Android Studio edits

Everything builds on Linux, with the same Gradle and JDK as CI. Any x86_64
Linux works; on Ubuntu and Debian the script installs missing packages itself.
On Windows, that Linux is WSL2: Android Studio runs on Windows and opens the
project folder that lives in WSL2.

## 1. Linux

On a Linux machine, skip to step 2.

On Windows, in PowerShell:

```
wsl --install -d Ubuntu
```

Optional, in `%UserProfile%\.wslconfig`, so WSL2 shares the Windows network
and can reach the phone directly:

```
[wsl2]
networkingMode=mirrored
```

## 2. The repo

Clone into the Linux file system, such as `~/src`. In WSL2, a repo under
`/mnt/c` builds many times slower.

```
mkdir -p ~/src && cd ~/src
git clone https://github.com/loyso/pure-app-navigation.git
cd pure-app-navigation
```

## 3. The toolchain

```
scripts/setup-linux.sh
```

It checks first, and stops before downloading anything if the machine can't
take the tools:

- the CPU must be x86_64: Google ships the Android SDK tools for Linux only
  for that;
- JDK 21, `unzip` and `curl` must be there. With `apt` it installs what's
  missing, using `sudo`; without `apt` it names what to install.

Then it installs, and checks the checksum of each download:

- Gradle 9.9.4 into `~/.local/opt`, with `gradle` on the `PATH`;
- the Android SDK into `~/Android/Sdk`: command-line tools, platform 37.2 and
  platform-tools (`adb`).

It writes the variables to one file, `~/.config/android-dev-setup/env.sh`:
`ANDROID_HOME`, `JAVA_HOME` (JDK 21, even when another JDK is the default
`java`) and a `PATH` with `gradle`, `adb` and the SDK's `android` tool. It adds
each folder only once, so loading the file twice changes nothing.

Then it loads that file from the startup files your shell reads, with a short
block between `# android-dev-setup begin` and `end` lines:

- bash: `~/.bashrc`, for terminals that aren't login shells, such as VS Code's
  terminals in WSL2; and `~/.bash_profile`, `~/.bash_login` or `~/.profile`,
  whichever bash reads first, for login shells;
- zsh: `~/.zshenv`, which every zsh reads.

Every run first removes any earlier block from all these files, including
blocks written by older versions of the script or copied by hand, so there is
only ever one per file. Inside a Gradle project it also writes
`local.properties` with the SDK path. Nothing else is tied to this repo, so
the same setup serves every Android project.

Open a new terminal, then:

```
gradle check
```

## 4. Android Studio

On Linux, open the folder as usual and point Studio at the same Gradle and JDK.
On Windows with WSL2:

1. File, Open: `\\wsl.localhost\Ubuntu\home\<you>\src\pure-app-navigation`.
2. Settings, Build Tools, Gradle:
   - Gradle JDK: the WSL one, `/usr/lib/jvm/java-21-openjdk-amd64`.
   - Use Gradle from: Specified location, `/home/<you>/.local/opt/gradle-9.9.4`.
     The repo has no Gradle wrapper.
3. Sync. Studio runs Gradle inside WSL2 and reads the SDK path from
   `local.properties`. Keep that file: if Studio writes a Windows SDK path
   into it, run `scripts/setup-linux.sh` again.

## 5. The phone

On the phone, turn on Developer options, then Wireless debugging. In the Linux terminal:

```
adb pair <ip>:<pairing-port>
adb connect <ip>:<port>
gradle :app:installDebug
```

Both numbers come from the Wireless debugging screen on the phone.

To judge how smooth the app is, install the release build. A debug build of Compose drops frames that a release
build doesn't:

```
gradle :app:installRelease
```

It is signed with the debug key of your computer, so it replaces the debug build and keeps its data. That key is not for
publishing. The `pureapp-test://` links for testing open only in the debug build.

To check that the app survives the system killing it, grant full gallery access once, then:

```
scripts/process_death.sh
```

It opens a photo by link, swipes to the one beside it, kills the process the way Android does in the background, reopens the app and
checks that the same photo is back with the grid under it. It prints `OK` or the step that failed. It turns
the phone's animations off while it runs and puts them back afterwards. Pass a photo id as the first
argument to pick one; otherwise it takes the first photo in the gallery. With a single photo it says so and
leaves the swipe out.
