package net.iplan

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.max
import kotlin.math.roundToInt

/** iPlan'ın beyni: planlar, kalanlar, seri, raporlar, hatırlatma hesapları. Ekranla ilgisi yok. (web/motor.js'nin Kotlin hâli) */
object M {
    // ---------- tarih yardımcıları (her şey yerel saat, 'YYYY-MM-DD') ----------
    fun tarihOku(s: String): LocalDate = LocalDate.parse(s)
    fun gunEkle(s: String, n: Int): String = tarihOku(s).plusDays(n.toLong()).toString()
    /** 0 = Pazartesi … 6 = Pazar */
    fun haftaGunu(s: String): Int = tarihOku(s).dayOfWeek.value - 1
    fun haftaBasi(s: String): String = gunEkle(s, -haftaGunu(s))
    fun gunFarki(a: String, b: String): Int = ChronoUnit.DAYS.between(tarihOku(a), tarihOku(b)).toInt()
    fun saatMs(tarih: String, saat: String): Long {
        val (h, m) = saat.split(":").map { it.toInt() }
        return LocalDateTime.of(tarihOku(tarih), LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59))).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    fun saatStr(ms: Long): String { val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()); return "%02d:%02d".format(t.hour, t.minute) }
    fun tarihMs(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    fun bugun(): String = LocalDate.now().toString()
    fun simdiSaat(): String = saatStr(System.currentTimeMillis())

    /** Pazar dinlenme günü mü? (Ayarlardan kapatılabilir; kapalıysa Pazar sıradan bir gündür.) */
    fun dinlenme(v: Veri, d: String) = v.ayar.pazarDinlenme && haftaGunu(d) == 6
    val GUNLER = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    val KISA = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
    val AYLAR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    fun guzelTarih(s: String): String { val d = tarihOku(s); return "${d.dayOfMonth} ${AYLAR[d.monthValue - 1]} ${GUNLER[haftaGunu(s)]}" }
    fun kisaTarih(s: String): String { val d = tarihOku(s); return "${d.dayOfMonth} ${AYLAR[d.monthValue - 1]}" }
    private const val HARF = "abcdefghijklmnopqrstuvwxyz0123456789"
    fun kimlik(on: String): String = on + (1..7).map { HARF.random() }.joinToString("")

    // ---------- veri ----------
    fun yeniVeri(bugun: String) = Veri(sonKontrol = gunEkle(bugun, -1), olusturma = bugun)

    val OE_BOLUNMUS = listOf(
        Gorev(id = "unite", ad = "Ünite dersi", dk = 15, gunler = listOf(1, 3, 5, 6), aciklama = "Sıradaki dersi bitir."),
        Gorev(id = "tekrar", ad = "Sesli tekrar", dk = 5, gunler = listOf(1, 5), aciklama = "Ünite dersindeki cümleleri 3-5 dakika sesli söyle."),
        Gorev(id = "okuma", ad = "Haber metni", dk = 10, gunler = listOf(3), aciklama = "Seviyene uygun bir haber metni oku, soruları çöz."),
        Gorev(id = "jenny", ad = "Jenny ile sohbet", dk = 5, gunler = listOf(3), aciklama = "2-3 dakika Jenny ile haber metnindeki kelimelerle sohbet et."),
    )
    fun oePlani(bugun: String) = Plan(
        id = "oe", ad = "Open English", simge = "🇬🇧", renk = "#3b6cf6", baslangic = bugun, aktif = true,
        gorevler = (listOf(Gorev(id = "canli", ad = "Canlı ders", dk = 25, gunler = listOf(0, 2, 4), kisalmaz = true, aylikSinir = 12,
            aciklama = "25 dakikalık canlı derse katıl. Akşam kalabalık olabiliyor, bir gün önceden yer ayırtmak işini kolaylaştırır.")) +
            OE_BOLUNMUS.map { it.copy() }).toMutableList(),
    )

    /** Eski Open English planını (birleşik işler) bölünmüş hâline çevirir. */
    fun oeBol(v: Veri, bugun: String): Boolean {
        val p = plan(v, "oe") ?: return false
        if (p.gorevler.any { it.id == "tekrar" || it.id == "jenny" }) return false
        val unite = p.gorevler.find { it.id == "unite" }; val okuma = p.gorevler.find { it.id == "okuma" }
        if (!(unite != null && unite.ad.contains("+")) && !(okuma != null && okuma.ad.contains("+"))) return false
        val yeni = mutableListOf<Gorev>()
        for (g in p.gorevler) {
            if (g.id == "unite" && g.ad.contains("+")) { yeni += OE_BOLUNMUS[0].copy(gunler = g.gunler); yeni += OE_BOLUNMUS[1].copy(gunler = g.gunler) }
            else if (g.id == "okuma" && g.ad.contains("+")) { yeni += OE_BOLUNMUS[2].copy(gunler = g.gunler); yeni += OE_BOLUNMUS[3].copy(gunler = g.gunler) }
            else yeni += g
        }
        planGuncelle(v, "oe", p.copy(gorevler = yeni), bugun)
        if (v.ayar.gunlukSinir == 2) v.ayar.gunlukSinir = 3
        return true
    }
    fun uniteGunEkle(v: Veri, bugun: String): Boolean {
        if (v.gocler["unitePersembe"] == true) return false
        v.gocler["unitePersembe"] = true
        val p = plan(v, "oe") ?: return false
        val u = p.gorevler.find { it.id == "unite" } ?: return false
        if (u.gunler.contains(3) || u.gunler != listOf(1, 5)) return false
        planGuncelle(v, "oe", p.copy(gorevler = p.gorevler.map { if (it.id == "unite") it.copy(gunler = listOf(1, 3, 5)) else it }.toMutableList()), bugun)
        return true
    }
    fun unitePazar(v: Veri, bugun: String): Boolean {
        if (v.gocler["unitePazar"] == true) return false
        v.gocler["unitePazar"] = true
        val p = plan(v, "oe") ?: return false
        val u = p.gorevler.find { it.id == "unite" } ?: return false
        if (u.gunler.contains(6) || u.gunler != listOf(1, 3, 5)) return false
        planGuncelle(v, "oe", p.copy(gorevler = p.gorevler.map { if (it.id == "unite") it.copy(gunler = listOf(1, 3, 5, 6)) else it }.toMutableList()), bugun)
        return true
    }

    data class Ilerleme(val gun: Int, val toplam: Int, val bitti: Boolean)
    fun planIlerleme(p: Plan, bugun: String): Ilerleme? {
        val bit = p.bitis ?: return null
        val toplam = gunFarki(p.baslangic, bit) + 1
        val gun = min(max(gunFarki(p.baslangic, bugun) + 1, 0), toplam)
        return Ilerleme(gun, toplam, bugun > bit)
    }
    fun planSeri(v: Veri, p: Plan, bugun: String): Int {
        var seri = 0
        for (i in 0 until 400) {
            val d = gunEkle(bugun, -i)
            if (d < p.baslangic) break
            val isler = gunIsleri(v, d).filter { it.planId == p.id && it.durum != "ara" && it.durum != "birakildi" }
            if (isler.any { bittiMi(it) }) { seri++; continue }
            if (i == 0 || araMi(v, d) || dinlenme(v, d) || durakta(p, d)) continue
            val kacti = isler.isNotEmpty() || v.ornekler.values.any { it.planId == p.id && it.asil == d && it.durum != "ara" }
            if (!kacti) continue
            break
        }
        return seri
    }
    fun bugunBaslat(v: Veri, pId: String, bugun: String): Int {
        val p = plan(v, pId) ?: return 0
        var n = 0
        for (g in p.gorevler) {
            val id = ornekId(p.id, g.id, bugun)
            if (gunIsleri(v, bugun).any { it.id == id }) continue
            v.ornekler[id] = Ornek(id, p.id, g.id, bugun, bugun, "bekliyor", null)
            n++
        }
        return n
    }

    // ---------- ara verme ----------
    fun araMi(v: Veri, d: String): Boolean {
        val a = v.ara
        if (a != null && d >= a.bas && (a.bit == null || d <= a.bit!!)) return true
        return v.aralar.any { d >= it.bas && it.bit != null && d <= it.bit!! }
    }
    fun araBitir(v: Veri, bugun: String, elle: Boolean = false) {
        val a = v.ara ?: return
        val bit = if (elle) gunEkle(bugun, -1) else a.bit
        if (bit != null && bit >= a.bas) v.aralar = (v.aralar + Ara(a.neden, a.bas, bit)).takeLast(50)
        v.aradanDondu = Donus(a.neden, bugun)
        v.ara = null
    }

    // ---------- plan durdurma ----------
    fun planDurdur(p: Plan, bugun: String) { if (!p.aktif) return; p.aktif = false; p.durdu = bugun }
    fun planBaslat(p: Plan, bugun: String) {
        if (p.aktif) return
        p.aktif = true
        val du = p.durdu
        if (du != null && du < bugun) p.duraklar = p.duraklar + Aralik(du, gunEkle(bugun, -1))
        p.durdu = null
        if (bugun < p.baslangic) p.baslangic = bugun
    }
    fun durakta(p: Plan, d: String) = p.duraklar.any { d >= it.bas && d <= it.bit }
    fun sablonda(p: Plan, g: Gorev, d: String): Boolean {
        if (!p.aktif || d < p.baslangic) return false
        val bit = p.bitis; if (bit != null && d > bit) return false
        if (durakta(p, d)) return false
        val gb = g.baslangic; if (gb != null && d < gb) return false
        val dg = g.degisim
        val gunler = if (dg != null && d < dg.tarih) dg.eski else g.gunler
        return gunler.contains(haftaGunu(d))
    }

    // ---------- işler ----------
    fun ornekId(pId: String, gId: String, asil: String) = "$pId|$gId|$asil"
    fun plan(v: Veri, id: String?): Plan? = v.planlar.find { it.id == id }
    fun gorev(v: Veri, pId: String?, gId: String?): Gorev? = plan(v, pId)?.gorevler?.find { it.id == gId }
    fun ornek(v: Veri, id: String): Ornek {
        v.ornekler[id]?.let { return it }
        val p = id.split("|")
        return Ornek(id, p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "" }, p.getOrElse(2) { "" }, "bekliyor", null)
    }
    private fun sakla(v: Veri, o: Ornek): Ornek { val k = o.copy(); v.ornekler[o.id] = k; return k }

    fun gunIsleri(v: Veri, d: String): List<Ornek> {
        val liste = mutableListOf<Ornek>()
        val idler = HashSet<String>()
        for (p in v.planlar) {
            if (!p.aktif || d < p.baslangic) continue
            val bit = p.bitis; if (bit != null && d > bit) continue
            if (durakta(p, d)) continue
            for (g in p.gorevler) {
                if (!sablonda(p, g, d)) continue
                val o = ornek(v, ornekId(p.id, g.id, d))
                if (o.tarih == d) { liste += o; idler += o.id }
            }
        }
        for (o in v.ornekler.values) if (o.tarih == d && o.id !in idler) { liste += o; idler += o.id }
        return liste.filter { gorev(v, it.planId, it.gorevId) != null || !it.ad.isNullOrEmpty() }
    }
    fun sahipsizTemizle(v: Veri, bugun: String) {
        val sil = v.ornekler.filter { (_, o) -> o.durum == "bekliyor" && (o.tarih == null || o.tarih!! >= bugun) && gorev(v, o.planId, o.gorevId) == null }.keys
        sil.forEach { v.ornekler.remove(it) }
    }
    fun eskiNotlariSil(v: Veri, bugun: String) {
        val sil = v.notlar.filter { it.tekrar == "yok" && it.tarih < bugun && v.notBitti["${it.id}|${it.tarih}"] != DOGRU }.map { it.id }.toSet()
        if (sil.isEmpty()) return
        v.notlar = v.notlar.filter { it.id !in sil }.toMutableList()
        v.notBitti.keys.filter { it.substringBefore("|") in sil }.forEach { v.notBitti.remove(it) }
    }
    fun kalanlar(v: Veri): List<Ornek> = v.ornekler.values.filter { it.tarih == null && it.durum == "bekliyor" && gorev(v, it.planId, it.gorevId) != null }.sortedBy { it.asil }

    fun isAdi(v: Veri, o: Ornek): String {
        val ad = o.ad
        if (!ad.isNullOrEmpty() && o.durum != "bekliyor") return ad
        return gorev(v, o.planId, o.gorevId)?.ad ?: ad?.takeIf { it.isNotEmpty() } ?: "İş"
    }
    fun bittiMi(o: Ornek) = o.durum == "yapildi" || o.durum == "kisa"

    fun isaretle(v: Veri, id: String, durum0: String, bugun: String): Ornek {
        val o = sakla(v, ornek(v, id))
        val g = gorev(v, o.planId, o.gorevId)
        if (g != null) o.ad = g.ad
        val durum = if (durum0 == "kisa" && g?.kisalmaz == true) "yapildi" else durum0
        o.durum = durum
        if (durum == "bekliyor") o.bitis = null
        else { o.bitis = bugun; val t = o.tarih; if (t == null || t > bugun) o.tarih = bugun }
        return o
    }
    fun yarin(bugun: String, v: Veri? = null): String { val y = gunEkle(bugun, 1); return if (haftaGunu(y) == 6 && (v == null || v.ayar.pazarDinlenme)) gunEkle(y, 1) else y }

    data class Tasima(val dolu: Boolean, val yuk: Int = 0, val oneri: String? = null)
    fun tasimaKontrol(v: Veri, hedef: String, haricId: String?): Tasima {
        val yuk = gunIsleri(v, hedef).count { it.id != haricId }
        if (yuk < v.ayar.gunlukSinir) return Tasima(false)
        var oneri: String? = null
        var i = 1
        while (i <= 14 && oneri == null) {
            val d = gunEkle(hedef, i); i++
            if (dinlenme(v, d) || araMi(v, d)) continue
            if (gunIsleri(v, d).count { it.id != haricId } < v.ayar.gunlukSinir) oneri = d
        }
        return Tasima(true, yuk, oneri)
    }
    fun tasi(v: Veri, id: String, hedef: String): Ornek {
        val o = sakla(v, ornek(v, id))
        gorev(v, o.planId, o.gorevId)?.let { o.ad = it.ad }
        o.tarih = hedef; o.durum = "bekliyor"; o.bitis = null
        return o
    }
    fun birak(v: Veri, id: String): Ornek { val o = sakla(v, ornek(v, id)); o.durum = "birakildi"; return o }

    // ---------- gün dönümü ----------
    fun gunDonumu(v: Veri, bugun: String) {
        sahipsizTemizle(v, bugun)
        eskiNotlariSil(v, bugun)
        var bas = v.sonKontrol?.let { gunEkle(it, 1) } ?: gunEkle(bugun, -1)
        val enEski = gunEkle(bugun, -60)
        if (bas < enEski) bas = enEski
        var d = bas
        while (d < bugun) {
            val durdu = araMi(v, d)
            for (o in gunIsleri(v, d)) {
                if (o.durum != "bekliyor") continue
                val k = sakla(v, o)
                val g = gorev(v, k.planId, k.gorevId)
                if (g != null) k.ad = g.ad
                val aylik = g?.aylikSinir != null
                if (durdu && !aylik) k.durum = "ara"
                else if (dinlenme(v, d) && k.asil == d && !aylik) k.durum = "birakildi"
                else k.tarih = null
            }
            d = gunEkle(d, 1)
        }
        var birakilan = 0
        for (o in kalanlar(v)) {
            val g = gorev(v, o.planId, o.gorevId)
            if (gunFarki(o.asil, bugun) > 14 || (g?.aylikSinir != null && o.asil.take(7) < bugun.take(7))) { o.durum = "birakildi"; birakilan++ }
        }
        val enYeni = HashMap<String, Ornek>()
        for (o in kalanlar(v).reversed()) {
            val g = gorev(v, o.planId, o.gorevId)
            if (g?.aylikSinir != null) continue
            val k = "${o.planId}|${o.gorevId}"
            val e = enYeni[k]
            if (e == null) { enYeni[k] = o; continue }
            e.birikti = (e.birikti ?: 1) + (o.birikti ?: 1)
            o.durum = "birakildi"
        }
        if (birakilan > 0) v.sonBirakilan += birakilan
        val a = v.ara
        if (a != null && a.bit != null && a.bit!! < bugun) araBitir(v, bugun)
        v.sonKontrol = gunEkle(bugun, -1)
        if (v.eve != null && v.eve!!.tarih != bugun) v.eve = null
    }

    // ---------- sayaçlar ----------
    fun girdiMi(v: Veri, d: String) = gunIsleri(v, d).any { bittiMi(it) } || v.ornekler.values.any { bittiMi(it) && it.tarih == d }
    fun seri(v: Veri, bugun: String): Int {
        var seri = 0
        for (i in 0 until 400) {
            val d = gunEkle(bugun, -i)
            if (d < v.olusturma) break
            if (girdiMi(v, d)) { seri++; continue }
            if (i == 0) continue
            if (araMi(v, d) || dinlenme(v, d)) continue
            val planli = gunIsleri(v, d).any { it.durum != "birakildi" && it.durum != "ara" } || v.ornekler.values.any { it.asil == d && it.durum != "ara" }
            if (!planli) continue
            break
        }
        return seri
    }
    data class HaftaPuani(val gun: Int, val girdi: Int)
    fun haftaPuani(v: Veri, bugun: String): HaftaPuani {
        val bas = haftaBasi(bugun)
        var gun = 0; var girdi = 0
        for (i in 0 until 7) {
            val d = gunEkle(bas, i)
            if (d > bugun) break
            if (araMi(v, d)) continue
            val g = girdiMi(v, d)
            if (dinlenme(v, d) && !g) continue
            val planli = g || v.ornekler.values.any { it.asil == d && it.durum != "ara" } || v.planlar.any { p -> p.gorevler.any { sablonda(p, it, d) } }
            if (planli) gun++
            if (g) girdi++
        }
        return HaftaPuani(gun, girdi)
    }
    data class Kota(val gorev: Gorev, val hedef: Int, val yapilan: Double)
    fun haftaKota(v: Veri, p: Plan, bugun: String): List<Kota> {
        val bas = haftaBasi(bugun); val son = gunEkle(bas, 6)
        return p.gorevler.map { g ->
            var hedef = 0; var yapilan = 0.0
            for (i in 0 until 6) { val d = gunEkle(bas, i); if (sablonda(p, g, d) && !araMi(v, d)) hedef++ }
            for (o in v.ornekler.values) {
                if (o.planId != p.id || o.gorevId != g.id || !bittiMi(o)) continue
                if (o.asil >= bas && o.asil <= son) yapilan += if (o.durum == "kisa") 0.5 else 1.0
            }
            Kota(g, hedef, yapilan)
        }
    }
    data class Aylik(val kullanilan: Int, val sinir: Int, val kalanGun: Int)
    fun aylikSayac(v: Veri, p: Plan, g: Gorev, bugun: String): Aylik {
        val ay = bugun.take(7)
        val n = v.ornekler.values.count { it.planId == p.id && it.gorevId == g.id && it.durum == "yapildi" && it.tarih?.take(7) == ay }
        val ayinSonu = tarihOku(bugun).withDayOfMonth(tarihOku(bugun).lengthOfMonth()).toString()
        return Aylik(n, g.aylikSinir ?: 0, gunFarki(bugun, ayinSonu))
    }

    // ---------- dönem özetleri: aylık rapor ve yıl özeti ----------
    data class PlanOzet(val id: String, val ad: String, val simge: String, val renk: String, var iss: Int = 0, var dk: Int = 0)
    data class GunSay(var plan: Int = 0, var not: Int = 0) { val top get() = plan + not }
    data class Gecen(val toplam: Int, val dakika: Int, val aktifGun: Int, val ayAd: String)
    data class Ozet(
        val bas: String, val son: String, val gunSayisi: Int, val aktifGun: Int, val toplam: Int, val planIs: Int, val notIs: Int,
        val kisa: Int, val dakika: Int, val oeDk: Int, val canli: Int, val enUzunSeri: Int, val enDolu: Pair<String, Int>?,
        val haftaGunleri: List<Int>, val enIyiGun: Int?, val enCokIsler: List<Pair<String, Int>>, val planlar: List<PlanOzet>,
        val gunler: Map<String, GunSay>,
        // aylık
        val ay: String = "", val ayAd: String = "", val yil: Int = 0, val bitti: Boolean = false, val gecen: Gecen? = null,
        // yıllık
        val aylar: List<Int> = emptyList(), val enIyiAy: Int? = null,
    ) { val enCokIs get() = enCokIsler.firstOrNull() }

    private fun isDk(g: Gorev?, o: Ornek): Int = if (g == null || g.dk == 0) 0 else if (o.durum == "kisa") min(5, g.dk) else g.dk

    fun donemOzeti(v: Veri, bas: String, son: String, bugun: String): Ozet {
        val ilk = if (v.olusturma.isNotEmpty() && v.olusturma > bas) v.olusturma else bas
        val sonGun = if (son > bugun) bugun else son
        val gunler = HashMap<String, GunSay>()
        val planlar = LinkedHashMap<String, PlanOzet>(); val isler = LinkedHashMap<String, Int>()
        var planIs = 0; var notIs = 0; var kisa = 0; var dakika = 0; var oeDk = 0; var canli = 0
        for (o in v.ornekler.values) {
            val t = o.tarih ?: continue
            if (!bittiMi(o) || t < ilk || t > sonGun) continue
            val g = gorev(v, o.planId, o.gorevId); val p = plan(v, o.planId)
            val dk = isDk(g, o)
            planIs++; dakika += dk
            if (o.durum == "kisa") kisa++
            if (o.planId == "oe") oeDk += dk
            if (g?.aylikSinir != null && o.durum == "yapildi") canli++
            gunler.getOrPut(t) { GunSay() }.plan++
            val pk = planlar.getOrPut(o.planId) { PlanOzet(o.planId, p?.ad ?: "Eski plan", p?.simge ?: "📌", p?.renk ?: "#8b6cff") }
            pk.iss++; pk.dk += dk
            val ad = isAdi(v, o); isler[ad] = (isler[ad] ?: 0) + 1
        }
        for ((k, x) in v.notBitti) {
            if (x != DOGRU) continue
            val d = k.substringAfterLast("|")
            if (d < ilk || d > sonGun) continue
            notIs++; gunler.getOrPut(d) { GunSay() }.not++
        }
        val haftaGunleri = IntArray(7)
        var gunSayisi = 0; var aktifGun = 0; var seri = 0; var enUzunSeri = 0; var enDolu: Pair<String, Int>? = null
        if (ilk <= sonGun) {
            var d = ilk
            while (d <= sonGun) {
                gunSayisi++
                val x = gunler[d]; val n = x?.top ?: 0
                if (n > 0) { aktifGun++; haftaGunleri[haftaGunu(d)] += n; if (enDolu == null || n > enDolu.second) enDolu = d to n }
                if (x != null && x.plan > 0) { seri++; if (seri > enUzunSeri) enUzunSeri = seri }
                else if (!(d == bugun || araMi(v, d) || dinlenme(v, d))) {
                    val planli = gunIsleri(v, d).any { it.durum != "birakildi" && it.durum != "ara" } || v.ornekler.values.any { it.asil == d && it.durum != "ara" }
                    if (planli) seri = 0
                }
                d = gunEkle(d, 1)
            }
        }
        val enIyi = haftaGunleri.max()
        return Ozet(ilk, sonGun, gunSayisi, aktifGun, planIs + notIs, planIs, notIs, kisa, dakika, oeDk, canli, enUzunSeri, enDolu,
            haftaGunleri.toList(), if (enIyi > 0) haftaGunleri.indexOf(enIyi) else null,
            isler.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            planlar.values.sortedByDescending { it.iss }, gunler)
    }
    fun ayAraligi(ay: String): Pair<String, String> { val d = LocalDate.parse("$ay-01"); return d.toString() to d.withDayOfMonth(d.lengthOfMonth()).toString() }
    fun ayEkle(ay: String, n: Int): String = LocalDate.parse("$ay-01").plusMonths(n.toLong()).toString().take(7)
    fun ayOzeti(v: Veri, ay: String, bugun: String): Ozet {
        val (bas, son) = ayAraligi(ay)
        val o = donemOzeti(v, bas, son, bugun)
        val (gb, gs) = ayAraligi(ayEkle(ay, -1))
        val g = if (v.olusturma.isNotEmpty() && gs < v.olusturma) null else donemOzeti(v, gb, gs, bugun)
        return o.copy(ay = ay, ayAd = AYLAR[ay.substring(5, 7).toInt() - 1], yil = ay.take(4).toInt(), bitti = son < bugun,
            gecen = if (g != null && g.toplam > 0) Gecen(g.toplam, g.dakika, g.aktifGun, AYLAR[gb.substring(5, 7).toInt() - 1]) else null)
    }
    fun yilOzeti(v: Veri, yil: Int, bugun: String): Ozet {
        val o = donemOzeti(v, "$yil-01-01", "$yil-12-31", bugun)
        val aylar = IntArray(12)
        for ((d, x) in o.gunler) aylar[d.substring(5, 7).toInt() - 1] += x.top
        val enIyi = aylar.max()
        return o.copy(yil = yil, aylar = aylar.toList(), enIyiAy = if (enIyi > 0) aylar.indexOf(enIyi) else null)
    }

    // ---------- notlar (kendi eklediğin işler, randevular) ----------
    fun notGunuMu(n: Not, d: String): Boolean {
        if (d < n.tarih) return false
        val b = n.bitis; if (b != null && d > b) return false
        if (n.istisna.contains(d)) return false
        return when (n.tekrar) {
            "gun" -> true
            "hafta" -> haftaGunu(d) == haftaGunu(n.tarih)
            "ay" -> { val x = tarihOku(d); x.dayOfMonth == min(tarihOku(n.tarih).dayOfMonth, x.lengthOfMonth()) }
            else -> d == n.tarih
        }
    }
    fun yaklasanlar(v: Veri, bugun: String): List<Pair<Not, String>> {
        val out = mutableListOf<Pair<Not, String>>()
        for (n in v.notlar) {
            if (n.tekrar == "gun") continue
            var d: String? = null
            if (n.tekrar == "yok") d = if (n.tarih > bugun && notGunuMu(n, n.tarih)) n.tarih else null
            else { var i = 1; while (i <= 62 && d == null) { val g = gunEkle(bugun, i); if (notGunuMu(n, g)) d = g; i++ } }
            if (d != null && notDurum(v, n, d) == "bekliyor") out += n to d
        }
        return out.sortedBy { it.second + (it.first.saat ?: "99") }
    }
    fun gunNotlari(v: Veri, d: String): List<Not> = v.notlar.filter { notGunuMu(it, d) }.sortedBy { it.saat ?: "99" }
    fun notDurum(v: Veri, n: Not, d: String): String {
        val x = v.notBitti["${n.id}|$d"] ?: return "bekliyor"
        return if (x == ATLA) "yapilmadi" else if (x == DOGRU) "yapildi" else "bekliyor"
    }

    // ---------- hatırlatmalar ----------
    private fun ozet(adlar: List<String>) = if (adlar.size <= 2) adlar.joinToString(" ve ") else "${adlar.take(2).joinToString(", ")} ve ${adlar.size - 2} iş daha"
    fun sayiId(s: String): Int { var h = 7; for (c in s) h = h * 31 + c.code; return ((abs(h.toLong()) % 2_000_000_000L) + 1).toInt() }
    private fun alarm(id: Int, tur: String, zaman: Long, baslik: String, metin: String, ids: List<String>, eylemler: List<String>, kosullu: Boolean = false) =
        JSONObject().put("id", id).put("tur", tur).put("zaman", zaman).put("baslik", baslik).put("metin", metin)
            .put("ids", JSONArray(ids)).put("eylemler", JSONArray(eylemler)).apply { if (kosullu) put("kosullu", true) }

    /** Sabah sorusu: önceki günden kalan işler. Tek işse üç düğme (Bugüne al / Aktarma / Gün seç), çoksa "Hepsini bugüne al". */
    fun sabahAlarmi(v: Veri, d: String, zaman: Long, ids: List<String>): JSONObject? {
        if (ids.isEmpty()) return null
        val adlar = ids.map { isAdi(v, ornek(v, it)) }
        val tek = ids.size == 1
        val dun = gunEkle(d, -1)
        val baslik = if (tek) (if (ornek(v, ids[0]).asil == dun) "Dün ${adlar[0]} kaldı 📌" else "${adlar[0]} hâlâ bekliyor 📌") else "Önceki günlerden ${ids.size} iş kaldı 📌"
        val metin = if (tek) "Bugüne alayım mı? Planın değişmez, yalnız bu iş taşınır." else ozet(adlar) + ". Hepsini bugüne al ya da dokunup tek tek seç 👆"
        return alarm(sayiId("sabah$d"), "sabah", zaman, baslik, metin, ids, if (tek) listOf("bugune", "birak") else listOf("bugune"), true)
    }
    /** Sabah sorulacak işler: bugün için şu anki kalanlar; sonraki günler için bir önceki günün bekleyen işleri. */
    fun sabahIsleri(v: Veri, bugun: String, d: String): List<String> {
        val i = gunFarki(bugun, d)
        val ids = LinkedHashSet<String>()
        if (i <= 1) kalanlar(v).forEach { ids += it.id }
        val dun = gunEkle(d, -1)
        if (i >= 1 && !araMi(v, dun) && !dinlenme(v, dun)) gunIsleri(v, dun).filter { it.durum == "bekliyor" }.forEach { ids += it.id }
        return ids.toList()
    }

    fun alarmlar(v: Veri, simdi: Long, gunSayisi: Int = 14): JSONArray {
        val out = mutableListOf<JSONObject>()
        val bugun = tarihMs(simdi)
        for (i in 0 until gunSayisi) {
            val d = gunEkle(bugun, i)
            val durdu = araMi(v, d)
            if (v.ayar.sabahAcik && !durdu) sabahAlarmi(v, d, saatMs(d, v.ayar.sabah), sabahIsleri(v, bugun, d))?.let { out += it }
            val isler = if (durdu) emptyList() else gunIsleri(v, d).filter { it.durum == "bekliyor" }
            fun isSaati(o: Ornek) = gorev(v, o.planId, o.gorevId)?.saat
            val saatliIsler = isler.filter { isSaati(it) != null }
            val ogleIsler = isler.filter { isSaati(it) == null }
            val notlar = if (durdu && v.ara?.notSus == true) emptyList() else gunNotlari(v, d).filter { it.hatirlat && notDurum(v, it, d) == "bekliyor" &&
                (it.defter == null || v.defterNotlar.none { x -> x.id == it.defter && (x.tamam || x.silindi != null) }) }
            val saatsiz = notlar.filter { it.saat == null }
            val adlar = isler.map { isAdi(v, it) }
            if (ogleIsler.isNotEmpty() || saatsiz.isNotEmpty()) {
                val hepsi = ogleIsler.map { isAdi(v, it) } + saatsiz.map { it.baslik }
                val tek = hepsi.size == 1
                out += alarm(sayiId("ogle$d"), "ogle", saatMs(d, v.ayar.ogle), "Bugünün planı 📋",
                    ozet(hepsi) + (if (tek) (if (ogleIsler.isNotEmpty()) ". Akşama kadar bir yerine sığdır 💪" else "") else ". Dokun, tek tek işaretle 👆"),
                    ogleIsler.map { it.id } + saatsiz.map { "not|${it.id}|$d" }, if (tek) listOf("yapildi") else emptyList())
            }
            for (o in saatliIsler) {
                val g = gorev(v, o.planId, o.gorevId) ?: continue
                val pl = plan(v, o.planId)
                val baslik = "${pl?.simge ?: "⭐"} ${isAdi(v, o)}"
                val saatler = gorevSaatleri(g)
                saatler.forEachIndexed { j, s ->
                    out += alarm(sayiId(if (j > 0) "is${o.id}@$s" else "is${o.id}"), "is", saatMs(d, s), baslik,
                        "⏰ $s${if (g.dk > 0) " · ${g.dk} dk" else ""}${if (pl != null) " · ${pl.ad}" else ""}", listOf(o.id), listOf("yapildi", "yarina"), j > 0)
                }
                if (g.tekrarDk > 0 && saatler.isNotEmpty()) {
                    val son = saatMs(d, saatler.last()); val gece = saatMs(d, "23:59")
                    for (k in 1..3) {
                        val z = son + k * g.tekrarDk * 60_000L
                        if (z > gece) break
                        out += alarm(sayiId("ist${o.id}#$k"), "is", z, "🔁 $baslik", "Hâlâ bekliyor (⏰ ${saatler.last()})${if (g.dk > 0) " · ${g.dk} dk" else ""}",
                            listOf(o.id), listOf("yapildi", "yarina"), true)
                    }
                }
            }
            val eve = v.eve
            val eveVar = i == 0 && eve != null && eve.tarih == d
            if (eveVar && eve != null) {
                val bekleyen = adlar + notlar.map { it.baslik }
                val tek = isler.size == 1 && notlar.isEmpty()
                out += alarm(sayiId("eve$d${eve.zaman}"), "eve", eve.zaman + v.ayar.eveDk * 60_000L,
                    if (bekleyen.isNotEmpty()) "Hoş geldin 🏠 Sıra bugünkü işinde" else "Hoş geldin 🏠",
                    if (bekleyen.isNotEmpty()) ozet(bekleyen) + " seni bekliyor." + (if (tek) "" else " Dokun, tek tek işaretle 👆") else "Bugün işin kalmadı 🎉 Dinlenebilirsin.",
                    if (tek) isler.map { it.id } else emptyList(), if (tek) listOf("yapildi", "yarina") else emptyList())
            }
            if (isler.isNotEmpty() && !eveVar) {
                val tek = isler.size == 1
                out += alarm(sayiId("aksam$d"), "aksam", saatMs(d, v.ayar.aksam), "Bugünkü işlerini yaptın mı? ✅",
                    ozet(adlar) + " seni bekliyor." + (if (tek) "" else " Dokun, tek tek işaretle 👆"),
                    isler.map { it.id }, if (tek) listOf("yapildi", "yarina") else emptyList(), true)
            }
            val a = v.ara
            if (a != null && a.bit == null && d > a.bas && gunFarki(a.bas, d) % 3 == 0) {
                out += alarm(sayiId("ara$d"), "ara", saatMs(d, v.ayar.ogle), "Dönmeye hazır mısın? 🌱",
                    "Ara veriyorsun, hatırlatmalar susuyor. Hazırsan uygulamayı açıp arayı bitir.", emptyList(), emptyList())
            }
            for (n in notlar) {
                // Birden çok saat: her saat kendi bildirimi; ilk saatin kimliği eskisiyle aynı kalır (kurulu alarmlar bozulmaz)
                val saatler = notSaatleri(n)
                saatler.forEachIndexed { j, saat ->
                    val ek = if (j > 0) "@$saat" else ""
                    for (m in oncedenTemiz(n.onceden)) {
                        val z = saatMs(d, saat) - m * 60_000L
                        if (z > simdi) out += alarm(sayiId("not${n.id}$d$ek@$m"), "not", z, "🔔 ${n.baslik}",
                            "${oncedenYazi(m)} sonra · ${if (m >= 1440) GUNLER[haftaGunu(d)] + " " else ""}⏰ $saat", listOf("not|${n.id}|$d"), listOf("yapildi"), true)
                    }
                    // kosullu: uygulama kapalıyken bildirimden "Yaptım" denmişse o günün sonraki bildirimleri çalmaz
                    out += alarm(sayiId("not${n.id}$d$ek"), "not", saatMs(d, saat), n.baslik,
                        "⏰ $saat${if (saatler.size > 1) " (${j + 1}/${saatler.size})" else ""}${if (n.aciklama.isNotEmpty()) " · " + n.aciklama else ""}", listOf("not|${n.id}|$d"), listOf("yapildi"), true)
                        .apply { if (n.defter != null) put("defter", n.defter) }
                }
            }
            if (v.ayar.ozet && haftaGunu(d) == 6 && !durdu && v.planlar.any { it.aktif }) {
                out += alarm(sayiId("ozet$d"), "ozet", saatMs(d, "20:00"), "Haftanın özeti hazır 📊",
                    "Bu hafta neler yaptığına bir bak. Kalan işler varsa gelecek haftaya taşıyabilirsin.", emptyList(), emptyList())
            }
        }
        val son = gunEkle(bugun, gunSayisi - 1)
        out += alarm(sayiId("yenile$son"), "yenile", saatMs(son, "11:00"), "iPlan seni özledi 🌱", "Hatırlatmaların devam etmesi için uygulamayı bir kez aç.", emptyList(), emptyList())
        return JSONArray(out.filter { it.getLong("zaman") > simdi }.sortedBy { it.getLong("zaman") })
    }

    /** Bildirimden basılan "Yaptım" / "Yarına aktar" (uygulama kapalıyken). */
    fun olaylariUygula(v: Veri, json: String) {
        val dizi = try { JSONArray(json) } catch (_: Exception) { return }
        for (k in 0 until dizi.length()) {
            val ol = dizi.optJSONObject(k) ?: continue
            val tur = ol.optString("tur"); val gun = tarihMs(ol.optLong("zaman", System.currentTimeMillis()))
            val ids = ol.optJSONArray("ids") ?: JSONArray()
            for (j in 0 until ids.length()) {
                val id = ids.optString(j)
                if (id.startsWith("not|")) {
                    if (tur == "yapildi") {
                        val p = id.split("|"); val key = "${p[1]}|${p.getOrElse(2) { "" }}"; if (v.notBitti[key] == null) v.notBitti[key] = DOGRU
                        // Defter hatırlatmasıysa defterdeki not da "bitti" olur
                        v.notlar.find { it.id == p[1] }?.defter?.let { D.tamamla(v, it, true, System.currentTimeMillis()) }
                    }
                    continue
                }
                if (ornek(v, id).durum != "bekliyor") continue
                if (tur == "yapildi") isaretle(v, id, "yapildi", gun)
                else if (tur == "yarina") { val y = yarin(gun, v); val t = tasimaKontrol(v, y, id); tasi(v, id, if (t.dolu && t.oneri != null) t.oneri else y) }
                else if (tur == "bugune") { if (ornek(v, id).tarih != gun) tasi(v, id, gun) }
                else if (tur == "birak") birak(v, id)
            }
        }
    }

    // ---------- plan oluşturma ----------
    private val SAAT_RE = Regex("^\\d\\d:\\d\\d$")
    fun oncedenTemiz(a: List<Int>?): List<Int> = (a ?: emptyList()).filter { it in 5..10080 }.distinct().sortedDescending().take(3)
    fun oncedenYazi(m: Int): String = when {
        m % 1440 == 0 -> "${m / 1440} gün"
        m % 60 == 0 -> "${m / 60} saat"
        m > 60 -> "${m / 60} saat ${m % 60} dk"
        else -> "$m dk"
    }
    const val NOT_SAAT_SINIR = 5
    /** Hatırlatmanın bütün saatleri, sıralı (saati yoksa boş). */
    fun notSaatleri(n: Not): List<String> { val s = n.saat ?: return emptyList(); return (listOf(s) + n.ekSaatler.filter { SAAT_RE.matches(it) }).distinct().sorted().take(NOT_SAAT_SINIR) }
    fun notSaatYazi(n: Not): String = notSaatleri(n).joinToString(" · ")
    /** Saat listesini düzenler: geçersizler atılır, sıralanır, tekrarsız, en çok 5. Dönen: (ilk saat, ek saatler). */
    fun notSaatDuzen(saatler: List<String>): Pair<String?, List<String>> {
        val l = saatler.filter { SAAT_RE.matches(it) && it.substring(0, 2).toInt() < 24 && it.substring(3).toInt() < 60 }.distinct().sorted().take(NOT_SAAT_SINIR)
        return l.firstOrNull() to l.drop(1)
    }
    /** "＋ Bir saat daha" için önerilen saat: son saatin bir saat sonrası; gece yarısını geçerse boş bir saat. */
    fun sonrakiSaat(saatler: List<String>): String {
        val son = saatler.lastOrNull() ?: "09:00"; val dk = son.substring(3)
        val dolu = saatler.toSet()
        val aday = (son.substring(0, 2).toInt() + 1..23).map { "%02d:%s".format(it, dk) } + (0..23).map { "%02d:%s".format(it, dk) }
        return aday.firstOrNull { it !in dolu } ?: son
    }
    /** Listede gösterilecek saat: bugünse sıradaki (hepsi geçtiyse sonuncu), başka günse ilki. */
    fun notGorunenSaat(n: Not, d: String, bugun: String, simdi: String): String? {
        val l = notSaatleri(n); if (l.size <= 1) return n.saat
        return if (d == bugun) l.firstOrNull { it >= simdi } ?: l.last() else l.first()
    }
    fun gorevSaatleri(g: Gorev?): List<String> { val s = g?.saat ?: return emptyList(); return (listOf(s) + g.ekSaatler).distinct().sorted() }
    private fun temizGorev(g: Gorev): Gorev {
        val saat = g.saat
        val ek = if (saat != null) g.ekSaatler.filter { SAAT_RE.matches(it) && it != saat }.distinct().sorted() else emptyList()
        return Gorev(id = g.id.ifEmpty { kimlik("g") }, ad = g.ad, dk = max(0, g.dk), gunler = g.gunler.distinct().sorted(), saat = saat,
            ekSaatler = ek, tekrarDk = if (saat != null && g.tekrarDk > 0) g.tekrarDk else 0, aciklama = g.aciklama, kisalmaz = g.kisalmaz,
            aylikSinir = g.aylikSinir?.takeIf { it > 0 })
    }
    fun planEkle(v: Veri, p: Plan, bugun: String): Plan {
        val yeni = Plan(id = p.id.ifEmpty { kimlik("p") }, ad = p.ad, simge = p.simge.ifEmpty { "⭐" }, renk = p.renk.ifEmpty { "#7c5cff" },
            baslangic = p.baslangic.ifEmpty { bugun }, aktif = true, bitis = p.bitis, gorevler = p.gorevler.map { temizGorev(it) }.toMutableList())
        v.planlar.add(yeni)
        return yeni
    }
    /** Plan değişince geçmiş bozulmasın: bugünden önceki şablon işleri saklanır, sonra yeni şablon geçerli olur. */
    fun planGuncelle(v: Veri, id: String, yeni: Plan, bugun: String): Plan? {
        val p = plan(v, id) ?: return null
        var d = gunEkle(bugun, -14)
        while (d < bugun) {
            if (d >= p.baslangic) for (o in gunIsleri(v, d)) if (v.ornekler[o.id] == null) { val k = sakla(v, o); k.ad = isAdi(v, o) }
            d = gunEkle(d, 1)
        }
        val eski = p.gorevler.associateBy { it.id }
        val yeniPlanMi = bugun <= p.baslangic
        p.ad = yeni.ad; p.simge = yeni.simge; p.renk = yeni.renk; p.bitis = yeni.bitis
        p.gorevler = yeni.gorevler.map { g ->
            val k = temizGorev(g)
            val o = eski[k.id]
            if (!yeniPlanMi) {
                if (o == null) k.baslangic = bugun
                else {
                    if (o.baslangic != null) k.baslangic = o.baslangic
                    if (o.gunler != k.gunler) k.degisim = Degisim(bugun, if (o.degisim != null && o.degisim!!.tarih == bugun) o.degisim!!.eski else o.gunler.toList())
                    else if (o.degisim != null) k.degisim = o.degisim
                }
            }
            k
        }.toMutableList()
        sahipsizTemizle(v, bugun)
        return p
    }

    /** Açılışta bir kez: eski planları yeni düzene getir. */
    fun goceler(v: Veri, bugun: String) {
        for (f in listOf(::oeBol, ::uniteGunEkle, ::unitePazar)) try { f(v, bugun) } catch (_: Exception) {}
    }
}

fun Double.yazi(): String = if (this % 1.0 == 0.0) this.toInt().toString() else this.toString().replace('.', ',')
fun Int.yuvarla(b: Double): Int = (this / b).roundToInt()
