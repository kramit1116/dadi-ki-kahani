# Progress

Done: milestones 1-6 (core, export, app, CI checks).

Known: not tried on a real phone or with a real person. TalkBack not tried. The exported page was tried in Chromium only.

CI run 51695682650 (2026-12-25, `0ea22cb`): build, lint and the on-phone test green (microphone at 0.89 of real time), but
`ci/phone.py` stopped at its first recording: nothing written, and its log said nothing useful. Probable cause, not proven:
the app's data had just been cleared and the script relied on `install -g` for the microphone. It now grants it outright,
says what was on screen and in the log, and runs all three scenarios even if one fails.

Run 51876934213 (2026-12-26, `67b8fe1`): everything green. Recording survived a kill, a call and a power cut
(`results/recovery.json`); the on-phone test passed and the pictures were looked at. After it, the book was drawn anew
(a quilt for a cover, one patch for each story, not broken over pages), tested in the session in `BookTest`; a second CI
push checked it with the real PdfDocument: run 51883975744 (`9ee27af`) is green and both book pages were looked at.
Next: review.

Review fixes (2026-12-26), all five important findings and 6 to 12, each with a test in `core/.../PromiseTest.kt` or
`session/.../PromiseTest.kt`:
- The asking stores the answer (`agreed`). Only a yes opens questions and copies; an unanswered asking asks again. A story
  that arrived in a copy counts as agreed (copies only hold such stories), until its asking is taken out here.
- Room is reckoned with what is already recorded; "could not be finished" is said, at every start, and never as
  "nothing was recorded". Recovery runs off the screen's thread. A full disk ends the recording even with the page gone.
- A long story draws at most six rows, with Play above the thread (looked at with 10 and 60 minutes, app and page).
- Joining moves my stories that their copy removed into the drawer. Also: missing sound is not counted as given, the
  photo survives the app being thrown away behind the camera, a zip is checked without unpacking it.
Not yet run: CI (the day's three pushes were used). Push `claude/build:claude/ci` on 2026-12-27 UTC or later; it is
the first build of these changes by the real Android plugin, lint and the on-phone test (edited for the new signatures).
Recheck 1 (2026-12-26): finding 13 fixed and tested. "They said no" deletes at once only the asking and one story told
today; anything more is asked about and goes to the drawer. An unanswered asking is no longer counted as a story.
CI on 2026-12-27: run 52033985174 (`7dc4b5c`) passed lint, the on-phone test, the kill and the call; the recording begun
straight after the power cut never started. Likeliest cause, not proven: Android redrew the page after the restart and
the press was lost (no microphone was opened, no error logged). `ci/phone.py` now waits for a still screen, presses
again if nothing was written, and records how often. Run 52035759844 (`2dc1211`) is green, first press each time.
Finding 14 closed. Next: recheck.
Recheck 2 (2026-12-27): 15 fixed (a no is recorded as `Quilt.no`, a yes carries `Story.answered`; tests in both join
orders and with a newer yes) and 16 fixed (a refused asking goes at once on any day; the count leaves out the drawer).
All core and session tests pass. CI not run for these (core and session work); push once at the end of polish.

Polish (2026-12-27): all ten of the Experience list and the small things of the rechecks (a brought-back story stays,
dates in words, the cover fills for any number of stories, impossible times refused). Questions that could be answered
with yes or no are turned; their Hindi is new and unchecked. Core and session tests pass; screens, book and page looked at.
CI run 52050784828 (2026-12-27, `0629462`) is green: release build, lint and the on-phone checks on the polish.
`results/recovery.json` and the README table are from this run. The pictures could not be downloaded here. Next: final.
