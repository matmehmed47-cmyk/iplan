package net.iplan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Verilerden bir "iPlan karakteri" çıkar. */
fun karakter(r: M.Ozet): Triple<String, String, String> {
    val oran = if (r.gunSayisi > 0) r.aktifGun.toDouble() / r.gunSayisi else 0.0
    return when {
        r.enUzunSeri >= 14 -> Triple("🏔️", "Zirve Tırmanıcısı", "${r.enUzunSeri} gün üst üste bırakmadın. Vazgeçmek senin sözlüğünde yok.")
        oran >= 0.8 -> Triple("☀️", "Her Gün Sahnede", "Günlerinin neredeyse hepsinde bir şey yaptın. İstikrar senin süper gücün.")
        r.planIs > 0 && r.kisa.toDouble() / r.planIs >= 0.15 -> Triple("🌱", "Az Ama Hiç Bırakmayan", "Yorgun günlerde bile “kısa da olsa yaparım” dedin. Asıl başarı bu.")
        r.enIyiGun == 5 -> Triple("🌙", "Hafta Sonu Savaşçısı", "Herkes dinlenirken sen çalıştın. Cumartesiler senin.")
        r.enIyiGun == 0 -> Triple("🚀", "Pazartesi Roketi", "Haftaya hep güçlü başladın. Pazartesi sendromu sana uğramıyor.")
        r.notIs > r.planIs -> Triple("🗒️", "Liste Ustası", "Kendi eklediğin işleri bir bir kapattın. Aklındakini unutmuyorsun.")
        else -> Triple("🧭", "Kendi Yolunun Kaşifi", "Kendi ritmini buldun. Yavaş ya da hızlı, hep ileri.")
    }
}

/** Aylık rapor: alttan açılan kart. Oklarla aylar arasında gezilir. */
fun ayRaporu(ay0: String) = Uyg.ac {
    var a by remember { mutableStateOf(ay0) }
    val b = Uyg.bugun(); val v = Uyg.v; val rr = rk
    val enEski = (v.olusturma.ifEmpty { b }).take(7); val buAy = b.take(7)
    val r = M.ayOzeti(v, a, b)
    val fark = r.gecen?.let { r.toplam - it.toplam }
    val kalan = M.gunFarki(b, M.ayAraligi(a).second)
    // üst: renkli başlık
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFF5A4BD8), Color(0xFFC04BD8)))).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OkBeyaz("‹", a > enEski) { a = M.ayEkle(a, -1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Yazi("AYLIK RAPOR", 11.5.sp, K8, Color.White.copy(alpha = .8f)); Yazi("${r.ayAd} ${r.yil}", 19.sp, K8, Color.White)
            }
            OkBeyaz("›", a < buAy) { a = M.ayEkle(a, 1) }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
            Yazi(fmt(r.toplam), 52.sp, K9, Color.White); Spacer(Modifier.width(8.dp)); Yazi("iş bitirdin", 17.sp, K7, Color.White, Modifier.padding(bottom = 10.dp))
        }
        val cip = if (!r.bitti) "⏳ Ay sürüyor · $kalan gün var" else if (fark == null) "✨ İlk ayın" else if (fark > 0) "↑ ${r.gecen!!.ayAd}'a göre $fark fazla" else if (fark < 0) "↓ ${r.gecen!!.ayAd}'a göre ${-fark} az" else "= ${r.gecen!!.ayAd} ile aynı"
        Box(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0x33FFFFFF)).padding(12.dp, 5.dp)) { Yazi(cip, 13.sp, K8, Color.White) }
    }
    if (r.toplam == 0) { Bos("🌙", "Bu ay henüz iş yok", if (a == buAy) "Bir şey bitirdiğinde burada görünecek." else "Bu ayda kayıt bulunamadı."); return@ac }
    val canliG = M.plan(v, "oe")?.gorevler?.find { it.aylikSinir != null }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RKutu(Modifier.weight(1f), "⏱️", sureYaz(r.dakika), "odak süresi")
        RKutu(Modifier.weight(1f), "📅", "${r.aktifGun}/${r.gunSayisi}", "aktif gün")
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RKutu(Modifier.weight(1f), "🔥", "${r.enUzunSeri} gün", "en uzun seri")
        if (canliG != null) RKutu(Modifier.weight(1f), "🎟️", "${r.canli}/${canliG.aylikSinir}", "canlı ders") else RKutu(Modifier.weight(1f), "🗒️", "${r.notIs}", "kendi işin")
    }
    RBaslik("Ayın haritası", "koyu = dolu gün")
    val (ab, aSon) = M.ayAraligi(a)
    val max = maxOf(1, r.gunler.values.maxOfOrNull { it.top } ?: 0)
    Row(Modifier.fillMaxWidth()) { M.KISA.forEach { Yazi(it.take(1), 11.sp, K8, rr.soluk, Modifier.weight(1f), ortala = true) } }
    val hucreler = List(M.haftaGunu(ab)) { null as String? } + generateSequence(ab) { if (it < aSon) M.gunEkle(it, 1) else null }.toList()
    hucreler.chunked(7).forEach { sira ->
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in 0 until 7) {
                val d = sira.getOrNull(k)
                if (d == null) { Spacer(Modifier.weight(1f)); continue }
                val n = r.gunler[d]?.top ?: 0
                val s = if (n > 0) ceil(n.toDouble() / max * 4).toInt() else 0
                val dis = d > b || d < r.bas
                val renk = if (s == 0) rr.zemin2 else rr.marka.copy(alpha = listOf(0f, .3f, .5f, .75f, 1f)[s])
                Box(Modifier.weight(1f).aspectRatio(1f).alpha(if (dis) .35f else 1f).clip(RoundedCornerShape(8.dp)).background(renk)
                    .then(if (d == b) Modifier.background(Color.Transparent) else Modifier), contentAlignment = Alignment.Center) {
                    Yazi("${M.tarihOku(d).dayOfMonth}", 11.5.sp, K7, if (s >= 3) Color.White else rr.yazi)
                }
            }
        }
    }
    if (r.planlar.isNotEmpty()) {
        RBaslik("Planlara göre")
        val enPlan = maxOf(1, r.planlar.maxOf { it.iss })
        r.planlar.forEach { p ->
            Column(Modifier.padding(bottom = 10.dp)) {
                Row { Yazi("${p.simge} ${p.ad}", 15.sp, K7, modifier = Modifier.weight(1f)); Yazi("${p.iss} iş${if (p.dk > 0) " · " + sureYaz(p.dk) else ""}", 13.sp, K6, rr.soluk) }
                Spacer(Modifier.height(6.dp)); Cubuk(p.iss.toFloat() / enPlan, Modifier.fillMaxWidth(), hex(p.renk), yukseklik = 9.dp)
            }
        }
    }
    RBaslik("Öne çıkanlar")
    val (ks, ka, _) = karakter(r)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(rr.zemin2).padding(horizontal = 14.dp, vertical = 4.dp)) {
        r.enIyiGun?.let { RSatir("📆", "En verimli günün", M.GUNLER[it]) }
        r.enCokIs?.let { RSatir("🎵", "Ayın marşı", "${it.first} · ${it.second}×") }
        r.enDolu?.let { RSatir("⚡", "En dolu gün", "${M.kisaTarih(it.first)} · ${it.second} iş") }
        if (r.kisa > 0) RSatir("🌱", "“Kısa yaptım” dediğin", "${r.kisa} kez")
        RSatir(ks, "Ayın karakteri", ka)
    }
    val soz = when {
        !r.bitti -> "Ay daha bitmedi, $kalan gün var. Haritayı doldurmaya devam 💪"
        r.gecen == null -> "Her şey bir yerden başlar. Bu ay başladın, gerisi gelir ✨"
        fark!! > 0 -> "Geçen aydan daha iyi gittin. Yükseliştesin 📈"
        fark < 0 -> "Bu ay biraz yavaştı. Sorun değil, yeni ay yeni sayfa 🌱"
        else -> "Aynı tempoyu korudun. İstikrar da bir başarı 💪"
    }
    Yazi(soz, 15.sp, K6, rr.soluk, Modifier.fillMaxWidth().padding(vertical = 14.dp), ortala = true)
    Dugme("▶ Hikâye olarak izle") { hikayeAc(r, "ay") }
}

@Composable
private fun OkBeyaz(y: String, etkin: Boolean, fn: () -> Unit) =
    Box(Modifier.size(40.dp).alpha(if (etkin) 1f else .3f).clip(RoundedCornerShape(12.dp)).background(Color(0x33FFFFFF)).clickable(enabled = etkin, onClick = fn), contentAlignment = Alignment.Center) {
        Yazi(y, 24.sp, K8, Color.White)
    }

@Composable
private fun RKutu(m: Modifier, s: String, d: String, a: String) = Column(m.clip(RoundedCornerShape(16.dp)).background(rk.zemin2).padding(12.dp)) {
    Yazi(s, 18.sp); Yazi(d, 18.sp, K8, tekSatir = true); Yazi(a, 12.5.sp, K6, rk.soluk)
}

@Composable
private fun RBaslik(y: String, alt: String? = null) = Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
    Yazi(y, 16.sp, K8, modifier = Modifier.weight(1f)); if (alt != null) Yazi(alt, 12.5.sp, K6, rk.soluk)
}

@Composable
private fun RSatir(s: String, a: String, d: String) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Yazi(s, 18.sp); Spacer(Modifier.width(10.dp)); Yazi(a, 14.5.sp, K6, rk.soluk, Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Yazi(d, 14.5.sp, K8)
}

// =====================================================================
// TAM EKRAN HİKÂYE
// =====================================================================
fun hikayeAc(r: M.Ozet, tur: String) {
    if (r.toplam == 0) { Uyg.goster("Özet için henüz bitmiş iş yok"); return }
    Uyg.kapat(); Uyg.hikaye = r to tur
}

private class Slayt(val a: Color, val b: Color, val icerik: @Composable ColumnScope.() -> Unit)

private fun sureBuyuk(dk: Int): Pair<String, String> = if (dk < 60) fmt(dk) to "dakika" else fmt((dk / 6.0).roundToInt() / 10.0) to "saat"

private fun slaytlar(r: M.Ozet, tur: String): List<Slayt> {
    val v = Uyg.v
    val ad = v.ad.ifEmpty { "Hocam" }
    val baslik = if (tur == "yil") "${r.yil}" else "${r.ayAd} ${r.yil}"
    val donem = if (tur == "yil") "bu yıl" else "bu ay"
    val tr = java.util.Locale("tr")
    val L = mutableListOf<Slayt>()
    fun ekle(a: Long, b: Long, ic: @Composable ColumnScope.() -> Unit) { L += Slayt(Color(a), Color(b), ic) }
    ekle(0xFF5A4BD8, 0xFFC04BD8) { Emo("✨"); Ust("${baslik.uppercase(tr)} ÖZETİN"); H1("$ad, $donem neler yaptın, bir bakalım mı?"); Alt("Dokun: ileri · Sola dokun: geri · Basılı tut: dur") }
    ekle(0xFFE3365F, 0xFFFF9A5C) {
        Ust("${donem.uppercase(tr)} TOPLAM"); Dev(r.toplam.toDouble(), null); H2("iş bitirdin")
        Alt("${if (r.notIs > 0) "${r.planIs} tanesi planından, ${r.notIs} tanesi kendi eklediklerin." else "Hepsi planından."}${if (r.kisa > 0) " ${r.kisa} kez “kısa yaptım” dedin ama bırakmadın." else ""}")
    }
    if (r.dakika > 0) ekle(0xFF11865A, 0xFF4FD6A0) {
        val (n, birim) = sureBuyuk(r.dakika)
        Emo("⏱️"); Ust("ODAKLANDIĞIN SÜRE"); DevYazi(n, birim); Alt("Bu, 30 dakikalık ${fmt((r.dakika / 30.0).roundToInt())} ders saati eder 📚")
    }
    if (M.plan(v, "oe") != null && r.oeDk > 0) ekle(0xFF2050D8, 0xFF6FA8FF) {
        val (n, birim) = sureBuyuk(r.oeDk)
        Emo("🇬🇧"); Ust("İNGİLİZCEYE AYIRDIĞIN"); DevYazi(n, birim)
        Alt(if (r.canli > 0) "${r.canli} canlı derse girdin. Konuşma kası böyle gelişir 🗣️" else "Her dakika kulağına ve diline yatırım 🗣️")
    }
    val oran = if (r.gunSayisi > 0) (r.aktifGun * 100.0 / r.gunSayisi).roundToInt() else 0
    ekle(0xFFD98A00, 0xFFFFD166) { Emo("📅"); Ust("SAHNEDE OLDUĞUN GÜN"); Dev(r.aktifGun.toDouble(), "/ ${r.gunSayisi} gün"); Alt("Günlerinin %$oran kadarında bir şey yaptın.") }
    ekle(0xFFC7362E, 0xFFFF8A4C) {
        Emo("🔥"); Ust("EN UZUN SERİN"); Dev(r.enUzunSeri.toDouble(), "gün")
        Alt(if (r.enUzunSeri >= 7) "Bir haftadan uzun, hiç kopmadan. Bu disiplin 💎" else "Her seri bir gün başlar. Bir sonrakini daha uzun yapalım 💪")
    }
    r.enIyiGun?.let { g -> ekle(0xFF6D28D9, 0xFFC084FC) { Ust("SENİN GÜNÜN"); H1(M.GUNLER[g], 40); Alt("En çok iş bitirdiğin gün ${M.GUNLER[g].lowercase(tr)}."); Cubuklar(r.haftaGunleri, M.KISA, g) } }
    if (tur == "yil" && r.enIyiAy != null) ekle(0xFF0B6F88, 0xFF2FD3EE) {
        Ust("EN PARLAK AYIN"); H1(M.AYLAR[r.enIyiAy], 40); Alt("${fmt(r.aylar[r.enIyiAy])} işle yılın zirvesi."); Cubuklar(r.aylar, M.AYLAR.map { it.take(1) }, r.enIyiAy)
    } else r.enDolu?.let { (t, n) -> ekle(0xFF0B6F88, 0xFF2FD3EE) { Emo("⚡"); Ust("EN DOLU GÜNÜN"); H1(M.kisaTarih(t), 40); Alt("O gün tam $n iş bitirdin.") } }
    if (r.enCokIsler.isNotEmpty()) ekle(0xFF121620, 0xFF2C3346) {
        Ust(if (tur == "yil") "YILIN LİSTESİ" else "AYIN LİSTESİ"); H2("En çok yaptıkların")
        Spacer(Modifier.height(14.dp))
        r.enCokIsler.forEachIndexed { k, (isAd, sayi) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0x26FFFFFF)), contentAlignment = Alignment.Center) { Yazi("${k + 1}", 16.sp, K9, Color.White) }
                Spacer(Modifier.width(12.dp)); Yazi(isAd, 18.sp, K7, Color.White, Modifier.weight(1f), tekSatir = true); Yazi("$sayi×", 17.sp, K8, Color.White)
            }
        }
    }
    val (ks, ka, kd) = karakter(r)
    ekle(0xFF4B3FD0, 0xFFE3365F) { Ust("İPLAN KARAKTERİN"); Yazi(ks, 96.sp, modifier = Modifier.padding(vertical = 8.dp)); H1(ka); Alt(kd) }
    ekle(0xFF161A26, 0xFF3A3361) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x1AFFFFFF)).padding(18.dp)) {
            Yazi("$ad · $baslik", 17.sp, K8, Color.White); Yazi("iPlan özeti", 13.sp, K6, Color.White.copy(alpha = .7f))
            Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Yazi(ks, 44.sp); Spacer(Modifier.width(12.dp))
                Column { Yazi("Karakterin", 12.sp, K6, Color.White.copy(alpha = .7f)); Yazi(ka, 18.sp, K8, Color.White) }
            }
            val kutular = listOf(Triple("✅", fmt(r.toplam), "iş"), Triple("⏱️", sureYaz(r.dakika), "odak"), Triple("📅", "${r.aktifGun}", "aktif gün"),
                Triple("🔥", "${r.enUzunSeri}", "en uzun seri"), Triple("📆", r.enIyiGun?.let { M.GUNLER[it] } ?: "—", "senin günün"), Triple("🎵", r.enCokIs?.first ?: "—", "en çok"))
            kutular.chunked(2).forEach { sira ->
                Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sira.forEach { (e, d, a) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Color(0x14FFFFFF)).padding(10.dp)) {
                            Yazi(e, 16.sp); Yazi(d, 16.sp, K8, Color.White, tekSatir = true); Yazi(a, 12.sp, K6, Color.White.copy(alpha = .7f))
                        }
                    }
                }
            }
        }
        Alt("Saklamak istersen ekran görüntüsü al 📸")
        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0x26FFFFFF)).clickable { HikayeDurum.git?.invoke(0) }.padding(20.dp, 12.dp)) { Yazi("↺ Baştan", 15.sp, K8, Color.White) }
            Box(Modifier.clip(RoundedCornerShape(99.dp)).background(Color.White).clickable { Uyg.hikaye = null }.padding(20.dp, 12.dp)) { Yazi("Kapat", 15.sp, K8, Color(0xFF161A26)) }
        }
    }
    return L
}

private object HikayeDurum { var git: ((Int) -> Unit)? = null }

@Composable private fun Emo(e: String) = Yazi(e, 64.sp, modifier = Modifier.padding(bottom = 8.dp))
@Composable private fun Ust(t: String) = Yazi(t, 13.sp, K8, Color.White.copy(alpha = .85f), Modifier.padding(bottom = 10.dp))
@Composable private fun H1(t: String, boyut: Int = 30) = Yazi(t, boyut.sp, K9, Color.White, satirAra = (boyut + 6).sp)
@Composable private fun H2(t: String) = Yazi(t, 24.sp, K8, Color.White)
@Composable private fun Alt(t: String) = Yazi(t, 17.sp, K6, Color.White.copy(alpha = .9f), Modifier.padding(top = 14.dp), satirAra = 24.sp)

@Composable
private fun Dev(n: Double, birim: String?) {
    val an = remember { Animatable(0f) }
    LaunchedEffect(n) { an.snapTo(0f); an.animateTo(1f, tween(1100)) }
    val e = 1 - Math.pow(1.0 - an.value, 3.0)
    DevYazi(fmt((n * e).roundToInt()), birim)
}

@Composable
private fun DevYazi(n: String, birim: String?) = Row(verticalAlignment = Alignment.Bottom) {
    Yazi(n, 84.sp, K9, Color.White, satirAra = 90.sp)
    if (birim != null) { Spacer(Modifier.width(10.dp)); Yazi(birim, 22.sp, K8, Color.White, Modifier.padding(bottom = 16.dp)) }
}

@Composable
private fun Cubuklar(deg: List<Int>, etk: List<String>, vurgu: Int) {
    val m = maxOf(1, deg.maxOrNull() ?: 0)
    Row(Modifier.fillMaxWidth().height(150.dp).padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        deg.forEachIndexed { k, x ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(maxOf(.04f, x.toFloat() / m) * .85f).clip(RoundedCornerShape(6.dp)).background(if (k == vurgu) Color.White else Color(0x59FFFFFF)))
                Yazi(etk[k], 11.sp, K8, Color.White.copy(alpha = if (k == vurgu) 1f else .7f), Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun Hikaye(r: M.Ozet, tur: String) {
    val L = remember(r, tur) { slaytlar(r, tur) }
    var i by remember { mutableIntStateOf(0) }
    var durdu by remember { mutableStateOf(false) }
    var ilerleme by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) { HikayeDurum.git = { i = it }; onDispose { HikayeDurum.git = null } }
    var sonI by remember { mutableIntStateOf(-1) }
    // Her slayt 6 sn. Animasyon ayarından bağımsız olsun diye zamanla ilerler (telefonda "animasyonları kapat" açık olabilir).
    LaunchedEffect(i, durdu) {
        if (i != sonI) { ilerleme = 0f; sonI = i }
        if (durdu) return@LaunchedEffect
        while (ilerleme < 1f) { kotlinx.coroutines.delay(50); ilerleme = minOf(1f, ilerleme + 50f / 6000f) }
        if (i < L.size - 1) i++
    }
    val s = L[i]
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(s.a, s.b)))
        .pointerInput(L.size) {
            awaitEachGesture {
                val d = awaitFirstDown()
                val t0 = System.currentTimeMillis(); durdu = true
                val up = waitForUpOrCancellation()
                durdu = false
                if (up != null && System.currentTimeMillis() - t0 < 300) {
                    i = if (d.position.x < size.width * 0.3f) maxOf(0, i - 1) else minOf(L.size - 1, i + 1)
                }
            }
        }) {
        Box(Modifier.align(Alignment.TopEnd).offset(80.dp, (-60).dp).size(260.dp).clip(CircleShape).background(Color(0x1AFFFFFF)))
        Box(Modifier.align(Alignment.BottomStart).offset((-90).dp, 70.dp).size(300.dp).clip(CircleShape).background(Color(0x14FFFFFF)))
        AnimatedContent(i, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) }, label = "slayt") { k ->
            Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 90.dp), verticalArrangement = Arrangement.Center, content = L[k].icerik)
        }
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            L.indices.forEach { k ->
                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x4DFFFFFF))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(if (k < i) 1f else if (k == i) ilerleme else 0f).background(Color.White))
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 24.dp, end = 12.dp).size(40.dp).clip(CircleShape).background(Color(0x26FFFFFF))
            .clickable { Uyg.hikaye = null }, contentAlignment = Alignment.Center) { Yazi("✕", 18.sp, K8, Color.White) }
    }
}
