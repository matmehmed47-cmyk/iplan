@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package net.iplan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Bir günün listesindeki tek satır: plandan gelen iş ya da kendi eklediğin not. */
class Kalem(val tur: String, val o: Ornek?, val n: Not?, val d: String, val durum: String, val anahtar: String, val bitti: Boolean, val acik: Boolean, val saat: String?)

/** Bir günün bütün işleri tek listede: saatliler saat sırasıyla, açıklar önce, kaçırılanlar en altta. */
fun gunListesi(d: String): List<Kalem> {
    val v = Uyg.v; val b = Uyg.bugun()
    val durdu = M.araMi(v, d)
    val isler = if (durdu) emptyList() else M.gunIsleri(v, d).filter { it.durum != "birakildi" && it.durum != "ara" }
        .map { Kalem("is", it, null, d, it.durum, it.id, M.bittiMi(it), it.durum == "bekliyor", M.gorev(v, it.planId, it.gorevId)?.saat) }
    val notlar = if (durdu && v.ara?.notSus == true) emptyList() else M.gunNotlari(v, d).map {
        val dr = M.notDurum(v, it, d)
        Kalem("not", null, it, d, dr, "${it.id}|$d", dr == "yapildi", dr == "bekliyor", M.notGorunenSaat(it, d, b, M.simdiSaat()))
    }
    val saatli = (notlar + isler).filter { it.saat != null }.sortedBy { it.saat }
    val kacan = if (d < b && !durdu) M.kalanlar(v).filter { it.asil == d }.map { Kalem("is", it, null, d, "kacirildi", "k" + it.id, false, false, null) } else emptyList()
    return (saatli + isler.filter { it.saat == null } + notlar.filter { it.saat == null }).sortedByDescending { if (it.acik) 1 else 0 } + kacan
}

fun Kalem.ad(): String = if (tur == "is") M.isAdi(Uyg.v, o!!) else n!!.baslik

// ---------- kararlar ----------
fun karar(x: Kalem, durum: String) {
    if (durum == "yapildi") Uyg.sonBiten = x.anahtar
    val mesaj = when (durum) { "yapildi" -> kutlama(); "yapilmadi" -> "Tamam, \"yapılmadı\" diye not ettim"; else -> "Geri alındı" }
    Uyg.degistir(mesaj, durum != "bekliyor") {
        if (x.tur == "is") M.isaretle(Uyg.v, x.o!!.id, durum, Uyg.bugun())
        else {
            val k = "${x.n!!.id}|${x.d}"
            if (durum == "bekliyor") Uyg.v.notBitti.remove(k) else Uyg.v.notBitti[k] = if (durum == "yapildi") DOGRU else ATLA
        }
    }
}

fun tasiIste(o: Ornek, hedef: String) {
    val k = M.tasimaKontrol(Uyg.v, hedef, o.id)
    if (!k.dolu) { Uyg.degistir("${gunAdi(hedef)} gününe aktarıldı") { M.tasi(Uyg.v, o.id, hedef) }; return }
    Uyg.ac {
        SheetBaslik("${gunAdi(hedef)} biraz dolu", "O gün zaten ${k.yuk} işin var. Bir güne çok iş yığılınca gözüne dağ gibi görünür.${if (k.oneri != null) " ${gunAdi(k.oneri)} daha boş." else ""}")
        if (k.oneri != null) Dugme("${gunAdi(k.oneri)} gününe koy") { Uyg.kapat(); Uyg.degistir("${gunAdi(k.oneri)} gününe aktarıldı") { M.tasi(Uyg.v, o.id, k.oneri) } }
        Spacer(Modifier.height(10.dp))
        Dugme("Yine de oraya koy", tur = Tur.SADE) { Uyg.kapat(); Uyg.degistir("${gunAdi(hedef)} gününe aktarıldı") { M.tasi(Uyg.v, o.id, hedef) } }
    }
}

fun gunSec(o: Ornek) = Uyg.ac {
    SheetBaslik("Hangi güne?", "Sarı noktalar o günün dolu yerleri.")
    for (i in 0 until 14) {
        val d = M.gunEkle(Uyg.bugun(), i)
        if (d == o.tarih) continue
        val yuk = M.gunIsleri(Uyg.v, d).count { it.id != o.id }
        Secenek(M.KISA[M.haftaGunu(d)], gunAdi(d), if (M.araMi(Uyg.v, d)) "Ara verdiğin gün" else if (yuk > 0) "$yuk iş var" else "Boş", sag = { YukNokta(yuk) }) { Uyg.kapat(); tasiIste(o, d) }
    }
}

@Composable
fun YukNokta(yuk: Int) = Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    repeat(maxOf(2, yuk)) { j -> Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(if (j < yuk) rk.sari else rk.cizgi)) }
}

fun isMenu(o: Ornek) = Uyg.ac {
    val v = Uyg.v; val b = Uyg.bugun()
    val g = M.gorev(v, o.planId, o.gorevId)
    val bitti = M.bittiMi(o)
    SheetBaslik(M.isAdi(v, o), "${planSimge(o)} ${M.plan(v, o.planId)?.ad ?: ""}${if ((g?.dk ?: 0) > 0) " · ${g!!.dk} dakika" else ""}${if (o.tarih != null) " · " + gunAdi(o.tarih!!) else " · bekleyen iş"}")
    if (!g?.aciklama.isNullOrEmpty()) Rehber(g!!.aciklama)
    Spacer(Modifier.height(10.dp))
    if (!bitti) {
        Secenek("✅", "Yaptım") { Uyg.kapat(); Uyg.sonBiten = o.id; Uyg.degistir(kutlama()) { M.isaretle(v, o.id, "yapildi", b) } }
        if (g?.kisalmaz != true) Secenek("🌤️", "Kısa yaptım (5 dk)", "Yorgun günler için. Gün sayılır, serin bozulmaz.") { Uyg.kapat(); Uyg.degistir("Az da olsa yaptın, bu çok değerli 🌱") { M.isaretle(v, o.id, "kisa", b) } }
        val y = M.yarin(if (o.tarih != null && o.tarih!! > b) o.tarih!! else b, v)
        Secenek("➡️", "Yarına aktar", gunAdi(y)) { Uyg.kapat(); tasiIste(o, y) }
        Secenek("📅", "Gün seç", "Önümüzdeki iki hafta") { gunSec(o) }
        if (o.tarih == null) Secenek("🕊️", "Bırak", "Bu işi listeden çıkar") { Uyg.kapat(); Uyg.degistir("İş bırakıldı") { M.birak(v, o.id) } }
    } else Secenek("↩️", "İşareti kaldır", "Yanlışlıkla işaretlediysen") { Uyg.kapat(); Uyg.degistir("İşaret kaldırıldı") { M.isaretle(v, o.id, "bekliyor", b) } }
}

fun notIsaret(n: Not, d: String) {
    val k = "${n.id}|$d"
    val bitti = Uyg.v.notBitti[k] == DOGRU
    if (!bitti) Uyg.sonBiten = k
    Uyg.degistir(if (bitti) "İşaret kaldırıldı" else kutlama()) {
        if (bitti) Uyg.v.notBitti.remove(k) else Uyg.v.notBitti[k] = DOGRU
        n.defter?.let { D.tamamla(Uyg.v, it, !bitti, System.currentTimeMillis()) }
    }
}

fun notMenu(n: Not, d: String) = Uyg.ac {
    val v = Uyg.v
    val bitti = M.notDurum(v, n, d) == "yapildi"
    val tekrarli = n.tekrar != "yok"
    SheetBaslik(n.baslik, "${gunAdi(d)}${if (n.saat != null) " · 🔔 ${M.notSaatYazi(n)}" else " · saat yok"}${if (tekrarli) " · " + TEKRAR_AD[n.tekrar] else ""}")
    if (n.aciklama.isNotEmpty()) Rehber(n.aciklama)
    Spacer(Modifier.height(10.dp))
    val dn = n.defter?.let { D.not(v, it) }?.takeIf { it.silindi == null }
    if (dn != null) Secenek("📒", "Deftere git", "Notu aç") { Uyg.kapat(); Defter.notAc(dn.id) }
    if (bitti) Secenek("↩️", "İşareti kaldır", "Yanlışlıkla işaretlediysen") { Uyg.kapat(); notIsaret(n, d) }
    else Secenek("✅", "Yaptım") { Uyg.kapat(); notIsaret(n, d) }
    Secenek("✏️", "Düzenle", "Adını, gününü ya da saatini değiştir") { ekleFormu(n, d) }
    Secenek("📅", "Başka güne taşı") { notGunSec(n, d) }
    if (tekrarli) Secenek("🗑️", "Sadece bu günü sil", "Diğer günler kalır") { Uyg.kapat(); Uyg.degistir("Bu günkü silindi") { notBul(n)?.let { it.istisna = it.istisna + d } } }
    Secenek("🗑️", if (tekrarli) "Hepsini sil" else "Sil", renk = rk.kirmizi) { Uyg.kapat(); Uyg.degistir("Silindi") { v.notlar.removeAll { it.id == n.id } } }
}

/** Geri almadan sonra eski nesne yerine güncel veriden bul. */
fun notBul(n: Not): Not? = Uyg.v.notlar.find { it.id == n.id }

fun notTasi(n0: Not, d: String, hedef: String) {
    val n = notBul(n0) ?: return
    if (n.tekrar == "yok") { n.tarih = hedef; return }
    n.istisna = n.istisna + d
    Uyg.v.notlar.add(n.copy(id = M.kimlik("n"), tarih = hedef, tekrar = "yok", istisna = emptyList()))
}

fun notGunSec(n: Not, d: String) = Uyg.ac {
    SheetBaslik("Hangi güne?")
    Spacer(Modifier.height(10.dp))
    for (i in 0 until 21) {
        val g = M.gunEkle(Uyg.bugun(), i)
        if (g == d) continue
        val say = gunListesi(g).size
        Secenek(M.KISA[M.haftaGunu(g)], gunAdi(g), if (say > 0) "$say iş var" else "Boş") { Uyg.kapat(); Uyg.degistir("${gunAdi(g)} gününe taşındı") { notTasi(n, d, g) } }
    }
}

fun aktarSec(x: Kalem) = Uyg.ac {
    val b = Uyg.bugun()
    val y = if (x.tur == "is") M.yarin(b, Uyg.v) else M.gunEkle(b, 1)
    SheetBaslik("Ne zamana aktarayım?", x.ad())
    Secenek("➡️", gunAdi(y), "${M.kisaTarih(y)} ${M.GUNLER[M.haftaGunu(y)]}") {
        Uyg.kapat()
        if (x.tur == "is") tasiIste(x.o!!, y) else Uyg.degistir("${gunAdi(y)} gününe aktarıldı") { notTasi(x.n!!, x.d, y) }
    }
    Secenek("📅", "Gün seç", "Önümüzdeki günlerden birini seç") { if (x.tur == "is") gunSec(x.o!!) else notGunSec(x.n!!, x.d) }
}

fun eveGeldim() = Uyg.degistir("Hoş geldin 🏠 ${Uyg.v.ayar.eveDk} dakika sonra hatırlatacağım") { Uyg.v.eve = Eve(Uyg.bugun(), System.currentTimeMillis()) }

// ---------- iş kartı ----------
@Composable
fun Satir(x: Kalem) {
    val r = rk; val v = Uyg.v; val b = Uyg.bugun()
    val renk = if (x.tur == "is") planRenk(x.o!!) else Color(0xFFE39A0C)
    val gecmisIs = x.tur == "is" && x.d < b
    val kacti = x.durum == "kacirildi" || (x.durum == "bekliyor" && gecmisIs)
    val soluk = kacti || x.durum == "yapilmadi"
    val bilgi = if (x.tur == "is") {
        val g = M.gorev(v, x.o!!.planId, x.o.gorevId)
        "${planSimge(x.o)} ${M.plan(v, x.o.planId)?.ad ?: ""}${if ((g?.dk ?: 0) > 0) " · ${g!!.dk} dk" else ""}"
    } else (if (M.notSaatleri(x.n!!).size > 1) "🔔 ${M.notSaatYazi(x.n)}" else if (x.n.saat != null) "🔔 hatırlatma var" else "gün içinde")
    val menu = { if (x.tur == "is") isMenu(x.o!!) else notMenu(x.n!!, x.d) }
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).alpha(if (kacti) .6f else if (x.durum == "yapilmadi") .75f else 1f)
        .then(if (soluk) Modifier.clip(RoundedCornerShape(18.dp)).background(r.zemin2) else Modifier.kart(r, 18.dp))) {
        Box(Modifier.padding(top = 14.dp).width(4.dp).height(36.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(renk))
        Column(Modifier.padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().clickable { menu() }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Yazi(x.ad(), 16.5.sp, FontWeightK.K75, if (x.bitti) r.soluk else r.yazi, ciz = x.bitti)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Yazi(bilgi, 13.5.sp, renk = r.soluk)
                        if (x.tur == "is" && x.o!!.tarih != null && x.o.asil != x.o.tarih) Etiket("${M.kisaTarih(x.o.asil)}'den", r.markaZ, r.marka)
                        if (x.tur == "not" && x.n!!.tekrar != "yok") Etiket(TEKRAR_AD[x.n.tekrar] ?: "")
                    }
                }
                if (x.saat != null) Yazi(x.saat, 15.sp, K8, r.marka, Modifier.padding(horizontal = 6.dp))
                Yazi("⋮", 20.sp, K8, r.soluk, Modifier.padding(horizontal = 6.dp))
            }
            if (kacti) Yazi(if (x.durum == "kacirildi") "⏭ Kaçırıldı → Bekleyenlerde" else "⏭ Kaçırıldı", 14.sp, K8, r.soluk, Modifier.padding(top = 8.dp))
            else if (x.durum == "bekliyor" && x.d <= b) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UcDugme("✓ Yaptım", r.yesil, Color.White, Modifier.weight(1f)) { karar(x, "yapildi") }
                    UcDugme("→ Aktar", r.markaZ, r.marka, Modifier.weight(.86f)) { aktarSec(x) }
                    UcDugme("✕ Yapmadım", r.zemin2.let { if (soluk) r.kart else it }, r.soluk, Modifier.weight(1.14f)) { karar(x, "yapilmadi") }
                }
            } else if (x.durum != "bekliyor") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val (yz, rn) = when (x.durum) { "yapildi" -> "✓ Yapıldı" to r.yesil; "kisa" -> "🌤️ Kısa yapıldı" to r.sari; else -> "✕ Yapılmadı" to r.soluk }
                    Yazi(yz, 14.sp, K8, rn, Modifier.weight(1f))
                    Yazi("Geri al", 14.sp, K8, r.marka, Modifier.clip(RoundedCornerShape(10.dp)).clickable { karar(x, "bekliyor") }.padding(8.dp, 4.dp))
                }
            }
        }
    }
}

object FontWeightK { val K75 = androidx.compose.ui.text.font.FontWeight(750) }

@Composable
fun UcDugme(yazi: String, zemin: Color, renk: Color, modifier: Modifier, fn: () -> Unit) =
    Box(modifier.height(46.dp).clip(RoundedCornerShape(13.dp)).background(zemin).clickable(onClick = fn), contentAlignment = Alignment.Center) {
        Yazi(yazi, 14.sp, K8, renk, tekSatir = true)
    }

// ---------- üst başlık ve şeritler ----------
@Composable
fun UstBaslik(ust: String?, baslik: String, geri: Boolean = false, cark: Boolean = true) {
    val r = rk
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (geri) {
            Box(Modifier.size(44.dp).kart(r, 14.dp).clickable { Uyg.git("ana") }, contentAlignment = Alignment.Center) { Yazi("‹", 28.sp, K7) }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            if (ust != null) Yazi(ust.uppercase(java.util.Locale("tr")), 14.sp, K6, r.soluk)
            Yazi(baslik, 28.sp, K8, modifier = Modifier.padding(top = 4.dp), satirAra = 32.sp)
        }
        if (cark) Box(Modifier.size(44.dp).kart(r, 14.dp).clickable { Uyg.git("ayarlar") }, contentAlignment = Alignment.Center) {
            Yazi("⚙️", 20.sp)
            if (Izin.sorunVar()) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(9.dp).clip(RoundedCornerShape(5.dp)).background(r.kirmizi))
        }
    }
}

@Composable
fun Seritler() {
    val r = rk; val v = Uyg.v
    if (Izin.sorunVar()) Serit(r.sariZ, "🔕", Izin.sorunMetni(), "Düzelt") { Uyg.git("ayarlar") }
    else if (Uyg.kacanSayi > 0) Serit(r.sariZ, "⚠️", "Son 2 günde ${Uyg.kacanSayi} hatırlatma gelmedi. Telefon iPlan'ı kapatmış olabilir.", "Düzelt") { Uyg.kacanSayi = 0; Uyg.git("ayarlar") }
    val dn = v.aradanDondu
    if (dn != null) Serit(r.yesilZ, "🌱", "Tekrar hoş geldin! ${if (dn.neden == "hasta") "Geçmiş olsun. " else ""}Programa kaldığın yerden devam.", "Tamam") { Uyg.degistir { v.aradanDondu = null } }
    if (v.ara != null) AraSeridi()
}

@Composable
fun AraSeridi() {
    val a = Uyg.v.ara ?: return
    val ne = when (a.neden) { "hasta" -> "🤒 Hastalık arası"; "tatil" -> "🏖️ Tatil arası"; else -> "⏸️ Ara" }
    val ne2 = if (a.bit != null) "${M.kisaTarih(a.bit!!)} dahil" else "sen açana kadar"
    Serit(rk.markaZ, "", "$ne · $ne2", "Bitir") { Uyg.degistir("Programa döndün 🌱") { M.araBitir(Uyg.v, Uyg.bugun(), true) } }
}

fun araFormu() = Uyg.ac {
    var neden by remember { mutableStateOf("hasta") }
    var sure by remember { mutableIntStateOf(1) }
    var sus by remember { mutableStateOf(false) }
    SheetBaslik("Ara ver", "Plan hatırlatmaları durur, serin bozulmaz. Canlı ders gibi aylık hakların kaybolmaz, bekleyenlerde durur.")
    Etiketli("Neden?") { Secimler { listOf("hasta" to "🤒 Hastayım", "tatil" to "🏖️ Tatildeyim", "diger" to "⏸️ Başka").forEach { (k, y) -> Secim(neden == k, y) { neden = k } } } }
    Etiketli("Ne kadar?") { Secimler { listOf(1 to "1 gün", 3 to "3 gün", 7 to "1 hafta", 0 to "Ben açana kadar").forEach { (k, y) -> Secim(sure == k, y) { sure = k } } } }
    AnahtarSatir("Takvim notlarını da sustur", "Kapalıysa randevu hatırlatmaları gelmeye devam eder", sus) { sus = !sus }
    Spacer(Modifier.height(8.dp))
    Dugme("Ara ver") {
        Uyg.kapat()
        Uyg.degistir(if (neden == "hasta") "Geçmiş olsun, dinlen 🤍" else "Ara verildi") {
            val v = Uyg.v; val b = Uyg.bugun()
            if (v.ara != null) { M.araBitir(v, b, true); v.aradanDondu = null }
            v.ara = Ara(neden, b, if (sure > 0) M.gunEkle(b, sure - 1) else null, sus)
        }
    }
}

@Composable
fun Etiketli(ad: String, icerik: @Composable () -> Unit) = Column(Modifier.padding(bottom = 16.dp)) {
    Yazi(ad, 14.sp, K7, rk.soluk, Modifier.padding(bottom = 8.dp)); icerik()
}

@Composable
fun AnahtarSatir(baslik: String, alt: String?, acik: Boolean, fn: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Yazi(baslik, 15.sp, K7); if (alt != null) Yazi(alt, 13.5.sp, renk = rk.soluk) }
        Spacer(Modifier.width(12.dp)); Anahtar(acik, fn)
    }

/** Ana sayfadaki "Sıradaki iş": saati geçmiş ilk açık iş, sonra saati gelecek olan, sonra saatsiz. */
fun siradaki(liste: List<Kalem>): Kalem? {
    val acik = liste.filter { it.acik }
    val s = M.simdiSaat()
    return acik.find { it.saat != null && it.saat < s } ?: acik.find { it.saat != null && it.saat >= s } ?: acik.find { it.saat == null }
}

fun selam(): String {
    val s = java.time.LocalTime.now().hour
    val z = if (s < 5) "İyi geceler" else if (s < 12) "Günaydın" else if (s < 18) "İyi günler" else "İyi akşamlar"
    return if (Uyg.v.ad.isNotEmpty()) "$z, ${Uyg.v.ad}" else z
}
