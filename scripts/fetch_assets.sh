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
