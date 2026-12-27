# What only a person can judge

Nobody has tried this app with a real person yet, and no one has used it on a real phone.

## First, on a real phone (30 minutes)

1. Install the APK. Press the red button, talk for two minutes with the screen off, press "बस, पूरी हुई". Listen: is the voice clear from across a table?
2. Start another recording and have somebody ring the phone. After the call, does the story go on, with a mark where it stopped?
3. Start a third and switch the phone off with the power key. Start it again and open the app: is the story there?
4. Make a zip, send it to a computer, open `index.html`. Play a story there, on an iPhone, and if you can on a television.
5. Make a folder onto a memory card, then join it from a second phone.
6. Turn on TalkBack and find your way to one story and back.

## With her

- Did she forget the phone was there?
- Which question made her talk longest? Which one sounded stupid or like a form? Read all of them aloud first: `core/src/main/resources/questions.json`.
- Is the asking at the beginning how one would really ask one's own grandmother? Did she understand that she can take a story back?
- Did the "और फिर?" line help, or did it make you speak into her silence?
- Did you hear the laugh?
- When you opened a story, did you find the marks, words and photo under the quiet line?
- Could your uncle open the folder without you?

## Hindi to check

All the Hindi is unchecked:

- every word on screen: `app/src/main/kotlin/dadi/app/Words.kt`
- the 150 questions and their follow-ups, in both forms ({थे|थीं}): `core/src/main/resources/questions.json`
- the exported page, its README and the book: `core/src/main/kotlin/dadi/core/Page.kt`, `app/src/main/kotlin/dadi/app/Book.kt`

Questions are all in आप. A grandchild who would say तुम should be able to tell us whether that matters.
There are no questions written in Magahi, Maithili, Bhojpuri or Santali: they are Hindi, to be said in your own tongue.
