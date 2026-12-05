package net.iplan

import android.content.Context
import android.os.Build
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Kendiliğinden güncellenen ekran.
 * Uygulamanın içinde bir ekran kopyası gelir. İnternette daha yeni tasarım varsa arka planda indirilir,
 * sonraki açılışta (ya da hemen) o gösterilir. İnternet yoksa en son indirilen ya da gömülü olan çalışır.
 */
object Arayuz {
    /** Bu APK'nın köprü sürümü. Web tarafı daha yüksek isterse indirilmez (yeni APK gerekir). */
    const val KOPRU = 2
    private const val SITE_KOK = "https://matmehmed47-cmyk.github.io/iplan/"
    /** Open English (Hoca) sürümü en yeniyi alır; arkadaşlar yalnız "herkese yayınla" denmiş kararlı ekranı. */
    private fun site(c: Context): String = SITE_KOK + if (oeMi(c)) "" else "kararli/"
    private fun oeMi(c: Context): Boolean = try { JSONObject(c.assets.open("www/yapi.json").bufferedReader().readText()).optBoolean("oe") } catch (_: Exception) { false }
    private const val KLASOR = "arayuz"
    @Volatile private var son = 0L

    private fun pref(c: Context) = c.getSharedPreferences("arayuz", Context.MODE_PRIVATE)
    private fun apkKodu(c: Context): Long = try {
        val pi = c.packageManager.getPackageInfo(c.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    } catch (_: Exception) { 0L }

    /** APK güncellendiyse eski indirilen ekranı sil: yeni APK'nın içindeki daha yeni olabilir. */
    fun hazirla(c: Context) {
        val p = pref(c)
        val kod = apkKodu(c)
        if (p.getLong("apk", -1) != kod) {
            File(c.filesDir, KLASOR).deleteRecursively()
            p.edit().putLong("apk", kod).remove("surum").apply()
        }
    }

    /** Şu an gösterilen ekranın sürümü (indirilen ya da gömülü). */
    fun surum(c: Context): String {
        pref(c).getString("surum", null)?.let { if (File(c.filesDir, KLASOR).isDirectory) return it }
        return try { JSONObject(c.assets.open("www/arayuz.json").bufferedReader().readText()).optString("surum", "") } catch (_: Exception) { "" }
    }

    private fun oku(adres: String): ByteArray {
        val b = URL(adres).openConnection() as HttpURLConnection
        b.connectTimeout = 10_000; b.readTimeout = 20_000; b.useCaches = false
        try {
            if (b.responseCode != 200) throw Exception("HTTP ${b.responseCode}")
            return b.inputStream.use { it.readBytes() }
        } finally { b.disconnect() }
    }

    /** İnternette yeni tasarım var mı bak; varsa indir ve [bitti] çağır. En fazla 15 dakikada bir bakar. */
    fun denetle(c: Context, zorla: Boolean = false, bitti: () -> Unit) {
        val simdi = System.currentTimeMillis()
        if (!zorla && simdi - son < 15 * 60_000) return
        son = simdi
        Thread {
            try {
                val site = site(c)
                val j = JSONObject(String(oku(site + "arayuz.json?t=$simdi")))
                val yeniSurum = j.getString("surum")
                if (j.optInt("kopru", 1) > KOPRU) return@Thread
                if (yeniSurum == surum(c)) return@Thread
                if (pref(c).getStringSet("kara", emptySet())!!.contains(yeniSurum)) return@Thread // daha önce açılmamıştı
                val gecici = File(c.filesDir, "$KLASOR.yeni").apply { deleteRecursively(); mkdirs() }
                val kok = gecici.canonicalPath + File.separator
                val dosyalar = j.getJSONArray("dosyalar")
                val iz = MessageDigest.getInstance("SHA-256")
                for (k in 0 until dosyalar.length()) {
                    val ad = dosyalar.getString(k)
                    val hedef = File(gecici, ad)
                    if (!hedef.canonicalPath.startsWith(kok)) throw Exception("geçersiz yol")
                    hedef.parentFile?.mkdirs()
                    val veri = oku(site + ad + "?s=" + yeniSurum)
                    iz.update(ad.toByteArray()); iz.update(veri)
                    hedef.writeBytes(veri)
                }
                // Parmak izi tutmuyorsa (yarı eski yarı yeni dosya) paketi at; 15 dk sonra yeniden dener
                val hesap = iz.digest().joinToString("") { "%02x".format(it) }.take(16)
                if (hesap != yeniSurum) { gecici.deleteRecursively(); son = 0L; return@Thread }
                val asil = File(c.filesDir, KLASOR)
                val eski = File(c.filesDir, "$KLASOR.eski").apply { deleteRecursively() }
                if (asil.exists()) asil.renameTo(eski)
                if (!gecici.renameTo(asil)) { eski.renameTo(asil); return@Thread }
                eski.deleteRecursively()
                pref(c).edit().putString("surum", yeniSurum).putString("deneme", yeniSurum).apply()
                bitti()
            } catch (_: Exception) { /* internet yok ya da site kapalı: eskisiyle devam */ }
        }.start()
    }

    /** Yeni ekran ilk kez açılıyor mu (web "açıldım" diyene kadar deneme sayılır). */
    fun denemede(c: Context): Boolean = pref(c).getString("deneme", null) != null
    fun acildi(c: Context) { pref(c).edit().remove("deneme").apply() }
    /** Yeni ekran açılamadı: sil, bu sürümü bir daha indirme, uygulamanın içindekine dön. */
    fun geriDon(c: Context) {
        val p = pref(c)
        val s = p.getString("deneme", null) ?: return
        File(c.filesDir, KLASOR).deleteRecursively()
        p.edit().putStringSet("kara", (p.getStringSet("kara", emptySet())!! + s).toSet()).remove("surum").remove("deneme").apply()
    }

    /** /assets/www/... isteklerini önce indirilen klasörden, yoksa APK'nın içinden verir. yapi.json hep APK'dan gelir. */
    class Yol(private val c: Context) : WebViewAssetLoader.PathHandler {
        private val gomulu = WebViewAssetLoader.AssetsPathHandler(c)
        override fun handle(path: String): WebResourceResponse? {
            if (path.startsWith("www/") && !path.endsWith("yapi.json")) {
                val kok = File(c.filesDir, KLASOR)
                val f = File(kok, path.removePrefix("www/"))
                if (f.isFile && f.canonicalPath.startsWith(kok.canonicalPath + File.separator)) {
                    return WebResourceResponse(tur(path), if (yaziMi(path)) "utf-8" else null, f.inputStream())
                }
            }
            return gomulu.handle(path)
        }
        private fun yaziMi(p: String) = p.endsWith(".html") || p.endsWith(".css") || p.endsWith(".js") || p.endsWith(".json") || p.endsWith(".svg")
        private fun tur(p: String) = when (p.substringAfterLast('.')) {
            "html" -> "text/html"; "css" -> "text/css"; "js" -> "text/javascript"; "json" -> "application/json"
            "png" -> "image/png"; "svg" -> "image/svg+xml"; "webp" -> "image/webp"; "jpg", "jpeg" -> "image/jpeg"
            else -> "application/octet-stream"
        }
    }
}
