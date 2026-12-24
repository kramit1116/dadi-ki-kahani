package dadi.app

/** Every word on the screen, in Hindi and English, side by side. The questions are in core's questions.json. */
class Words(val hi: Boolean) {
    private fun p(h: String, e: String) = if (hi) h else e

    val appName get() = p("दादी की कहानी", "Dadi ki Kahani")
    val otherLanguage get() = p("English", "हिन्दी")

    // Home
    val justTalking get() = p("वे बोलने लगी हैं, अभी रिकॉर्ड करें", "They have just begun to talk: record now")
    val sitTogether get() = p("साथ बैठिए", "Sit together")
    val whoWillSpeak get() = p("कौन बोलेगा? नया नाम जोड़ें", "Who will speak? Add a name")
    val listen get() = p("सुनिए", "Listen")
    val noStories get() = p("अभी कोई कहानी नहीं। पास बैठिए, और एक सवाल पूछिए।", "No stories yet. Sit close, and ask one question.")
    fun onlyHere(n: Int) = if (n == 1) p("1 कहानी सिर्फ़ इसी फ़ोन में है।", "1 story is only on this phone.") else p("$n कहानियाँ सिर्फ़ इसी फ़ोन में हैं।", "$n stories are only on this phone.")
    val giveCopy get() = p("किसी को एक प्रति दीजिए", "Give someone a copy")
    val tree get() = p("परिवार का पेड़", "The family tree")
    val give get() = p("प्रति बनाइए या जोड़िए", "Make a copy, or join one")
    val drawer get() = p("निकाली हुई कहानियाँ", "Stories taken out")
    val repaired get() = p("कहानियों की सूची ख़राब हो गई थी। आवाज़ें सब सुरक्षित हैं; बताइए कौन बोल रहा था।", "The list of stories was damaged. Every voice is safe; say who was speaking.")
    val cutOff get() = p("एक कहानी बीच में कट गई थी। वह सुरक्षित है।", "One story was cut off. It is safe.")
    val hearIt get() = p("उसे सुनिए", "Hear it")
    val back get() = p("वापस", "Back")
    val everyone get() = p("सब", "Everyone")

    // Asking first
    val askTitle get() = p("पहले पूछिए", "First, ask")
    val askReadAloud get() = p("रिकॉर्डिंग शुरू करके यह पढ़कर सुनाइए:", "Start recording, then read this aloud:")
    val askScript get() = p(
        "“आपकी कहानियाँ हम बच्चों के लिए, और आगे आने वालों के लिए रखना चाहते हैं। वे इसी फ़ोन में रहेंगी। प्रति सिर्फ़ घर वालों को देंगे। आप कभी भी कह सकते हैं: वह वाली निकाल दो। ठीक है?”",
        "“We would like to keep your stories for the children, and for those still to come. They stay on this phone. We will give copies only to family. You can say at any time: take that one out. Is that all right?”",
    )
    val startAsking get() = p("रिकॉर्ड करके पूछें", "Record, and ask")
    val notToday get() = p("आज नहीं", "Not today")
    val allRight get() = p("कोई बात नहीं। उनके पास बैठिए।", "That is all right. Sit with them.")
    val saidYes get() = p("उन्होंने हाँ कहा", "They said yes")
    val saidNo get() = p("उन्होंने मना किया: मिटा दें", "They said no: delete it")
    val didTheyAgree get() = p("क्या उन्होंने हाँ कहा?", "Did they say yes?")
    val faint get() = p("आवाज़ धीमी आई है। फ़ोन थोड़ा पास, किसी नरम चीज़ पर रखिए।", "The voice is faint. Put the phone a little nearer, on something soft.")
    val mayWeKeep get() = p("जो अभी कहा, क्या हम रख लें?", "May we keep what you just said?")

    // A question
    fun forPerson(name: String) = p("$name के लिए", "For $name")
    val beginRecording get() = p("रिकॉर्ड करें", "Record")
    val another get() = p("कोई और सवाल", "Another question")
    val ownQuestion get() = p("अपना सवाल", "Our own question")
    val writeQuestion get() = p("आपका सवाल", "Your question")
    val ifItFeelsRight get() = p("तभी पूछिए जब मन ठीक लगे", "Only if it feels right")
    fun room(minutes: Long) = p("फ़ोन में लगभग $minutes मिनट की जगह है।", "About $minutes minutes of room on this phone.")
    val noRoom get() = p("फ़ोन में जगह नहीं है। कुछ हटाइए, या प्रति बनाकर दीजिए।", "There is no room on this phone. Delete something, then try again.")
    val needMic get() = p("आवाज़ सुनने के लिए माइक्रोफ़ोन की इजाज़त चाहिए।", "To hear the voice, the app needs the microphone.")
    val allowMic get() = p("इजाज़त दीजिए", "Allow it")
    val micBusy get() = p("माइक्रोफ़ोन नहीं खुला। कोई और ऐप उसे इस्तेमाल तो नहीं कर रहा?", "The microphone did not open. Is another app using it?")

    // Recording
    val recording get() = p("कहानी रिकॉर्ड हो रही है", "A story is being recorded")
    val touchToSee get() = p("देखने के लिए छूइए", "Touch to see")
    val markThis get() = p("यहाँ निशान लगाएँ", "Mark this")
    val marked get() = p("निशान लग गया", "Marked")
    val thatWasIt get() = p("बस, पूरी हुई", "That was it")
    val yesDone get() = p("हाँ, पूरी हुई", "Yes, that was it")
    val keepOn get() = p("अभी जारी रखें", "Keep on")
    val pausedForCall get() = p("फ़ोन कॉल के लिए रुका है। कॉल के बाद अपने-आप चलेगा।", "Paused for the call. It goes on when the call ends.")
    val saving get() = p("सहेज रहे हैं…", "Keeping it…")
    val endedFull get() = p("जगह ख़त्म होने वाली थी, इसलिए कहानी यहीं सहेज ली।", "The room was running out, so the story was kept here.")
    val endedMic get() = p("माइक्रोफ़ोन रुक गया। जो सुना, वह सहेज लिया।", "The microphone stopped. What was heard is kept.")
    val nothingHeard get() = p("कुछ रिकॉर्ड नहीं हुआ।", "Nothing was recorded.")

    // After
    val kept get() = p("रख ली।", "Kept.")
    val nextAsk get() = p("आगे यह पूछिए", "Ask this next")
    val askNext get() = p("अगला सवाल", "The next question")
    val enough get() = p("आज के लिए बस", "Enough for today")
    val whoWasThat get() = p("यह कौन बोल रहा था?", "Who was that speaking?")
    val someoneNew get() = p("कोई नया", "Someone new")

    // A story
    val play get() = p("सुनाएँ", "Play")
    val pause get() = p("रोकें", "Pause")
    val fromStart get() = p("शुरू से", "From the start")
    val words get() = p("कुछ शब्द (आपके अपने)", "A few words (yours)")
    val saveWords get() = p("शब्द सहेजें", "Keep the words")
    val saved get() = p("सहेज लिया", "Kept")
    val nameMark get() = p("इस निशान का नाम (जैसे: रेल वाली बात)", "Name this moment (like: the train story)")
    val ok get() = p("ठीक", "OK")
    val cancel get() = p("रहने दें", "Cancel")
    val addPhoto get() = p("कोई पुरानी फ़ोटो जोड़ें", "Add an old photo")
    val camera get() = p("फ़ोटो खींचें", "Take a photo")
    val gallery get() = p("फ़ोन से चुनें", "Choose from the phone")
    val inCopies get() = p("प्रतियों में न डालें", "Not in the copies")
    val notInCopies get() = p("यह प्रतियों में नहीं जाती। फिर से डालें", "Not in the copies. Put it back")
    val inTree get() = p("पेड़ में यही आवाज़ सुनाएँ", "Play this one in the family tree")
    val isInTree get() = p("पेड़ में यही सुनाई देती है", "This one plays in the family tree")
    val takeOut get() = p("इसे निकाल दें", "Take this out")
    val takeOutAsk get() = p("इसे निकाल दें? सात दिन तक वापस ला सकते हैं, फिर आवाज़ और शब्द मिट जाएँगे। जो प्रतियाँ आप दे चुके हैं, उनमें यह रहेगी। उनसे भी कहिए।", "Take this out? You can bring it back for seven days, then sound and words are gone. Copies you have already given away still have it. Ask them too.")
    val yesTakeOut get() = p("हाँ, निकाल दें", "Yes, take it out")
    val bringBack get() = p("वापस लाएँ", "Bring it back")
    val deleteNow get() = p("अभी मिटा दें", "Delete now")
    fun goesIn(days: Long) = p("$days दिन में मिट जाएगी", "Gone in $days days")
    val justTalked get() = p("उन्होंने बस बोलना शुरू किया", "They just began to talk")
    val theAsking get() = p("पहले पूछा", "First, we asked")
    fun was(s: String) = p("पहले नंबर $s", "was $s")

    // A person
    val name get() = p("नाम", "Name")
    val call get() = p("घर में क्या कहते हैं (दादी, नाना…)", "What the family calls them (Dadi, Nana…)")
    val born get() = p("जन्म का साल (पता हो तो)", "Year of birth, if known")
    val gone get() = p("गुज़रने का साल (अगर नहीं रहे)", "Year they died, if they have")
    val howToAddress get() = p("सवाल कैसे पूछें?", "How should the Hindi questions speak to them?")
    val asWoman get() = p("कहती थीं", "As a woman")
    val asMan get() = p("कहते थे", "As a man")
    val language get() = p("कौन-सी बोली?", "Which language?")
    val languages get() = listOf("मगही", "मैथिली", "भोजपुरी", "संथाली", "हिन्दी", "English")
    val english get() = p("अंग्रेज़ी", "English")
    fun story(n: Int) = p("कहानी $n", "Story $n")
    val otherTongue get() = p("कोई और बोली", "Another language")
    val parents get() = p("माता-पिता", "Their parents")
    val partner get() = p("जीवनसाथी", "Husband or wife")
    val photoOfThem get() = p("उनकी फ़ोटो", "A photo of them")
    val save get() = p("सहेजें", "Save")
    val needName get() = p("नाम लिखिए", "Write a name")
    val change get() = p("बदलें", "Change")

    // Tree
    val nobodyYet get() = p("अभी कोई नहीं।", "Nobody yet.")
    val tapToHear get() = p("छूकर सुनिए", "touch to hear")
    val noVoice get() = p("इनकी आवाज़ नहीं है। दूसरों से इनके बारे में पूछिए।", "There is no voice of theirs. Ask the others about them.")
    fun oneOrTwo(a: String, b: String) = p("क्या “$a” और “$b” एक ही हैं?", "Are “$a” and “$b” one person?")
    val sameYes get() = p("हाँ, एक ही हैं", "Yes, one person")

    // Copies
    val copyExplain get() = p("प्रति एक साधारण फ़ोल्डर है: एक पन्ना जो किसी भी ब्राउज़र में खुलता है, आवाज़ की फ़ाइलें, फ़ोटो और छापने लायक किताब। इस ऐप के बिना भी चलती है।", "A copy is an ordinary folder: a page any browser opens, the sound files, the photos and a book to print. It works without this app.")
    val saveFolder get() = p("फ़ोल्डर में सहेजें (कार्ड या पेनड्राइव)", "Save into a folder (card or stick)")
    val saveZip get() = p("भेजने के लिए एक ज़िप फ़ाइल बनाएँ", "Make one zip file to send")
    val joinZip get() = p("किसी की ज़िप फ़ाइल जोड़ें", "Join someone's zip file")
    val joinFolder get() = p("किसी का फ़ोल्डर जोड़ें", "Join someone's folder")
    val working get() = p("काम चल रहा है… रुकिए", "Working… please wait")
    fun whole(n: Int) = p("$n कहानियाँ, सब पढ़कर जाँच लीं, पूरी हैं।", "$n stories, all read back and whole.")
    val notWhole get() = p("प्रति पूरी नहीं बनी। दूसरी जगह कोशिश कीजिए।", "The copy is not whole. Try another place.")
    val copyFailed get() = p("प्रति नहीं बन पाई। जगह देखिए और फिर कोशिश कीजिए।", "The copy could not be made. Check the room there and try again.")
    fun theirs(name: String, n: Int, fresh: Int) = p("$name: $n कहानियाँ, $fresh नई", "$name: $n stories, $fresh new")
    fun damaged(n: Int) = p("$n कहानियाँ ख़राब हैं, वे नहीं जुड़ेंगी।", "$n stories are damaged and will be left out.")
    val joinNow get() = p("जोड़ें", "Join them")
    fun joined(n: Int) = p("$n नई कहानियाँ जुड़ गईं।", "$n new stories joined.")
    val notACopy get() = p("यह कहानियों की प्रति नहीं है, या ख़राब हो गई है।", "This is not a copy of stories, or it is damaged.")

    val bookForNumbers get() = p("हर कहानी का एक नंबर है। फ़ोल्डर का पन्ना खोलिए और वही नंबर सुनिए।", "Every story has a number. Open the page in the folder and listen to that number.")
}
