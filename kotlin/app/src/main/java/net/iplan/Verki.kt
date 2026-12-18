package net.iplan

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.*
import java.net.HttpURLConnection
import java.net.URL

/** Verki: yapay zekâ yardımcısı. Sohbet kalıcı değil (açılışta ve 10 dk arka plandan sonra silinir). */
object Verki {
    private const val ADRES = "https://gdvkpezwxlyhlueihiqv.supabase.co/functions/v1/iplan-verki"
    private const val ANAHTAR = "sb_publishable_BR84w6rXInIsB82M6psoWg_GlTH8dGi"
    val ORNEK = listOf("Yarın saat 3'te dişçi randevum var", "Bugün ne yapmam lazım?", "Jenny'yi cumartesiye al, 10 dakika olsun", "2 gün hastayım, ara ver")
    private val TARIH_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val SAAT_RE = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    private val GUN_KISA = M.KISA
    private val TUR_AD = mapOf("ekle" to "ekleme", "notDegistir" to "değiştirme", "sil" to "silme", "aktar" to "taşıma", "isaretle" to "işaretleme",
        "planGorev" to "plan işi", "plan" to "plan", "ara" to "ara verme", "ayar" to "ayar", "eveGeldim" to "eve geldim", "defter" to "defter")
    private val ana = Handler(Looper.getMainLooper())

    class Mesaj(val rol: String, val metin: String, val hata: Boolean = false, val yapilan: List<Pair<String, String>> = emptyList(), var fark: JsonObject? = null, var geriAlindi: Boolean = false)

    val mesajlar = mutableStateListOf<Mesaj>()
    var bekliyor by mutableStateOf(false)
    var taslak by mutableStateOf("")
    var dinliyor by mutableStateOf(false)
    var duzeltiyor by mutableStateOf(false)
    private var sesTaban = ""
    private var sesYokSay = false
    private var duzeltSira = 0

    fun temizle() { mesajlar.clear(); taslak = "" }

    private fun cihaz(): String {
        val v = Uyg.v
        if (v.cihaz.isNullOrEmpty()) v.cihaz = (1..20).map { "abcdefghijklmnopqrstuvwxyz0123456789".random() }.joinToString("")
        return v.cihaz!!
    }

    // ---------- özet ----------
    private fun JsonObjectBuilder.koy(k: String, s: String?) { if (s != null) put(k, s) }
    private fun ozet(): JsonObject {
        val v = Uyg.v; val d = Uyg.bugun()
        val hp = M.haftaPuani(v, d)
        return buildJsonObject {
            put("hitap", Uyg.hitap()); put("bugun", d); put("bugunGun", M.GUNLER[M.haftaGunu(d)]); put("saat", M.simdiSaat())
            putJsonArray("gunler") {
                for (i in -3..14) {
                    val g = M.gunEkle(d, i)
                    val l = gunListesi(g)
                    if (l.isEmpty() && i != 0) continue
                    addJsonObject {
                        put("tarih", g); put("gun", M.GUNLER[M.haftaGunu(g)]); if (i == 0) put("bugun", true)
                        putJsonArray("isler") {
                            for (x in l) addJsonObject {
                                put("id", x.anahtar); put("ad", x.ad()); put("tur", if (x.tur == "is") "plan işi" else "hatırlatma")
                                koy("saat", x.n?.saat ?: x.saat); put("durum", x.durum)
                                x.n?.let { nn -> if (nn.ekSaatler.isNotEmpty()) putJsonArray("saatler") { M.notSaatleri(nn).forEach { add(it) } } }
                                x.n?.onceden?.let { o -> putJsonArray("onceden") { o.forEach { add(it) } } }
                            }
                        }
                    }
                }
            }
            putJsonArray("bekleyenler") { for (o in M.kalanlar(v)) addJsonObject { put("id", o.id); put("ad", M.isAdi(v, o)); put("aslindaTarih", o.asil) } }
            putJsonArray("planlar") {
                for (p in v.planlar) addJsonObject {
                    put("id", p.id); put("ad", p.ad); put("simge", p.simge); put("aktif", p.aktif); put("baslangic", p.baslangic); koy("bitis", p.bitis)
                    putJsonArray("gorevler") {
                        for (g in p.gorevler) addJsonObject {
                            put("id", g.id); put("ad", g.ad); put("dk", g.dk); koy("saat", g.saat)
                            putJsonArray("ekSaatler") { g.ekSaatler.forEach { add(it) } }; put("tekrarDk", g.tekrarDk)
                            putJsonArray("gunler") { g.gunler.forEach { add(GUN_KISA[it]) } }
                        }
                    }
                }
            }
            putJsonObject("ayarlar") { put("ogle", v.ayar.ogle); put("aksam", v.ayar.aksam); put("eveDk", v.ayar.eveDk); put("gunlukSinir", v.ayar.gunlukSinir); put("ozet", if (v.ayar.ozet) "acik" else "kapali") }
            put("eveGeldiBugun", v.eve?.tarih == d)
            putJsonArray("hatirlatmalar") {
                for (n in v.notlar.filter { it.tekrar != "yok" || it.tarih >= M.gunEkle(d, 15) }.take(40)) addJsonObject {
                    put("id", n.id); put("ad", n.baslik); put("ilkTarih", n.tarih); koy("saat", n.saat); put("tekrar", n.tekrar)
                    if (n.ekSaatler.isNotEmpty()) putJsonArray("ekSaatler") { M.notSaatleri(n).drop(1).forEach { add(it) } }
                    n.onceden?.let { o -> putJsonArray("onceden") { o.forEach { add(it) } } }
                }
            }
            // Defter: kategoriler ve son 20 not (uzun yazının ilk 300 harfi). Fotoğraflar gönderilmez, yalnız sayısı.
            putJsonObject("defter") {
                putJsonArray("kategoriler") { for (k in D.kategoriler(v)) addJsonObject { put("ad", k.ad); put("notSayisi", D.sayi(v, k.id)) } }
                putJsonArray("notlar") {
                    for (n in D.sonNotlar(v, 20)) addJsonObject {
                        put("id", n.id); put("kategori", D.kategori(v, n.kategori)?.ad ?: "Genel"); put("baslik", D.baslik(n))
                        put("yazi", n.yazi.trim().let { if (it.length > 300) it.take(300) + "…" else it })
                        if (n.maddeler.isNotEmpty()) putJsonArray("maddeler") { n.maddeler.take(10).forEach { m -> add((if (m.tamam) "[x] " else "[ ] ") + m.yazi.take(80)) }; if (n.maddeler.size > 10) add("… ${n.maddeler.size - 10} madde daha") }
                        if (n.tamam) put("bitti", true); if (n.sabit) put("sabit", true); if (n.fotolar.isNotEmpty()) put("fotograf", n.fotolar.size)
                        D.hatirlatma(v, n)?.let { h -> put("hatirlatma", "${h.tarih} ${h.saat ?: ""}".trim()) }
                    }
                }
            }
            put("ekran", Uyg.ekran); put("seri", M.seri(v, d))
            putJsonObject("buHafta") { put("yapilanGun", hp.girdi); put("isGunu", hp.gun) }
            val a = v.ara
            if (a != null) putJsonObject("ara") { put("neden", a.neden); koy("bitis", a.bit) } else put("ara", JsonNull)
        }
    }

    // ---------- eylemler ----------
    private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.n(k: String): Int? = (this[k] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() ?: it.content.toIntOrNull() }
    private fun JsonObject.liste(k: String): List<JsonPrimitive> = (this[k] as? JsonArray)?.mapNotNull { it as? JsonPrimitive } ?: emptyList()
    private fun tarih(s: String?) = s != null && TARIH_RE.matches(s)
    private fun saat(s: String?) = s != null && SAAT_RE.matches(s)
    private fun kucuk(s: String) = s.trim().lowercase(java.util.Locale("tr"))
    private fun ilk2(s: String): String { val i = java.text.BreakIterator.getCharacterInstance(); i.setText(s); var son = 0; repeat(2) { val x = i.next(); if (x != java.text.BreakIterator.DONE) son = x }; return s.take(son) }

    /** Verki'nin önerdiği eylemdeki işi bulur. */
    private fun bul(id: String?): Kalem? {
        if (id == null) return null
        for (i in -14..40) gunListesi(M.gunEkle(Uyg.bugun(), i)).find { it.anahtar == id }?.let { return it }
        val o = M.ornek(Uyg.v, id)
        return if (Uyg.v.ornekler.containsKey(id) && o.tarih == null) Kalem("is", o, null, Uyg.bugun(), o.durum, o.id, false, true, null) else null
    }
    private fun notBulId(id: String?): Pair<Not, String?>? {
        val p = (id ?: "").split("|")
        val n = Uyg.v.notlar.find { it.id == p[0] } ?: return null
        return n to p.getOrNull(1)?.takeIf { tarih(it) }
    }
    private fun planBul(id: String?, yeniler: Map<String, Plan>, kesin: Boolean = false): Plan? {
        val v = Uyg.v; val k = kucuk(id ?: "")
        if (kesin && k.isEmpty()) return null
        return M.plan(v, id) ?: yeniler[k] ?: v.planlar.find { kucuk(it.ad) == k } ?: if (!kesin && v.planlar.size == 1 && k.isEmpty()) v.planlar[0] else null
    }
    private fun oncedenYaz(o: List<Int>) = o.joinToString(", ") { M.oncedenYazi(it) + " önce" }

    private fun uygula(e: JsonObject, yeniler: MutableMap<String, Plan>): Pair<String, String>? {
        val v = Uyg.v; val b = Uyg.bugun()
        when (e.s("tur")) {
            "ekle" -> {
                val baslik = e.s("baslik"); val t = e.s("tarih")
                if (baslik.isNullOrEmpty() || !tarih(t)) return null
                val (s, ekS) = e.s("saat").takeIf { saat(it) }?.let { M.notSaatDuzen(listOf(it) + e.liste("ekSaatler").map { x -> x.content }) } ?: (null to emptyList())
                val tekrar = e.s("tekrar").takeIf { it in listOf("gun", "hafta", "ay") } ?: "yok"
                var onceden = if (s != null) M.oncedenTemiz(e.liste("onceden").mapNotNull { it.intOrNull }) else emptyList()
                val ayni = if (tekrar == "yok") v.notlar.find { it.tekrar == "yok" && it.tarih == t && kucuk(it.baslik) == kucuk(baslik) } else null
                if (ayni != null && s != null && (ekS.isNotEmpty() || ayni.saat == null)) {
                    val (a1, a2) = M.notSaatDuzen(M.notSaatleri(ayni) + listOfNotNull(s) + ekS); ayni.saat = a1; ayni.ekSaatler = a2
                    return "🔔" to "${ayni.baslik}: ${M.notSaatYazi(ayni)} saatlerinde hatırlatacağım (yeni kayıt açmadım)"
                }
                if (ayni != null) {
                    val as_ = ayni.saat
                    if (s != null && as_ != null && s < as_) onceden = onceden + ((M.saatMs(t!!, as_) - M.saatMs(t, s)) / 60000).toInt()
                    val eski = M.oncedenTemiz(ayni.onceden)
                    val yeni = M.oncedenTemiz(eski + if (as_ != null) onceden else emptyList())
                    ayni.onceden = yeni.ifEmpty { null }
                    val yeniEk = yeni.filter { it !in eski }
                    return "🔔" to if (yeniEk.isNotEmpty()) "${ayni.baslik}: ayrıca ${oncedenYaz(yeniEk)} haber vereceğim (yeni kayıt açmadım)" else "${ayni.baslik} zaten var, ikinci kez eklemedim"
                }
                val yeniN = Not(M.kimlik("n"), baslik, t!!, s, tekrar, emptyList(), "", true, onceden.ifEmpty { null }, ekSaatler = ekS)
                v.notlar.add(yeniN)
                return "➕" to "$baslik · ${gunAdi(t)}${if (s != null) " " + M.notSaatYazi(yeniN) else ""}${if (tekrar != "yok") " · " + TEKRAR_AD[tekrar] else ""}${if (onceden.isNotEmpty()) " · 🔔 " + oncedenYaz(onceden) else ""}"
            }
            "notDegistir" -> {
                val n = notBulId(e.s("id"))?.first ?: return null
                e.s("baslik")?.takeIf { it.isNotEmpty() }?.let { n.baslik = it }
                e.s("tarih")?.takeIf { tarih(it) }?.let { n.tarih = it }
                val s = e.s("saat"); if (s == "yok") n.saat = null else if (saat(s)) n.saat = s
                e.s("tekrar")?.takeIf { it in listOf("yok", "gun", "hafta", "ay") }?.let { n.tekrar = it }
                val ekl = e.liste("ekSaatler").map { it.content }
                if (ekl.isNotEmpty()) n.ekSaatler = if ("yok" in ekl) emptyList() else ekl
                val ns = n.saat
                if (ns == null) n.ekSaatler = emptyList() else { val (a1, a2) = M.notSaatDuzen(listOf(ns) + n.ekSaatler); n.saat = a1; n.ekSaatler = a2 }
                val on = e.liste("onceden").mapNotNull { it.intOrNull }
                if (on.isNotEmpty()) { val o = if (0 in on) emptyList() else M.oncedenTemiz(on); n.onceden = o.ifEmpty { null } }
                if (n.saat == null) n.onceden = null
                return "✏️" to "${n.baslik} · ${gunAdi(n.tarih)}${if (n.saat != null) " " + M.notSaatYazi(n) else ""}${if (n.tekrar != "yok") " · " + TEKRAR_AD[n.tekrar] else ""}${n.onceden?.let { " · 🔔 " + oncedenYaz(it) } ?: ""}"
            }
            "sil" -> {
                val bn = notBulId(e.s("id"))
                if (bn != null) {
                    val (n, gun) = bn
                    if (e.s("kapsam") == "sadeceBuGun" && n.tekrar != "yok") {
                        if (gun == null) return null
                        n.istisna = n.istisna + gun; return "🗑️" to "${n.baslik} · sadece ${gunAdi(gun)}"
                    }
                    v.notlar.removeAll { it.id == n.id }
                    v.notBitti.keys.filter { it.startsWith(n.id + "|") }.forEach { v.notBitti.remove(it) }
                    return "🗑️" to "${n.baslik} silindi"
                }
                val x = bul(e.s("id")) ?: return null
                if (x.tur != "is") return null
                M.birak(v, x.o!!.id)
                return "🗑️" to "${x.ad()} · ${gunAdi(x.d)} bırakıldı"
            }
            "aktar" -> {
                val h = e.s("hedef"); if (!tarih(h)) return null
                val x = bul(e.s("id")) ?: return null
                val ad = x.ad()
                if (x.tur == "is") M.tasi(v, x.o!!.id, h!!) else notTasi(x.n!!, x.d, h!!)
                return "➡️" to "$ad → ${gunAdi(h)}"
            }
            "isaretle" -> {
                val x = bul(e.s("id")) ?: return null
                val d = e.s("durum")
                if (d !in listOf("yapildi", "kisa", "yapilmadi", "bekliyor")) return null
                if (x.tur == "is") M.isaretle(v, x.o!!.id, d!!, b)
                else { val k = "${x.n!!.id}|${x.d}"; if (d == "bekliyor") v.notBitti.remove(k) else v.notBitti[k] = if (d == "yapilmadi") ATLA else DOGRU }
                return mapOf("yapildi" to "✅", "kisa" to "🌤️", "yapilmadi" to "✕", "bekliyor" to "↩️")[d]!! to "${x.ad()} · ${mapOf("yapildi" to "yapıldı", "kisa" to "kısa yapıldı", "yapilmadi" to "yapılmadı", "bekliyor" to "işaret kaldırıldı")[d]}"
            }
            "plan" -> {
                val islem = e.s("islem")
                if (islem == "yeni") {
                    val ad = e.s("ad"); if (ad.isNullOrEmpty()) return null
                    val bit = e.s("bitis")?.takeIf { tarih(it) && it >= b }
                    val p = M.planEkle(v, Plan(ad = ad.take(40), simge = ilk2(e.s("simge") ?: "⭐").ifEmpty { "⭐" }, renk = RENKLER[v.planlar.size % RENKLER.size], bitis = bit), b)
                    yeniler[kucuk(ad)] = p
                    return "⭐" to "Yeni plan: ${p.simge} ${p.ad}${if (p.bitis != null) " · " + M.kisaTarih(p.bitis!!) + " tarihine kadar" else ""}"
                }
                val p = planBul(e.s("planId"), yeniler, islem == "sil" || islem == "durdur") ?: return null
                when (islem) {
                    "sil" -> { v.planlar.removeAll { it.id == p.id }; v.ornekler.entries.removeAll { it.value.planId == p.id }; return "🗑️" to "${p.ad} planı silindi" }
                    "durdur" -> { M.planDurdur(p, b); return "⏸️" to "${p.ad} durduruldu" }
                    "baslat" -> { M.planBaslat(p, b); return "▶️" to "${p.ad} yeniden başladı" }
                    "bugunBaslat" -> { val n = M.bugunBaslat(v, p.id, b); return if (n > 0) "☀️" to "${p.ad}: $n iş bugüne eklendi" else null }
                }
                val bit = e.s("bitis")
                if (islem == "adDegistir" || !bit.isNullOrEmpty()) {
                    if (islem == "adDegistir") { e.s("ad")?.takeIf { it.isNotEmpty() }?.let { p.ad = it.take(40) }; e.s("simge")?.takeIf { it.isNotEmpty() }?.let { p.simge = ilk2(it) } }
                    if (bit == "yok") p.bitis = null else if (tarih(bit)) p.bitis = bit
                    return "✏️" to "${p.simge} ${p.ad}${if (p.bitis != null) " · " + M.kisaTarih(p.bitis!!) + " tarihine kadar" else " · süresiz"}"
                }
                return null
            }
            "planGorev" -> {
                val p = planBul(e.s("planId"), yeniler) ?: return null
                val taslak = JSON.decodeFromString(Plan.serializer(), JSON.encodeToString(Plan.serializer(), p))
                val gunler = e.liste("gunler").map { GUN_KISA.indexOf(it.content) }.filter { it >= 0 }.distinct().sorted()
                val gunYazi = { gs: List<Int> -> gs.joinToString(", ") { GUN_KISA[it] } }
                val islem = e.s("islem")
                val tekrarDk = e.n("tekrarDk")
                if (islem == "ekle") {
                    val ad = e.s("ad"); if (ad.isNullOrEmpty() || gunler.isEmpty()) return null
                    val s = e.s("saat").takeIf { saat(it) }
                    val dk = e.n("dk")?.takeIf { it > 0 } ?: 15
                    taslak.gorevler.add(Gorev(ad = ad, dk = dk, gunler = gunler, saat = s, ekSaatler = e.liste("ekSaatler").map { it.content }.filter { saat(it) },
                        tekrarDk = if (tekrarDk in listOf(30, 60, 120)) tekrarDk!! else 0))
                    M.planGuncelle(v, p.id, taslak, b)
                    return "📋" to "${p.ad}: $ad eklendi · ${gunYazi(gunler)} · $dk dk${if (s != null) " · ⏰$s" else ""}"
                }
                val gid = e.s("gorevId")
                val g = taslak.gorevler.find { it.id == gid } ?: taslak.gorevler.find { kucuk(it.ad) == kucuk(gid ?: e.s("ad") ?: "") } ?: return null
                if (islem == "sil") {
                    taslak.gorevler.removeAll { it.id == g.id }
                    M.planGuncelle(v, p.id, taslak, b)
                    return "🗑️" to "${p.ad}: ${g.ad} programdan çıkarıldı"
                }
                e.s("ad")?.takeIf { it.isNotEmpty() }?.let { g.ad = it }
                e.n("dk")?.takeIf { it > 0 }?.let { g.dk = it }
                if (gunler.isNotEmpty()) g.gunler = gunler
                val s = e.s("saat"); if (s == "yok") g.saat = null else if (saat(s)) g.saat = s
                val ek = e.liste("ekSaatler").map { it.content }
                if (ek.isNotEmpty()) g.ekSaatler = if ("yok" in ek) emptyList() else ek.filter { saat(it) }
                if (tekrarDk == -1) g.tekrarDk = 0 else if (tekrarDk in listOf(30, 60, 120)) g.tekrarDk = tekrarDk!!
                M.planGuncelle(v, p.id, taslak, b)
                val g2 = M.gorev(v, p.id, g.id) ?: g
                return "📋" to "${p.ad}: ${g2.ad} · ${gunYazi(g2.gunler)} · ${g2.dk} dk${if (g2.saat != null) " · ⏰" + M.gorevSaatleri(g2).joinToString(", ") else ""}${if (g2.tekrarDk > 0) " · 🔁 yapmazsan " + M.oncedenYazi(g2.tekrarDk) + " sonra tekrar" else ""}"
            }
            "ara" -> {
                if (e.s("islem") == "bitir") { if (v.ara == null) return null; M.araBitir(v, b, true); return "▶️" to "Ara bitti, programa dönüldü" }
                val bas = e.s("bas")?.takeIf { tarih(it) } ?: b
                val bit = e.s("bit")?.takeIf { tarih(it) && it >= bas }
                val neden = e.s("neden")?.takeIf { it in listOf("hasta", "tatil") } ?: "diger"
                if (v.ara != null) { M.araBitir(v, b, true); v.aradanDondu = null }
                v.ara = Ara(neden, bas, bit, false)
                return "⏸️" to "${when (neden) { "hasta" -> "Hastalık arası"; "tatil" -> "Tatil arası"; else -> "Ara" }} · ${gunAdi(bas)}${if (bit != null) " – " + gunAdi(bit) else ""}"
            }
            "ayar" -> {
                val d = ((e["deger"] as? JsonPrimitive)?.content ?: "").trim()
                when (e.s("anahtar")) {
                    "ogle" -> if (saat(d)) { v.ayar.ogle = d; return "⚙️" to "Gün içi hatırlatma: $d" }
                    "aksam" -> if (saat(d)) { v.ayar.aksam = d; return "⚙️" to "Akşam hatırlatma: $d" }
                    "eveDk" -> d.toIntOrNull()?.takeIf { it in 5..180 }?.let { v.ayar.eveDk = it; return "⚙️" to "Eve geldim: $it dk sonra" }
                    "gunlukSinir" -> d.toIntOrNull()?.takeIf { it in 1..10 }?.let { v.ayar.gunlukSinir = it; return "⚙️" to "Günlük sınır: $it iş" }
                    "ozet" -> { val ac = !Regex("kapa|hay|false|0", RegexOption.IGNORE_CASE).containsMatchIn(d); v.ayar.ozet = ac; return "⚙️" to "Pazar akşamı haftalık özet ${if (ac) "açık" else "kapalı"}" }
                }
                return null
            }
            "eveGeldim" -> { v.eve = Eve(b, System.currentTimeMillis()); return "🏠" to "Hoş geldin · ${v.ayar.eveDk} dk sonra hatırlatacağım" }
            "defter" -> return D.verkiIslem(v, e.s("islem"), e.s("notId"), e.s("kategori"), e.s("baslik"), e.s("yazi"), e.liste("maddeler").map { it.content },
                e.s("tarih"), e.s("saat"), System.currentTimeMillis(), b)
        }
        return null
    }

    // ---------- geri alma: yalnız Verki'nin değiştirdiği kayıtlar ----------
    private val FARK_LISTE = listOf("notlar", "planlar", "defter", "defterNotlar")
    private val FARK_NESNE = listOf("ornekler", "notBitti")
    private val FARK_ALAN = listOf("ayar", "ara", "aralar", "eve", "aradanDondu")
    private fun agac(): JsonObject = JSON.encodeToJsonElement(Veri.serializer(), Uyg.v).jsonObject
    private fun yazi(x: JsonElement?): JsonElement = x ?: JsonPrimitive("__yok__")
    private val YOK = JsonPrimitive("__yok__")
    private fun idli(e: JsonElement?): Map<String, JsonElement> = (e as? JsonArray)?.associateBy { (it.jsonObject["id"] as JsonPrimitive).content } ?: emptyMap()

    private fun fark(once: JsonObject, sonra: JsonObject): JsonObject? {
        val f = mutableMapOf<String, MutableMap<String, JsonElement>>()
        fun ekle(yer: String, k: String, a: JsonElement?, b: JsonElement?) {
            val aa = if (a == null || a is JsonNull) YOK else a; val bb = if (b == null || b is JsonNull) YOK else b
            if (aa != bb) f.getOrPut(yer) { mutableMapOf() }[k] = JsonArray(listOf(aa, bb))
        }
        for (yer in FARK_LISTE) { val a = idli(once[yer]); val b = idli(sonra[yer]); for (k in a.keys + b.keys) ekle(yer, k, a[k], b[k]) }
        for (yer in FARK_NESNE) { val a = once[yer]?.jsonObject ?: JsonObject(emptyMap()); val b = sonra[yer]?.jsonObject ?: JsonObject(emptyMap()); for (k in a.keys + b.keys) ekle(yer, k, a[k], b[k]) }
        for (yer in FARK_ALAN) ekle("alan", yer, once[yer], sonra[yer])
        return if (f.isEmpty()) null else JsonObject(f.mapValues { JsonObject(it.value) })
    }

    fun geriAl(m: Mesaj) {
        val f = m.fark ?: return
        val v = agac().toMutableMap()
        var atlanan = 0
        for (yer in FARK_LISTE) {
            val liste = (v[yer] as? JsonArray)?.toMutableList() ?: mutableListOf()
            for ((k, ey) in f[yer]?.jsonObject ?: JsonObject(emptyMap())) {
                val (eski, yeni) = ey.jsonArray
                val idx = liste.indexOfFirst { (it.jsonObject["id"] as JsonPrimitive).content == k }
                val simdi = if (idx >= 0) liste[idx] else YOK
                if (simdi != yeni) { atlanan++; continue }
                if (eski == YOK) liste.removeAt(idx) else if (idx >= 0) liste[idx] = eski else liste.add(eski)
            }
            v[yer] = JsonArray(liste)
        }
        for (yer in FARK_NESNE) {
            val o = (v[yer] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            for ((k, ey) in f[yer]?.jsonObject ?: JsonObject(emptyMap())) {
                val (eski, yeni) = ey.jsonArray
                if (yazi(o[k]) != yeni) { atlanan++; continue }
                if (eski == YOK) o.remove(k) else o[k] = eski
            }
            v[yer] = JsonObject(o)
        }
        for ((k, ey) in f["alan"]?.jsonObject ?: JsonObject(emptyMap())) {
            val (eski, yeni) = ey.jsonArray
            val simdi = v[k].let { if (it == null || it is JsonNull) YOK else it }
            if (simdi != yeni) { atlanan++; continue }
            v[k] = if (eski == YOK) JsonNull else eski
        }
        Defter.kaydetBekleyen()
        try { Uyg.v = JSON.decodeFromJsonElement(Veri.serializer(), JsonObject(v)).also { D.yetimleriGenele(it) } } catch (_: Exception) { Uyg.goster("Geri alınamadı"); return }
        Defter.disDegisim++
        m.geriAlindi = true; m.fark = null
        val i = mesajlar.indexOf(m); if (i >= 0) mesajlar[i] = m
        Uyg.kaydet(); Uyg.yenile()
        Uyg.goster(if (atlanan > 0) "Geri alındı · sonradan değiştirdiğin $atlanan şeye dokunmadım" else "Geri alındı")
    }

    // ---------- ağ ----------
    /** Link sürümü Hocam'ın sunucusuna, Play sürümü kullanıcının kendi Gemini anahtarıyla doğrudan Google'a sorar. */
    val sunucu get() = BuildConfig.VERKI_SUNUCU
    fun anahtarGerek() = !sunucu && !GeminiAnahtar.var_()
    private fun gonderHttp(govde: JsonObject, zaman: Int): Pair<Int, JsonObject?> = if (sunucu) sunucuHttp(govde, zaman) else VerkiYerel.sor(govde, zaman)
    private fun sunucuHttp(govde: JsonObject, zaman: Int): Pair<Int, JsonObject?> {
        val b = URL(ADRES).openConnection() as HttpURLConnection
        try {
            b.requestMethod = "POST"; b.connectTimeout = 10_000; b.readTimeout = zaman; b.doOutput = true
            b.setRequestProperty("content-type", "application/json"); b.setRequestProperty("apikey", ANAHTAR)
            b.outputStream.use { it.write(govde.toString().toByteArray()) }
            val kod = b.responseCode
            val metin = try { (if (kod < 400) b.inputStream else b.errorStream)?.bufferedReader()?.readText() ?: "" } catch (_: Exception) { "" }
            val j = try { Json.parseToJsonElement(metin) as? JsonObject } catch (_: Exception) { null }
            return kod to j
        } finally { b.disconnect() }
    }

    fun gonder(metin0: String) {
        val metin = metin0.trim()
        if (metin.isEmpty() || bekliyor) return
        if (anahtarGerek()) { anahtarFormu(); return }
        if (dinliyor) Ses.durdur()
        sesYokSay = true; duzeltSira++
        val cih = cihaz()
        mesajlar.add(Mesaj("kullanici", metin))
        while (mesajlar.size > 40) mesajlar.removeAt(0)
        taslak = ""; bekliyor = true
        val gecmis = buildJsonArray { mesajlar.filter { !it.hata }.takeLast(10).forEach { m -> addJsonObject { put("rol", m.rol); put("metin", m.metin) } } }
        val govde = buildJsonObject { put("cihaz", cih); put("mesajlar", gecmis); put("ozet", ozet()) }
        Thread {
            val sonuc = try { gonderHttp(govde, 60_000) } catch (_: Exception) { -1 to null }
            ana.post { cevapGeldi(sonuc.first, sonuc.second) }
        }.start()
    }

    private fun cevapGeldi(kod: Int, j: JsonObject?) {
        bekliyor = false
        val h = Uyg.hitap()
        val cevap = (j?.get("cevap") as? JsonPrimitive)?.content
        if (kod !in 200..299 || cevap.isNullOrEmpty()) {
            val m = when {
                kod == -1 -> "İnternete bağlanamadım. Bağlantını kontrol edip tekrar dener misin?"
                kod == VerkiYerel.ANAHTAR_YOK -> "Önce Gemini anahtarını bağlaman gerekiyor. Ayarlar → Verki'den bağlayabilirsin."
                kod == VerkiYerel.ANAHTAR_GECERSIZ -> "Gemini anahtarın çalışmıyor. Ayarlar → Verki'den yeniden bağlar mısın?"
                kod == 429 && !sunucu -> "Gemini'nin bugünkü ücretsiz hakkın doldu${if (h.isNotEmpty()) " $h" else ""}. Biraz sonra ya da yarın yine konuşalım 🦉"
                kod == 429 -> "Bugünlük soru hakkın doldu${if (h.isNotEmpty()) " $h" else ""}. Yarın yine konuşalım 🦉"
                kod == 503 && (j?.get("hata") as? JsonPrimitive)?.content == "yogun" -> "Verki bugün çok yoğun, senin hakkın bitmedi. Biraz sonra ya da yarın tekrar dener misin? 🦉"
                kod == 404 -> "Ben henüz tam kurulmadım. Çok yakında buradayım 🦉"
                else -> "Şu an cevap veremedim. Birazdan tekrar dener misin?"
            }
            mesajlar.add(Mesaj("verki", m, hata = true))
            if (Uyg.ekran != "verki") Uyg.goster("🦉 Verki cevap verdi")
            return
        }
        var metin: String = cevap
        val islemler = (j["eylemler"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
        var hedef: String? = null
        var yapilan = emptyList<Pair<String, String>>()
        var fark: JsonObject? = null
        if (islemler.isNotEmpty()) {
            Defter.kaydetBekleyen() // açık notta yazılmamış harf kalmasın
            val once = agac()
            val yeniler = mutableMapOf<String, Plan>()
            val yap = mutableListOf<Pair<String, String>>(); val yapma = mutableListOf<Pair<String, String>>()
            fun sira(e: JsonObject): Int { val t = e.s("tur"); val i = e.s("islem")
                return if (t == "plan" && i == "yeni") 0 else if (t == "plan" && i == "bugunBaslat") 2 else if (t == "sil" || (t == "plan" && i == "sil")) 3 else 1 }
            for (e in islemler.withIndex().sortedWith(compareBy({ sira(it.value) }, { it.index })).map { it.value }) {
                if (e.s("tur") == "git") { e.s("ekran")?.takeIf { it in listOf("ana", "bugun", "takvim", "plan", "hafta", "ayarlar", "verki", "defter") }?.let { hedef = it }; continue }
                val y = try { uygula(e, yeniler) } catch (_: Exception) { null }
                if (y != null) yap += y
                else { val ad = e.s("baslik") ?: e.s("ad") ?: ""; yapma += "⚠️" to "Yapılamadı: ${TUR_AD[e.s("tur")] ?: e.s("tur")}${if (ad.isNotEmpty()) " · " + ad.take(40) else ""}" }
            }
            if (yap.isNotEmpty()) { yapilan = yap + yapma; fark = fark(once, agac()) }
            else if (hedef == null && islemler.any { it.s("tur") != "git" }) metin += "\n(Bunu uygulamada bulamadım, bir daha söyler misin?)"
        }
        if (fark != null) Defter.disDegisim++ // açık not sayfası Verki'nin yazdığını hemen göstersin
        val m = Mesaj("verki", metin, yapilan = yapilan, fark = fark)
        mesajlar.add(m)
        while (mesajlar.size > 40) mesajlar.removeAt(0)
        Uyg.kaydet(); Uyg.yenile()
        val h2 = hedef
        if (h2 != null && h2 != "verki") { Uyg.git(h2); Uyg.goster("🦉 " + metin.lines().first().take(60)); return }
        if (Uyg.ekran != "verki") Uyg.goster("🦉 Verki cevap verdi")
        if (fark != null) { val n = yapilan.count { it.first != "⚠️" }; Uyg.goster("✓ ${if (n > 1) "$n değişiklik yapıldı" else "Yapıldı"}") { geriAl(m) } }
    }

    // ---------- ses ----------
    fun ipuclari(): List<String> {
        val v = Uyg.v
        val k = linkedSetOf("Verki")
        if (v.ad.isNotEmpty()) k += v.ad
        v.planlar.forEach { p -> p.gorevler.forEach { k += it.ad } }
        for (i in -2..14) M.gunNotlari(v, M.gunEkle(Uyg.bugun(), i)).forEach { k += it.baslik }
        return k.map { it.replace(Regex("[^\\p{L}\\p{N} '’-]"), "").trim() }.filter { it.isNotEmpty() }.take(50)
    }
    fun sesle() {
        if (dinliyor) { Ses.durdur(); return }
        sesTaban = taslak.trim(); sesYokSay = false
        Ses.baslat()
    }
    fun sesAra(metin: String) { if (sesYokSay) return; taslak = listOf(sesTaban, metin.trim()).filter { it.isNotEmpty() }.joinToString(" ") }
    fun sesBitti(hata: String?) {
        dinliyor = false
        when {
            hata == "izin" -> Uyg.goster("Mikrofon izni verilmedi. Ayarlar'dan izin verebilirsin")
            hata == "yok" -> Uyg.goster("Bu telefonda ses tanıma bulunamadı")
            hata != null && Regex("^hata(1|2|4|11)$").matches(hata) -> Uyg.goster("İnternet yok ya da zayıf, sesini yazıya çeviremedim")
            hata == "hata3" -> Uyg.goster("Mikrofon açılamadı. Başka bir uygulama kullanıyor olabilir")
            hata != null && Regex("^hata(8|10)$").matches(hata) -> Uyg.goster("Ses tanıma meşgul, biraz bekleyip tekrar dene")
            !hata.isNullOrEmpty() -> Uyg.goster("Sesini tam alamadım, tekrar dener misin?")
            !sesYokSay && taslak.drop(sesTaban.length).trim().isNotEmpty() -> duzelt()
        }
    }
    /** Durdurunca: yeni söylenen kısmı yapay zekâya düzelttir; beğenmezse geri al. */
    private fun duzelt() {
        val ham = taslak
        val yeni = ham.drop(sesTaban.length).trim()
        if (yeni.isEmpty() || !Ekran.onde) return
        val sira = ++duzeltSira
        duzeltiyor = true
        val govde = buildJsonObject { put("cihaz", cihaz()); put("duzelt", yeni); putJsonArray("ipuclari") { ipuclari().forEach { add(it) } } }
        val taban = sesTaban
        Thread {
            val duz = try { val (k, j) = gonderHttp(govde, 12_000); if (k in 200..299) ((j?.get("metin") as? JsonPrimitive)?.content ?: "").trim() else "" } catch (_: Exception) { "" }
            ana.post {
                duzeltiyor = false
                if (sira != duzeltSira || taslak != ham || duz.isEmpty() || duz == yeni) return@post
                taslak = listOf(taban, duz).filter { it.isNotEmpty() }.joinToString(" ")
                Uyg.goster("✨ Düzelttim, kontrol et") { taslak = ham }
            }
        }.start()
    }
}

// =====================================================================
// VERKİ EKRANI
// =====================================================================
@Composable
fun VerkiSayfa() {
    Uyg.surum
    val r = rk; val v = Uyg.v
    val h = Uyg.hitap()
    UstBaslik("Yapay zekâ yardımcın", "Verki 🦉", geri = true, cark = false)
    if (Verki.mesajlar.isEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(74.dp).clip(CircleShape).background(gecis(r.marka, r.marka2)), contentAlignment = Alignment.Center) { Yazi("🦉", 40.sp) }
        Spacer(Modifier.height(12.dp))
        Yazi("Merhaba${if (h.isNotEmpty()) " $h" else ""}, ben Verki.", 19.sp, K8, ortala = true)
        Yazi("Bana yazarak ya da 🎤 ile söyle: ekleyeyim, düzelteyim, sileyim, taşıyayım, planını ya da ayarları değiştireyim. Dediğini hemen yaparım; beğenmezsen ↩️ Geri al.",
            14.5.sp, renk = r.soluk, ortala = true, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
        Verki.ORNEK.forEach { o ->
            Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).kart(r, 14.dp).clickable { Verki.gonder(o) }.padding(14.dp, 12.dp)) { Yazi(o, 15.sp, K6, r.marka) }
        }
    }
    if (Verki.anahtarGerek()) Kart(Modifier.padding(bottom = 12.dp)) {
        Yazi("🔑 Verki'yi açmak için bir adım kaldı", 16.sp, K8)
        Yazi("Verki, Google'ın ücretsiz yapay zekâsı Gemini ile çalışır. Kendi ücretsiz anahtarını bir kez bağlaman yeter; iki dakika sürer.", 14.5.sp, renk = r.soluk, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
        Dugme("Anahtarı bağla") { anahtarFormu() }
    }
    if (!v.verkiGizlilik || v.verkiGizlilikSurum < 2) Serit(r.markaZ, "🔒", if (Verki.sunucu) "Cevap verebilmem için yazdıkların, planlarının ve defterinin özeti yapay zekâ servisine (Google Gemini, yoğunsa Mistral) gider. Başka bir yerde saklanmaz."
        else "Cevap verebilmem için yazdıkların, planlarının ve defterinin özeti senin anahtarınla doğrudan Google Gemini'ye gider. Başka bir yere gitmez.", "Anladım") {
        Uyg.degistir { Uyg.v.verkiGizlilik = true; Uyg.v.verkiGizlilikSurum = 2 }
    }
    for (m in Verki.mesajlar) {
        if (m.rol == "kullanici") {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp, start = 48.dp), horizontalArrangement = Arrangement.End) {
                Box(Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(r.marka).padding(14.dp, 10.dp)) { Yazi(m.metin, 15.5.sp, renk = Color.White) }
            }
            continue
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp, end = 30.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(r.markaZ), contentAlignment = Alignment.Center) { Yazi("🦉", 17.sp) }
            Spacer(Modifier.width(8.dp))
            Column {
                Box(Modifier.clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp)).background(if (m.hata) r.sariZ else r.kart).padding(14.dp, 10.dp)) { Yazi(m.metin, 15.5.sp) }
                if (!m.hata) Yazi("⚑ Bu cevabı bildir", 12.5.sp, K6, r.soluk, Modifier.clickable { cevapBildir(m.metin) }.padding(6.dp, 4.dp))
            }
        }
        if (m.yapilan.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(start = 40.dp, bottom = 12.dp).alpha(if (m.geriAlindi) .55f else 1f).kart(r, 16.dp).padding(12.dp)) {
            m.yapilan.forEach { (s, y) -> Row(Modifier.padding(vertical = 4.dp)) { Yazi(s, 16.sp); Spacer(Modifier.width(8.dp)); Yazi(y, 14.5.sp, K7, ciz = m.geriAlindi) } }
            if (m.geriAlindi) Yazi("↩️ Geri alındı", 13.5.sp, K7, r.soluk, Modifier.padding(top = 6.dp))
            else if (m.fark != null) Box(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(r.zemin2).clickable { Verki.geriAl(m) }.padding(12.dp, 8.dp)) { Yazi("↩️ Geri al", 14.sp, K8) }
        }
    }
    if (Verki.bekliyor) Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(r.markaZ), contentAlignment = Alignment.Center) { Yazi("🦉", 17.sp) }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.clip(RoundedCornerShape(18.dp)).background(r.kart).padding(16.dp, 10.dp)) { Yazi("• • •", 16.sp, K8, r.soluk) }
    }
    if (Verki.mesajlar.isNotEmpty()) Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Yazi("Sohbeti temizle", 14.sp, K7, r.soluk, Modifier.clickable { Verki.temizle(); Uyg.goster("Sohbet temizlendi") }.padding(8.dp))
    }
}

/** Verki ekranının altındaki yazma çubuğu. */
@Composable
fun VerkiCubuk() {
    val r = rk
    Row(Modifier.fillMaxWidth().background(r.kart).padding(10.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(if (Verki.dinliyor) r.kirmizi else r.markaZ).clickable { Verki.sesle() }, contentAlignment = Alignment.Center) {
            Yazi(if (Verki.dinliyor) "⏹" else "🎤", 20.sp, renk = if (Verki.dinliyor) Color.White else r.marka)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).heightIn(max = 140.dp)) {
            Girdi(Verki.taslak, if (Verki.dinliyor) "Dinliyorum… konuş, bitince ⏹ bas" else if (Verki.duzeltiyor) "Düzeltiyorum…" else "Verki'ye yaz…", cokSatir = false) { if (!Verki.dinliyor) Verki.taslak = it }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(48.dp).alpha(if (Verki.bekliyor) .4f else 1f).clip(CircleShape).background(gecis(r.marka, r.marka2)).clickable(enabled = !Verki.bekliyor) { Verki.gonder(Verki.taslak) },
            contentAlignment = Alignment.Center) { Yazi("➤", 20.sp, K8, Color.White) }
    }
}

/** Uygunsuz ya da yanlış Verki cevabını geliştiriciye bildirme (Google Play'in yapay zekâ kuralı). */
fun cevapBildir(metin: String) {
    val govde = "Verki'nin bu cevabı uygunsuz ya da hatalı:\n\n\"${metin.take(800)}\"\n\n(İstersen neden olduğunu yaz)\n— iPlan ${BuildConfig.VERSION_NAME} · ${Uyg.bugun()}"
    val adres = BuildConfig.BILDIR_EPOSTA
    if (adres.isNotEmpty()) Ekran.disAc("mailto:$adres?subject=" + android.net.Uri.encode("iPlan · Verki cevabı bildirimi") + "&body=" + android.net.Uri.encode(govde))
    else Ekran.disAc("https://wa.me/?text=" + android.net.Uri.encode(govde))
}

/** Play sürümü: kullanıcının kendi Gemini anahtarını bağlama penceresi. */
fun anahtarFormu() = Uyg.ac {
    val r = rk
    var a by remember { mutableStateOf("") }
    var bekle by remember { mutableStateOf(false) }
    var hata by remember { mutableStateOf<String?>(null) }
    val bagli = GeminiAnahtar.var_()
    SheetBaslik(if (bagli) "Gemini anahtarın" else "Verki'yi aç", if (bagli) "Bağlı · …${GeminiAnahtar.son4()}. Yalnız bu telefonda, şifreli duruyor."
        else "Verki, Google'ın ücretsiz yapay zekâsı Gemini ile çalışır. Kendi ücretsiz anahtarını bir kez bağlaman yeter.")
    Rehber("1. Aşağıdaki düğmeyle Google AI Studio'yu aç, Google hesabınla gir.\n2. \"API anahtarı oluştur\" (Create API key) düğmesine bas.\n3. Çıkan anahtarı kopyala, aşağıya yapıştır.\n\nÜcretsizdir. \"Set up billing\" (ödeme) kısmına dokunma; böylece hiçbir zaman ücret çıkmaz.")
    Spacer(Modifier.height(12.dp))
    Dugme("🔗 Google AI Studio'yu aç", tur = Tur.SADE) { Ekran.disAc("https://aistudio.google.com/apikey") }
    Spacer(Modifier.height(14.dp))
    Girdi(a, "Anahtarı buraya yapıştır", hata = hata != null) { a = it.trim(); hata = null }
    hata?.let { Yazi(it, 13.5.sp, K6, r.kirmizi, Modifier.padding(top = 6.dp)) }
    Spacer(Modifier.height(12.dp))
    Dugme(if (bekle) "Deniyorum…" else "Kaydet", etkin = a.length >= 20 && !bekle) {
        bekle = true; val deneme = a
        Thread {
            val k = VerkiYerel.dene(deneme)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                bekle = false
                when (k) {
                    200 -> { GeminiAnahtar.kaydet(deneme); Uyg.kapat(); Uyg.yenile(); Uyg.goster("🦉 Verki hazır") }
                    VerkiYerel.ANAHTAR_GECERSIZ -> hata = "Bu anahtar çalışmadı. Tamamını kopyaladığından emin ol."
                    -1 -> hata = "İnternete bağlanamadım, tekrar dener misin?"
                    else -> hata = "Google şu an cevap vermedi, birazdan tekrar dene."
                }
            }
        }.start()
    }
    if (bagli) {
        Spacer(Modifier.height(10.dp))
        Dugme("Anahtarı kaldır", tur = Tur.SADE) { GeminiAnahtar.sil(); Uyg.kapat(); Uyg.yenile(); Uyg.goster("Anahtar kaldırıldı") }
    }
    Kucuk("Anahtarın yalnız bu telefonda şifreli durur, iPlan'ın ya da başka birinin sunucusuna gitmez. Sorduğun sorular senin anahtarınla doğrudan Google'a gider.", Modifier.padding(top = 12.dp))
}
