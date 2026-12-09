#!/usr/bin/env bash
# Downloads the OFL fonts used by the app into res/font (run in CI before Gradle; needs network).
set -euo pipefail
dir="app/src/main/res/font"; lic="app/src/main/assets/licenses"
mkdir -p "$dir" "$lic"
base="https://raw.githubusercontent.com/google/fonts/main/ofl"
get() { curl -fsSL --retry 3 -o "$2" "$base/$1"; }
get "doto/Doto%5BROND,wght%5D.ttf" "$dir/doto.ttf"
get "spacemono/SpaceMono-Regular.ttf" "$dir/space_mono.ttf"
get "spacemono/SpaceMono-Bold.ttf" "$dir/space_mono_bold.ttf"
get "inter/Inter%5Bopsz,wght%5D.ttf" "$dir/inter.ttf"
get "doto/OFL.txt" "$lic/doto-OFL.txt"
get "spacemono/OFL.txt" "$lic/spacemono-OFL.txt"
get "inter/OFL.txt" "$lic/inter-OFL.txt"
ls -l "$dir"
