@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package net.iplan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// PLANIM
// =====================================================================
@Composable
fun PlanSayfa() {
    Uyg.surum
    val v = Uyg.v; val b = Uyg.bugun(); val r = rk
    val bugunNo = M.haftaGunu(b)
    UstBaslik(null, "Planım", geri = true)
    AraSeridi()
    if (v.planlar.isEmpty()) Bos("🧭", "İlk planını kur", "Spor, kitap, dil, ders… Hangi günler ve kaç dakika olacağını sen seç.") {
        Spacer(Modifier.height(16.dp)); Dugme("＋ Plan kur", tam = false) { planFormu(null) }
    }
    for (p in v.planlar) {
        val kota = M.haftaKota(v, p, b)
        val top = kota.sumOf { it.hedef }; val yap = kota.sumOf { it.yapilan }
        val aylik = p.gorevler.filter { it.aylikSinir != null }.map { g -> val s = M.aylikSayac(v, p, g, b); "${g.ad} bu ay ${s.kullanilan} / ${s.sinir}" }
        val il = M.planIlerleme(p, b)
        val pSeri = M.planSeri(v, p, b)
        val renk = hex(p.renk)
        Column(Modifier.fillMaxWidth().padding(top = 4.dp).alpha(if (p.aktif) 1f else .7f).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(if (p.aktif) listOf(renk, renk.acik(.45f)) else listOf(Color(0xFF8A8F9C), Color(0xFFB8BCC6)))).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(Color(0x38FFFFFF)), contentAlignment = Alignment.Center) { Yazi(p.simge, 30.sp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Yazi(p.ad, 21.sp, K8, Color.White)
                    Yazi(if (p.aktif) "Bu hafta ${yap.yazi()} / $top" else "Durduruldu", 14.sp, K6, Color.White.copy(alpha = .93f))
                    aylik.forEach { Yazi(it, 14.sp, K6, Color.White.copy(alpha = .93f)) }
                }
                if (p.aktif && pSeri > 0) Rozet("🔥 $pSeri")
            }
            if (il != null) {
                Spacer(Modifier.height(12.dp))
                Cubuk(il.gun.toFloat() / il.toplam, Modifier.fillMaxWidth(), Color.White, Color(0x40FFFFFF), 8.dp)
                Yazi(if (il.bitti) "🏁 Bitti · ${il.toplam} gün" else "${il.gun}. gün / ${il.toplam} · ${M.kisaTarih(p.bitis!!)} tarihinde biter", 13.5.sp, K7, Color.White.copy(alpha = .9f), Modifier.padding(top = 6.dp))
            }
        }
        BolumAd("HAFTALIK PROGRAM", Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().kart(r, 18.dp).padding(horizontal = 16.dp, vertical = 4.dp)) {
            for (i in 0 until 7) {
                val gs = p.gorevler.filter { i in it.gunler }
                val bu = i == bugunNo
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(r.cizgi))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Yazi(M.GUNLER[i], 15.sp, if (bu) K8 else K7, if (bu) r.marka else r.yazi)
                    Spacer(Modifier.width(12.dp))
                    Yazi(if (gs.isNotEmpty()) gs.joinToString(" · ") { g -> "${g.ad}${if (g.dk > 0) " · ${g.dk} dk" else ""}${if (g.saat != null) " · ⏰" + M.gorevSaatleri(g).joinToString(", ") else ""}${if (g.tekrarDk > 0) " 🔁" else ""}" } else "Dinlenme 😌",
                        15.sp, if (bu) K8 else K6, if (bu) r.marka else r.soluk, Modifier.weight(1f), ortala = false)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, r.marka.copy(alpha = .35f), RoundedCornerShape(16.dp))
            .clickable { planFormu(p) }.padding(14.dp), contentAlignment = Alignment.Center) { Yazi("✏️ Programı değiştir", 15.5.sp, K8, r.marka) }
    }
    if (v.planlar.isNotEmpty()) { Spacer(Modifier.height(12.dp)); Dugme("＋ Yeni plan ekle", tur = Tur.SADE) { planFormu(null) } }
    Spacer(Modifier.height(10.dp))
    Dugme(if (v.ara != null) "⏸️ Arayı düzenle" else "⏸️ Ara ver (hastalık, tatil)", tur = Tur.SADE) { araFormu() }
}

val RENKLER = listOf("#3b6cf6", "#7c5cff", "#e0559b", "#ef6b3a", "#e3a008", "#1c9a5e", "#0ea5a5", "#64748b")
val SIMGELER = listOf("🇬🇧", "📚", "🏃", "🏋️", "🧘", "📖", "🕌", "✍️", "🎸", "🧮", "💧", "🥗", "😴", "🧹", "💻", "⭐")
private val HER = listOf(0, 1, 2, 3, 4, 5, 6)
val SABLONLAR = listOf(
    Plan(ad = "Kitap okuma", simge = "📚", renk = "#e0559b", gorevler = mutableListOf(Gorev(ad = "Kitap oku", dk = 20, gunler = HER, saat = "21:30", aciklama = "Her gün en az 20 sayfa ya da 20 dakika."))),
    Plan(ad = "Spor", simge = "🏃", renk = "#ef6b3a", gorevler = mutableListOf(Gorev(ad = "Yürüyüş / koşu", dk = 30, gunler = listOf(0, 2, 4), saat = "18:30", aciklama = "Isınarak başla, yavaşlayarak bitir."))),
    Plan(ad = "Su içme", simge = "💧", renk = "#0ea5a5", gorevler = mutableListOf(Gorev(ad = "Sabah 2 bardak su", dk = 0, gunler = HER, saat = "08:00"), Gorev(ad = "Öğleden sonra 2 bardak su", dk = 0, gunler = HER, saat = "15:00"))),
    Plan(ad = "Ders çalışma", simge = "📖", renk = "#3b6cf6", gorevler = mutableListOf(Gorev(ad = "Ders çalış", dk = 45, gunler = listOf(0, 1, 2, 3, 4), saat = "19:00", aciklama = "25 dk çalış, 5 dk mola."))),
)
val GUN_HAZIR = listOf("Her gün" to HER, "Hafta içi" to listOf(0, 1, 2, 3, 4), "Hafta sonu" to listOf(5, 6))
val DK_HAZIR = listOf(10, 15, 20, 30, 45, 60)

private fun Plan.derin(): Plan = JSON.decodeFromString(Plan.serializer(), JSON.encodeToString(Plan.serializer(), this))

/** Plan kurma / düzenleme: numaralı sorular, hazır düğmeler, işe saat, plana bitiş tarihi. */
fun planFormu(p0: Plan?, ilk: Plan? = null): Unit = Uyg.ac {
    val c = LocalContext.current
    val b = Uyg.bugun()
    val p = p0?.let { M.plan(Uyg.v, it.id) }
    val yeni = p == null
    val taslak = remember { (ilk ?: p)?.derin() ?: Plan(ad = "", simge = "⭐", renk = RENKLER[1], gorevler = mutableListOf(Gorev(dk = 20))) }
    var ver by remember { mutableIntStateOf(0) }
    val yenile = { ver++ }
    var sureSecim by remember { mutableStateOf(if (taslak.bitis == null) "yok" else "tarih") }
    var adHata by remember { mutableStateOf(false) }
    val acikAyrinti = remember { mutableStateMapOf<Int, Boolean>() }
    ver.let { }
    val r = rk

    SheetBaslik(if (yeni) "Yeni plan" else "Planı düzenle")
    if (yeni && ilk == null) {
        AltSoru("Hazır planla başla")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SABLONLAR.chunked(2).forEach { sira ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sira.forEach { x ->
                        val rn = hex(x.renk)
                        Row(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(rn.copy(alpha = .14f)).border(1.5.dp, rn.copy(alpha = .35f), RoundedCornerShape(14.dp))
                            .clickable { planFormu(null, x) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Yazi(x.simge, 22.sp); Spacer(Modifier.width(8.dp)); Yazi(x.ad, 14.5.sp, K7)
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Soru(1, "Planın adı ne?") {
        Girdi(taslak.ad, "Örn. Sabah sporu", buyuk = true, hata = adHata) { taslak.ad = it.take(40); adHata = false; yenile() }
        AltSoru("Simge")
        SIMGELER.chunked(8).forEach { sira ->
            Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                sira.forEach { x ->
                    Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(if (taslak.simge == x) r.markaZ else r.zemin2)
                        .then(if (taslak.simge == x) Modifier.border(2.dp, r.marka, RoundedCornerShape(12.dp)) else Modifier)
                        .clickable { taslak.simge = x; yenile() }, contentAlignment = Alignment.Center) { Yazi(x, 20.sp) }
                }
            }
        }
        AltSoru("Renk")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RENKLER.forEach { x ->
                Box(Modifier.size(38.dp).clip(CircleShape).border(3.dp, if (taslak.renk == x) r.yazi else Color.Transparent, CircleShape).padding(5.dp).clip(CircleShape).background(hex(x))
                    .clickable { taslak.renk = x; yenile() })
            }
        }
    }
    Soru(2, "Neler yapacaksın?") {
        taslak.gorevler.forEachIndexed { i, g ->
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(r.zemin).border(1.5.dp, r.cizgi, RoundedCornerShape(16.dp)).padding(14.dp)) {
                Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(r.markaZ), contentAlignment = Alignment.Center) { Yazi("${i + 1}", 14.sp, K8, r.marka) }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f)) { Girdi(g.ad, "Ne yapacaksın? (örn. 30 dk koşu)") { g.ad = it.take(50); yenile() } }
                    if (taslak.gorevler.size > 1) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(r.kirmiziZ).clickable { taslak.gorevler.removeAt(i); yenile() }, contentAlignment = Alignment.Center) { Yazi("🗑️", 16.sp) }
                    }
                }
                AltSoru("Hangi günler?")
                Secimler { GUN_HAZIR.forEach { (y, gs) -> Secim(g.gunler.sorted() == gs, y) { g.gunler = gs; yenile() } } }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    M.KISA.forEachIndexed { j, k ->
                        val sec = j in g.gunler
                        Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(if (sec) r.markaZ else r.kart).border(1.5.dp, if (sec) r.marka else r.cizgi, RoundedCornerShape(12.dp))
                            .clickable { g.gunler = if (sec) g.gunler - j else (g.gunler + j).sorted(); yenile() }, contentAlignment = Alignment.Center) { Yazi(k, 13.sp, K7, if (sec) r.marka else r.yazi) }
                    }
                }
                AltSoru("Kaç dakika?")
                Secimler {
                    DK_HAZIR.forEach { d -> Secim(g.dk == d, "$d dk") { g.dk = d; yenile() } }
                    Box(Modifier.width(90.dp)) { Girdi(if (g.dk > 0 && g.dk !in DK_HAZIR) "${g.dk}" else "", "başka", sayi = true) { s -> g.dk = s.filter { it.isDigit() }.take(3).toIntOrNull() ?: 0; yenile() } }
                }
                AltSoru("Kaçta hatırlatayım?")
                Secimler {
                    Secim(g.saat == null, "Saat yok") { g.saat = null; g.ekSaatler = emptyList(); g.tekrarDk = 0; yenile() }
                    Secim(g.saat != null, "🕒 Saat yaz") { if (g.saat == null) g.saat = "08:00"; yenile() }
                }
                val gs = g.saat
                if (gs != null) {
                    Spacer(Modifier.height(8.dp))
                    SaatSec(gs) { g.saat = it; yenile() }
                    g.ekSaatler.forEachIndexed { j, es ->
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SaatSec(es) { yeniS -> g.ekSaatler = g.ekSaatler.toMutableList().also { it[j] = yeniS }; yenile() }
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(r.kirmiziZ).clickable { g.ekSaatler = g.ekSaatler.filterIndexed { k, _ -> k != j }; yenile() }, contentAlignment = Alignment.Center) { Yazi("🗑️", 16.sp) }
                        }
                    }
                    if (g.ekSaatler.size < 5) {
                        Spacer(Modifier.height(8.dp))
                        Dugme("＋ Bir saat daha", tur = Tur.IKINCIL, tam = false, kucuk = true) {
                            val (a, bb) = (g.ekSaatler.lastOrNull() ?: gs).split(":")
                            g.ekSaatler = g.ekSaatler + "%02d:%s".format(minOf(a.toInt() + 1, 23), bb); yenile()
                        }
                    }
                }
                Kucuk(if (gs != null) "O günlerde bu saatlerde bildirim gelir. Önceden haber istersen daha erken bir saat ekle." else "Saat yoksa ${Uyg.v.ayar.ogle}'deki günlük hatırlatmada gelir.")
                if (gs != null) {
                    AltSoru("Yapmazsam tekrar hatırlatsın mı?")
                    Secimler { listOf(0 to "Hayır", 30 to "30 dk sonra", 60 to "1 saat sonra", 120 to "2 saat sonra").forEach { (dk, y) -> Secim(g.tekrarDk == dk, y) { g.tekrarDk = dk; yenile() } } }
                    if (g.tekrarDk > 0) Kucuk("Son saatten sonra en çok 3 kez tekrar gelir. \"Yaptım\" deyince susar.")
                }
                val ayr = acikAyrinti[i] == true
                Yazi(if (ayr) "▾ Ayrıntılar" else "▸ Ayrıntılar", 14.sp, K7, r.soluk, Modifier.padding(top = 12.dp).clickable { acikAyrinti[i] = !ayr })
                if (ayr) {
                    Spacer(Modifier.height(10.dp))
                    Girdi(g.aciklama, "Nasıl yapacaksın? (isteğe bağlı)", cokSatir = true) { g.aciklama = it.take(300); yenile() }
                    AltSoru("Aylık sınır (örn. ayda 12 canlı ders)")
                    Girdi(g.aylikSinir?.toString() ?: "", "Yok", sayi = true) { s -> g.aylikSinir = s.filter { it.isDigit() }.take(2).toIntOrNull()?.takeIf { it > 0 }; yenile() }
                    AnahtarSatir("Kısaltılamaz", "\"Kısa yaptım (5 dk)\" seçeneği çıkmasın", g.kisalmaz) { g.kisalmaz = !g.kisalmaz; yenile() }
                }
            }
        }
        Dugme("＋ Bir iş daha ekle", tur = Tur.IKINCIL) { taslak.gorevler.add(Gorev(dk = 20)); yenile() }
    }
    Soru(3, "Ne kadar sürsün?") {
        val bas = p?.baslangic ?: b
        fun gunSay(n: Int) = M.gunEkle(bas, n - 1)
        Secimler {
            Secim(sureSecim == "yok", "Süresiz") { sureSecim = "yok"; taslak.bitis = null; yenile() }
            listOf(30, 60, 90).forEach { n -> Secim(sureSecim == "tarih" && taslak.bitis == gunSay(n), "$n gün") { sureSecim = "tarih"; taslak.bitis = gunSay(n); yenile() } }
            Secim(sureSecim == "tarih" && listOf(30, 60, 90).none { taslak.bitis == gunSay(it) }, "📅 Tarih seç") {
                sureSecim = "tarih"; if (taslak.bitis == null) taslak.bitis = gunSay(30); yenile()
                tarihSec(c, taslak.bitis!!, b) { taslak.bitis = it; yenile() }
            }
        }
        val bt = taslak.bitis
        Kucuk(if (bt != null) "${M.kisaTarih(bt)} günü biter (${M.gunFarki(bas, bt) + 1} gün). Planım'da ilerlemeni görürsün." else "Sen durdurana kadar devam eder.")
    }
    Dugme(if (yeni) "Planı kur" else "Kaydet") {
        taslak.ad = taslak.ad.trim()
        val eksik = taslak.gorevler.find { it.ad.isNotBlank() && it.gunler.isEmpty() }
        val gorevler = taslak.gorevler.filter { it.ad.isNotBlank() && it.gunler.isNotEmpty() }.map { it.copy(ad = it.ad.trim()) }
        when {
            taslak.ad.isEmpty() -> { adHata = true; Uyg.goster("Önce planına bir ad ver") }
            eksik != null -> Uyg.goster("\"${eksik.ad.trim()}\" için gün seç")
            gorevler.isEmpty() -> Uyg.goster("En az bir iş yaz ve gün seç")
            else -> {
                Uyg.kapat()
                val son = taslak.copy(gorevler = gorevler.toMutableList())
                var kurulan: Plan? = null
                Uyg.degistir(if (yeni) "${son.simge} ${son.ad} planı hazır!" else "Plan güncellendi") {
                    if (yeni) kurulan = M.planEkle(Uyg.v, son.copy(id = ""), b) else M.planGuncelle(Uyg.v, p!!.id, son, b)
                }
                val k = kurulan
                if (k != null && M.gunIsleri(Uyg.v, b).none { it.planId == k.id }) bugunSor(k)
            }
        }
    }
    if (!yeni) Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Dugme(if (p!!.aktif) "⏸️ Durdur" else "▶️ Başlat", Modifier.weight(1f), Tur.SADE) {
            Uyg.kapat(); val aktif = p.aktif
            Uyg.degistir(if (aktif) "Plan durduruldu" else "Plan yeniden başladı") { M.plan(Uyg.v, p.id)?.let { if (aktif) M.planDurdur(it, b) else M.planBaslat(it, b) } }
        }
        Dugme("Sil", Modifier.weight(1f), Tur.TEHLIKE) { planSil(p) }
    }
}

/** Yeni planın bugün işi yoksa: bugün de başlayalım mı? */
fun bugunSor(p: Plan) = Uyg.ac {
    val ilkGun = remember { (1..7).map { M.gunEkle(Uyg.bugun(), it) }.firstOrNull { d -> M.gunIsleri(Uyg.v, d).any { it.planId == p.id } } }
    SheetBaslik("${p.simge} Bugün de başlayalım mı?", "Bugün bu planın günü değil.${if (ilkGun != null) " İlk günü ${gunAdi(ilkGun)}." else ""} İstersen bugün de yaparsın, bugünün listesine eklerim.")
    Dugme("Evet, bugün başlayalım") { Uyg.kapat(); Uyg.degistir("Bugünün listesine eklendi ☀️") { M.bugunBaslat(Uyg.v, p.id, Uyg.bugun()) } }
    Spacer(Modifier.height(10.dp))
    Dugme(if (ilkGun != null) "Hayır, ${gunAdi(ilkGun)} başlasın" else "Hayır", tur = Tur.SADE) { Uyg.kapat() }
}

fun planSil(p: Plan) = Uyg.ac {
    SheetBaslik("${p.ad} silinsin mi?", "Planın ve geçmiş işaretlerin silinir. Hemen ardından \"Geri al\" ile geri getirebilirsin.")
    Dugme("Evet, sil", tur = Tur.TEHLIKE) {
        Uyg.kapat()
        Uyg.degistir("Plan silindi") { Uyg.v.planlar.removeAll { it.id == p.id }; Uyg.v.ornekler.entries.removeAll { it.value.planId == p.id } }
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

// =====================================================================
// AYARLAR
// =====================================================================
@Composable
fun AyarlarSayfa() {
    Uyg.surum
    val v = Uyg.v; val r = rk
    UstBaslik("Ayarlar", "iPlan ve sen", geri = true, cark = false)
    KartBaslik("Bildirimler")
    Kart { IzinPaneli() }
    KartBaslik("Hatırlatma saatleri")
    Kart(ic = PaddingValues(16.dp, 4.dp)) {
        AyarSatir("☀️", "Gün içi", "Günün işleri ve notları") { SaatSec(v.ayar.ogle, kucuk = true) { s -> if (s != v.ayar.ogle) Uyg.degistir("Saat kaydedildi", false) { Uyg.v.ayar.ogle = s } } }
        Cizgi()
        AyarSatir("🌙", "Akşam", "\"Yaptın mı?\" sorusu") { SaatSec(v.ayar.aksam, kucuk = true) { s -> if (s != v.ayar.aksam) Uyg.degistir("Saat kaydedildi", false) { Uyg.v.ayar.aksam = s } } }
        Cizgi()
        AnahtarSatir("📌 Sabah: dünden kalanlar", "Dün yapılmayan iş varsa sabah sorar: bugüne al, aktarma ya da gün seç", v.ayar.sabahAcik) { Uyg.degistir { Uyg.v.ayar.sabahAcik = !Uyg.v.ayar.sabahAcik } }
        if (v.ayar.sabahAcik) AyarSatir("⏰", "Sabah saati", "Kalan işleri sorduğu saat") { SaatSec(v.ayar.sabah, kucuk = true) { s -> if (s != v.ayar.sabah) Uyg.degistir("Saat kaydedildi", false) { Uyg.v.ayar.sabah = s } } }
        Cizgi()
        Column(Modifier.padding(vertical = 14.dp)) {
            Yazi("🏠 Eve geldim · kaç dakika sonra hatırlatayım?", 15.sp, K7, modifier = Modifier.padding(bottom = 10.dp))
            Secimler { listOf(15, 30, 45, 60).forEach { d -> Secim(v.ayar.eveDk == d, "$d dk") { Uyg.degistir { Uyg.v.ayar.eveDk = d } } } }
        }
        Cizgi()
        Column(Modifier.padding(vertical = 14.dp)) {
            Yazi("📦 Günlük iş sınırı · bir güne en fazla kaç iş", 15.sp, K7, modifier = Modifier.padding(bottom = 10.dp))
            Secimler { listOf(2, 3, 4, 5).forEach { d -> Secim(v.ayar.gunlukSinir == d, "$d iş") { Uyg.degistir { Uyg.v.ayar.gunlukSinir = d } } } }
        }
        Cizgi()
        AnahtarSatir("📊 Pazar akşamı haftalık özet", "Saat 20:00'de", v.ayar.ozet) { Uyg.degistir { Uyg.v.ayar.ozet = !Uyg.v.ayar.ozet } }
        Cizgi()
        AnahtarSatir("🌙 Pazar dinlenme günü", if (v.ayar.pazarDinlenme) "Pazar yapılmayan iş borç olmaz, serin bozulmaz" else "Kapalı: Pazar da sıradan bir gün gibi sayılır", v.ayar.pazarDinlenme) { Uyg.degistir(if (Uyg.v.ayar.pazarDinlenme) "Pazar artık sıradan bir gün" else "Pazar yine dinlenme günü") { Uyg.v.ayar.pazarDinlenme = !Uyg.v.ayar.pazarDinlenme } }
    }
    KartBaslik("Genel")
    Kart(ic = PaddingValues(16.dp, 10.dp)) {
        var ad by remember { mutableStateOf(v.ad) }
        Yazi("Adın", 14.sp, K7, r.soluk, Modifier.padding(bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Girdi(ad, "Adın") { ad = it.take(30) } }
            if (ad.trim() != v.ad) { Spacer(Modifier.width(8.dp)); Dugme("Kaydet", tam = false, kucuk = true) { Uyg.degistir("Kaydedildi", false) { Uyg.v.ad = ad.trim() } } }
        }
        Spacer(Modifier.height(6.dp))
        AyarSatir("⏸️", "Ara ver", if (v.ara != null) "Şu an ara veriyorsun" else "Hastalık, tatil", fn = { araFormu() }) { Yazi("›", 22.sp, renk = r.soluk) }
        Cizgi()
        AyarSatir("💾", "Yedek al", "Telefon değişirse verilerin kaybolmasın", fn = { yedekAl() }) { Yazi("›", 22.sp, renk = r.soluk) }
        Cizgi()
        AyarSatir("📥", "Yedeği geri yükle", "Eski iPlan'dan aldığın yedek dosyasını seç", fn = { Ekran.dosyaSec() }) { Yazi("›", 22.sp, renk = r.soluk) }
    }
    if (!Verki.sunucu) {
        KartBaslik("Verki")
        Kart(ic = PaddingValues(16.dp, 4.dp)) {
            AyarSatir("🔑", "Gemini anahtarı", if (GeminiAnahtar.var_()) "Bağlı · …${GeminiAnahtar.son4()}" else "Bağlı değil · Verki için gerekli", fn = { anahtarFormu() }) { Yazi("›", 22.sp, renk = r.soluk) }
        }
    }
    KartBaslik("Uygulama")
    Kart(ic = PaddingValues(16.dp, 10.dp)) {
        AyarSatir("📱", "iPlan K", "Sürüm ${BuildConfig.VERSION_NAME} · Kotlin${if (BuildConfig.OE) " · Open English" else ""}") {
            Box(Modifier.clip(RoundedCornerShape(99.dp)).background(r.yesilZ).padding(10.dp, 6.dp)) { Yazi("Yerli", 13.sp, K8, r.yesil) }
        }
        Cizgi()
        AyarSatir("💬", "Sorun bildir", "WhatsApp'ta hazır mesaj açılır, kime göndereceğini sen seçersin", fn = { sorunBildir() }) {}
        Kucuk(if (Verki.sunucu) "Verilerin bu telefonda durur. Yalnız Verki'ye sorduğunda, cevap için planlarının özeti yapay zekâ servisine gider." else "Verilerin bu telefonda durur. Yalnız Verki'ye sorduğunda, cevap için planlarının özeti senin anahtarınla Google Gemini'ye gider.", Modifier.padding(top = 8.dp, bottom = 6.dp))
    }
}

@Composable
fun Cizgi() = Box(Modifier.fillMaxWidth().height(1.dp).background(rk.cizgi))

@Composable
fun AyarSatir(simge: String, ad: String, alt: String, fn: (() -> Unit)? = null, sag: @Composable () -> Unit) {
    val r = rk
    Row(Modifier.fillMaxWidth().then(if (fn != null) Modifier.clickable(onClick = fn) else Modifier).padding(vertical = 14.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(r.zemin2), contentAlignment = Alignment.Center) { Yazi(simge, 20.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Yazi(ad, 15.sp, K7); Yazi(alt, 13.5.sp, renk = r.soluk) }
        Spacer(Modifier.width(8.dp)); sag()
    }
}

fun sorunBildir() {
    val metin = "iPlan sorunu: (buraya ne olduğunu yaz)\n\n— iPlan K ${BuildConfig.VERSION_NAME}${if (BuildConfig.OE) " · OE" else ""} · ${Uyg.bugun()}"
    Ekran.disAc("https://wa.me/?text=" + java.net.URLEncoder.encode(metin, "UTF-8").replace("+", "%20"))
}

fun yedekAl() {
    val fotolar = DefterDosya.yedekFotolari(Uyg.v)
    // Fotoğraf varsa veriler ve fotoğraflar tek .zip dosyasında; yoksa eskisi gibi .json
    if (fotolar.isEmpty()) Ekran.paylas("iplan-yedek-${Uyg.bugun()}.json", Uyg.v.yazi(true))
    else Ekran.yedekZip("iplan-yedek-${Uyg.bugun()}.zip", Uyg.v.yazi(true), fotolar)
    Uyg.degistir("Yedek hazır. Kendine WhatsApp'tan ya da Drive'a gönder.", false) { Uyg.v.sonYedek = Uyg.bugun() }
}

/** Seçilen yedek dosyası: önce sor, sonra yükle (geri alınabilir). */
fun yedekGeldi(s: String, fotoKlasor: java.io.File? = null) {
    val y = veriOku(s)
    if (y == null) { Uyg.goster("Bu dosya bir iPlan yedeği değil"); return }
    val dn = y.defterNotlar.count { it.silindi == null }
    val foto = fotoKlasor?.list()?.size ?: 0
    // Yedek dosyasındaki adlar denetlenir: güvensiz fotoğraf adı veriye girmez
    y.defterNotlar.forEach { n -> n.fotolar = n.fotolar.mapNotNull { Yedek.guvenliAd(it) }.toMutableList() }
    val simdikiFoto = Uyg.v.defterNotlar.sumOf { it.fotolar.size }
    Uyg.ac {
        SheetBaslik("Yedek yüklensin mi?", "${y.planlar.size} plan, ${y.notlar.size} hatırlatma" +
            (if (dn > 0) ", $dn defter notu" else "") + (if (foto > 0) " ve $foto fotoğraf" else "") + " var. Şu anki verilerin yerine geçer.")
        if (simdikiFoto > 0 && foto == 0) Rehber("⚠️ Bu yedekte fotoğraf yok. Şu anki defterindeki $simdikiFoto fotoğraf silinir. Önce yeni bir yedek almanı öneririm.")
        Dugme("Evet, yükle") {
            Uyg.kapat()
            fun yukle() = Uyg.degistir("Yedek yüklendi") {
                y.kurulum = true
                if (y.olusturma.isEmpty()) y.olusturma = Uyg.bugun()
                M.goceler(y, Uyg.bugun()); M.gunDonumu(y, Uyg.bugun())
                Uyg.v = y
            }
            if (fotoKlasor == null) { yukle(); return@Dugme }
            Uyg.goster("Fotoğraflar yükleniyor…")
            Thread {
                try {
                    fotoKlasor.listFiles()?.forEach { f -> Yedek.guvenliAd(f.name)?.let { f.copyTo(java.io.File(DefterDosya.klasor(), it), overwrite = true) } }
                    fotoKlasor.deleteRecursively()
                } catch (_: Exception) {}
                android.os.Handler(android.os.Looper.getMainLooper()).post { yukle() }
            }.start()
        }
        Spacer(Modifier.height(10.dp))
        Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
    }
}
