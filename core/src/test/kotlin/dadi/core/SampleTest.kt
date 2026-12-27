package dadi.core

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Puts the voices made by ci/sample.py through the same road a recording takes, and writes the copy a family would get. */
class SampleTest {
    @Test fun writeTheSample() {
        val from = System.getenv("DADI_VOICES")?.let(::File)
        assumeTrue(from != null)
        val vault = Vault(tmp("sample"))
        fun person(p: Person) = vault.change { it.copy(name = "सीता देवी").with(p) }
        person(Person("sita", "सीता देवी", "दादी", 1941, woman = true, language = "मगही"))
        person(Person("ram", "रामेश्वर", "दादा", 1936, gone = 2004, woman = false, partner = "sita"))
        person(Person("usha", "उषा", "बुआ", 1966, woman = true, language = "हिन्दी", parents = listOf("ram", "sita")))
        person(Person("anil", "अनिल", "पापा", 1963, woman = false, parents = listOf("ram", "sita")))
        person(Person("pihu", "पीहू", "", 1998, woman = true, parents = listOf("anil")))
        fun tell(voice: String, who: String, told: String, hi: String, en: String, words: String = "", marks: List<Mark> = emptyList(), consent: Boolean = false, id: String = voice) {
            val rec = vault.record(Story(id = id, number = 0, person = who, consent = consent, questionHi = hi, questionEn = en, told = told))
            val aac = File(from, "$voice.aac").readBytes()
            for (f in scan(aac).frames) rec.frame(aac.copyOfRange(f.at, f.at + f.size))
            val pcm = ByteBuffer.wrap(File(from, "$voice.pcm").readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val samples = ShortArray(pcm.remaining()).also { pcm.get(it) }
            val s = Stitcher()
            s.add(samples) { rec.stitch(it) }
            s.finish { rec.stitch(it) }
            rec.close()
            vault.finish(id)
            vault.change { c -> c.with(c.story(id)!!.copy(words = words, marks = marks, agreed = consent)) }
        }
        tell("yes", "sita", "2026-11-14", "", "", consent = true)
        tell("rain", "sita", "2026-11-14", "बारिश में घर की महक कैसी होती थी?", "What did the house smell like in the rain?", "छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं।", listOf(Mark(2200, "बर्तनों की आवाज़")))
        tell("train", "sita", "2026-11-14", "पहली बार रेल में कब बैठीं?", "When were you first on a train?", "गया से पटना। खिड़की वाली जगह के लिए झगड़ा हुआ।")
        // Nothing of a person goes into a copy without their own yes.
        tell("yes", "usha", "2026-11-15", "", "", consent = true, id = "usha-yes")
        tell("laughed", "usha", "2026-11-15", "दादाजी किस बात पर हँसते थे?", "What made Grandfather laugh?", "अपने ही चुटकुलों पर, सुनाने से पहले।")
        val out = File("build/sample").apply { deleteRecursively() }
        export(vault, vault.load(), fonts, folderSink(out))
    }
}
