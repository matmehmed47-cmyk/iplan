#!/usr/bin/env bash
# Çok saatli hatırlatma: artıdan ekleme formunda "＋ Bir saat daha", silme, kaydetme ve listelerde görünüm.
# Play deneme sürümü, örnek verilerle (kaydedilmez).
set -u
Q=net.iplan.app/net.iplan.AnaEkran
SONUC=ekranlar/coksaat-sonuc.txt; : > $SONUC
yaz() { echo "$1" | tee -a $SONUC; }
cek() { sleep "${2:-2}"; adb exec-out screencap -p > "ekranlar/$1.png"; }
dok() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > ekranlar/u.xml 2>/dev/null; }
bul() { dok; python3 kotlin/ui.py ekranlar/u.xml "$1" ${2:-}; }
bekle() { for i in $(seq 1 ${2:-6}); do if bul "$1" >/dev/null; then return 0; fi; sleep 1.2; done; return 1; }
tikla() { local k; k=$(bul "$1" ${2:-}) || { yaz "  (bulunamadı: $1)"; return 1; }; adb shell input tap $k; sleep 1.5; }
varK() { if bekle "$1"; then yaz "✅ $2"; else yaz "❌ $2"; fi; }
kaydir() { for i in 1 2 3 4 5; do if bul "$1" >/dev/null; then return 0; fi; adb shell input swipe 540 1700 540 1000; sleep 1; done; return 1; }
# Ekrandaki "SS:DD · SS:DD · SS:DD" yazısındaki saat sayısı
saatSay() { dok; grep -oE '[0-9]{2}:[0-9]{2}( · [0-9]{2}:[0-9]{2})+' ekranlar/u.xml | awk -F' · ' '{print NF}' | sort -nr | head -1; }
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0

yaz "=== 1. Formda '＋ Bir saat daha' ==="
adb shell am start -W -n $Q --ez demo true --es ekran ana --es ac ekle >/dev/null; sleep 3
tikla "Örn: Dişçiye git"; adb shell input text "Ilac"; sleep 1; adb shell input keyevent 111; sleep 1
tikla "Yarın" tam
kaydir "＋ Bir saat daha"; varK "＋ Bir saat daha" "formda '＋ Bir saat daha' düğmesi var"
tikla "＋ Bir saat daha"; tikla "＋ Bir saat daha"; tikla "＋ Bir saat daha"; tikla "＋ Bir saat daha"; cek c1-bes-saat 1
if bul "＋ Bir saat daha" >/dev/null; then yaz "❌ 5 saatten sonra düğme hâlâ görünüyor"; else yaz "✅ 5 saat olunca '＋ Bir saat daha' kayboldu (sınır 5)"; fi
varK "Bu saatlerin her birinde bildirim gelir" "açıklama: her saatte bildirim, Yaptım deyince kalanı gelmez"
tikla "Saati sil 5"; tikla "Saati sil 4"; cek c2-uc-saat 1
if bul "Saati sil 4" >/dev/null; then yaz "❌ saat silinemedi"; else yaz "✅ 🗑️ ile iki saat silindi, 3 saat kaldı"; fi
varK "＋ Bir saat daha" "silince '＋ Bir saat daha' geri geldi"

yaz "=== 2. Kaydetme ==="
kaydir "Kaydet"; tikla "Kaydet" tam; cek c3-kaydedildi 0
varK "3 saatte hatırlatacağım" "kaydedildi: '3 saatte hatırlatacağım'"

yaz "=== 3. Ana sayfada Yaklaşanlar ==="
adb shell am start -W -n $Q --es ekran ana >/dev/null; sleep 2; cek c4-yaklasanlar 1
varK "Ilac" "hatırlatma Yaklaşanlar'da"
n=$(saatSay); if [ "${n:-0}" = "3" ]; then yaz "✅ Yaklaşanlar'da 3 saat yan yana yazıyor"; else yaz "❌ Yaklaşanlar'da saatler yan yana değil (${n:-0})"; fi

yaz "=== 4. Düzenleme: bir saati silip güncelleme ==="
tikla "Ilac"; cek c5-menu 1
n=$(saatSay); if [ "${n:-0}" = "3" ]; then yaz "✅ menü başlığında 3 saat"; else yaz "❌ menü başlığında saatler yok (${n:-0})"; fi
tikla "Düzenle"; sleep 1
kaydir "Saati sil 3"; tikla "Saati sil 3"; kaydir "Güncelle"; tikla "Güncelle" tam; sleep 1
adb shell am start -W -n $Q --es ekran ana >/dev/null; sleep 2; cek c6-guncellendi 1
n=$(saatSay); if [ "${n:-0}" = "2" ]; then yaz "✅ güncellenince 2 saat kaldı"; else yaz "❌ güncelleme sonrası saat sayısı ${n:-0}"; fi

yaz "=== 5. Takvimde (yarın) ==="
adb shell am start -W -n $Q --es ekran takvim >/dev/null; sleep 2
# Takvim bugünle açılır; yarının gününe dokunulur (telefonun kendi saatine göre)
YARIN=$(python3 -c "import datetime,sys; print((datetime.datetime.fromtimestamp(int(sys.argv[1])).date()+datetime.timedelta(1)).day)" $(adb shell date +%s | tr -d '\r'))
tikla "$YARIN" tam; sleep 1; kaydir "Ilac"; cek c7-takvim 1
varK "Ilac" "takvimde yarının listesinde"
n=$(saatSay); if [ "${n:-0}" = "2" ]; then yaz "✅ takvim satırında 2 saat yan yana (🔔 ... · ...)"; else yaz "❌ takvim satırında saatler yok (${n:-0})"; fi
