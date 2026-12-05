#!/bin/sh
# "Herkese yayınla": şu anki ekranı arkadaşların (genel sürüm) kanalına kopyalar.
# Open English (Hoca) sürümü her değişikliği hemen alır; arkadaşlar yalnız bu komut çalışınca.
# Kullanım: sh araclar/kararli.sh && git add web/kararli && git commit -m "Herkese yayınla" && git push
set -e
cd "$(dirname "$0")/.."
rm -rf web/kararli && mkdir -p web/kararli
for f in web/*; do
  ad=$(basename "$f")
  case "$ad" in kararli|tasarim|arayuz.json|surum.json) continue ;; esac
  cp -r "$f" web/kararli/
done
echo "web/kararli hazır: $(ls web/kararli | wc -l) öğe"
