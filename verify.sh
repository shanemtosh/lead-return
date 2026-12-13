#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export TZ=UTC
for mode in baseline test; do
    mkdir -p build
    bash build.sh "$mode" | tee "build/$mode.log"
    grep -Fq 'LEAD RETURN: ALL CHECKS PASSED' "build/$mode.log"
done
version=$(python3 -c 'import json; print(json.load(open("main/resources/fabric.mod.json"))["version"])')
cd dist
jar="lead-return-${version}+26.4.jar"
sha256sum "$jar" > SHA256SUMS
if [[ $version = 1.0.0 ]]; then
    echo "91e70927fd24dde2de76416cb360f41cac9c3c0454ab632a6056887c6dff8cc7  $jar" | sha256sum -c -
fi
