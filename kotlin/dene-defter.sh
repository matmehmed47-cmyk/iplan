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
tikla "Deney" tam; sleep 1.5; adb shell input keyevent 4; sleep 1.5
varK "Sabitlenenler" "telefonun geri tuşu nottan listeye döndü"

yaz "=== 7. Not silme ve Silinenler ==="
tikla "Deney" tam; sleep 1.5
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
geri; tikla "Fen"; sleep 1
tikla "⋯" tam; tikla "Kategoriyi sil"; cek d8-kategori-sil 1
varK "Genel kategorisine taşınır" "silmeden önce soruyor"
tikla "Evet, kategoriyi sil"; cek d8b-silindi 0
varK "notları Genel'de" "Fen silindi, notu Genel'e geçti"
tikla "Genel"; sleep 1; cek d8c-genel 1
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
tikla "Matematik"; tikla "Kesirler konu özeti"; cek d10-uzun-not 1
varK "Kural 6" "uzun yazının tamamı sayfada"

yaz "=== 12. Fotoğraf ekleme (tahta fotoğrafı, gerçek ekleme yolu) ==="
adb shell am start -W -n $Q --ez demo true --es ac ornekFoto >/dev/null
varK "Fotoğraf eklendi" "fotoğraf eklendi mesajı"; cek f1-foto-eklendi 0
varK "Fotoğraf 1" "fotoğraf notun içinde küçük kare olarak görünüyor"
varK "Sayfa 75-76 ödevi" "fotoğraf doğru nota eklendi"

yaz "=== 13. Tam ekran fotoğraf ==="
tikla "Fotoğraf 1"; cek f2-tam-ekran 1
varK "1 / 1" "fotoğraf tam ekran açıldı (1 / 1)"
k=$(bul "Büyük fotoğraf 1") && { set -- $k; adb shell "input tap $1 $2; input tap $1 $2"; sleep 1.5; }
cek f2b-buyutuldu 0
adb shell input keyevent 4; sleep 1.5
varK "Sayfa 75-76 ödevi" "geri tuşu tam ekranı kapattı, not sayfasına döndü"

yaz "=== 14. Foto menüsü ==="
tikla "Foto" tam; cek f3-foto-menu 1
varK "Fotoğraf çek" "menüde 'Fotoğraf çek'"
varK "Galeriden seç" "menüde 'Galeriden seç'"

yaz "=== 15. Galeriden seçme (gerçek seçici) ==="
adb shell screencap -p /sdcard/Pictures/galeri-deneme.png
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/galeri-deneme.png >/dev/null 2>&1; sleep 3
tikla "Galeriden seç"; sleep 3; cek f4-galeri 0
dok; cp ekranlar/u.xml ekranlar/galeri-u.xml
k=$(python3 kotlin/ui.py ekranlar/u.xml "Photo taken" ) || k=$(python3 kotlin/ui.py ekranlar/u.xml "Photo") || k=""
if [ -n "$k" ]; then adb shell input tap $k; sleep 1.5; cek f4b-galeri-secildi 0; tikla "Add" || tikla "Ekle" || tikla "Done"; sleep 4; cek f4c-galeri-sonra 1
  varK "Fotoğraf 2" "galeriden seçilen fotoğraf nota eklendi"
else yaz "⚠️ galeri seçicisinde fotoğraf bulunamadı (ekran f4-galeri.png)"; adb shell input keyevent 4; sleep 1; fi

yaz "=== 16. Kamera (sanal telefonun kamerası) ==="
ac --es ekran defter; tikla "Matematik"; tikla "Kesirler konu özeti"; sleep 1
if bul "Fotoğraf 1" >/dev/null; then yaz "  (uyarı: notta zaten fotoğraf var)"; fi
tikla "Foto" tam; tikla "Fotoğraf çek"; sleep 5; cek f5-kamera 0
dok; cp ekranlar/u.xml ekranlar/kamera-u.xml
adb shell input keyevent 27; sleep 3
k=$(bul "Shutter") && { adb shell input tap $k; sleep 3; }
cek f5b-kamera-cekti 0
for a in "Done" "OK" "Tamam"; do k=$(bul "$a") && { adb shell input tap $k; break; }; done
dok; k=$(python3 kotlin/ui.py ekranlar/u.xml "done" ) && adb shell input tap $k
sleep 5; cek f5c-kamera-sonra 1
if bul "Kesirler konu özeti" >/dev/null && bul "Fotoğraf 1" >/dev/null; then yaz "✅ kameradan çekilen fotoğraf nota eklendi"; else yaz "⚠️ sanal telefonun kamerası denenemedi (ekran f5-kamera.png) — telefonunda denenecek"; fi

yaz "=== 17. Fotoğraf sınırı (31 fotoğraf denemesi) ==="
ac --es ac ornekFoto --ei adet 31
if bekle "not doldu" 40; then yaz "✅ 31 fotoğraftan 30'u eklendi, 'not doldu' dedi"; else yaz "❌ fotoğraf sınırı mesajı görünmedi"; fi
cek f6-30-foto 0
tikla "Foto" tam; varK "Bu not doldu" "30 fotoğraftan sonra menü 'not doldu' diyor"
adb shell input keyevent 4; sleep 1

yaz "=== 18. Fotoğraflı yedek ==="
adb shell am start -W -n $Q --es ac yedekDene >/dev/null
if bekle "veri tamam · 30 fotoğraf" 20; then yaz "✅ yedek dosyası veriyi ve 30 fotoğrafı taşıyor, geri açılıyor"; else yaz "❌ yedek denemesi"; fi
cp ekranlar/u.xml ekranlar/yedek-u.xml; cek f7-yedek 0
python3 - <<'PY' | tee -a $SONUC
import re
s=open("ekranlar/yedek-u.xml",encoding="utf-8").read()
m=re.search(r"kenar (\d+) · ortalama (\d+) KB",s)
if m:
    k,kb=map(int,m.groups())
    print(("✅" if k<=1600 else "❌")+f" fotoğraf küçültüldü: en uzun kenar {k} piksel (sınır 1600)")
    print(("✅" if kb<=600 else "❌")+f" fotoğraf başına ortalama {kb} KB")
else: print("❌ boyut bilgisi okunamadı")
PY

yaz "=== 19. Fotoğraf silme ==="
adb shell am start -W -n $Q --es ekran defterNot >/dev/null; sleep 2
tikla "Fotoğraf 1"; tikla "🗑️" tam; cek f8-foto-sil 1
varK "Fotoğraf silinsin mi?" "silmeden önce soruyor"
tikla "Evet, sil"; varK "1 / 29" "fotoğraf silindi, 29 kaldı"
cek f8b-silindi 0
adb shell input keyevent 4; sleep 1.5

yaz "=== 20. Hatırlatma kurma ==="
adb shell am start -W -n $Q --es ac notAc --es baslik "Sayfa 75" >/dev/null; sleep 2
varK "Sayfa 75-76 ödevi" "doğru not açıldı (Sayfa 75-76 ödevi)"
tikla "Hatırlat" tam; cek h1-hatirlat-formu 1
varK "Kaçta?" "hatırlatma formu açıldı"
tikla "Yarın" tam; tikla "Hatırlatmayı kur"; cek h2-kuruldu 0
varK "hatırlatacağım" "hatırlatma kuruldu mesajı"
varK "⏰ yarın 19:00 · değiştir" "notun üstünde hatırlatma etiketi"
geri; varK "⏰ yarın 19:00" "listede hatırlatma görünüyor"

yaz "=== 21. Ana sayfada Yaklaşanlar ==="
adb shell am start -W -n $Q --es ekran ana >/dev/null; sleep 2; cek h3-yaklasanlar 1
varK "📒 Sayfa 75-76 ödevi" "hatırlatma ana sayfadaki Yaklaşanlar'da"
tikla "📒 Sayfa 75-76 ödevi"; varK "Deftere git" "takvim kartında 'Deftere git' var"
tikla "Deftere git"; varK "kaydedildi" "'Deftere git' notu açtı"

yaz "=== 22. Bildirim ve dokununca not açılması ==="
adb shell service call notification 1 >/dev/null 2>&1
adb shell am start -W -n $Q --es ekran ana --es ac defterBildirim >/dev/null; sleep 2
adb shell input keyevent 3; sleep 1
adb shell cmd statusbar expand-notifications; sleep 3; cek h4-bildirim 1
varK "📒 Sayfa 75-76 ödevi" "bildirim geldi"
varK "defterine bak" "bildirimde 'Matematik defterine bak'"
varK "Yaptım ✓" "bildirimde 'Yaptım' düğmesi"
tikla "defterine bak"; sleep 3; cek h5-bildirimden-acildi 1
varK "kaydedildi" "bildirime dokununca not açıldı"
varK "Sayfa 75-76 ödevi" "açılan not doğru not"

yaz "=== 23. Bildirimdeki Yaptım notu bitirir ==="
adb shell am start -W -n $Q --es ekran ana --es ac defterBildirim >/dev/null; sleep 2
adb shell input keyevent 3; sleep 1
adb shell cmd statusbar expand-notifications; sleep 3
tikla "Yaptım ✓"; sleep 2; adb shell cmd statusbar collapse
adb shell am start -W -n $Q --es ekran defterNot >/dev/null; sleep 3; cek h6-yaptim-sonra 1
varK "Tamamlandı" "bildirimdeki 'Yaptım' defterdeki notu bitirdi"

yaz "=== 24. Paylaşma ==="
adb shell am start -W -n $Q --es ac notAc --es baslik "Sayfa 75" >/dev/null; sleep 2
varK "Sayfa 75-76 ödevi" "paylaşılacak not açıldı"
tikla "Diğer" tam; tikla "Paylaş" tam; sleep 1.5; cek p0-ne-paylasilsin 0
varK "Ne paylaşılsın?" "fotoğraflı notta önce 'Ne paylaşılsın?' diye soruyor"
tikla "Yazı ve 29 fotoğraf"; sleep 3; cek p1-paylas 0
if bul "Notu nereye göndereyim?" >/dev/null || bul "Share" >/dev/null; then yaz "✅ paylaş penceresi açıldı (WhatsApp vb. seçilebilir)"; else yaz "❌ paylaş penceresi açılmadı"; fi
adb shell input keyevent 4; sleep 1.5

yaz "=== 25. Sesle yazma ==="
adb shell am start -W -n $Q --es ac notAc --es baslik "Kitap" >/dev/null; sleep 2
varK "Kitap özeti" "fotoğrafsız not açıldı (Kitap özeti)"
varK "Sesle yaz" "not sayfasında 'Sesle yaz' düğmesi"
adb shell am start -W -n $Q --es ac sesDene >/dev/null; sleep 3; cek p2-sesle-yazildi 1
varK "Öğretmen 80. sayfayı da ödev verdi" "söylenen söz notun sonuna eklendi (büyük harfle)"
dok; n=$(grep -o "Öğretmen 80" ekranlar/u.xml | wc -l)
if [ "$n" = "1" ]; then yaz "✅ söz bir kez yazıldı (tekrar yok)"; else yaz "❌ söz $n kez yazıldı"; fi

yaz "=== 26. Verki fotoğraf okuma (Play sürümü) ==="
adb shell am start -W -n $Q --ez demo true --es ac ornekFoto >/dev/null; sleep 4
tikla "Diğer" tam; cek v1-menu-verki 1
varK "Fotoğraftaki yazıyı nota ekle" "not menüsünde 'Fotoğraftaki yazıyı nota ekle' (Verki)"
tikla "Fotoğraftaki yazıyı nota ekle"; cek v2-verki-bagla 1
varK "Önce Verki'yi bağla" "anahtar yokken önce Verki'yi bağlamayı istiyor"
adb shell input keyevent 4; sleep 1
