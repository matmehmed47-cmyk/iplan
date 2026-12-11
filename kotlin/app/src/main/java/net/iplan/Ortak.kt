@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package net.iplan

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

// ---------- renkler (açık ve koyu tema; web sürümüyle aynı) ----------
data class Renkler(
    val zemin: Color, val zemin2: Color, val kart: Color, val yazi: Color, val soluk: Color, val cizgi: Color,
    val marka: Color, val marka2: Color, val markaZ: Color, val yesil: Color, val yesilZ: Color,
    val sari: Color, val sariZ: Color, val kirmizi: Color, val kirmiziZ: Color, val koyu: Boolean,
)
val ACIK = Renkler(Color(0xFFF4F2EC), Color(0xFFEBE7DE), Color.White, Color(0xFF1D2230), Color(0xFF6C7080), Color(0xFFE6E1D6),
    Color(0xFF5A4BD8), Color(0xFF8B6CFF), Color(0xFFECEBFF), Color(0xFF1C9A5E), Color(0xFFE1F4EA),
    Color(0xFFE39A0C), Color(0xFFFFF3D9), Color(0xFFD4483F), Color(0xFFFDE8E6), false)
val KOYU = Renkler(Color(0xFF101218), Color(0xFF171A22), Color(0xFF1B1F29), Color(0xFFECEEF4), Color(0xFF9AA0B0), Color(0xFF2A2F3B),
    Color(0xFF8B80FF), Color(0xFFB39BFF), Color(0xFF26244A), Color(0xFF3CCF8A), Color(0xFF15352A),
    Color(0xFFF5B83D), Color(0xFF3A2E12), Color(0xFFFF6B61), Color(0xFF3D1D1B), true)
val LocalRenk = staticCompositionLocalOf { ACIK }
val rk: Renkler @Composable get() = LocalRenk.current

@Composable
fun TemaSagla(koyu: Boolean, icerik: @Composable () -> Unit) = CompositionLocalProvider(LocalRenk provides if (koyu) KOYU else ACIK, content = icerik)

fun hex(s: String?): Color = try { Color(android.graphics.Color.parseColor(s ?: "#7c5cff")) } catch (_: Exception) { Color(0xFF7C5CFF) }
fun Color.acik(oran: Float) = Color(red + (1 - red) * oran, green + (1 - green) * oran, blue + (1 - blue) * oran, alpha)
fun gecis(a: Color, b: Color) = Brush.linearGradient(listOf(a, b))

// ---------- yazı ----------
@Composable
fun Yazi(
    metin: String, boyut: TextUnit = 15.sp, kalin: FontWeight = FontWeight.Normal, renk: Color = rk.yazi, modifier: Modifier = Modifier,
    tekSatir: Boolean = false, ortala: Boolean = false, ciz: Boolean = false, satirAra: TextUnit = TextUnit.Unspecified,
) = Text(
    metin, modifier = modifier, color = renk, maxLines = if (tekSatir) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis,
    style = TextStyle(fontSize = boyut, fontWeight = kalin, lineHeight = satirAra, textAlign = if (ortala) TextAlign.Center else TextAlign.Start,
        textDecoration = if (ciz) TextDecoration.LineThrough else null),
)
val K7 = FontWeight.W700
val K8 = FontWeight.W800
val K6 = FontWeight.W600
val K9 = FontWeight.W900

// ---------- kutular ----------
fun Modifier.kart(r: Renkler, yaricap: Dp = 20.dp, golge: Boolean = true) =
    (if (golge) this.shadow(if (r.koyu) 0.dp else 3.dp, RoundedCornerShape(yaricap), ambientColor = Color(0x22000000), spotColor = Color(0x22000000)) else this)
        .clip(RoundedCornerShape(yaricap)).background(r.kart)

fun Modifier.tikla(fn: () -> Unit) = this.clickable(onClick = fn)

@Composable
fun Kart(modifier: Modifier = Modifier, ic: PaddingValues = PaddingValues(18.dp), icerik: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(bottom = 14.dp).kart(rk).padding(ic), content = icerik)

enum class Tur { ANA, IKINCIL, SADE, TEHLIKE, YESIL }

@Composable
fun Dugme(yazi: String, modifier: Modifier = Modifier, tur: Tur = Tur.ANA, tam: Boolean = true, kucuk: Boolean = false, etkin: Boolean = true, fn: () -> Unit) {
    val r = rk
    val (zemin, renk) = when (tur) {
        Tur.ANA -> r.marka to Color.White
        Tur.IKINCIL -> r.markaZ to r.marka
        Tur.SADE -> r.zemin2 to r.yazi
        Tur.TEHLIKE -> r.kirmiziZ to r.kirmizi
        Tur.YESIL -> r.yesil to Color.White
    }
    Box(
        modifier.then(if (tam) Modifier.fillMaxWidth() else Modifier).heightIn(min = if (kucuk) 40.dp else 50.dp)
            .clip(RoundedCornerShape(16.dp)).background(if (etkin) zemin else zemin.copy(alpha = .45f))
            .clickable(enabled = etkin, onClick = fn).padding(horizontal = if (kucuk) 14.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) { Yazi(yazi, if (kucuk) 14.5.sp else 16.sp, K7, renk, ortala = true) }
}

@Composable
fun Secim(secili: Boolean, yazi: String, fn: () -> Unit) {
    val r = rk
    Box(
        Modifier.heightIn(min = 42.dp).clip(RoundedCornerShape(12.dp)).background(if (secili) r.markaZ else r.kart)
            .border(1.5.dp, if (secili) r.marka else r.cizgi, RoundedCornerShape(12.dp)).clickable(onClick = fn).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Yazi(yazi, 14.5.sp, K7, if (secili) r.marka else r.yazi) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Secimler(icerik: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { icerik() }

@Composable
fun Secenek(simge: String, yazi: String, alt: String? = null, renk: Color? = null, sag: (@Composable () -> Unit)? = null, fn: () -> Unit) {
    val r = rk
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = fn).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(r.zemin2), contentAlignment = Alignment.Center) { Yazi(simge, 20.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Yazi(yazi, 16.sp, K7, renk ?: r.yazi)
            if (alt != null) Yazi(alt, 13.5.sp, FontWeight.W500, r.soluk)
        }
        sag?.invoke()
    }
}

@Composable
fun Serit(arka: Color, simge: String, metin: String, dugme: String? = null, fn: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(arka).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Yazi(simge, 20.sp); Spacer(Modifier.width(12.dp))
        Yazi(metin, 14.5.sp, K6, modifier = Modifier.weight(1f))
        if (dugme != null && fn != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x0F000000)).clickable(onClick = fn).padding(horizontal = 12.dp, vertical = 8.dp)) { Yazi(dugme, 14.5.sp, K8) }
        }
    }
}

@Composable
fun Cubuk(oran: Float, modifier: Modifier = Modifier, renk: Color = rk.marka, zemin: Color = rk.zemin2, yukseklik: Dp = 10.dp) {
    Box(modifier.height(yukseklik).clip(RoundedCornerShape(99.dp)).background(zemin)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(oran.coerceIn(0f, 1f)).clip(RoundedCornerShape(99.dp)).background(renk))
    }
}

@Composable
fun Etiket(yazi: String, arka: Color = rk.zemin2, renk: Color = rk.soluk) =
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(arka).padding(horizontal = 8.dp, vertical = 2.dp)) { Yazi(yazi, 12.sp, K7, renk) }

@Composable
fun Anahtar(acik: Boolean, fn: () -> Unit) {
    val r = rk
    Box(Modifier.size(52.dp, 32.dp).clip(RoundedCornerShape(99.dp)).background(if (acik) r.yesil else r.cizgi).clickable(onClick = fn).padding(3.dp),
        contentAlignment = if (acik) Alignment.CenterEnd else Alignment.CenterStart) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun BolumAd(yazi: String, modifier: Modifier = Modifier) = Yazi(yazi, 12.5.sp, K8, rk.soluk, modifier)

@Composable
fun KartBaslik(baslik: String, ek: String? = null) = Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
    Yazi(baslik, 19.sp, K8, modifier = Modifier.weight(1f))
    if (ek != null) Yazi(ek, 13.sp, K6, rk.soluk)
}

@Composable
fun Bos(simge: String, baslik: String, metin: String, alt: (@Composable () -> Unit)? = null) = Kart {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Yazi(simge, 46.sp); Spacer(Modifier.height(6.dp))
        Yazi(baslik, 18.sp, K8, ortala = true); Spacer(Modifier.height(4.dp))
        Yazi(metin, 14.5.sp, renk = rk.soluk, ortala = true)
        alt?.invoke()
    }
}

@Composable
fun SheetBaslik(baslik: String, aciklama: String? = null) {
    Yazi(baslik, 21.sp, K8)
    if (aciklama != null) Yazi(aciklama, 15.sp, renk = rk.soluk, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
}

@Composable
fun Rehber(metin: String) = Box(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(rk.zemin2).padding(14.dp, 14.dp)) { Yazi(metin, 14.5.sp) }

// ---------- tarih ve saat seçiciler ----------
@Composable
fun SaatSec(saat: String, kucuk: Boolean = false, fn: (String) -> Unit) {
    val c = LocalContext.current
    val r = rk
    Box(Modifier.clip(RoundedCornerShape(12.dp)).border(1.5.dp, r.cizgi, RoundedCornerShape(12.dp)).background(r.kart)
        .clickable {
            val (h, m) = saat.split(":").map { it.toIntOrNull() ?: 0 }
            TimePickerDialog(c, { _, hh, mm -> fn("%02d:%02d".format(hh, mm)) }, h, m, true).show()
        }.padding(horizontal = if (kucuk) 12.dp else 18.dp, vertical = if (kucuk) 8.dp else 12.dp)) {
        Yazi(saat, if (kucuk) 18.sp else 24.sp, K8)
    }
}
fun tarihSec(c: android.content.Context, ilk: String, enAz: String?, fn: (String) -> Unit) {
    val d = M.tarihOku(ilk)
    val dlg = DatePickerDialog(c, { _, y, mo, g -> fn(LocalDate.of(y, mo + 1, g).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth)
    if (enAz != null) dlg.datePicker.minDate = M.saatMs(enAz, "00:00")
    dlg.show()
}

// ---------- ortak metinler ----------
fun gunAdi(d: String): String {
    val f = M.gunFarki(M.bugun(), d)
    return when (f) { 0 -> "Bugün"; 1 -> "Yarın"; -1 -> "Dün"; else -> M.guzelTarih(d) }
}
val TEKRAR_AD = mapOf("gun" to "her gün", "hafta" to "her hafta", "ay" to "her ay")
val KUTLAMA = listOf("Harika, bir iş daha bitti! 🎉", "Süpersin! ✅", "Bugün de yaptın 💪", "Damla damla göl olur 💧", "Seri büyüyor 🔥")
fun kutlama() = KUTLAMA.random()
fun planRenk(o: Ornek) = hex(M.plan(Uyg.v, o.planId)?.renk ?: "#7c5cff")
fun planSimge(o: Ornek) = M.plan(Uyg.v, o.planId)?.simge ?: "⭐"
fun sureYaz(dk: Int) = if (dk < 60) "$dk dk" else "${dk / 60} sa${if (dk % 60 > 0) " ${dk % 60} dk" else ""}"
fun fmt(n: Number): String = java.text.NumberFormat.getInstance(java.util.Locale("tr", "TR")).format(n)

@Composable
fun Girdi(
    deger: String, ipucu: String, modifier: Modifier = Modifier, buyuk: Boolean = false, cokSatir: Boolean = false, sayi: Boolean = false,
    hata: Boolean = false, fn: (String) -> Unit,
) {
    val r = rk
    androidx.compose.foundation.text.BasicTextField(
        deger, fn,
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(r.zemin).border(1.5.dp, if (hata) r.kirmizi else r.cizgi, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = if (buyuk) 16.dp else 13.dp),
        textStyle = TextStyle(fontSize = if (buyuk) 18.sp else 16.sp, color = r.yazi, fontWeight = if (buyuk) K7 else FontWeight.Normal),
        singleLine = !cokSatir, minLines = if (cokSatir) 3 else 1,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(r.marka),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = if (sayi) androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text,
            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
        decorationBox = { ic -> Box { if (deger.isEmpty()) Yazi(ipucu, if (buyuk) 18.sp else 16.sp, renk = r.soluk); ic() } },
    )
}

@Composable
fun Soru(no: Int, yazi: String, icerik: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
    Row(Modifier.padding(start = 2.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(rk.marka), contentAlignment = Alignment.Center) { Yazi("$no", 13.5.sp, K8, Color.White) }
        Spacer(Modifier.width(9.dp)); Yazi(yazi, 16.sp, K8)
    }
    icerik()
}

@Composable
fun AltSoru(yazi: String) = Yazi(yazi, 13.5.sp, K8, rk.soluk, Modifier.padding(start = 2.dp, top = 14.dp, bottom = 8.dp))

@Composable
fun Kucuk(yazi: String, modifier: Modifier = Modifier) = Yazi(yazi, 13.5.sp, renk = rk.soluk, modifier = modifier.padding(start = 2.dp, top = 6.dp))
