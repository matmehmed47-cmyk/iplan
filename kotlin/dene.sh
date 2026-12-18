#!/usr/bin/env bash
# Emülatörde iPlan K: açılıyor mu, ekranlar çöküyor mu? Her ekranın görüntüsünü alır.
set -u
P=net.iplan.kotlin
A=$P/net.iplan.AnaEkran
mkdir -p ekranlar
adb install -r kotlin/app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS || true
adb logcat -c
cek() { sleep "${2:-4}"; adb exec-out screencap -p > "ekranlar/$1.png"; }
adb shell am start -W -n $A; cek 1-kurulum 6
adb shell input tap 540 1900; cek 1b-kurulum-dokunma 2
for e in ana bugun hafta takvim plan ayarlar verki; do
  adb shell am start -W -n $A --ez demo true --es ekran $e; cek "2-$e"
done
adb shell am start -W -n $A --ez demo true --es ekran hafta --es ac rapor; cek 3-rapor 5
adb shell am start -W -n $A --ez demo true --es ekran ana --es ac ekle; cek 4-ekle
adb shell am start -W -n $A --ez demo true --es ekran plan --es ac planform; cek 5-planform
adb shell am start -W -n $A --ez demo true --es ekran hafta --es ac ozet; cek 6-ozet-1 3
adb shell input tap 900 1200; cek 6-ozet-2 2
adb shell input tap 900 1200; cek 6-ozet-3 2
adb shell cmd uimode night yes; adb shell am start -W -n $A --ez demo true --es ekran ana; cek 7-ana-koyu 5
adb shell cmd uimode night no
# Play sürümü (Verki kendi anahtarıyla): ayrı paket olarak kurulur
if [ -f play-debug.apk ]; then
  Q=net.iplan.app/net.iplan.AnaEkran
  adb install -r play-debug.apk
  # Mağaza görüntüleri: bildirim izni ve pil muafiyeti verilir ki uyarı şeritleri görünmesin
  adb shell pm grant net.iplan.app android.permission.POST_NOTIFICATIONS || true
  adb shell dumpsys deviceidle whitelist +net.iplan.app || true
  for e in ana bugun hafta takvim plan; do adb shell am start -W -n $Q --ez demo true --es ekran $e; cek "magaza-$e" 4; done
  adb shell am start -W -n $Q --ez demo true --es ekran hafta --es ac rapor; cek magaza-rapor 5
  adb shell am start -W -n $Q --ez demo true --es ekran ana --es ac ekle; cek magaza-ekle 4
  adb shell am start -W -n $Q --ez demo true --es ekran hafta --es ac ozet; cek magaza-ozet 4
  adb shell cmd uimode night yes; adb shell am start -W -n $Q --ez demo true --es ekran ana; cek magaza-koyu 5; adb shell cmd uimode night no
  adb shell am start -W -n $Q --ez demo true --es ekran verki; cek 8-play-verki
  adb shell am start -W -n $Q --ez demo true --es ekran ayarlar --es ac anahtar; cek 8-play-anahtar
  adb shell input swipe 540 1500 540 600; cek 8-play-anahtar-2 2
  bash kotlin/dene-magaza.sh || true
  bash kotlin/dene-kalan.sh || true
  bash kotlin/dene-defter.sh || true
  bash kotlin/dene-coksaat.sh || true
fi
adb logcat -d > ekranlar/logcat.txt
if grep -E "FATAL EXCEPTION|AndroidRuntime: (java|kotlin)" ekranlar/logcat.txt; then
  grep -A30 "FATAL EXCEPTION" ekranlar/logcat.txt | head -60
  echo "ÇÖKME VAR"; exit 1
fi
echo "Çökme yok"
