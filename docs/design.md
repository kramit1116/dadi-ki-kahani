# Design: Dadi ki Kahani

Hindi name **दादी की कहानी**. Keep your grandmother's stories, in her own voice, for the grandchildren she will never meet.

## Who it is for

**Pihu**, 28, home for four days. She has meant to do this for years. She does not know how to begin, and is a little afraid that it will look like saying goodbye.

**Her grandmother**, 85, who says "what is there to tell?", speaks Magahi, and has never seen her language written on a telephone. She will not touch the phone. She must feel that somebody is listening, not that something is recording.

**And someone in forty years**, who never met either of them. They have no app, no account, perhaps no Android. They have a folder.

The third person decides every quarrel about how this is built.

## The moment

You open an old recording, and she laughs before she answers.

The laugh is there because of three rules, and they are the heart of the app:

1. **Recording begins before the question is asked.** The question appears *after* the red thread has started to run. So the asking, the "अरे!", the laugh, are all in it.
2. **Nothing is ever trimmed, levelled away, or called silence.** No "remove pauses", no "clean up". The app never says a recording is too long, too quiet or empty.
3. **Listening begins at the first second.** Not at "the good part". Marks lead to moments, but the plain touch always starts at the beginning.

## Its look: a voice is a thread

In Bihar, grandmothers have long sewn old saris into quilts for newborn children with plain running stitch, and told their lives on them: *sujani*
([Wikipedia](https://en.wikipedia.org/wiki/Sujini_embroidery), [the government's handicrafts portal](https://handicrafts.gov.in/crafts/All_Crafts/According_to_list_of_crafts/Textile/Embroidery/Sujini_Embroidery_Work_of_Bihar/Sujini_Embroidery_Work_of_Biharwebpage.html); both read only through a search). Old cloth, made into something for a child who is still to come. That is this app.

So **her voice is drawn as running stitch**, eight stitches to a second. A loud moment is a tall stitch, a quiet one short, silence a small flat stitch that goes on. Every story is a patch of old cloth. While it plays, the thread is sewn stitch by stitch in its colour. While you record, you see it being sewn, which is also the honest answer to "is it recording?".
All stories together are the quilt.

![The exported page: a family tree sewn with a dashed thread, and three patches; in the first the red thread has followed the voice as far as the second row](pictures/export.jpg)

This is drawn from a real sound file by the prototype (a machine's voice, and noise for the laugh). We take the *stitch* from the craft and leave its figures and patterns alone: they belong to the women who draw them. `CREDITS.md` names the craft and says that this is not sujani work.

| Role | Colour |
|---|---|
| Ground, like an unbleached sheet | `#e0d3b8` |
| Patches of old cotton | `#f1e4cb` `#e9dcc6` `#f3e8d6` `#e6dfc9`, with a weave one can hardly see |
| Threads: madder, indigo, turmeric, leaf | `#a83a2c` `#27466b` `#b5750f` `#3f6146` |
| Thread not yet sewn (chalk) | `#b9a27a` |
| Words / quieter words | `#2b2320` / `#5a4a40` |

- Turmeric and chalk are for thread and large figures, never for reading text (too pale: check each pair for AA).
- Each speaker has one thread colour and one cloth, always with their name: never told by colour alone.
- Type: **Tiro Devanagari Hindi** (OFL, `@fontsource/tiro-devanagari-hindi` 5.3.1, both scripts), one weight, as in a printed book. Large: 19 px and up. Santali's own script, Ol Chiki, is missing in it: add Noto Sans Ol Chiki (OFL) for what people type.
- No tape recorder, no microphone picture, no sepia, no hearts, no "memories". Movement: the thread, and nothing else. With reduced motion the row is sewn at once.
- Sound of its own: none. The app is silent, so that hers is the only voice in it.

## How it works

### Sitting down together

1. **Who will speak?** Name, what the family calls them, year of birth if known, a photo if there is one, and the language: मगही, मैथिली, भोजपुरी, संथाली, हिन्दी, English, or one's own word for it.
2. **Asking first.** A page to be read aloud, short, with the phone already recording: "We would like to keep your stories for the children, and for those still to come. They stay on this phone. We will give copies only to family. You can say at any time: take that one out. Is that all right?" Her answer, in her voice, is **patch 0**. No box to tick, no signature.
   If she says no, "Not today" is a large button, and the app says: "That is all right. Sit with her."
   Until a person has a patch 0, no other question can be recorded for them.
3. **Is the voice clear?** The stitches of patch 0 show it. If they are hardly there, one line: "Put the phone a little nearer, on something soft."

### One question

The screen has the question, in very large type, and one round button. Below, small: "another question", "our own question".

- Touch the button: the thread begins to run, a short shake of the phone, and **one second later** the question comes up from pale to dark. Put the phone down. The screen dims, but the thread still moves. Everything is large enough to press without looking for it.
- After a long silence (12 seconds) one small line appears and goes: "और फिर?" · "And then?", "Who else was there?", "What did it smell of?" It is for the grandchild's eyes and makes no sound. Between them, nothing: silence is where the second story is.
- **"That was it"** ends it (a second touch confirms with "Keep on" beside it). Then not a menu but the next question, chosen near to this one, and "Enough for today".
- "Mark this" while listening *or* recording, one touch; name it later ("the train story").
- A story may be told without a question: "She has just begun to talk" is always on the first page. **One touch from opening the app to recording**, no setting up; who it was can be said afterwards. (Patch 0 is then asked for before the next one.)

### The questions

About 150 in ten themes. They are the character of the app; write them with more care than any code. Rules: about one small thing that can be seen, smelt or held, never "tell me about your life"; none that can be answered with yes; none that assume a husband, children, school, wealth, a religion, or that she could read; hard things may be asked, gently, and are marked
"only if it feels right"; Hindi first, as one would say it at home and not in an office, with तुम or आप chosen once for each person. Each says in one line what to ask next. In every theme the first three are easy.

| Theme | Some of them |
|---|---|
| **घर** The house | बारिश में घर की महक कैसी होती थी? · What did the house smell like in the rain? — रात को कौन कहाँ सोता था? · Who slept where at night? — कौन-सा दरवाज़ा सबसे ज़्यादा चरमराता था? · Which door creaked the most? |
| **रसोई** The kitchen | चूल्हे पर सबसे पहले क्या चढ़ता था? · What went on the fire first? — ऐसा क्या बनता था जो अब कोई नहीं बनाता? · What was cooked that nobody cooks now? — किससे छिपाकर क्या खाया? · What did you eat in secret, and who from? |
| **बचपन** Being small | किस पेड़ पर चढ़ते थे? · Which tree did you climb? — किस बात पर सबसे ज़्यादा डाँट पड़ी? · What were you scolded for the most? — कौन-सा खेल था जो अब कोई नहीं खेलता? · What did you play that nobody plays now? |
| **रास्ते** Going away | पहली बार रेल में कब बैठीं/बैठे? · When were you first on a train? — घर से निकलते समय पोटली में क्या था? · What was in your bundle when you left home? |
| **काम** Work | हाथों ने सबसे पहले कौन-सा काम सीखा? · What was the first work your hands learned? — पहली कमाई का क्या किया? · What did you do with the first money you earned? |
| **लोग** People | आपकी दादी की आवाज़ कैसी थी? · What was *your* grandmother's voice like? — घर में सबसे ज़्यादा कौन हँसाता था? · Who made everyone laugh? |
| **त्योहार और गीत** Feasts and songs | वह गीत जो माँ काम करते हुए गाती थीं, थोड़ा सुनाइए · Sing a little of what your mother sang at work — किस दिन नए कपड़े मिलते थे? · On which day were there new clothes? |
| **मुश्किल दिन** Hard days (only if it feels right) | जिस साल सब कुछ कम था, तब घर कैसे चला? · The year there was little of anything, how did you manage? — किसकी याद अब भी आती है? · Whom do you still miss? |
| **बोली** Our words | कौन-सा शब्द सिर्फ़ हमारे घर में बोला जाता है? · Which word is only said in our house? — ग़ुस्से में क्या कहती थीं/कहते थे? · What did they say when they were angry? |
| **जो आएँगे** For those to come | जो बच्चा अभी पैदा नहीं हुआ, उसे क्या बताएँगी/बताएँगे? · What would you tell a child who is not born yet? — आपका नाम किसने रखा? · Who gave you your name? |

The last theme is not offered before ten stories have been told. "Our words" is the one to put forward for languages that are seldom written down.
All the Hindi above is mine and unchecked: `docs/for-people.md` must list it.

### Listening

The quilt: patches in the order they were told, a filter by person or theme, no search field before there are 20. Touch a patch: it fills the screen, an old photo beside it if there is one, and plays. Touch any stitch to hear from there. A photo can have its own story: "Who is in this picture?" is a question like the others, with the photo in place of the words.

**The tree that can be heard.** Rows by generation, joined by dashed thread. Touch a person: their name, and their voice, from the beginning of a story *they* told that the family has chosen (at first: patch 0, because it begins with a name and a yes). Those who are gone and were never recorded have a dashed edge; touching them plays what others tell about them. For a screen reader it is a nested list.

### Taking a story back

On every patch: "Take this out". It asks once, in the words of patch 0, waits seven days in a drawer (it may have been a slip), and is then gone, sound and words. Only its number remains, without a name, so that it does not come back when an old copy is joined in. And it says the truth: "Copies you have already given away still have it. Ask them too."
Gentler: "Not in the copies" keeps a story on this phone only.

## It must outlive the app

The export is the main thing we make. The app is how one fills it.

```
Sita-Devi-2026-12-24/
  index.html            the whole page: words, tree, quilt, stitches, letters. Opens by touching it, no internet
  audio/001-sita.m4a    ordinary sound files, numbered, that any player opens
  photos/…              ordinary pictures
  book.pdf              A4, to print
  stories.json          the same, for a computer, and for joining collections
  README.txt            what this is, in Hindi and English, for somebody who finds it in forty years
  SHA256SUMS.txt        to see whether it is still whole
```

- `index.html` has everything in it except sound and pictures, the type too: pages opened from a disk may not read other files. Without JavaScript it is still whole: names, words, stitches and the browser's own players.
- **The code in the book is a number,** large, beside each story: "7". One finds 7 on the page, in the app, or as the file `007-…`. The brief says "a code next to each story". A square code would have to hold an address, and a folder has none. If the family has put the folder somewhere on the web and types that address, *then* squares with `address#7` are printed as well. That is an extra, last.
- The book: a page for each person, then number, question, the few words the family wrote, the marks, the photo, and her voice as stitches in two or three thin rows. One can see where she laughed.
- **Given, then checked.** After writing, every file is read back and compared. Only then: "24 stories, all read back and whole." A folder on a card or stick (through the system's own file picker), or one zip for sending.
- The first page always says how many stories exist *only on this phone*: "6 stories are only here." No red, no nagging, but always there. After each evening: "Give a copy to someone."
- **Joining.** A folder or zip is opened, looked over ("Usha's collection: 12 stories, 9 new"), checked against its sums, and joined. Every story has its own lasting id; the same story is never there twice; for words changed on both sides the later one stands and the other is kept in the file as `also`. Two people who may be one ("Sita Devi 1941" and "Dadi 1941"): it asks, showing both faces.
  Taken out stays out. A story of this phone that the other copy had taken out goes into the drawer, named, and never straight to destruction: a zip that somebody else made must not be able to destroy a voice.
- Numbers never change once given. Joined stories get the next free ones, and keep their old one as "was 3 in Usha's".

## Never lose a recording

**What the prototype showed** (`prototype/aac`, a 68-second recording made with ffmpeg's encoder):

| Tried | Result |
|---|---|
| cut at 5,000 random bytes | every frame (23 ms) that was whole is saved, none is made up |
| a 4 KB block of zeros or rubbish inside, 300 times | besides the block, at most one more frame is lost (23 ms); nothing false let in |
| our own `.m4a` around the same frames | decodes to exactly the same sound as before, can be sought in, and plays in Chromium from the disk |

So: while recording, sound is encoded to **AAC, one voice, 44.1 kHz, 96 kbit/s**, and each frame is added to a plain `.aac` file, which needs no ending. It is forced to the disk once a second: a dead battery costs about a second. When a recording ends, or when the app next starts and finds one that did not, the frames are put into an ordinary `.m4a` *without encoding again*, that is read back, and only then is the `.aac` deleted.
About 43 MB an hour. Not WAV (320 MB an hour is too much for an old phone and for sending); not Opus (older iPhones and televisions do not play it).

- A foreground service of type `microphone`, started while the app is on the screen; it goes on with the screen off.
- **A phone call:** the system gives other apps silence instead of sound. Pause when that is reported (`isClientSilenced`, Android 10+), or when the call mode starts, and say "Paused for the call. Touch to go on"; the same story continues, with a mark where the gap is. No source I found settles exactly what happens to us: test it on the emulator (`gsm call`).
- **Space:** below one hour left it says so *before* the question ("about 40 minutes of room"). At five minutes it says it on the screen, with a shake. It ends by itself while there is still room to save, never in the middle of a write.
- Killed, restarted, updated: the next start finishes what was open, and says "One story was cut off. It is safe." with a button to hear it.
- **Uninstalling:** `hasFragileUserData` makes Android 10+ ask whether to keep the data ([XDA](https://www.xda-developers.com/android-10-manifest-flag-developers-retain-app-data-before-uninstalling/)), though perhaps not when removed from a shop. Say so in the README; the real answer is a copy.
- **Nothing is uploaded:** no internet permission, and cloud backup off, *but* moving from an old phone to a new one by cable allowed (`dataExtractionRules`: cloud excluded, device transfer allowed). Sources disagree on how this mixes with `allowBackup`: check the reference.

## How it is built

- As in dawa-awaaz, which is the example to copy from (branch `claude/build`: `session/`, the root build, `ci/emulator.sh`): Kotlin, plain Android views, no AndroidX. `core/` plain Kotlin; `app/`; `session/` with Robolectric for pictures. minSdk 26, targetSdk 36.
- `core/`: AAC frames and m4a (the prototype's file, with tests), stitches from sound, collection and journal, ids, joining, export (HTML, JSON, README, sums), the choosing of questions, tree layout. All of the export must run without Android, so that the session can open its result in a browser.
- `app/`: recording (AudioRecord, MediaCodec), playing (MediaPlayer on our own files), screens, camera and gallery, file picker, `book.pdf` (PdfDocument: only seen on the emulator).
- The stitches come from the sound while it is being recorded and are kept with the story; joining or restoring makes them anew from the file (MediaCodec) if they are missing.
- Changes are written as a journal that is only added to, plus a last good copy, as in dawa-awaaz.
- Hindi and English in one file; the questions in a second, `questions.json`, so that somebody can add Maithili without touching code.

## Choices not taken

- **Turning speech into text.** Nothing offline knows Magahi, and a wrong transcript would look like her words. The family writes one or two lines; the voice is the record.
- **An online family space.** It dies with whoever pays for it. A folder does not.
- **Video.** People sit differently before a camera, and it is thirty times larger.
- **Improving the sound.** A cock crowing behind her is part of 1951. What is recorded is what is kept.
- **Prompts by notification** ("Call your grandmother!"). It is not our place.
- **Database file as export.** Nobody can open it in forty years.

## Risks

| Risk | What we do |
|---|---|
| Recording works here and fails on a real phone | the emulator in CI: record from its test tone, kill with `kill -9`, reboot, a call in between; then a person, first of all, in `for-people.md` |
| The questions sound like a form | a person must read them aloud; list them all; ten that are loved are better than a hundred and fifty |
| It feels like preparing for a death | the words: never "before it is too late", "legacy", "last". Always "for the children" |
| She is recorded without wanting it | patch 0, "Not today", taking back; and "she has just begun to talk" asks afterwards, and deletes if the answer is no |
| `.m4a` made by our own hand does not open in some player | tested here with ffmpeg and Chromium only; in CI also MediaPlayer on Android and Media Foundation on Windows once; `for-people.md`: iPhone, a television |
| Large collections | 100 hours are 4 GB. Export file by file, never all in memory; a test with 300 stories |

## Milestones

1. **A voice that cannot be lost, and a folder that outlives us.** All of `core/`: AAC, m4a, stitches, collection, export, joining. *Check:* the cut and hole tests above in the tests; export → import → export is the same byte for byte; three collections joined in any order give the same; taken out stays out; the page opens from `file://` in Chromium
   without JavaScript, with axe, at 200% text, at 390, 820 and 1440 px, and in print; 300 stories; damaged and hostile zips (`../`, wrong sums, half a file).
2. **The moment.** Recording service, one question, listening with the thread. *Check:* in the session with a fake sound source: pictures at 320 and 390 px, 200%, both languages; first emulator run: **record, `kill -9`, start: story there, at most 2 seconds short**; the same after a reboot; a call; a full disk. Seconds lost in `results/recovery.json`.
3. **Sitting down together.** Patch 0, "not today", people, photos, marks, taking out, all 150 questions in both languages with their themes and how the next is chosen. *Check:* a whole evening by script; nobody without patch 0 has other stories; no question twice.
4. **Family.** The tree, the quilt, joining on the phone, two people who are one. *Check:* trees of 1, 12 and 60 people, two marriages, unknown parents; TalkBack order.
5. **Giving it away.** Folder and zip through the file picker, read back; the book. *Check:* on the emulator, the exported folder is pulled out, its sums checked and its page opened in Chromium by the session or CI; `book.pdf` turned into pictures and looked at.
6. **Everyone and finished.** TalkBack, large letters, low light, README with the export's page as its picture, then "Done means". Remove `prototype/`.

If time is short, cut in this order: squares with an address, the drawer of seven days (delete after asking twice), filters. Never patch 0, reading back, or the order "record first, then ask".

`docs/for-people.md` should ask: did she forget the phone? Which question made her talk longest, and which was stupid? Did you hear the laugh? Could your uncle open the folder without you? Is the asking at the beginning how one would really ask one's own grandmother?

## As built (2026-12-25)

Where the build differs from the plan above:

- **Saving the list:** no journal. The list is replaced whole and the copy before it is kept; if both are unreadable, a new list is made from the sound files.
- **A phone call:** the recording goes on by itself when the call ends, with a mark. Waiting for a touch could lose the rest of a story if the phone lay face down.
- **तुम or आप:** always आप. What is chosen for each person is the verb form (थे or थीं).
- **A no is stronger than an older yes.** It is written down, for the person, with its time, and travels in copies; only a yes answered later counts. So an old copy joined back changes nothing. If another phone's copy holds a yes that is *newer* than the no (somebody asked her again there, and she agreed), that later answer stands: it is what she said last. A yes answered on the phone that holds the no always counts as later, whatever its clock says. Between two phones the clocks are trusted.
- **One touch to record** stores the story under nobody; it goes into no copy until somebody says who spoke, and they are then asked.
- **A person who is gone** has no recording of what others tell about them; touching them in the tree says to ask the others.
- **A story's page** shows only the question, Play and the thread until it has been heard to the end or the quiet line is touched. A mark is a knot in the thread.
- **An empty phone** leads with sitting together and one question; once there are stories the one-touch button leads.
- **A story brought back** after a joined copy took it out stays: joining such a copy again leaves it alone.
- **"These are two people"** is remembered, and travels in copies.
- **Not built:** square codes with a web address, a photo as the question itself.
- **The book:** the cover is a small quilt, one patch for every story in its speaker's thread; each story inside is one patch, kept on one page unless it is longer than a page.
