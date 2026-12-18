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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// ANA SAYFA
// =====================================================================
@Composable
fun AnaSayfa() {
    Uyg.surum
    val v = Uyg.v; val d = Uyg.bugun(); val r = rk
    var yaklasanAcik by remember { mutableStateOf(false) }
    UstBaslik(M.guzelTarih(d), selam())
    Seritler()
    val liste = gunListesi(d)
    val biten = liste.count { it.bitti }
    val durdu = M.araMi(v, d)
    val sira = siradaki(liste)
    val kal = if (durdu) emptyList() else M.kalanlar(v)

    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).kart(r, 22.dp).padding(16.dp)) {
        when {
            durdu && sira == null -> BosMini(if (v.ara?.neden == "hasta") "🤒" else "🏖️", if (v.ara?.neden == "hasta") "Bugün dinlen, iyileşmene bak" else "Ara verdin, keyfini çıkar", "Plan hatırlatmaları duruyor, serin bozulmaz.")
            sira != null -> {
                val gecti = sira.saat != null && sira.saat < M.simdiSaat()
                val alt = (if (sira.tur == "is") "${planSimge(sira.o!!)} ${M.plan(v, sira.o.planId)?.ad ?: ""}${if (sira.saat != null) " · ⏰ " + sira.saat else ""}"
                else if (sira.saat != null) "🔔 ${sira.saat}" else "gün içinde") + if (gecti) " · saati geçti" else ""
                BolumAd("SIRADAKİ İŞ")
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { if (sira.tur == "is") isMenu(sira.o!!) else notMenu(sira.n!!, d) }) {
                        Yazi(sira.ad(), 19.sp, K8, satirAra = 24.sp); Yazi(alt, 14.sp, K6, r.soluk)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).background(r.yesil).clickable { karar(sira, "yapildi") }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Yazi("✓ Yaptım", 15.5.sp, K8, Color.White)
                    }
                }
            }
            kal.isNotEmpty() -> Box(Modifier.clickable { Uyg.git("bugun") }) { BosMini("📌", "Önceki günlerden ${kal.size} iş kaldı", "Bugün ekranında bekliyor. Dokun, bak →") }
            liste.isNotEmpty() -> BosMini("🎉", "Bugünkü her şey tamam!", "Gurur duy. Yarın görüşürüz.")
            else -> BosMini("🌙", "Bugün boş", "Bir şey eklemek için alttaki ＋ düğmesine bas.")
        }
    }

    val yak = M.yaklasanlar(v, d)
    if (yak.isNotEmpty()) {
        val gorunen = if (yaklasanAcik) yak else yak.take(4)
        Column(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(24.dp)).background(gecis(Color(0xFF0B8F86), Color(0xFF3CCFB0))).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Yazi("🔔", 26.sp); Spacer(Modifier.width(10.dp))
                Yazi("Yaklaşanlar", 19.sp, K8, Color.White, Modifier.weight(1f))
                Rozet(yak.size.toString())
            }
            for ((n, g) in gorunen) {
                val t = M.tarihOku(g); val f = M.gunFarki(d, g)
                val altY = "${if (f == 1) "Yarın" else if (f < 7) M.GUNLER[M.haftaGunu(g)] else "$f gün sonra"}${if (n.saat != null) " · ⏰ " + M.notSaatYazi(n) else ""}${if (n.tekrar != "yok") " · 🔁" else ""}"
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x29FFFFFF)).clickable { notMenu(n, g) }.padding(9.dp, 9.dp, 12.dp, 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.size(44.dp, 46.dp).clip(RoundedCornerShape(11.dp)).background(Color.White), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Yazi("${t.dayOfMonth}", 19.sp, K9, Color(0xFF0B8F86)); Yazi(M.AYLAR[t.monthValue - 1].take(3).uppercase(java.util.Locale("tr")), 10.5.sp, K8, Color(0xFF0B8F86))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Yazi(n.baslik, 16.sp, K8, Color.White, tekSatir = true); Yazi(altY, 13.sp, K6, Color.White.copy(alpha = .92f), tekSatir = true) }
                    Yazi("›", 24.sp, K7, Color.White.copy(alpha = .7f))
                }
            }
            if (yak.size > 4) Box(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x38FFFFFF)).clickable { yaklasanAcik = !yaklasanAcik }.padding(9.dp), contentAlignment = Alignment.Center) {
                Yazi(if (yaklasanAcik) "Daha az göster" else "Hepsini gör (+${yak.size - 4})", 14.sp, K8, Color.White)
            }
        }
    }

    // Verki çubuğu
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).kart(r, 18.dp).border(1.5.dp, r.markaZ, RoundedCornerShape(18.dp)).clickable { Uyg.git("verki") }.padding(14.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(gecis(r.marka, r.marka2)), contentAlignment = Alignment.Center) { Yazi("🦉", 20.sp) }
            Spacer(Modifier.width(10.dp)); Yazi("Verki'ye sor ya da söyle…", 15.sp, K6, r.soluk)
        }
        Box(Modifier.width(58.dp).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(gecis(r.marka, r.marka2)).clickable { Uyg.git("verki"); Verki.sesle() }, contentAlignment = Alignment.Center) { Yazi("🎤", 24.sp) }
    }

    OzetSeridi()

    val p = v.planlar.find { it.aktif }
    val aktifler = v.planlar.filter { it.aktif }
    val hp = M.haftaPuani(v, d)
    val eve = v.eve
    val eveAcik = eve != null && eve.tarih == d
    val eveSaat = if (eve != null) M.saatStr(eve.zaman + v.ayar.eveDk * 60_000L) else ""
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Karo(Modifier.weight(1f), Color(0xFF5A4BD8), Color(0xFF8B6CFF), "☀️", if (liste.isNotEmpty()) "$biten / ${liste.size}" else null, "Bugün",
                if (kal.isNotEmpty()) "Yapacaklarım · +${kal.size} kalan" else "Yapacaklarım") { Uyg.git("bugun") }
            Karo(Modifier.weight(1f), Color(0xFF2F62EA), Color(0xFF6FA0FF), p?.simge ?: "✍️", if (p != null) "🔥 ${M.seri(v, d)}" else null, "Planım",
                if (aktifler.size > 1) "${aktifler.size} plan: ${aktifler.joinToString(" ") { it.simge }}" else p?.ad ?: if (v.planlar.isNotEmpty()) "Plan durdu" else "Plan kur") { Uyg.git("plan") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Karo(Modifier.weight(1f), Color(0xFFEC7A17), Color(0xFFFFB15C), "📊", if (hp.gun > 0) "${hp.girdi} / ${hp.gun}" else null, "Haftam", "Neler yaptım") { Uyg.git("hafta") }
            Karo(Modifier.weight(1f), if (eveAcik) Color(0xFF1C9A5E) else Color(0xFFD9487A), if (eveAcik) Color(0xFF4FD08E) else Color(0xFFFF8FAE), "🏠", null,
                if (eveAcik) "Hoş geldin" else "Eve geldim", if (eveAcik) "${eveSaat}'de hatırlatırım" else "${v.ayar.eveDk} dk sonra ⏰") {
                if (eveAcik) Uyg.goster("${eveSaat}'de hatırlatacağım") else eveGeldim()
            }
        }
        DefterKarti()
    }
}

@Composable
fun BosMini(simge: String, baslik: String, alt: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Yazi(simge, 34.sp); Spacer(Modifier.width(14.dp))
    Column { Yazi(baslik, 17.sp, K8); Yazi(alt, 14.sp, renk = rk.soluk) }
}

@Composable
fun Rozet(yazi: String) = Box(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0x3DFFFFFF)).padding(horizontal = 9.dp, vertical = 4.dp)) { Yazi(yazi, 12.5.sp, K8, Color.White, tekSatir = true) }

@Composable
fun Karo(modifier: Modifier, a: Color, b: Color, simge: String, rozet: String?, ad: String, alt: String, fn: () -> Unit) {
    Box(modifier.height(138.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(a, b))).clickable(onClick = fn)) {
        Box(Modifier.align(Alignment.BottomEnd).offset(30.dp, 40.dp).size(120.dp).clip(CircleShape).background(Color(0x1FFFFFFF)))
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Yazi(simge, 30.sp); if (rozet != null) Rozet(rozet)
            }
            Column { Yazi(ad, 19.sp, K8, Color.White, tekSatir = true); Yazi(alt, 13.sp, K6, Color.White.copy(alpha = .92f), tekSatir = true) }
        }
    }
}

// =====================================================================
// BUGÜN
// =====================================================================
@Composable
fun BugunSayfa() {
    Uyg.surum
    val v = Uyg.v; val d = Uyg.bugun(); val r = rk
    val durdu = M.araMi(v, d)
    val liste = gunListesi(d)
    val biten = liste.count { it.bitti }
    UstBaslik(M.guzelTarih(d), "Bugün yapacaklarım", geri = true)
    AraSeridi()
    if (liste.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).kart(r, 18.dp).padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Cubuk(biten.toFloat() / liste.size, Modifier.weight(1f), yukseklik = 11.dp)
        Spacer(Modifier.width(12.dp)); Yazi("$biten / ${liste.size} yapıldı", 14.5.sp, K7)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0xFFFFF1E3)).padding(9.dp, 4.dp)) { Yazi("🔥 ${M.seri(v, d)}", 13.sp, K8, Color(0xFFC25B00)) }
    }
    val kal = if (durdu) emptyList() else M.kalanlar(v)
    if (kal.size > 1) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Yazi("📌 Önceki günlerden ${kal.size} iş kaldı", 14.5.sp, K7, r.soluk, Modifier.weight(1f))
        Dugme("Hepsini bugüne al", tam = false, kucuk = true) { Uyg.degistir("${kal.size} iş bugüne alındı") { for (o in kal) M.tasi(Uyg.v, o.id, d) } }
    }
    for (o in kal) Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).kart(r, 20.dp).padding(16.dp, 14.dp, 12.dp, 12.dp)) {
        Column(Modifier.fillMaxWidth().clickable { isMenu(o) }) {
            Yazi("${planSimge(o)} ${M.isAdi(v, o)}", 16.sp, K7)
            Yazi(if ((o.birikti ?: 1) > 1) "${o.birikti} gündür yapılmadı · en son ${gunAdi(o.asil)}" else "${gunAdi(o.asil)} kalmıştı · bugüne alayım mı?", 13.5.sp, renk = r.soluk)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            UcDugme("✓ Bugüne al", r.yesil, Color.White, Modifier.weight(1.1f)) { tasiIste(o, d) }
            UcDugme("✕ Aktarma", r.zemin2, r.soluk, Modifier.weight(1f)) { Uyg.degistir("Tamam, bu sefer aktarmadım") { M.birak(Uyg.v, o.id) } }
            UcDugme("📅 Gün seç", r.markaZ, r.marka, Modifier.weight(1f)) { gunSec(o) }
        }
    }
    if (durdu) Bos(if (v.ara?.neden == "hasta") "🤒" else "🏖️", if (v.ara?.neden == "hasta") "Bugün dinlen, iyileşmene bak" else "Ara verdin, keyfini çıkar", "Plan hatırlatmaları duruyor. Serin bozulmaz.")
    for (x in liste) key(x.anahtar) { Satir(x) }
    for (o in v.ornekler.values.filter { it.asil == d && it.tarih != null && it.tarih!! > d && it.durum == "bekliyor" }) {
        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).alpha(.6f).clip(RoundedCornerShape(18.dp)).background(r.zemin2).padding(18.dp, 12.dp)) {
            Yazi(M.isAdi(v, o), 16.5.sp, K7); Yazi("→ ${gunAdi(o.tarih!!)} günü aktarıldı", 13.5.sp, renk = r.soluk)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Yazi("➡️ Aktarıldı", 14.sp, K8, r.soluk, Modifier.weight(1f))
                Yazi("Geri al", 14.sp, K8, r.marka, Modifier.clickable { Uyg.degistir("Bugüne geri alındı") { M.tasi(Uyg.v, o.id, d) } }.padding(8.dp, 4.dp))
            }
        }
    }
    if (liste.isEmpty() && !durdu && kal.isEmpty()) Bos("🌙", "Bugün iş yok", "Eklemek için alttaki ＋ düğmesine bas.")
    if (liste.isNotEmpty()) Yazi("💡 Her işin altındaki düğmelerle karar ver. İşin adına dokunursan daha fazla seçenek açılır: kısa yaptım, düzenle, sil.", 13.5.sp, renk = r.soluk, modifier = Modifier.padding(6.dp))
}

// =====================================================================
// HAFTA
// =====================================================================
@Composable
fun HaftaSayfa() {
    Uyg.surum
    val v = Uyg.v; val b = Uyg.bugun(); val r = rk
    val kay = Uyg.haftaKay
    val bas = M.gunEkle(M.haftaBasi(b), kay * 7); val son = M.gunEkle(bas, 6)
    UstBaslik("Haftam", when (kay) { 0 -> "Bu hafta"; 1 -> "Gelecek hafta"; -1 -> "Geçen hafta"; else -> "${M.kisaTarih(bas)} haftası" }, geri = true)
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        OkDugme("‹") { Uyg.haftaKay-- }
        Yazi("${M.kisaTarih(bas)} – ${M.kisaTarih(son)}", 16.sp, K8)
        OkDugme("›") { Uyg.haftaKay++ }
    }
    if (kay == 0) {
        val yil = M.tarihOku(b).year
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OzetGiris(Modifier.weight(1f), Color(0xFF2F62EA), Color(0xFF8B6CFF), "📅", "Aylık rapor", "${M.AYLAR[M.tarihOku(b).monthValue - 1]} nasıl gidiyor?") { ayRaporu(b.take(7)) }
            OzetGiris(Modifier.weight(1f), Color(0xFFE3365F), Color(0xFFFF9A5C), "✨", "$yil özetim", "Hikâye gibi izle") { hikayeAc(M.yilOzeti(Uyg.v, yil, Uyg.bugun()), "yil") }
        }
        val p = M.haftaPuani(v, b)
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SayiKutu(Modifier.weight(1f), "🔥 ${M.seri(v, b)}", "günlük seri")
            SayiKutu(Modifier.weight(1f), "${p.girdi}/${p.gun}", "bu hafta çalıştığın gün")
        }
        for (pl in v.planlar.filter { it.aktif }) Kart {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Yazi("${pl.simge} ${pl.ad}", 15.sp, K8, modifier = Modifier.weight(1f)); Yazi("haftalık hedef", 13.sp, K6, r.soluk)
            }
            for (k in M.haftaKota(v, pl, b)) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Yazi(k.gorev.ad, 14.5.sp, K6, modifier = Modifier.weight(1f), tekSatir = true)
                Spacer(Modifier.width(10.dp))
                Cubuk((k.yapilan / maxOf(1, k.hedef)).toFloat(), Modifier.width(90.dp), hex(pl.renk), yukseklik = 8.dp)
                Spacer(Modifier.width(10.dp))
                Yazi("${k.yapilan.yazi()}/${k.hedef}", 13.5.sp, K8, r.soluk)
            }
            for (g in pl.gorevler.filter { it.aylikSinir != null }) {
                val s = M.aylikSayac(v, pl, g, b)
                Kucuk("🎟️ ${g.ad}: bu ay ${s.kullanilan}/${s.sinir} · ay bitimine ${s.kalanGun} gün", Modifier.padding(top = 8.dp))
            }
        }
    }
    KartBaslik("Günler", "Bir işe dokun: yaptım, aktar…")
    Kart(ic = PaddingValues(14.dp, 6.dp)) {
        for (i in 0 until 7) {
            val d = M.gunEkle(bas, i)
            val isler = M.gunIsleri(v, d).filter { it.durum != "birakildi" }
            val notSay = M.gunNotlari(v, d).size
            val bugunMu = d == b
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(r.cizgi))
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 2.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.width(46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Yazi(M.KISA[i], 13.sp, K7, if (bugunMu) r.marka else r.soluk)
                    Yazi("${M.tarihOku(d).dayOfMonth}", 20.sp, K8, if (bugunMu) r.marka else r.yazi)
                }
                Spacer(Modifier.width(12.dp))

                FlowRow(Modifier.weight(1f).heightIn(min = 36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val ara = M.araMi(v, d)
                    if (ara) Yazi(if (v.ara?.neden == "hasta") "🤒 ara" else "⏸️ ara", 14.sp, K6, r.soluk, Modifier.align(Alignment.CenterVertically))
                    for (o in isler) Cip(o, d < b && o.durum == "bekliyor")
                    if (isler.isEmpty() && !ara) Yazi(if (M.dinlenme(Uyg.v, d)) "🌙 dinlenme" else "—", 14.sp, K6, r.soluk, Modifier.align(Alignment.CenterVertically))
                    if (notSay > 0) Box(Modifier.align(Alignment.CenterVertically)) { Etiket("🗒️ $notSay") }
                }
            }
        }
    }
    val kal = M.kalanlar(v)
    if (kal.isNotEmpty() && kay == 0) {
        KartBaslik("Bekleyenler", "${kal.size} iş")
        Kart(ic = PaddingValues(14.dp, 6.dp)) {
            kal.forEachIndexed { i, o ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(r.cizgi))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Yazi(M.kisaTarih(o.asil), 13.sp, K6, r.soluk, Modifier.widthIn(min = 54.dp))
                    Spacer(Modifier.width(12.dp))
                    Yazi("${planSimge(o)} ${M.isAdi(v, o)}", 15.sp, K6, modifier = Modifier.weight(1f).clickable { isMenu(o) })
                    Dugme("Gün seç", tur = Tur.SADE, tam = false, kucuk = true) { gunSec(o) }
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Dugme(if (v.ara != null) "⏸️ Arayı düzenle" else "⏸️ Ara ver (hastalık, tatil)", tur = Tur.SADE) { araFormu() }
}

@Composable
fun Cip(o: Ornek, gecti: Boolean) {
    val r = rk
    val bitti = M.bittiMi(o)
    val zemin = when { bitti && o.durum == "kisa" -> r.sariZ; bitti -> r.yesilZ; gecti -> Color.Transparent; else -> r.zemin2 }
    Row(Modifier.alpha(if (o.durum == "ara") .5f else 1f).clip(RoundedCornerShape(12.dp)).background(zemin)
        .then(if (gecti) Modifier.border(1.5.dp, r.cizgi, RoundedCornerShape(12.dp)) else Modifier)
        .clickable { isMenu(o) }.padding(11.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (bitti) r.yesil else planRenk(o)))
        Spacer(Modifier.width(6.dp))
        Yazi((if (bitti) "✓ " else "") + M.isAdi(Uyg.v, o), 14.sp, K6, if (bitti && o.durum != "kisa") r.yesil else if (gecti) r.soluk else r.yazi)
    }
}

@Composable
fun OkDugme(yazi: String, etkin: Boolean = true, zemin: Color? = null, fn: () -> Unit) =
    Box(Modifier.size(42.dp).alpha(if (etkin) 1f else .35f).then(if (zemin != null) Modifier.clip(RoundedCornerShape(14.dp)).background(zemin) else Modifier.kart(rk, 14.dp))
        .clickable(enabled = etkin, onClick = fn), contentAlignment = Alignment.Center) { Yazi(yazi, 26.sp, K7) }

@Composable
fun SayiKutu(modifier: Modifier, b: String, alt: String) = Column(modifier.kart(rk, 20.dp).padding(14.dp)) {
    Yazi(b, 26.sp, K8); Yazi(alt, 13.sp, K6, rk.soluk)
}

@Composable
fun OzetGiris(modifier: Modifier, a: Color, b: Color, simge: String, ad: String, alt: String, fn: () -> Unit) =
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(a, b))).clickable(onClick = fn).padding(14.dp)) {
        Yazi(simge, 24.sp); Yazi(ad, 16.sp, K8, Color.White); Yazi(alt, 12.5.sp, K6, Color.White.copy(alpha = .9f))
    }

/** Ana sayfadaki duyuru: ayın ilk haftası geçen ayın raporu, 15 Aralık–15 Ocak yıl özeti. */
@Composable
fun OzetSeridi() {
    val v = Uyg.v; val b = Uyg.bugun(); val t = M.tarihOku(b); val gun = t.dayOfMonth; val ay = t.monthValue - 1
    @Composable
    fun serit(k: String, a: Color, c: Color, simge: String, bas: String, alt: String, fn: () -> Unit) {
        if (v.ozetGizli == k) return
        Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(a, c))).clickable(onClick = fn).padding(14.dp, 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Yazi(simge, 26.sp); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { Yazi(bas, 16.sp, K8, Color.White); Yazi(alt, 13.sp, K6, Color.White.copy(alpha = .92f)) }
            Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable { Uyg.degistir { Uyg.v.ozetGizli = k } }, contentAlignment = Alignment.Center) { Yazi("✕", 14.sp, K8, Color.White) }
        }
    }
    if ((ay == 11 && gun >= 15) || (ay == 0 && gun <= 15)) {
        val yil = if (ay == 0) t.year - 1 else t.year
        val r = M.yilOzeti(v, yil, b)
        if (r.toplam > 0) { serit("yil-$yil", Color(0xFF5A4BD8), Color(0xFFC04BD8), "✨", "$yil özetin hazır", "Yılını hikâye gibi izle →") { hikayeAc(M.yilOzeti(Uyg.v, yil, Uyg.bugun()), "yil") }; return }
    }
    if (gun <= 7) {
        val onceki = M.ayEkle(b.take(7), -1)
        if (v.olusturma.isNotEmpty() && v.olusturma.take(7) > onceki) return
        val r = M.ayOzeti(v, onceki, b)
        if (r.toplam > 0) serit("ay-$onceki", Color(0xFF2F62EA), Color(0xFF8B6CFF), "📅", "${r.ayAd} raporun hazır", "${r.toplam} iş · ${sureYaz(r.dakika)} · dokun, bak →") { ayRaporu(onceki) }
    }
}

// =====================================================================
// TAKVİM
// =====================================================================
@Composable
fun TakvimSayfa() {
    Uyg.surum
    val v = Uyg.v; val b = Uyg.bugun(); val r = rk
    val ilk = M.tarihOku(b).withDayOfMonth(1).plusMonths(Uyg.ayKay.toLong())
    val ayBas = ilk.toString()
    val sec = Uyg.secGun ?: b
    fun ayGit(adim: Int) { Uyg.ayKay += adim; Uyg.secGun = if (Uyg.ayKay == 0) b else M.tarihOku(b).withDayOfMonth(1).plusMonths(Uyg.ayKay.toLong()).toString() }
    UstBaslik("Takvim", "${M.AYLAR[ilk.monthValue - 1]} ${ilk.year}")
    Kart {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            OkDugme("‹", zemin = r.zemin2) { ayGit(-1) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Yazi(M.AYLAR[ilk.monthValue - 1], 18.sp, K8)
                if (Uyg.ayKay != 0 || sec != b) Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(99.dp)).background(r.markaZ).clickable { Uyg.ayKay = 0; Uyg.secGun = b }.padding(10.dp, 3.dp)) { Yazi("Bugün", 12.sp, K7, r.marka) }
            }
            OkDugme("›", zemin = r.zemin2) { ayGit(1) }
        }
        Row(Modifier.fillMaxWidth()) { M.KISA.forEach { Yazi(it, 12.sp, K7, r.soluk, Modifier.weight(1f).padding(vertical = 4.dp), ortala = true) } }
        val basGun = M.haftaBasi(ayBas)
        for (hafta in 0 until 6) {
            val ilkGun = M.gunEkle(basGun, hafta * 7)
            if (hafta >= 5 && ilkGun.take(7) != ayBas.take(7)) break
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (g in 0 until 7) {
                    val d = M.gunEkle(ilkGun, g)
                    val gl = gunListesi(d)
                    val renkler = gl.filter { it.tur == "is" }.map { planRenk(it.o!!) }.distinct().take(3) + if (gl.any { it.tur == "not" }) listOf(Color(0xFFE39A0C)) else emptyList()
                    val eksik = d < b && gl.any { it.durum == "kacirildi" || (it.durum == "bekliyor" && it.tur == "is") }
                    val secili = d == sec; val bugunMu = d == b
                    Box(Modifier.weight(1f).aspectRatio(1f).alpha(if (d.take(7) != ayBas.take(7)) .3f else 1f).clip(RoundedCornerShape(14.dp))
                        .background(if (secili) r.marka else if (bugunMu) r.markaZ else Color.Transparent).clickable { Uyg.secGun = d }) {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Yazi("${M.tarihOku(d).dayOfMonth}", 15.sp, K7, if (secili) Color.White else if (bugunMu) r.marka else r.yazi)
                            Row(Modifier.height(6.dp).padding(top = 1.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                renkler.forEach { c -> Box(Modifier.size(5.dp).clip(CircleShape).background(if (secili) Color.White else c)) }
                            }
                        }
                        if (eksik) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(6.dp).border(1.5.dp, r.kirmizi, CircleShape))
                    }
                }
            }
        }
    }
    val liste = gunListesi(sec)
    val f = M.gunFarki(b, sec)
    KartBaslik("${gunAdi(sec)}${if (f > 1 || f < -1) "" else " · " + M.kisaTarih(sec)}", if (liste.isNotEmpty()) "${liste.size} iş" else null)
    for (x in liste) key(x.anahtar) { Satir(x) }
    if (liste.isEmpty()) Bos("📭", "Bu gün boş", "Bu güne eklemek için ＋ düğmesine bas.") {
        Spacer(Modifier.height(12.dp)); Dugme("＋ Bu güne ekle", tur = Tur.IKINCIL, tam = false) { ekleFormu(null, sec) }
    }
}

// =====================================================================
// ＋ EKLE (kendi işin, randevu, not)
// =====================================================================
fun ekleFormu(n0: Not?, tarih: String?) = Uyg.ac {
    val c = LocalContext.current
    val v = Uyg.v; val b = Uyg.bugun()
    val n = n0?.let { notBul(it) }
    val yeni = n == null
    val ilkTarih = remember { if (n != null) (if (n.tekrar == "yok") n.tarih else tarih ?: n.tarih) else if (tarih != null && tarih >= b) tarih else b }
    var baslik by remember { mutableStateOf(n?.baslik ?: "") }
    var hata by remember { mutableStateOf(false) }
    var gunSecim by remember { mutableStateOf(if (ilkTarih == b) "bugun" else if (ilkTarih == M.gunEkle(b, 1)) "yarin" else "sec") }
    var secTarih by remember { mutableStateOf(ilkTarih) }
    var saatVar by remember { mutableStateOf(n?.saat != null || yeni) }
    var saat by remember {
        mutableStateOf(n?.saat ?: run {
            val t = java.time.LocalDateTime.now().plusHours(1).withMinute(0)
            if (t.toLocalDate() == java.time.LocalDate.now()) "%02d:00".format(t.hour) else "09:00"
        })
    }
    var ekler by remember { mutableStateOf(if (n != null) M.notSaatleri(n).drop(1) else emptyList()) }
    var tekrar by remember { mutableStateOf(n?.tekrar ?: "yok") }
    var onceden by remember { mutableStateOf(M.oncedenTemiz(n?.onceden)) }
    var gecti by remember { mutableStateOf(false) }

    fun kaydetNot(kapsam: String) {
        val ad = baslik.trim()
        if (ad.isEmpty()) { hata = true; Uyg.goster("Önce ne yapacağını yaz"); return }
        val t = when (gunSecim) { "bugun" -> b; "yarin" -> M.gunEkle(b, 1); else -> secTarih }
        val (s, ek) = if (saatVar) M.notSaatDuzen(listOf(saat) + ekler) else null to emptyList()
        val hepsi = listOfNotNull(s) + ek
        var tt = t
        if (n != null && kapsam == "hepsi" && n.tekrar != "yok" && t == ilkTarih) tt = n.tarih
        // Birden çok saatte, en az biri gelecekteyse kurulur (geçenler o gün atlanır)
        if (tekrar == "yok" && s != null && M.saatMs(t, hepsi.last()) <= System.currentTimeMillis()) { gecti = true; return }
        val on = if (s != null && onceden.isNotEmpty()) onceden else null
        Uyg.kapat()
        val mesaj = if (yeni) "Eklendi ✓ ${gunAdi(t)}${if (hepsi.size > 1) hepsi.count { tekrar != "yok" || M.saatMs(t, it) > System.currentTimeMillis() }.let { k -> " $k saatte hatırlatacağım ⏰" } else if (s != null) " ${s}'de hatırlatacağım ⏰" else if (t == b && M.saatMs(b, v.ayar.ogle) <= System.currentTimeMillis()) " · bugünün hatırlatması geçti, listede duruyor" else ""}" else "Güncellendi"
        Uyg.degistir(mesaj) {
            val vv = Uyg.v
            if (n == null) vv.notlar.add(Not(M.kimlik("n"), ad, tt, s, tekrar, emptyList(), "", true, on, ekSaatler = ek))
            else {
                val k = vv.notlar.find { it.id == n.id } ?: return@degistir
                if (kapsam == "bu") {
                    k.istisna = k.istisna + (tarih ?: k.tarih)
                    vv.notlar.add(Not(M.kimlik("n"), ad, tt, s, "yok", emptyList(), k.aciklama, true, on, ekSaatler = ek))
                } else { k.baslik = ad; k.tarih = tt; k.saat = s; k.ekSaatler = ek; k.tekrar = tekrar; k.onceden = on }
            }
        }
        Uyg.secGun = tt
        val a = M.tarihOku(b); val x = M.tarihOku(tt)
        Uyg.ayKay = (x.year - a.year) * 12 + x.monthValue - a.monthValue
    }

    SheetBaslik(if (yeni) "Yeni ekle" else "Düzenle")
    Spacer(Modifier.height(14.dp))
    Soru(1, "Ne yapacaksın?") { Girdi(baslik, "Örn: Dişçiye git", buyuk = true, hata = hata) { baslik = it.take(80); hata = false } }
    Soru(2, "Hangi gün?") {
        Secimler {
            Secim(gunSecim == "bugun", "Bugün") { gunSecim = "bugun"; gecti = false }
            Secim(gunSecim == "yarin", "Yarın") { gunSecim = "yarin"; gecti = false }
            Secim(gunSecim == "sec", if (gunSecim == "sec") "📅 ${M.kisaTarih(secTarih)}" else "📅 Gün seç") {
                gunSecim = "sec"; tarihSec(c, secTarih, b) { secTarih = it; gecti = false }
            }
        }
    }
    Soru(3, "Kaçta hatırlatayım?") {
        Secimler { Secim(saatVar, "🕒 Saat yaz") { saatVar = true }; Secim(!saatVar, "Saat yok") { saatVar = false; ekler = emptyList(); gecti = false } }
        if (saatVar) {
            Spacer(Modifier.height(8.dp)); SaatSec(saat) { saat = it; gecti = false }
            ekler.forEachIndexed { j, es ->
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SaatSec(es) { yeniS -> ekler = ekler.toMutableList().also { it[j] = yeniS }; gecti = false }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(rk.kirmiziZ).clickable { ekler = ekler.filterIndexed { k, _ -> k != j }; gecti = false }
                        .semantics { contentDescription = "Saati sil ${j + 2}" }, contentAlignment = Alignment.Center) { Yazi("🗑️", 16.sp) }
                }
            }
            if (ekler.size < M.NOT_SAAT_SINIR - 1) {
                Spacer(Modifier.height(8.dp))
                Dugme("＋ Bir saat daha", tur = Tur.IKINCIL, tam = false, kucuk = true) { ekler = ekler + M.sonrakiSaat(listOf(saat) + ekler); gecti = false }
            }
            Spacer(Modifier.height(10.dp))
            Secimler { (listOf(15, 60, 1440) + onceden).distinct().sorted().forEach { m -> Secim(m in onceden, "🔔 ${M.oncedenYazi(m)} önce") { onceden = if (m in onceden) onceden - m else M.oncedenTemiz(onceden + m) } } }
        }
        if (gecti) {
            Yazi("Bu saat geçti, bildirim gelemez. Saati değiştir ya da yarına al.", 13.5.sp, K7, rk.kirmizi, Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(6.dp)); Secim(true, "Yarına al") { gunSecim = "yarin"; gecti = false }
        } else Kucuk(if (saatVar && ekler.isNotEmpty()) "Bu saatlerin her birinde bildirim gelir${if (onceden.isNotEmpty()) " (önceden haberler de)" else ""}. \"Yaptım\" dersen o gün kalanı gelmez."
            else if (saatVar) (if (onceden.isNotEmpty()) "Bu saatte ve ${onceden.joinToString(", ") { M.oncedenYazi(it) + " önce" }} bildirim gelir." else "Tam bu saatte bildirim gelir. Önceden de haber istersen yukarıdan seç.")
            else "Saat yoksa ${v.ayar.ogle}'deki günlük hatırlatmada gelir.", Modifier.padding(top = 2.dp))
    }
    Soru(4, "Tekrar etsin mi?") { Secimler { listOf("yok" to "Hayır", "gun" to "Her gün", "hafta" to "Her hafta", "ay" to "Her ay").forEach { (k, y) -> Secim(tekrar == k, y) { tekrar = k } } } }
    if (!yeni && n!!.tekrar != "yok") Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Dugme("Sadece bu gün", Modifier.weight(1f), Tur.SADE) { kaydetNot("bu") }
        Dugme("Hepsini değiştir", Modifier.weight(1f)) { kaydetNot("hepsi") }
    } else Dugme(if (yeni) "Kaydet" else "Güncelle") { kaydetNot("hepsi") }
}
