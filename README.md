# Dadi ki Kahani · दादी की कहानी

Keep your grandmother's stories, in her own voice, for the grandchildren she will never meet.

You sit together. The phone shows one question, "बारिश में घर की महक कैसी होती थी?", you press the button, put it down and listen.
Her voice is sewn across the screen as running stitch. Years later you open the story and she laughs before she answers, because
recording begins before the question does, and nothing is ever trimmed.

![A question; recording, with a small "and then?" after a long silence; listening, the thread sewn as far as she has spoken; the family tree](docs/pictures/app.jpg)

*These pictures are drawn by the test build with made-up people and a made-up voice.
The app has not been used on a real phone or by a real person yet.*

## What it does

- 150 questions in ten themes, about small things one can see or smell, each with what to ask next. Or your own. Hard days are offered only later, and marked.
- **Asking first:** a short page read aloud and answered on the recording. Recording it is not enough: somebody answers "did they say yes?", and without that yes no question can be recorded for that person and none of their stories goes into a copy. The app says so on the first page. If they say no, the asking and what was just said are deleted at once. If there is more of theirs, the app says how much and keeps it seven days, so that a slip of the thumb does not cost a voice. A no is written down with its time, goes with every copy, and is stronger than any yes given before it: joining an older copy does not turn it back into a yes. Only a yes answered after it counts.
- One touch records straight away when somebody has just begun to talk; say who it was afterwards.
- **Listening has the screen to itself:** the question, Play and the thread. Marks, words, the photo and the rest wait under one quiet line, or until the story has been heard to the end.
- Mark a moment ("the train story") and it becomes a knot in the thread, in the app, on the exported page and in the book. Add an old photo, write a few words of your own. A family tree you can hear.
- **Take a story back:** it waits seven days, then sound and words are gone, and old copies cannot bring it back. If a copy you join had taken a story out, yours is not destroyed: it moves to the same place, the app names it, and you can bring it back.
- For Magahi, Maithili, Bhojpuri, Santali and any tongue: nothing is transcribed or "cleaned". The voice is the record.

## It outlives the app

"Give someone a copy" writes an ordinary folder (or one zip):

    index.html        everyone and every story, opens by touching it, no internet, no app
    audio/001-sita.m4a
    photos/
    book.pdf          to print; each story has the number of its file
    stories.json      the same for a computer, and for joining collections
    README.txt        what this is, for somebody who finds it in forty years
    SHA256SUMS.txt    to see whether it is still whole

Every file is read back before the app says the copy is made. Another phone can join such a copy to its own.

![Four pages of the printed book: a cover sewn of one patch for each story, then each story on its own patch with its number, the question and her voice as stitches](docs/pictures/book.jpg)

*The book, with made-up people and a made-up voice.*

![The exported page in a browser: the family, and each story as a patch with its stitches and a player](docs/pictures/export.jpg)

## Never lose a recording

Sound goes to the disk frame by frame as plain AAC, forced out once a second, and becomes an `.m4a` only afterwards, without
encoding again. A recording that was cut off is finished at the next start.

## Get it

CI builds the APK: open the latest run of the **build** workflow and download `dadi-ki-kahani-apk` (kept 14 days). Android 8 or later.
It is signed with the build machine's throwaway key, so a later build cannot update it in place: **make a copy first**, uninstall, install, join the copy.
A release meant for keeping needs a signing key of your own.

No account, no ads, no internet permission, no cloud backup. When uninstalling, Android 10 and later offers to keep the data; do not count on it, keep copies.

## Limits

- About 43 MB an hour of talking.
- Hindi and English. The Hindi has not been checked by a second person ([what to check](docs/for-people.md)).
- The questions are written in Hindi and English, not in the other languages named.
- "Take this out" cannot reach copies already given away. The app says so.
- One family on one phone. No search.

## Build and test

Without the Android SDK (JDK 21 and Gradle 8.14): the whole app is compiled against a full Android jar and driven by Robolectric.

    cd session && gradle --no-daemon :core:test :app:test     # screenshots land in app/build/shots
    ci/check-page.sh                                          # the exported page in Chromium (espeak-ng, ffmpeg, Playwright)

With the Android SDK: `./gradlew :core:test :app:assembleRelease`. On an emulator with the debug APK: `python3 ci/phone.py app/build/outputs/apk/debug/app-debug.apk`.

## How it is made

`core/` is plain Kotlin: the sound file, the collection, joining, the copy and its page, the questions, the tree. `app/` is plain
Android views, no AndroidX. Why it is this way: [docs/design.md](docs/design.md). Credits: [CREDITS.md](CREDITS.md). Licence: MIT.

## Measured

| What | Result | From |
|---|---|---|
| A recording cut at 3,000 random places | every whole frame (23 ms) kept, none made up | `core/src/test/kotlin/dadi/core/AacTest.kt` |
| The exported page from the disk: axe at three widths, 200% text, playing | no violations, no sideways scroll, no network | [results/page.json](results/page.json) |
| Killed outright while recording, screen off (Android emulator) | 27.3 s on disk the moment before, 27.4 s kept | [results/recovery.json](results/recovery.json) |
| Power cut while recording (the kernel restarted) | 30.5 s on disk, 30.0 s kept: about half a second lost (an earlier run lost none); the next recording starts | [results/recovery.json](results/recovery.json) |
| A phone call in the middle | nothing written during the call, a mark left where it was, the story goes on | [results/recovery.json](results/recovery.json) |

An emulator hears silence, and none of this has been tried on a real phone.
