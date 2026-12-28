#!/usr/bin/env bash
# Downloads free (OFL) fonts and the English Hunspell dictionary into the app's assets folder.
# Run from the repository root. The GitHub workflow runs it before the Gradle build.
# A failed download only prints FAIL; the app falls back gracefully for anything missing.
set -u
A="app/src/main/assets"
mkdir -p "$A/fonts" "$A/dict"

get() {
  if curl -fsSL --retry 3 --retry-delay 2 "$1" -o "$2"; then
    echo "OK    $2"
  else
    echo "FAIL  $1"
    rm -f "$2"
  fi
}

G="https://raw.githubusercontent.com/google/fonts/main/ofl"

# Amharic fonts
get "$G/notosansethiopic/NotoSansEthiopic%5Bwdth%2Cwght%5D.ttf" "$A/fonts/NotoSansEthiopic.ttf"
get "$G/notoserifethiopic/NotoSerifEthiopic%5Bwdth%2Cwght%5D.ttf" "$A/fonts/NotoSerifEthiopic.ttf"
get "$G/abyssinicasil/AbyssinicaSIL-Regular.ttf" "$A/fonts/AbyssinicaSIL.ttf"

# English fonts
get "$G/inter/Inter%5Bopsz%2Cwght%5D.ttf" "$A/fonts/Inter.ttf"
get "$G/roboto/Roboto%5Bwdth%2Cwght%5D.ttf" "$A/fonts/Roboto.ttf"
get "$G/opensans/OpenSans%5Bwdth%2Cwght%5D.ttf" "$A/fonts/OpenSans.ttf"
get "$G/poppins/Poppins-Regular.ttf" "$A/fonts/Poppins.ttf"
get "$G/montserrat/Montserrat%5Bwght%5D.ttf" "$A/fonts/Montserrat.ttf"
get "$G/nunito/Nunito%5Bwght%5D.ttf" "$A/fonts/Nunito.ttf"
get "$G/lora/Lora%5Bwght%5D.ttf" "$A/fonts/Lora.ttf"
get "$G/jetbrainsmono/JetBrainsMono%5Bwght%5D.ttf" "$A/fonts/JetBrainsMono.ttf"

# English Hunspell dictionary (en_US)
W="https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en"
get "$W/index.dic" "$A/dict/en_US.dic"
get "$W/index.aff" "$A/dict/en_US.aff"

# Amharic Hunspell: add am_ET.dic (and am_ET.aff if it has one) to app/src/main/assets/dict/ by hand.
if [ -f "$A/dict/am_ET.dic" ]; then
  echo "OK    $A/dict/am_ET.dic (from repository)"
else
  echo "NOTE  no Amharic Hunspell file found: add am_ET.dic to $A/dict/"
fi

# Word frequencies, most common first.
# Amharic: Dataset.ET "Amharic Gemination Lexicon" on Hugging Face (CC BY 4.0).
# English: wordfreq by Robyn Speer, via sean-reed/wordfreq on Hugging Face (CC BY-SA 4.0).
freq() {  # $1 = en|am, $2 = output file, $3 = source URL
  tmp="$(mktemp)"
  if curl -fsSL --connect-timeout 20 --max-time 300 --retry 2 "$3" -o "$tmp" &&
     python3 - "$1" "$tmp" "$2" <<'PY'
import sys, re, csv, collections
lang, src, out = sys.argv[1:]
counts = collections.Counter()
word = re.compile(r"[a-z]+(?:'[a-z]+)?" if lang == "en" else "[\u1200-\u135a]+")
with open(src, encoding="utf-8-sig", newline="") as f:
    if lang == "am":
        rows = ((r["word"], r["frequency"]) for r in csv.DictReader(f))
    else:
        # word <tab> Zipf frequency (a decimal); scaled to a whole number
        pairs = (line.rstrip().split("\t") for line in f)
        rows = ((p[0], str(int(float(p[1]) * 100))) for p in pairs if len(p) >= 2 and re.fullmatch(r"[0-9]+(\.[0-9]+)?", p[1]))
    for w, n in rows:
        w = w.lower().strip("\u1361\u1362\u1363\u1364\u1365\u1366\u1367\u1368.,!?\"()")
        if 2 <= len(w) <= 24 and word.fullmatch(w) and n.isdigit():
            counts[w] += int(n)
top = [w for w, n in counts.most_common(40000) if n >= 3]  # rare words are often typos
if len(top) < 1000:
    sys.exit(1)
open(out, "w", encoding="utf-8").write("\n".join(top) + "\n")
print(len(top), "words")
PY
  then echo "OK    $2"; else echo "FAIL  $2 ($3)"; fi
  rm -f "$tmp"
}

mkdir -p "$A/dict"
freq en "$A/dict/freq_en.txt" "https://huggingface.co/datasets/sean-reed/wordfreq/resolve/main/en.tsv"
freq am "$A/dict/freq_am.txt" "https://huggingface.co/datasets/Chapimenge/amharic-gemination-lexicon/resolve/main/data/gemination_lexicon_v3.csv"

# Afaan Oromoo: word frequencies worked out from the next-word model in wordlists/om.parquet
if [ -f wordlists/om.parquet ] && pip install --quiet pyarrow && python3 - "$A/dict/freq_om.txt" <<'PY'
import sys, re, collections
import pyarrow.parquet as pq
t = pq.read_table("wordlists/om.parquet", columns=["next_token", "probability", "context_count"]).to_pydict()
counts = collections.Counter()
word = re.compile(r"[a-z]+(?:'[a-z]+)*")
for w, p, n in zip(t["next_token"], t["probability"], t["context_count"]):
    w = (w or "").lower().replace("\u2019", "'").strip(".,!?;:\"()")
    if 2 <= len(w) <= 24 and word.fullmatch(w):
        counts[w] += p * n
top = [w for w, n in counts.most_common(40000) if n >= 3]
if len(top) < 500:
    sys.exit(1)
open(sys.argv[1], "w", encoding="utf-8").write("\n".join(top) + "\n")
print(len(top), "words")
PY
then echo "OK    $A/dict/freq_om.txt"; else echo "FAIL  $A/dict/freq_om.txt"; fi
bash scripts/amharic_words.sh
