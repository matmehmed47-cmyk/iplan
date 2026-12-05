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
import android.speech.RecognizerIntent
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
    private var bekleyenEkran: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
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
            web.evaluateJavascript("window.iplanSes && iplanSes(${JSONObject.quote(metin)})", null)
        }
    }

    @Deprecated("Activity API")
    override fun onBackPressed() {
        web.evaluateJavascript("window.iplanGeri ? iplanGeri() : false") { s -> if (s != "true") runOnUiThread { moveTaskToBack(true) } }
    }

    private fun ayarAc(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }

    inner class Kopru {
        @JavascriptInterface fun veriOku(): String = try { File(filesDir, "veri.json").readText() } catch (_: Exception) { "" }
        @JavascriptInterface fun veriYaz(s: String) {
            val gecici = File(filesDir, "veri.json.yeni"); gecici.writeText(s); gecici.renameTo(File(filesDir, "veri.json"))
        }
        @JavascriptInterface fun olaylariAl(): String = Alarmlar.olaylariAl(this@AnaEkran)
        @JavascriptInterface fun alarmlariKur(s: String) = Alarmlar.kur(this@AnaEkran, s)

        @JavascriptInterface fun bildirimDurum(): String {
            val izin = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            val nm = getSystemService(android.app.NotificationManager::class.java)
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            return JSONObject()
                .put("izin", izin && nm.areNotificationsEnabled())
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
        /** Telefonun kendi ses tanıma penceresini açar; söylenen yazı iplanSes(...) ile sayfaya döner. */
        @JavascriptInterface fun sesBaslat(): Boolean {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Verki dinliyor…")
            return try { runOnUiThread { try { startActivityForResult(i, 8) } catch (_: Exception) { web.evaluateJavascript("window.iplanSes && iplanSes(null)", null) } }; true } catch (_: Exception) { false }
        }
    }
}
