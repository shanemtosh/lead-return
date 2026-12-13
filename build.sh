#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
python3 fetch.py
mkdir -p dist
assemble() {
  local kind=$1 target=$2 cls
  cls=$(mktemp -d build/classes.XXXXXXXX)
  javac --release 25 -proc:none -cp 'build/*:build/compile/*' -d "$cls" "$kind"/*.java
  jar --create --file "$target" --date=2026-12-08T10:00:00Z --no-manifest -C "$cls" . -C "$kind/resources" .
  rm -r "$cls"
}
mod=dist/lead-return-1.0.0+26.4.jar
assemble main "$mod"
if [[ ${1:-} = test || ${1:-} = baseline ]]; then
  temp=$(mktemp -d build/test.XXXXXXXX)
  trap 'rm -r "$temp"' EXIT
  mkdir "$temp/mods"
  baseline=false
  if [[ $1 = baseline ]]; then baseline=true; else cp "$mod" "$temp/mods/"; fi
  assemble test "$temp/mods/test.jar"
  (cd "$temp" && java -Dtest.baseline="$baseline" -Xmx1400m -XX:ActiveProcessorCount=3 -cp '../*' net.fabricmc.loader.impl.launch.knot.KnotServer nogui)
fi
