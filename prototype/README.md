# Prototype

Two questions. `docs/design.md` says what they showed. Remove this folder when milestone 2 is done.

- **Can a recording be cut off anywhere and still be saved?** `cd aac && gradle --no-daemon -q installDist && ./build/install/aac/bin/aac some.aac out/` (make `some.aac` with `ffmpeg -i any.wav -ar 44100 -ac 1 -c:a aac -b:a 96k some.aac`). `src/main/kotlin/Aac.kt` is meant to be kept.
- **Is a folder with one page enough to keep a voice?** `cd page && npm ci && node make.mjs out`, then open `out/index.html` straight from the disk. The voice is a machine and the laugh is noise. Needs `espeak-ng` and `ffmpeg`.
