#!/usr/bin/env bash
# Play mağaza görüntüleri (yeni özellikler): Defter, not sayfası, çok saatli hatırlatma. Örnek verilerle, kaydedilmez.
set -u
Q=net.iplan.app/net.iplan.AnaEkran
cek() { sleep "${2:-2}"; adb exec-out screencap -p > "ekranlar/$1.png"; }
dok() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > ekranlar/u.xml 2>/dev/null; }
bul() { dok; python3 kotlin/ui.py ekranlar/u.xml "$1" ${2:-}; }
tikla() { local k; k=$(bul "$1" ${2:-}) || { echo "  (bulunamadı: $1)"; return 1; }; adb shell input tap $k; sleep 1.5; }
kaydir() { for i in 1 2 3 4 5; do if bul "$1" >/dev/null; then return 0; fi; adb shell input swipe 540 1700 540 1000; sleep 1; done; return 1; }
adb shell am start -W -n $Q --ez demo true --es ekran defter >/dev/null; cek magaza-defter 4
adb shell am start -W -n $Q --es ac notAc --es baslik "Sayfa 75" >/dev/null; cek magaza-not 4
adb shell input keyevent 111; sleep 1; cek magaza-not 1
# Not sayfası açık kalmasın: uygulama kapatılıp formla yeniden açılır
adb shell am force-stop net.iplan.app; sleep 1
adb shell am start -W -n $Q --ez demo true --es ekran ana --es ac ekle >/dev/null; sleep 3
tikla "Örn: Dişçiye git"; adb shell input text "Vitamin%sal"; sleep 1; adb shell input keyevent 111; sleep 1
kaydir "＋ Bir saat daha"; tikla "＋ Bir saat daha"; tikla "＋ Bir saat daha"
kaydir "Her gün"; tikla "Her gün" tam
cek magaza-coksaat 1
bul "Bir saat daha" >/dev/null && echo "mağaza: çok saatli form çekildi" || echo "mağaza: çok saatli form AÇILMADI"
adb shell am force-stop net.iplan.app
