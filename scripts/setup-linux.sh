#!/usr/bin/env bash
set -euo pipefail

GRADLE_VERSION=9.9.4
GRADLE_SHA256=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b
CMDLINE_TOOLS_ZIP=commandlinetools-linux-17093898_latest.zip
CMDLINE_TOOLS_SHA256=c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3
ANDROID_PACKAGES=("platforms;android-37.2" "platform-tools")
JDK_APT_PACKAGE=openjdk-21-jdk-headless
MARKER=android-dev-setup
OLD_MARKER=purenav-setup

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CACHE="$HOME/.cache/$MARKER"
OPT="$HOME/.local/opt"
BIN="$HOME/.local/bin"
SDK="$HOME/Android/Sdk"
ENV_FILE="$HOME/.config/$MARKER/env.sh"
STARTUP_FILES=(.profile .bash_profile .bash_login .bashrc .zprofile .zshrc .zshenv)

step() { printf '\n== %s\n' "$*"; }
fail() { printf 'error: %s\n' "$*" >&2; exit 1; }
has() { command -v "$1" >/dev/null 2>&1; }

as_root() {
  if [[ $(id -u) == 0 ]]; then "$@"; else sudo "$@"; fi
}

jdk21_home() {
  local java_bin home
  if has java && java -version 2>&1 | grep -q 'version "21'; then
    java_bin="$(readlink -f "$(command -v java)")"
    home="${java_bin%/bin/java}"
    if [[ -x $home/bin/javac ]]; then printf '%s' "$home"; return; fi
  fi
  for home in /usr/lib/jvm/*; do
    [[ -x $home/bin/javac ]] || continue
    if "$home/bin/java" -version 2>&1 | grep -q 'version "21'; then readlink -f "$home"; return; fi
  done
}

startup_files() {
  case "$(basename "${SHELL:-bash}")" in
    zsh) printf '%s\n' "$HOME/.zshenv" ;;
    bash)
      if [[ -f $HOME/.bash_profile ]]; then printf '%s\n' "$HOME/.bash_profile"
      elif [[ -f $HOME/.bash_login ]]; then printf '%s\n' "$HOME/.bash_login"
      else printf '%s\n' "$HOME/.profile"
      fi
      printf '%s\n' "$HOME/.bashrc" ;;
    *) printf '%s\n' "$HOME/.profile" ;;
  esac
}

remove_blocks() {
  local file=$1
  [[ -f $file ]] || return 0
  awk -v begin="# $MARKER begin" -v end="# $MARKER end" -v old="# $OLD_MARKER" '
    $0 == begin { skip = 1; next }
    skip && $0 == end { skip = 0; next }
    skip { next }
    $0 == old { drop = 2; next }
    drop > 0 && /^export / { drop--; next }
    { drop = 0; lines[++n] = $0 }
    END {
      while (n > 0 && lines[n] == "") n--
      for (i = 1; i <= n; i++) print lines[i]
    }
  ' "$file" > "$file.tmp"
  mv "$file.tmp" "$file"
}

fetch() {
  local url=$1 sha=$2 file="$CACHE/$(basename "$1")"
  mkdir -p "$CACHE"
  if [[ ! -f $file ]]; then
    curl -fL --retry 3 -o "$file.part" "$url"
    mv "$file.part" "$file"
  fi
  echo "$sha  $file" | sha256sum -c --quiet - || { rm -f "$file"; fail "checksum mismatch: $url"; }
  printf '%s' "$file"
}

step "Checks"
[[ $(uname -s) == Linux ]] || fail "this script is for Linux, including WSL2"
[[ $(uname -m) == x86_64 ]] || fail "the Android SDK tools for Linux run only on x86_64, not $(uname -m)"
in_repo=false
[[ -f $REPO/settings.gradle.kts ]] && in_repo=true
if $in_repo && [[ $REPO == /mnt/* ]]; then
  echo "warning: the repo is on the Windows drive; clone it inside WSL (for example ~/src) for fast builds" >&2
fi

JDK_HOME="$(jdk21_home || true)"
missing=()
[[ -n $JDK_HOME ]] || missing+=("JDK 21")
has unzip || missing+=("unzip")
has curl || missing+=("curl")

if (( ${#missing[@]} )); then
  has apt-get || fail "install these with your package manager, then run this again: ${missing[*]}"
  step "Installing with apt: ${missing[*]}"
  packages=()
  for item in "${missing[@]}"; do
    if [[ $item == "JDK 21" ]]; then packages+=("$JDK_APT_PACKAGE"); else packages+=("$item"); fi
  done
  as_root apt-get update
  as_root apt-get install -y "${packages[@]}"
  JDK_HOME="$(jdk21_home || true)"
  [[ -n $JDK_HOME ]] || fail "JDK 21 is still missing after apt"
fi
echo "JDK 21: $JDK_HOME"

mapfile -t TARGETS < <(startup_files)
case "$(basename "${SHELL:-bash}")" in
  bash|zsh|sh|dash) ;;
  *) echo "warning: $SHELL may not read ${TARGETS[*]}; source $ENV_FILE from its own startup file" >&2 ;;
esac

step "Gradle $GRADLE_VERSION"
if [[ -x $OPT/gradle-$GRADLE_VERSION/bin/gradle ]]; then
  echo "already installed"
else
  zip=$(fetch "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" "$GRADLE_SHA256")
  mkdir -p "$OPT"
  unzip -q -o "$zip" -d "$OPT"
fi
mkdir -p "$BIN"
ln -sf "$OPT/gradle-$GRADLE_VERSION/bin/gradle" "$BIN/gradle"

step "Android SDK"
if [[ -x $SDK/cmdline-tools/latest/bin/android ]]; then
  echo "command-line tools already installed"
else
  zip=$(fetch "https://dl.google.com/android/repository/$CMDLINE_TOOLS_ZIP" "$CMDLINE_TOOLS_SHA256")
  rm -rf "$SDK/cmdline-tools/latest" "$CACHE/cmdline-tools"
  unzip -q -o "$zip" -d "$CACHE"
  mkdir -p "$SDK/cmdline-tools"
  mv "$CACHE/cmdline-tools" "$SDK/cmdline-tools/latest"
fi
JAVA_HOME="$JDK_HOME" "$SDK/cmdline-tools/latest/bin/android" --no-metrics --sdk="$SDK" sdk install "${ANDROID_PACKAGES[@]}"

step "Environment in $ENV_FILE"
mkdir -p "$(dirname "$ENV_FILE")"
cat > "$ENV_FILE" <<ENV
export ANDROID_HOME="$SDK"
export JAVA_HOME="$JDK_HOME"
for dir in "$SDK/cmdline-tools/latest/bin" "$SDK/platform-tools" "$BIN"; do
  case ":\$PATH:" in
    *":\$dir:"*) ;;
    *) PATH="\$dir:\$PATH" ;;
  esac
done
unset dir
export PATH
ENV
cat "$ENV_FILE"

block="# $MARKER begin
[ -f \"$ENV_FILE\" ] && . \"$ENV_FILE\"
# $MARKER end"
for file in "${STARTUP_FILES[@]}"; do
  remove_blocks "$HOME/$file"
done
for file in "${TARGETS[@]}"; do
  printf '\n%s\n' "$block" >> "$file"
  echo "sourced from $file"
done
if $in_repo; then
  echo "sdk.dir=$SDK" > "$REPO/local.properties"
fi

step "Done"
echo "Open a new terminal. In any Android project: gradle check, or ./gradlew check where the project has a wrapper."
