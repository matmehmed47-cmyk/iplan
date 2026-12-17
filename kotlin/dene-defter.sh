#!/usr/bin/env bash
# Defter: ana sayfa kartı, kategori, not yazma, madde, sabitleme, bitirme, silme/geri getirme, kategori silme, arama.
# Play deneme sürümü, örnek verilerle (kaydedilmez).
set -u
Q=net.iplan.app/net.iplan.AnaEkran
SONUC=ekranlar/defter-sonuc.txt; : > $SONUC
yaz() { echo "$1" | tee -a $SONUC; }
cek() { sleep "${2:-2}"; adb exec-out screencap -p > "ekranlar/$1.png"; }
dok() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > ekranlar/u.xml 2>/dev/null; }
bul() { dok; python3 kotlin/ui.py ekranlar/u.xml "$1" ${2:-}; }
bekle() { for i in $(seq 1 ${2:-6}); do if bul "$1" >/dev/null; then return 0; fi; sleep 1.2; done; return 1; }
tikla() { local k; k=$(bul "$1" ${2:-}) || { yaz "  (bulunamadı: $1)"; return 1; }; adb shell input tap $k; sleep 1.5; }
varK() { if bekle "$1"; then yaz "✅ $2"; else yaz "❌ $2"; fi; }
yokK() { sleep 1; if bul "$1" >/dev/null; then yaz "❌ $2"; else yaz "✅ $2"; fi; }
yazdir() { adb shell input text "$1"; sleep 1; }
geri() { tikla "‹" tam; }
ac() { adb shell am start -W -n $Q --ez demo true "$@" >/dev/null; sleep 3; }
kaydir() { for i in 1 2 3 4 5; do if bul "$1" >/dev/null; then return 0; fi; adb shell input swipe 540 1600 540 800; sleep 1; done; return 1; }
YOG=$(adb shell wm density | grep -o '[0-9]*' | tail -1); dp() { echo $(( $1 * YOG / 160 )); }
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0

yaz "=== 1. Ana sayfadaki Defter kartı ==="
ac --es ekran ana
kaydir "Defter"; cek d1-ana-kart 1
varK "Defter" "ana sayfada Defter kartı var"
varK "Son: Sayfa 75-76 ödevi" "kartta son not yazıyor"

yaz "=== 2. Defter ekranı ==="
tikla "Defter" tam; cek d2-defter 1
varK "Kategoriler" "Defter ekranı açıldı"
varK "Genel" "Genel kategorisi var"
varK "Matematik" "Matematik kategorisi var"
varK "Yeni kategori" "'Yeni kategori' kutusu var"
kaydir "Son notlar"; varK "Son notlar" "son notlar listesi var"

yaz "=== 3. Yeni kategori ==="
ac --es ekran defter
tikla "Yeni kategori"; cek d3-yeni-kategori 1
varK "Kategori adı" "yeni kategori formu açıldı"
tikla "Kategori adı"; yazdir "Fen"
tikla "Kaydet" tam; cek d3b-fen 1
varK "Bu kategori boş" "Fen kategorisi açıldı ve boş"

yaz "=== 4. Yeni not yazma ==="
tikla "Yeni not"; sleep 1
varK "Yazmaya başla" "not sayfası açıldı"
yazdir "Sayfa%s80%sdeney%sraporu%syazilacak"
tikla "Başlık" tam; yazdir "Deney"
cek d4-not-yaziliyor 1
varK "kaydedildi" "yazı kendiliğinden kaydedildi"
adb shell input keyevent 4; sleep 1; geri; cek d4b-liste 1
varK "Deney" "not listede başlığıyla görünüyor"
varK "Sayfa 80 deney raporu" "listede yazının önizlemesi var"

yaz "=== 5. Madde, sabitleme, bitirme ==="
tikla "Deney" tam; sleep 1
tikla "Madde" tam; yazdir "Malzeme%slistesi"; adb shell input keyevent 66; sleep 1.5
varK "MADDELER · 0/1" "madde eklendi (0/1)"
k=$(bul "Malzeme listesi" sol) && { set -- $k; adb shell input tap $(( $1 - $(dp 25) )) $2; sleep 1.5; }
varK "MADDELER · 1/1" "maddenin kutusuna basınca işaretlendi (1/1)"
adb shell input keyevent 4; sleep 1
tikla "Sabitle" tam; varK "Sabitlendi" "📌 sabitlendi mesajı"
tikla "Bitirdim" tam; varK "Tamamlandı" "✓ tamamlandı işareti"
cek d5-not-sayfasi 0
geri; cek d5b-sabit-liste 1
varK "Sabitlenenler" "listede 'Sabitlenenler' bölümü"
varK "☑ 1/1" "listede madde sayısı (☑ 1/1)"

yaz "=== 6. Geri tuşu ==="
tikla "Deney" tam; sleep 1; adb shell input keyevent 4; sleep 1; adb shell input keyevent 4; sleep 1.5
varK "Sabitlenenler" "telefonun geri tuşu nottan listeye döndü"

yaz "=== 7. Not silme ve Silinenler ==="
tikla "Deney" tam; sleep 1; adb shell input keyevent 4; sleep 1
tikla "Diğer" tam; cek d6-not-menusu 1
tikla "Notu sil"; cek d6b-silindi 0
varK "Bu kategori boş" "not silindi, kategori boş kaldı"
geri; kaydir "Silinenler"; cek d7-silinenler-satiri 1
varK "Silinenler (1)" "Defter'de 'Silinenler (1)' görünüyor"
tikla "Silinenler (1)"; cek d7b-silinenler 1
varK "30 gün sonra silinecek" "silinen not 30 gün sayıyor"
tikla "Geri getir"; varK "Not geri geldi" "'Geri getir' notu geri getirdi"
cek d7c-geri-geldi 0

yaz "=== 8. Kategori silinince notlar Genel'e ==="
geri; tikla "Fen" tam; sleep 1
tikla "⋯" tam; tikla "Kategoriyi sil"; cek d8-kategori-sil 1
varK "Genel kategorisine taşınır" "silmeden önce soruyor"
tikla "Evet, kategoriyi sil"; cek d8b-silindi 0
varK "notları Genel'de" "Fen silindi, notu Genel'e geçti"
tikla "Genel" tam; sleep 1; cek d8c-genel 1
varK "Deney" "not Genel kategorisinde"

yaz "=== 9. Boş not saklanmaz ==="
tikla "Yeni not"; sleep 1; adb shell input keyevent 4; sleep 1; geri; sleep 1
yokK "Adsız not" "hiçbir şey yazılmayan not listeye eklenmedi"

yaz "=== 10. Arama ==="
ac --es ekran defter
tikla "Defterde ara"; yazdir "kesir"; adb shell input keyevent 4; sleep 1; cek d9-arama 1
varK "Kesirler konu özeti" "'kesir' araması Kesirler notunu buldu"
varK "Sayfa 75-76 ödevi" "'kesir' yazıda geçen ödevi de buldu"
yokK "Kitap özeti" "ilgisiz not aramada çıkmadı"

yaz "=== 11. Uzun not sayfası ==="
ac --es ekran defter
tikla "Matematik" tam; tikla "Kesirler konu özeti"; cek d10-uzun-not 1
varK "Kural 6" "uzun yazının tamamı sayfada"
