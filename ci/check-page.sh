#!/bin/bash
# The exported page, checked in a browser: voices -> recordings -> export -> Chromium. Needs espeak-ng, ffmpeg, Node and Playwright.
set -euo pipefail
cd "$(dirname "$0")/.."
voices="$PWD/core/build/voices"
python3 ci/sample.py "$voices"
(cd session && DADI_VOICES="$voices" gradle --no-daemon -q :core:test --tests dadi.core.SampleTest --rerun)
(cd core/build/sample && sha256sum --quiet -c SHA256SUMS.txt)
(cd ci/page && { [ -d node_modules ] || npm ci --silent; })
node ci/page/check.mjs core/build/sample shots/page results/page.json
