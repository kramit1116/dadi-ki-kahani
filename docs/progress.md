# Progress

Done: milestones 1-6 (core, export, app, CI checks).

Known: not tried on a real phone or with a real person. TalkBack not tried. The exported page was tried in Chromium only.

CI run 51695682650 (2026-12-25, `0ea22cb`): build, lint and the on-phone test green (microphone at 0.89 of real time), but
`ci/phone.py` stopped at its first recording: nothing written, and its log said nothing useful. Probable cause, not proven:
the app's data had just been cleared and the script relied on `install -g` for the microphone. It now grants it outright,
says what was on screen and in the log, and runs all three scenarios even if one fails.
