package net.iplan

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.Executors

/** Uygulamanın durumu: veri, açık ekran, alttan açılan pencere, hikâye, kısa mesaj. Ekranlar buradan okur. */
object Uyg {
    lateinit var baglam: Context
    var v: Veri = Veri()
    /** Her değişiklikte artar; ekranlar bunu okuyarak yeniden çizilir. */
    var surum by mutableIntStateOf(0)
    var ekran by mutableStateOf("ana")
    var tabaka by mutableStateOf<(@Composable () -> Unit)?>(null)
    var tabakaNo by mutableIntStateOf(0)
    var hikaye by mutableStateOf<Pair<M.Ozet, String>?>(null)
    var yudum by mutableStateOf<Yudum?>(null)
    var kurulumAdim by mutableIntStateOf(0)
    var haftaKay by mutableIntStateOf(0)
    var ayKay by mutableIntStateOf(0)
    var secGun by mutableStateOf<String?>(null)
    var kacanSayi by mutableIntStateOf(0)
    var sonBiten by mutableStateOf<String?>(null)
    var kayitKilit = false
    /** Yalnız test sürümü: örnek veri kaydedilmez. */
    var demoModu = false
    private val alarmSirasi = Executors.newSingleThreadExecutor()

    class Yudum(val mesaj: String, val geriAl: (() -> Unit)?, val kimlik: Long = System.nanoTime())

    fun bugun() = M.bugun()
    fun yenile() { surum++ }

    // ---------- kayıt ----------
    fun yukle(c: Context): Boolean {
        baglam = c.applicationContext
        val asil = File(c.filesDir, "veri.json")
        val ham = if (asil.exists()) try { asil.readText() } catch (_: Exception) { "!HATA" } else ""
        var veri = if (ham.isNotEmpty()) veriOku(ham) else null
        var kurtarildi = false
        if (veri == null && ham.isNotEmpty()) {
            veri = try { veriOku(File(c.filesDir, "veri.onceki.json").readText()) } catch (_: Exception) { null }
            if (veri != null) kurtarildi = true else kayitKilit = true
        }
        if (veri == null) {
            veri = M.yeniVeri(bugun())
            if (BuildConfig.OE) veri.planlar.add(M.oePlani(bugun()))
        }
        if (veri.olusturma.isEmpty()) veri.olusturma = bugun()
        v = veri
        M.goceler(v, bugun())
        if (!kurtarildi && !kayitKilit) try { DefterDosya.sahipsizTemizle(v) } catch (_: Exception) {}
        return kurtarildi
    }

    fun kaydet() {
        if (kayitKilit || demoModu) return
        val s = v.yazi()
        try {
            val f = baglam.filesDir
            val asil = File(f, "veri.json")
            if (asil.exists()) {
                val eski = try { asil.readText() } catch (_: Exception) { "" }
                if (veriOku(eski) != null) File(f, "veri.onceki.json").writeText(eski)
                else if (eski.isNotEmpty()) asil.renameTo(File(f, "veri-bozuk-${System.currentTimeMillis()}.json"))
            }
            val gecici = File(f, "veri.json.yeni"); gecici.writeText(s)
            if (!gecici.renameTo(asil)) { asil.writeText(s); gecici.delete() }
        } catch (_: Exception) {}
        alarmlariKur()
    }

    fun alarmlariKur() {
        val liste = try { M.alarmlar(v, System.currentTimeMillis()).toString() } catch (_: Exception) { return }
        val c = baglam
        alarmSirasi.execute { try { Alarmlar.kur(c, liste) } catch (_: Exception) {} }
    }

    // ---------- değişiklik ----------
    /** Her değişiklik buradan geçer: kaydedilir, ekran yenilenir, 5 saniye geri alınabilir. */
    /** İşlemden hemen sonra açık defter notunun hali: Geri al'a kadar değişmediyse not da tamamen geri alınır. */
    private var sonrasi: String? = null
    private fun acikNotIzi(): String? = if (ekran == "defterNot") Defter.notId?.let { D.not(v, it) }?.let { it.baslik + "\u0000" + it.yazi + "\u0000" + it.maddeler } else null
    fun degistir(mesaj: String? = null, geriAlinir: Boolean = true, fn: () -> Unit) {
        val once = v.yazi()
        fn()
        sonrasi = acikNotIzi()
        kaydet(); yenile()
        if (mesaj != null) goster(mesaj, if (geriAlinir) ({ geriDon(once) }) else null)
    }
    fun geriDon(once: String) {
        Defter.kaydetBekleyen()
        // Açık defter notunda o arada yazılanlar geri alınmaz (yalnız yapılan işlem geri alınır)
        val acik = if (ekran == "defterNot" && acikNotIzi() != sonrasi) Defter.notId?.let { D.not(v, it) } else null
        veriOku(once)?.let { y ->
            if (acik != null) D.not(y, acik.id)?.let { x -> x.baslik = acik.baslik; x.yazi = acik.yazi; x.maddeler = acik.maddeler.map { it.copy() }.toMutableList() }
            D.yetimleriGenele(y)
            v = y
        }
        Defter.disDegisim++
        kaydet(); yenile(); goster("Geri alındı")
    }
    fun goster(mesaj: String, geriAl: (() -> Unit)? = null) { yudum = Yudum(mesaj, geriAl) }

    // ---------- gezinme ----------
    fun git(e: String) {
        ekran = e
        if (e == "hafta") haftaKay = 0
        if (e == "takvim") { ayKay = 0; secGun = bugun() }
        tabaka = null
    }
    fun ac(icerik: @Composable () -> Unit) { tabakaNo++; tabaka = icerik }
    fun kapat() { tabaka = null }

    /** Açılışta ve öne gelince: bildirimden basılanlar, gün dönümü, hatırlatmalar. */
    fun tazele() {
        val olaylar = try { Alarmlar.olaylariAl(baglam) } catch (_: Exception) { "[]" }
        if (olaylar != "[]") { M.olaylariUygula(v, olaylar); yudum = null }
        M.gunDonumu(v, bugun())
        if (!demoModu) try { DefterDosya.sil(D.temizle(v, System.currentTimeMillis())) } catch (_: Exception) {}
        val bir = v.sonBirakilan
        if (bir > 0) v.sonBirakilan = 0
        kaydet(); yenile()
        if (bir > 0) goster("$bir eski iş 14 günü geçtiği için listeden kaldırıldı")
        kacanSayi = try { Alarmlar.kacanlar(baglam) } catch (_: Exception) { 0 }
    }

    /** Yalnız test sürümünde: ekranlar dolu görünsün diye örnek veri (kaydedilmez). */
    fun demo() {
        val b = bugun()
        val x = M.yeniVeri(b); x.ad = if (BuildConfig.OE) "Mehmetnur" else "Deniz"; x.kurulum = true; x.olusturma = M.gunEkle(b, -30)
        if (BuildConfig.OE) x.planlar.add(M.oePlani(M.gunEkle(b, -30)))
        else M.planEkle(x, Plan(ad = "Spor", simge = "🏃", renk = "#3d7bf0", baslangic = M.gunEkle(b, -30), gorevler = mutableListOf(
            Gorev(ad = "Yürüyüş", dk = 30, gunler = listOf(0, 2, 4, 6), saat = "07:30"), Gorev(ad = "Esneme", dk = 10, gunler = listOf(0, 1, 2, 3, 4, 5, 6)),
            Gorev(ad = "Su iç", dk = 5, gunler = listOf(0, 1, 2, 3, 4, 5, 6)))), b)
        for (i in 1..20) { val d = M.gunEkle(b, -i); if (i == 9) continue; for (o in M.gunIsleri(x, d)) M.isaretle(x, o.id, if (i == 4) "kisa" else "yapildi", d) }
        x.sonKontrol = M.gunEkle(b, -1)
        val dun = M.gunEkle(b, -1)
        M.gunIsleri(x, dun).firstOrNull()?.let { M.isaretle(x, it.id, "bekliyor", dun); x.ornekler[it.id]?.tarih = null }
        x.notlar.add(Not("n1", if (BuildConfig.OE) "Özgür Hoca'yı ara" else "Annemi ara", b, "16:00"))
        x.notlar.add(Not("n2", "Annemlere uğra", b, null))
        if (BuildConfig.OE) x.notlar.add(Not("n3", "Su iç 💧", M.gunEkle(b, -10), "10:00", "gun"))
        x.notlar.add(Not("n4", "Dişçi randevusu", M.gunEkle(b, 3), "15:30"))
        val ek = M.planEkle(x, Plan(ad = "Kitap okuma", simge = "📚", renk = "#e0559b", baslangic = M.gunEkle(b, -30),
            gorevler = mutableListOf(Gorev(ad = "20 sayfa kitap", dk = 25, gunler = listOf(0, 1, 2, 3, 4, 5)))), b)
        for (i in 1..12) { val d = M.gunEkle(b, -i); for (o in M.gunIsleri(x, d)) if (o.planId == ek.id && i != 2) M.isaretle(x, o.id, "yapildi", d) }
        M.gunIsleri(x, b).find { it.planId == ek.id }?.let { M.isaretle(x, it.id, "yapildi", b) }
        // Defter örnekleri
        val t = System.currentTimeMillis()
        val mat = D.kategoriEkle(x, "Matematik", "📐", "#3b6cf6")!!
        val tr = D.kategoriEkle(x, "Türkçe", "📖", "#e0559b")!!
        D.kategoriEkle(x, "Alışveriş", "🛒", "#1c9a5e")
        val o = D.notEkle(x, mat.id, t - 3_600_000, "Sayfa 75-76 ödevi", "Perşembeye kadar 75 ve 76. sayfadaki soruları çöz.\nKesirlerde toplama ve çıkarma.")
        D.maddeEkle(x, o.id, "Sayfa 75: 1-10 arası", t); D.maddeEkle(x, o.id, "Sayfa 76: problemler", t)
        D.maddeIsaretle(x, o.id, o.maddeler[0].id, t - 3_600_000)
        val k = D.notEkle(x, mat.id, t - 86_400_000, "Kesirler konu özeti", (1..6).joinToString("\n\n") { "Kural $it: Paydaları eşit kesirler toplanırken paylar toplanır, payda aynı kalır. Paydalar farklıysa önce paydalar eşitlenir." })
        D.sabitle(x, k.id)
        D.notEkle(x, tr.id, t - 2 * 86_400_000, "Kitap özeti", "Okuduğum kitabın ana fikri ve karakterleri.")
        v = x; demoModu = true; yenile()
    }

    fun hitap(): String {
        val ad = v.ad.trim()
        return if (BuildConfig.OE && (ad.isEmpty() || ad.lowercase().contains("mehmetnur"))) "Hocam" else ad
    }
}
