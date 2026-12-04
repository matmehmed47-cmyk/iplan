# iPlan

Takvim, planlar ve hatırlatmalar. Android uygulaması.

- **İndir (genel):** https://github.com/matmehmed47-cmyk/iplan/releases/download/android/iplan.apk
- **İndir (Open English planlı):** https://github.com/matmehmed47-cmyk/iplan/releases/download/android/iplan-oe.apk
- **Tarayıcı önizlemesi:** https://matmehmed47-cmyk.github.io/iplan/?demo

## Yapı
- `web/` ekranlar (HTML/CSS/JS). `motor.js` beyin (planlar, kalanlar, seri, hatırlatmalar), `arayuz.js` ekranlar, `kopru.js` telefon köprüsü.
- `android/` Kotlin kabuğu: WebView, telefonun alarmıyla bildirim, bildirimdeki "Yaptım ✓ / Yarına aktar" düğmeleri, açılışta yeniden kurma.
- `test/` beynin testleri: `node --test test/motor.test.js`
- Her `main` gönderiminde GitHub Actions iki APK üretir ve `android` sürümüne koyar.
