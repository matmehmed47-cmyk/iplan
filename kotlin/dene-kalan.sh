#!/usr/bin/env bash
# Dünden kalan iş: karttaki üç düğme, sabah bildirimi ve ayarlar. Play deneme sürümüyle (örnek veri).
set -u
Q=net.iplan.app/net.iplan.AnaEkran
SONUC=ekranlar/kalan-sonuc.txt; : > $SONUC
yaz() { echo "$1" | tee -a $SONUC; }
cek() { sleep "${2:-2}"; adb exec-out screencap -p > "ekranlar/$1.png"; }
dok() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > ekranlar/u.xml 2>/dev/null; }
bul() { dok; python3 kotlin/ui.py ekranlar/u.xml "$1" ${2:-}; }
bekle() { for i in $(seq 1 ${2:-8}); do if bul "$1" >/dev/null; then return 0; fi; sleep 1.5; done; return 1; }
tikla() { local k; k=$(bul "$1" ${2:-}) || { yaz "  (bulunamadı: $1)"; return 1; }; adb shell input tap $k; sleep 1.5; }
var() { if bekle "$1" ${2:-8}; then yaz "✅ $2"; else yaz "❌ $2"; fi; }
varK() { if bekle "$1" 8; then yaz "✅ $2"; else yaz "❌ $2"; fi; }
dolu() { if bul "Yine de oraya koy" >/dev/null; then tikla "Yine de oraya koy"; fi; }
ac() { adb shell am start -W -n $Q --ez demo true "$@" >/dev/null; sleep 3; }
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0

yaz "=== 1. Bugün ekranındaki kart ==="
ac --es ekran bugun; cek k1-kart
varK "Bugüne al" "kartta 'Bugüne al' düğmesi var"
varK "Aktarma" "kartta 'Aktarma' düğmesi var"
varK "Gün seç" "kartta 'Gün seç' düğmesi var"

yaz "=== 2. Aktarma + Geri al ==="
tikla "Aktarma"; cek k2-aktarma 0
dok
if python3 kotlin/ui.py ekranlar/u.xml "aktarmadım" >/dev/null; then yaz "✅ Aktarma'ya basınca 'Tamam, bu sefer aktarmadım' ve Geri al çıktı"; else yaz "❌ Aktarma sonrası mesaj görünmedi"; fi
if python3 kotlin/ui.py ekranlar/u.xml "kalmıştı" >/dev/null; then yaz "❌ kart hâlâ duruyor"; else yaz "✅ kart kalktı"; fi
k=$(python3 kotlin/ui.py ekranlar/u.xml "Geri al" tam son) && adb shell input tap $k; sleep 2; cek k2b-geri-al 0
varK "Bugüne al" "Geri al ile kart geri geldi"

yaz "=== 3. Gün seç ==="
ac --es ekran bugun
k=$(bul "Gün seç") && { adb shell input tap $k; sleep 2; }
cek k3-gun-sec 1
varK "Hangi güne?" "gün seçme listesi açıldı"
tikla "Yarın"; dolu; cek k4-gun-secildi 1
varK "gününe aktarıldı" "seçilen güne aktarıldı"
if bul "Bugüne al" >/dev/null; then yaz "❌ kart hâlâ duruyor"; else yaz "✅ kart kalktı, iş seçilen güne gitti"; fi

yaz "=== 4. Bugüne al ==="
ac --es ekran bugun
tikla "Bugüne al"; dolu; cek k5-bugune 1
varK "aktarıldı" "bugüne alındı"
if bul "kalmıştı" >/dev/null; then yaz "❌ kart hâlâ duruyor"; else yaz "✅ kart kalktı, iş bugünün listesinde"; fi

yaz "=== 5. Sabah bildirimi ==="
adb shell service call notification 1 >/dev/null 2>&1
ac --es ekran ana --es ac sabah
adb shell input keyevent 3; sleep 1
adb shell cmd statusbar expand-notifications; sleep 3; cek k6-bildirim 1
varK "kaldı 📌" "sabah bildirimi geldi"
varK "Bugüne al ✓" "bildirimde 'Bugüne al' düğmesi"
varK "Aktarma ✕" "bildirimde 'Aktarma' düğmesi"
varK "Gün seç 📅" "bildirimde 'Gün seç' düğmesi"
tikla "Gün seç 📅"; sleep 3; cek k7-bildirimden-gun-sec 1
varK "Hangi güne?" "bildirimdeki 'Gün seç' uygulamayı gün listesiyle açtı"
ac --es ekran ana --es ac sabah
adb shell input keyevent 3; sleep 1
adb shell cmd statusbar expand-notifications; sleep 3
tikla "Aktarma ✕"; cek k8-bildirimden-aktarma 0
adb shell cmd statusbar collapse
adb shell am start -W -n $Q --es ekran bugun >/dev/null; sleep 3; cek k8b-aktarma-sonrasi 0
if bul "kalmıştı" >/dev/null; then yaz "❌ bildirimdeki 'Aktarma' sonrası kart hâlâ duruyor"; else yaz "✅ bildirimdeki 'Aktarma' işi listeden çıkardı (uygulama açılmadan)"; fi

yaz "=== 6. Ayarlar ==="
ac --es ekran ayarlar
for i in 1 2 3 4 5; do if bul "Pazar dinlenme" >/dev/null; then break; fi; adb shell input swipe 540 1700 540 900; sleep 1; done
cek k9-ayarlar 1
varK "Sabah: dünden kalanlar" "ayarlarda sabah hatırlatması"
varK "08:30" "sabah saati 08:30"
varK "Pazar dinlenme günü" "ayarlarda Pazar dinlenme anahtarı"
