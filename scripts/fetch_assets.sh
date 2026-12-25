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

# Word frequencies from the Leipzig Corpora Collection (downloadable corpora are CC BY).
freq() {  # $1 = en|am, $2 = output file, rest = corpus names, first that works wins
  lang="$1"; out="$2"; shift 2
  for name in "$@"; do
    tmp="$(mktemp -d)"
    if curl -fsSL --retry 2 "https://downloads.wortschatz-leipzig.de/corpora/$name.tar.gz" -o "$tmp/c.tar.gz" &&
       tar -xzf "$tmp/c.tar.gz" -C "$tmp" &&
       python3 - "$lang" "$tmp" "$out" <<'PY'
import sys, re, glob, collections
lang, tmp, out = sys.argv[1:]
word = re.compile(r"[a-z]+(?:'[a-z]+)?" if lang == "en" else "[\u1200-\u135f]+")
counts = collections.Counter()
for path in glob.glob(tmp + "/**/*-words.txt", recursive=True):
    for line in open(path, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if len(p) < 3 or not p[-1].isdigit():
            continue
        w = p[1].lower()
        if 2 <= len(w) <= 24 and word.fullmatch(w):
            counts[w] += int(p[-1])
# rare words are often typos, so they are dropped
top = [w for w, n in counts.most_common(40000) if n >= 3]
if not top:
    sys.exit(1)
open(out, "w", encoding="utf-8").write("\n".join(top) + "\n")
print(len(top), "words")
PY
    then echo "OK    $out ($name)"; rm -rf "$tmp"; return 0; fi
    echo "FAIL  $name"; rm -rf "$tmp"
  done
}

freq en "$A/dict/freq_en.txt" eng_news_2023_100K eng_news_2020_100K eng_wikipedia_2016_100K
freq am "$A/dict/freq_am.txt" amh_wikipedia_2021_30K amh_wikipedia_2021_10K amh_wikipedia_2016_30K amh_wikipedia_2016_10K amh_community_2017
