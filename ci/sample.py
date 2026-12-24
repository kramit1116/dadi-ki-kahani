#!/usr/bin/env python3
"""Makes made-up voices for the sample collection: ci/sample.py OUT. The voice is a machine (espeak-ng) and the laugh
is noise; they stand in for people only so that pictures and checks have something to show. Needs espeak-ng and ffmpeg."""
import array, math, random, subprocess, sys
from pathlib import Path

RATE = 44100
r = random.Random(7)

def run(*a, data=None):
    return subprocess.run(a, input=data, capture_output=True, check=True).stdout

def say(text, speed):
    wav = run("espeak-ng", "-v", "hi+f3", "-s", str(speed), "--stdout", text)
    return list(array.array("h", run("ffmpeg", "-loglevel", "error", "-i", "-", "-ar", str(RATE), "-ac", "1", "-f", "s16le", "-", data=wav)))

def quiet(s):
    return [int((r.random() - 0.5) * 130) for _ in range(int(s * RATE))]

def laugh():
    a = quiet(1.9)
    for k in range(8):
        at, f, n = int((0.12 + k * 0.2) * RATE), 330 - k * 14, int(0.13 * RATE)
        for i in range(n):
            v = math.sin(math.pi * i / n) ** 2 * (0.62 - k * 0.055) * (math.sin(2 * math.pi * f * i / RATE) * 0.6 + (r.random() - 0.5) * 0.8)
            a[at + i] = max(-32767, min(32767, a[at + i] + int(v * 32767)))
    return a

STORIES = {
    "yes": say("हाँ, रखो। बच्चों के लिए रखो।", 120) + quiet(0.8) + laugh(),
    "rain": quiet(0.4) + laugh() + quiet(0.7) + say("अरे, मिट्टी की महक आती थी। छत टपकती थी, और माँ हर जगह बर्तन रख देती थीं।", 125) + quiet(1.4)
            + say("हम भाई बहन उन बर्तनों की आवाज़ गिनते थे। सबसे ज़ोर से पीतल वाला बोलता था।", 130) + quiet(0.9) + laugh() + say("एक बार तो मैं गिनते गिनते सो गई।", 120) + quiet(1),
    "train": quiet(1.6) + say("गया से पटना। मैं दस साल की थी।", 118) + quiet(2.1) + say("खिड़की वाली जगह के लिए झगड़ा हुआ। भैया जीत गए, पर रास्ते भर मुझे बताते रहे कि बाहर क्या दिख रहा है।", 132) + quiet(1.2),
    "laughed": quiet(0.5) + say("अपने ही चुटकुलों पर।", 125) + laugh() + quiet(0.5) + say("सुनाने से पहले ही हँस देते थे, तो चुटकुला कभी पूरा हुआ ही नहीं।", 135) + quiet(1),
}
out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
for name, samples in STORIES.items():
    pcm = array.array("h", samples).tobytes()
    (out / f"{name}.pcm").write_bytes(pcm)
    run("ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "aac", "-b:a", "96k", str(out / f"{name}.aac"), data=pcm)
