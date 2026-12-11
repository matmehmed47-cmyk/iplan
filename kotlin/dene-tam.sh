#!/usr/bin/env bash
# Gerçek kullanım denemesi (yayın APK'larıyla, deneme verisi yok):
#  1) eski iPlan kurulur, ad girilir  2) Kotlin arkadaş sürümü üstüne kurulur: veri kaldı mı?
#  3) not ekleme  4) Verki (gerçek sunucu)  5) Verki ile 2 dk sonraya hatırlatma: bildirim geldi mi?
#  6) Play sürümü: yanlış anahtar reddediliyor mu?
set -u
mkdir -p tam; SONUC=tam/sonuc.txt; : > $SONUC
yaz() { echo "$1" | tee -a $SONUC; }
cek() { adb exec-out screencap -p > "tam/$1.png"; }
dok() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > tam/u.xml 2>/dev/null; }
bul() { dok; python3 kotlin/ui.py tam/u.xml "$1" ${2:-}; }
bekle() { for i in $(seq 1 ${2:-15}); do if bul "$1" >/dev/null; then return 0; fi; sleep 2; done; return 1; }
tikla() { local k; k=$(bul "$1" ${2:-}) || { yaz "  (bulunamadı: $1)"; return 1; }; adb shell input tap $k; sleep 1.5; }
var() { if bekle "$1" ${2:-10}; then yaz "✅ $3"; else yaz "❌ $3"; cek "hata-$(date +%s)"; fi; }
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0

yaz "=== 1. Eski iPlan (WebView) ==="
adb install -r eski.apk >/dev/null && yaz "✅ eski iPlan kuruldu" || yaz "❌ eski iPlan kurulamadı"
adb shell pm grant net.iplan android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p net.iplan -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 10; cek 1-eski-acilis
if k=$(bul "Adın"); then adb shell input tap $k; sleep 1; adb shell input text "Denemeci"; sleep 1; adb shell input keyevent 111; fi
for i in 1 2 3 4 5 6; do for t in "Başlayalım" "Devam" "Hadi başlayalım" "Uygulamaya geç" "Tamam" "Anladım" "Sonra"; do
  if k=$(bul "$t" tam); then adb shell input tap $k; sleep 2; break; fi; done; done
cek 1-eski-son
sleep 3; adb shell am force-stop net.iplan

yaz "=== 2. Kotlin arkadaş sürümü eskinin üstüne ==="
if adb install -r iplan-arkadas.apk 2>&1 | tee -a $SONUC | grep -q Success; then yaz "✅ üstüne kuruldu (imza ve sürüm uyumlu)"; else yaz "❌ üstüne kurulamadı"; fi
adb shell pm grant net.iplan android.permission.POST_NOTIFICATIONS 2>/dev/null
adb logcat -c
adb shell monkey -p net.iplan -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 8; cek 2-kotlin-acilis
if bekle "Denemeci" 5; then yaz "✅ eski veri geldi (ad: Denemeci)"; else
  if bul "hoş geldin" >/dev/null; then yaz "❌ eski veri gelmedi: kurulum ekranı açıldı"; else yaz "❓ ad görünmüyor"; fi; fi
# kurulum açıldıysa geç
for i in 1 2 3; do for t in "Başlayalım" "Devam" "Uygulamaya geç" "Hadi başlayalım"; do if k=$(bul "$t" tam); then adb shell input tap $k; sleep 2; break; fi; done; done
for t in "Anladım" "Sonra"; do k=$(bul "$t" tam) && adb shell input tap $k && sleep 1; done
cek 2-kotlin-ana

yaz "=== 3. Not ekleme ==="
tikla "＋" tam; tikla "Dişçiye git"; adb shell input text "Kotlin%sdeneme%snotu"; adb shell input keyevent 111; sleep 1
tikla "Saat yok" tam; tikla "Kaydet" tam; sleep 2; cek 3-kayit
var "Kotlin deneme notu" 5 "not eklendi ve ekranda"

yaz "=== 4. Verki (sunucu) ==="
adb shell am force-stop net.iplan; adb shell monkey -p net.iplan -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 5
var "Kotlin deneme notu" 5 "uygulama kapanıp açılınca not duruyor (kayıt çalışıyor)"
tikla "Verki'ye sor"; sleep 2
for t in "Anladım"; do k=$(bul "$t" tam) && adb shell input tap $k && sleep 1; done
SAAT=$(adb shell 'date -d @$(( $(date +%s) + 180 )) +%H:%M' 2>/dev/null | tr -d '' | grep -E '^[0-9]{2}:[0-9]{2}$')
[ -z "$SAAT" ] && SAAT=$(date -u -d "+3 min" +%H:%M)
yaz "  cihaz saati: $(adb shell date +%H:%M | tr -d '\r'), hatırlatma: $SAAT"
tikla "Verki'ye yaz"; adb shell input text "Bugun%ssaat%s${SAAT}%sicin%ssu%sic%sdiye%shatirlatma%skur"; adb shell input keyevent 111; sleep 1
tikla "➤" tam
if bekle "Geri al" 20; then yaz "✅ Verki cevap verdi ve işlemi yaptı"; else
  if bul "cevap veremedim" >/dev/null || bul "İnternete" >/dev/null || bul "yoğun" >/dev/null; then yaz "❌ Verki hata mesajı verdi"; else yaz "❌ Verki işlem yapmadı"; fi; fi
cek 4-verki

yaz "=== 5. Hatırlatma bildirimi ==="
adb shell input keyevent 3
for i in $(seq 1 40); do
  if adb shell dumpsys notification --noredact 2>/dev/null | grep -qiE "su (ic|iç)"; then GELDI=1; break; fi; sleep 6; done
cek 5-bildirim
if [ "${GELDI:-0}" = 1 ]; then yaz "✅ hatırlatma bildirimi zamanında geldi"; else yaz "❌ hatırlatma bildirimi gelmedi (4 dk beklendi)"; adb shell dumpsys alarm | grep -A3 "net.iplan" | head -20 >> $SONUC; fi
adb shell cmd statusbar expand-notifications; sleep 2; cek 5-bildirim-perde; adb shell cmd statusbar collapse

yaz "=== 6. Play sürümü: kendi anahtarı ==="
adb install -r iplan-play.apk >/dev/null && yaz "✅ Play sürümü ayrı uygulama olarak kuruldu" || yaz "❌ Play sürümü kurulamadı"
P=$(aapt dump badging iplan-play.apk 2>/dev/null | sed -n "s/package: name='\([^']*\)'.*/\1/p"); P=${P:-net.iplan.app}
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 7
if k=$(bul "Adın"); then adb shell input tap $k; sleep 1; adb shell input text "Oyuncu"; adb shell input keyevent 111; fi
for i in 1 2 3; do for t in "Başlayalım" "Devam" "Uygulamaya geç" "Hadi başlayalım"; do if k=$(bul "$t" tam); then adb shell input tap $k; sleep 2; break; fi; done; done
adb shell am start -n $P/net.iplan.AnaEkran --es ekran verki >/dev/null; sleep 3
var "Anahtarı bağla" 5 "Verki anahtar istiyor"
tikla "Anahtarı bağla" tam; tikla "buraya yapıştır"; adb shell input text "AIzaSyBozukAnahtar0000000000000000000"; adb shell input keyevent 111; sleep 1
tikla "Kaydet" tam
var "çalışmadı" 10 "yanlış anahtar reddedildi"
cek 6-play-anahtar

adb logcat -d > tam/logcat.txt
if grep -q "FATAL EXCEPTION" tam/logcat.txt; then yaz "❌ ÇÖKME VAR"; grep -A25 "FATAL EXCEPTION" tam/logcat.txt | head -40 >> $SONUC; fi
echo; cat $SONUC
