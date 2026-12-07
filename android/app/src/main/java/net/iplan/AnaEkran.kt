package net.iplan

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.view.ViewTreeObserver
import java.util.concurrent.Executors
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.io.File

/** iPlan'ın ekranı: telefondaki web dosyalarını gösterir (internetsiz çalışır), telefonla köprü kurar. */
class AnaEkran : Activity() {
    private val YEREL = "https://appassets.androidplatform.net/assets/www/index.html"
    private lateinit var web: WebView
    private var dosyaSecici: ValueCallback<Array<Uri>>? = null
    private var hazir = false
    /** Ekran ilk kez çizildi mi (JS "acildi" der). O zamana kadar telefonun açılış simgesi ekranda kalır, siyah görünmez. */
    @Volatile private var ekranHazir = false
    /** Bildirim kurma sırayla ve arka planda: ekranı bekletmez. */
    private val alarmSirasi = Executors.newSingleThreadExecutor()
    private var bekleyenEkran: String? = null
    // Canlı ses yazma: konuştukça yazı sayfaya akar, kullanıcı durdurana kadar dinler.
    private var dinleyici: SpeechRecognizer? = null
    private var dinliyor = false
    private var sesBirikmis = ""
    private var sesIpuclari = arrayListOf<String>()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val acilis = System.currentTimeMillis()
        val icerik = findViewById<View>(android.R.id.content)
        icerik.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ekranHazir && System.currentTimeMillis() - acilis < 3000) { icerik.postDelayed({ icerik.invalidate() }, 30); return false }
                icerik.viewTreeObserver.removeOnPreDrawListener(this); return true
            }
        })
        Bildirim.kanallar(this)
        Arayuz.hazirla(this)
        val yukleyici = WebViewAssetLoader.Builder().addPathHandler("/assets/", Arayuz.Yol(this)).build()
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.textZoom = 100
        web.setBackgroundColor(getColor(R.color.zemin))
        web.addJavascriptInterface(Kopru(), "Android")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = yukleyici.shouldInterceptRequest(r.url)
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.host == "appassets.androidplatform.net") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                return true
            }
            override fun onPageFinished(v: WebView, url: String) {
                hazir = true
                bekleyenEkran?.let { ekranAc(it) }; bekleyenEkran = null
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                dosyaSecici?.onReceiveValue(null)
                dosyaSecici = cb
                val i = Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                startActivityForResult(Intent.createChooser(i, "Yedek dosyasını seç"), 7)
                return true
            }
        }
        bekleyenEkran = intent?.getStringExtra("ekran")
        web.loadUrl(YEREL)
        denemeIzle()
        Thread { Alarmlar.yenidenKur(this) }.start()
    }

    private fun ekranAc(e: String) = web.evaluateJavascript("window.iplanAc && iplanAc(${JSONObject.quote(e)})", null)

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i); setIntent(i)
        i.getStringExtra("ekran")?.let { if (hazir) ekranAc(it) else bekleyenEkran = it }
    }

    override fun onResume() {
        super.onResume()
        if (hazir) web.evaluateJavascript("window.iplanDondu && iplanDondu()", null)
        Arayuz.denetle(this) { runOnUiThread { yeniArayuz() } }
    }

    /** Yeni tasarım indi: sayfa izin verirse hemen yenile (açık pencere varsa kapanınca yenilenir). */
    private fun yeniArayuz() {
        if (isFinishing) return
        web.evaluateJavascript("window.iplanYeniArayuz ? iplanYeniArayuz() : 'yok'") { s -> if (s == "\"yok\"") web.reload() }
        denemeIzle()
    }

    /** Yeni indirilen ekran 20 sn içinde "açıldım" demezse (beyaz ekran) uygulamanın içindeki ekrana dön. */
    private fun denemeIzle() {
        if (!Arayuz.denemede(this)) return
        web.postDelayed({
            if (!isFinishing && Arayuz.denemede(this)) { Arayuz.geriDon(this); web.loadUrl(YEREL) }
        }, 20_000)
    }

    override fun onPause() {
        super.onPause()
        if (dinliyor) sesBitir("")
    }

    private fun js(kod: String) = web.evaluateJavascript(kod, null)
    private fun sesAra(metin: String) = js("window.iplanSesAra && iplanSesAra(${JSONObject.quote(metin)})")
    private fun birlestir(a: String, b: String) = listOf(a.trim(), b.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    private fun sesNiyet() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        .putExtra("android.speech.extra.ENABLE_FORMATTING", "quality")
        .putStringArrayListExtra("android.speech.extra.BIASING_STRINGS", sesIpuclari)

    /** En iyi tanıyan servis: varsa Google'ınki, yoksa telefonun varsayılanı. */
    private fun sesServisi(): ComponentName? {
        val hepsi = try { packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0) } catch (_: Exception) { emptyList() }
        val sira = listOf("com.google.android.googlequicksearchbox", "com.google.android.tts", "com.google.android.as")
        for (paket in sira) hepsi.firstOrNull { it.serviceInfo.packageName == paket }?.let { return ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        return null
    }

    private fun sesBasla() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 11); return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            try { startActivityForResult(sesNiyet(), 8) } catch (_: Exception) { js("window.iplanSesBitti && iplanSesBitti('yok')") }
            return
        }
        sesBirikmis = ""; dinliyor = true
        dinleyici?.destroy()
        dinleyici = (sesServisi()?.let { SpeechRecognizer.createSpeechRecognizer(this, it) } ?: SpeechRecognizer.createSpeechRecognizer(this)).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { js("window.iplanSesDurum && iplanSesDurum('dinliyor')") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(r: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(t: Int, p: Bundle?) {}
                override fun onPartialResults(p: Bundle?) {
                    val k = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                    sesAra(birlestir(sesBirikmis, k))
                }
                override fun onResults(p: Bundle?) {
                    val k = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                    sesBirikmis = birlestir(sesBirikmis, k)
                    sesAra(sesBirikmis)
                    if (dinliyor) yenidenDinle() else sesBitir(null)
                }
                override fun onError(hata: Int) {
                    val sessiz = hata == SpeechRecognizer.ERROR_NO_MATCH || hata == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (dinliyor && sessiz) { yenidenDinle(); return }
                    sesBitir(if (sessiz || hata == SpeechRecognizer.ERROR_CLIENT) "" else if (hata == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) "izin" else "hata$hata")
                }
            })
            startListening(sesNiyet())
        }
    }
    /** Kullanıcı durdurmadıysa, sessizlikte kapanan tanımayı yeniden başlatır (sürekli dinleme). */
    private fun yenidenDinle() {
        web.postDelayed({ if (dinliyor) try { dinleyici?.startListening(sesNiyet()) } catch (_: Exception) { sesBitir("") } }, 50)
    }
    private fun sesBitir(hata: String?) {
        dinliyor = false
        try { dinleyici?.destroy() } catch (_: Exception) {}
        dinleyici = null
        js("window.iplanSesBitti && iplanSesBitti(${if (hata.isNullOrEmpty()) "null" else JSONObject.quote(hata)})")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 11) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) sesBasla() else js("window.iplanSesBitti && iplanSesBitti('izin')")
            return
        }
        web.evaluateJavascript("window.iplanIzinYenile && iplanIzinYenile()", null)
    }

    @Deprecated("Activity API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7) {
            val u = data?.data
            dosyaSecici?.onReceiveValue(if (resultCode == RESULT_OK && u != null) arrayOf(u) else null)
            dosyaSecici = null
        }
        if (requestCode == 8) {
            val metin = if (resultCode == RESULT_OK) data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "" else ""
            sesAra(metin)
            sesBitir(null)
        }
    }

    @Deprecated("Activity API")
    override fun onBackPressed() {
        web.evaluateJavascript("window.iplanGeri ? iplanGeri() : false") { s -> if (s != "true") runOnUiThread { moveTaskToBack(true) } }
    }

    private fun ayarAc(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }

    inner class Kopru {
        // Dosya yoksa "", okunamazsa "!HATA" döner (web bozuk veriyi boş sanıp üzerine yazmasın diye)
        @JavascriptInterface fun veriOku(): String {
            val f = File(filesDir, "veri.json")
            if (!f.exists()) return ""
            return try { f.readText() } catch (_: Exception) { "!HATA" }
        }
        @JavascriptInterface fun veriOnceki(): String = try { File(filesDir, "veri.onceki.json").readText() } catch (_: Exception) { "" }
        @JavascriptInterface fun veriYaz(s: String): Boolean = try {
            val asil = File(filesDir, "veri.json")
            if (asil.exists()) {
                val eski = try { asil.readText() } catch (_: Exception) { "" }
                val saglam = try { org.json.JSONObject(eski); true } catch (_: Exception) { false }
                // Sağlamsa bir önceki kopya olur; bozuksa silinmez, kenara alınır
                if (saglam) File(filesDir, "veri.onceki.json").writeText(eski)
                else asil.renameTo(File(filesDir, "veri-bozuk-${System.currentTimeMillis()}.json"))
            }
            val gecici = File(filesDir, "veri.json.yeni"); gecici.writeText(s)
            if (!gecici.renameTo(asil)) { asil.writeText(s); gecici.delete() }
            true
        } catch (_: Exception) { false }
        @JavascriptInterface fun olaylariAl(): String = Alarmlar.olaylariAl(this@AnaEkran)
        @JavascriptInterface fun kacanlar(): Int = Alarmlar.kacanlar(this@AnaEkran)
        @JavascriptInterface fun acildi() { ekranHazir = true; Arayuz.acildi(this@AnaEkran) }
        @JavascriptInterface fun alarmlariKur(s: String) { alarmSirasi.execute { try { Alarmlar.kur(this@AnaEkran, s) } catch (_: Exception) {} } }

        @JavascriptInterface fun bildirimDurum(): String {
            val izin = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            val nm = getSystemService(android.app.NotificationManager::class.java)
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            return JSONObject()
                .put("izin", izin && nm.areNotificationsEnabled() && (nm.getNotificationChannel(Bildirim.KANAL)?.importance ?: 1) != android.app.NotificationManager.IMPORTANCE_NONE)
                .put("kanalKapali", nm.areNotificationsEnabled() && nm.getNotificationChannel(Bildirim.KANAL)?.importance == android.app.NotificationManager.IMPORTANCE_NONE)
                .put("tamAlarm", Alarmlar.tamAlarmVar(this@AnaEkran))
                .put("pil", pm.isIgnoringBatteryOptimizations(packageName))
                .put("marka", "${Build.MANUFACTURER} ${Build.BRAND}")
                .put("model", Build.MODEL)
                .put("sdk", Build.VERSION.SDK_INT).toString()
        }
        @JavascriptInterface fun bildirimIste() = runOnUiThread {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !getSharedPreferences("a", MODE_PRIVATE).getBoolean("soruldu", false)) {
                getSharedPreferences("a", MODE_PRIVATE).edit().putBoolean("soruldu", true).apply()
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9)
            } else bildirimAyarAc()
        }
        @JavascriptInterface fun bildirimAyarAc() {
            ayarAc(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) || uygulamaAyarAc()
        }
        @JavascriptInterface fun tamAlarmAc() {
            if (Build.VERSION.SDK_INT >= 31) ayarAc(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) || uygulamaAyarAc()
        }
        @SuppressLint("BatteryLife")
        @JavascriptInterface fun pilAc() {
            ayarAc(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) ||
                ayarAc(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        /** Tecno/Infinix (HiOS), Xiaomi gibi markaların otomatik başlatma ekranı. Bulamazsa false. */
        @JavascriptInterface fun otoBaslatAc(): Boolean {
            val adaylar = listOf(
                "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
                "com.transsion.phonemanager" to "com.itel.autobootmanager.activity.AutoBootMgrActivity",
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
                "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            )
            for ((p, s) in adaylar) if (ayarAc(Intent().setComponent(ComponentName(p, s)))) return true
            return false
        }
        @JavascriptInterface fun uygulamaAyarAc(): Boolean = ayarAc(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        @JavascriptInterface fun denemeBildirim() {
            Bildirim.hemen(this@AnaEkran, "iPlan çalışıyor 🎉", "Bildirimler sorunsuz geliyor. Şimdi uygulamayı kapat; 1 dakika sonra bir tane daha gelecek.")
            Alarmlar.denemeKur(this@AnaEkran)
        }
        @JavascriptInterface fun paylas(ad: String, metin: String) = runOnUiThread {
            try {
                val klasor = File(cacheDir, "paylas").apply { mkdirs() }
                val f = File(klasor, ad); f.writeText(metin)
                val u = FileProvider.getUriForFile(this@AnaEkran, "net.iplan.dosya", f)
                val i = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_SUBJECT, "iPlan yedeği").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                startActivity(Intent.createChooser(i, "Yedeği nereye kaydedeyim?"))
            } catch (_: Exception) {}
        }
        @JavascriptInterface fun surumKodu(): Long = try {
            val pi = packageManager.getPackageInfo(packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        } catch (_: Exception) { 0L }
        @JavascriptInterface fun disAc(u: String) { ayarAc(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
        @JavascriptInterface fun arayuzSurumu(): String = Arayuz.surum(this@AnaEkran)
        /** Canlı ses yazmayı başlatır; yazı iplanSesAra(...) ile sayfaya akar, gönderme kullanıcıdadır. */
        /** Tanıyıcıya ipucu kelimeler (plan iş adları vb.), JSON dizi. */
        @JavascriptInterface fun sesIpucu(json: String) {
            sesIpuclari = try { val a = org.json.JSONArray(json); ArrayList((0 until minOf(a.length(), 50)).map { a.getString(it) }) } catch (_: Exception) { arrayListOf() }
        }
        @JavascriptInterface fun sesServisAdi(): String = sesServisi()?.packageName ?: "varsayılan"
        @JavascriptInterface fun sesBaslat(): Boolean { runOnUiThread { if (!dinliyor) sesBasla() }; return true }
        /** Dinlemeyi bitirir: son kelimeler gelir, sonra iplanSesBitti çağrılır. */
        @JavascriptInterface fun sesDurdur() = runOnUiThread {
            if (!dinliyor) return@runOnUiThread
            dinliyor = false
            try { dinleyici?.stopListening() } catch (_: Exception) { sesBitir(null) }
            web.postDelayed({ if (dinleyici != null && !dinliyor) sesBitir(null) }, 2500)
        }
    }
}
