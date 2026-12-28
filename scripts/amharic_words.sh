# Amharic spelling list: yilkalargaw/amharic-wordlist (public domain). Replaces the GPL Hunspell files.
rm -f app/src/main/assets/dict/am_ET.dic app/src/main/assets/dict/am_ET.aff
T="$(mktemp -d)"
if curl -fsSL --retry 2 https://github.com/yilkalargaw/amharic-wordlist/archive/HEAD.tar.gz | tar -xz -C "$T" &&
   python3 - "$T" app/src/main/assets/dict/am_ET.dic <<'PY'
import sys, re, glob, os
words = set()
for f in glob.glob(sys.argv[1] + "/**/*", recursive=True):
    if os.path.isfile(f) and not re.search(r"readme|license|\.md$", os.path.basename(f), re.I):
        words.update(re.findall("[\u1200-\u135a]{2,24}", open(f, encoding="utf-8", errors="ignore").read()))
if len(words) < 1000:
    sys.exit(1)
os.makedirs(os.path.dirname(sys.argv[2]), exist_ok=True)
open(sys.argv[2], "w", encoding="utf-8").write(str(len(words)) + "\n" + "\n".join(sorted(words)) + "\n")
print(len(words), "words")
PY
then echo "OK    Amharic word list"; else echo "FAIL  Amharic word list"; fi
