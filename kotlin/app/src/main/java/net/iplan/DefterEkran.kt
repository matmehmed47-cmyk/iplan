package net.iplan

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Defter ekranlarının gezinme ve kayıt durumu. */
object Defter {
    var kat by mutableStateOf(D.GENEL)
    var notId by mutableStateOf<String?>(null)
    var donus = "defter"
    var arama by mutableStateOf("")
    /** Yazı belleğe işlendi, diske yazılması bekleniyor (yazarken her harfte değil, durunca kaydedilir). */
    var bekleyen = false
    var degisim by mutableIntStateOf(0)
    /** Not sayfası açıkken yazı dışarıdan değişirse (Verki fotoğraf okudu) sayfa yeniden okur. */
    var disDegisim by mutableIntStateOf(0)
    /** Tam ekran açık fotoğraf: not kimliği ve sırası */
    var goruntu by mutableStateOf<Pair<String, Int>?>(null)

    fun simdi() = System.currentTimeMillis()
    fun degisti() { bekleyen = true; degisim++ }
    fun kaydetBekleyen() { if (bekleyen) { bekleyen = false; Uyg.kaydet() } }
    fun ac() { arama = ""; Uyg.git("defter") }
    fun katAc(id: String) { kat = id; Uyg.git("defterKat") }
    fun notAc(id: String) {
        if (Uyg.ekran != "defterNot") donus = Uyg.ekran
        notId = id; Uyg.git("defterNot")
    }
    fun yeniNot(kategori: String) {
        var id = ""
        Uyg.degistir { id = D.notEkle(Uyg.v, kategori, simdi()).id }
        notAc(id)
    }
    /** Geri tuşu: defterin içinde bir üst sayfaya döner. Defterin dışındaysa false. */
    fun geri(): Boolean = when (Uyg.ekran) {
        "defterNot" -> { Uyg.git(if (donus == "defterNot") "defter" else donus); true }
        "defterKat", "defterSil" -> { Uyg.git("defter"); true }
        else -> false
    }
}

fun zamanYaz(ms: Long): String {
    if (ms <= 0) return ""
    val g = M.tarihMs(ms); val b = Uyg.bugun()
    return when (g) { b -> "bugün ${M.saatStr(ms)}"; M.gunEkle(b, -1) -> "dün ${M.saatStr(ms)}"; else -> M.kisaTarih(g) }
}

// =====================================================================
// ANA SAYFA KARTI
// =====================================================================
@Composable
fun DefterKarti() {
    Uyg.surum
    val v = Uyg.v
    val n = D.toplam(v); val son = D.sonNotlar(v, 1).firstOrNull()
    Karo(Modifier.fillMaxWidth(), Color(0xFF0E7490), Color(0xFF38BDF8), "📒", if (n > 0) "$n not" else null, "Defter",
        if (son != null) "Son: ${D.baslik(son)}" else "Uzun notlar, ödevler, fotoğraflar") { Defter.ac() }
}

@Composable
fun DefterBaslik(ust: String?, baslik: String, sag: (@Composable () -> Unit)? = null) {
    val r = rk
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).kart(r, 14.dp).clickable { if (!Defter.geri()) Uyg.git("ana") }, contentAlignment = Alignment.Center) { Yazi("‹", 28.sp, K7) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (ust != null) Yazi(ust.uppercase(java.util.Locale("tr")), 14.sp, K6, r.soluk)
            Yazi(baslik, 26.sp, K8, modifier = Modifier.padding(top = 4.dp), satirAra = 30.sp)
        }
        if (sag != null) { Spacer(Modifier.width(10.dp)); sag() }
    }
}

// =====================================================================
// DEFTER (kategoriler, arama, son notlar)
// =====================================================================
@Composable
fun DefterSayfa() {
    Uyg.surum
    val v = Uyg.v; val r = rk
    DefterBaslik("📒 ${D.toplam(v)} not", "Defter")
    Girdi(Defter.arama, "🔍 Defterde ara…") { Defter.arama = it }
    Spacer(Modifier.height(6.dp))
    val q = Defter.arama
    if (q.isNotBlank()) {
        val sonuc = D.ara(v, q)
        KartBaslik("Arama sonucu", "${sonuc.size} not")
        if (sonuc.isEmpty()) Bos("🔍", "Bulunamadı", "Başka bir kelimeyle dene.")
        else Kart(ic = PaddingValues(6.dp)) { for (n in sonuc) key(n.id) { NotSatir(n, true) } }
        return
    }
    KartBaslik("Kategoriler")
    val kutular: List<DKategori?> = D.kategoriler(v) + listOf(null)
    for (sira in kutular.chunked(2)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (k in sira) if (k != null) KategoriKutu(Modifier.weight(1f), k, D.sayi(v, k.id)) else YeniKategoriKutu(Modifier.weight(1f))
            if (sira.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    val son = D.sonNotlar(v, 5)
    if (son.isNotEmpty()) {
        KartBaslik("Son notlar")
        Kart(ic = PaddingValues(6.dp)) { for (n in son) key(n.id) { NotSatir(n, true) } }
    }
    val sil = D.silinenler(v)
    if (sil.isNotEmpty()) Kart(ic = PaddingValues(4.dp)) {
        Secenek("🗑️", "Silinenler (${sil.size})", "30 gün durur, sonra kendiliğinden silinir", sag = { Yazi("›", 22.sp, renk = r.soluk) }) { Uyg.git("defterSil") }
    }
}

@Composable
fun KategoriKutu(m: Modifier, k: DKategori, sayi: Int) {
    val renk = hex(k.renk)
    Column(m.height(104.dp).clip(RoundedCornerShape(20.dp)).background(gecis(renk, renk.acik(.3f))).clickable { Defter.katAc(k.id) }.padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Yazi(k.simge, 26.sp)
        Column { Yazi(k.ad, 16.5.sp, K8, Color.White, tekSatir = true); Yazi("$sayi not", 13.sp, K6, Color.White.copy(alpha = .92f)) }
    }
}

@Composable
fun YeniKategoriKutu(m: Modifier) {
    val r = rk
    Column(m.height(104.dp).clip(RoundedCornerShape(20.dp)).border(2.dp, r.cizgi, RoundedCornerShape(20.dp)).clickable { kategoriFormu(null) }.padding(14.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Yazi("＋", 26.sp, K8, r.marka); Yazi("Yeni kategori", 14.5.sp, K7, r.marka)
    }
}

@Composable
fun NotSatir(n: DNot, katGoster: Boolean = false) {
    Uyg.surum
    val r = rk; val v = Uyg.v
    val k = D.kategori(v, n.kategori)
    val (biten, toplam) = D.maddeSayisi(n)
    val isaret = listOfNotNull(
        if (katGoster && k != null) "${k.simge} ${k.ad}" else null,
        zamanYaz(n.guncelleme).ifEmpty { null },
        if (n.fotolar.isNotEmpty()) "📷 ${n.fotolar.size}" else null,
        if (toplam > 0) "☑ $biten/$toplam" else null,
        D.hatirlatmaYazi(v, n, Uyg.bugun()),
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().alpha(if (n.tamam) .55f else 1f).clip(RoundedCornerShape(14.dp)).clickable { Defter.notAc(n.id) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (n.sabit) Yazi("📌 ", 14.sp)
                if (n.tamam) Yazi("✓ ", 15.sp, K8, r.yesil)
                Yazi(D.baslik(n), 16.sp, K7, tekSatir = true, ciz = n.tamam)
            }
            val o = D.onizleme(n)
            if (o.isNotEmpty()) Yazi(o, 14.sp, renk = r.soluk, modifier = Modifier.padding(top = 2.dp))
            if (isaret.isNotEmpty()) Yazi(isaret, 12.5.sp, K6, r.soluk, Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.width(8.dp))
        Yazi("›", 22.sp, renk = r.soluk)
    }
}

// =====================================================================
// KATEGORİ
// =====================================================================
@Composable
fun DefterKatSayfa() {
    Uyg.surum
    val v = Uyg.v; val r = rk
    val k = D.kategori(v, Defter.kat)
    if (k == null) { LaunchedEffect(Unit) { Uyg.git("defter") }; return }
    val liste = D.notlar(v, k.id)
    DefterBaslik("${k.simge} ${liste.size} not", k.ad) {
        Box(Modifier.size(44.dp).kart(r, 14.dp).clickable { kategoriMenu(k) }, contentAlignment = Alignment.Center) { Yazi("⋯", 22.sp, K8) }
    }
    Dugme("＋ Yeni not") { Defter.yeniNot(k.id) }
    Spacer(Modifier.height(4.dp))
    if (liste.isEmpty()) { Spacer(Modifier.height(10.dp)); Bos("📝", "Bu kategori boş", "Yukarıdaki düğmeyle ilk notunu yaz.") }
    else {
        val sabit = liste.filter { it.sabit }
        val diger = liste.filter { !it.sabit }
        if (sabit.isNotEmpty()) { KartBaslik("📌 Sabitlenenler"); Kart(ic = PaddingValues(6.dp)) { for (n in sabit) key(n.id) { NotSatir(n) } } }
        if (diger.isNotEmpty()) { KartBaslik(if (sabit.isNotEmpty()) "Diğer notlar" else "Notlar"); Kart(ic = PaddingValues(6.dp)) { for (n in diger) key(n.id) { NotSatir(n) } } }
    }
}

fun kategoriMenu(k: DKategori) = Uyg.ac {
    SheetBaslik("${k.simge} ${k.ad}")
    Secenek("✏️", "Adını, simgesini, rengini değiştir") { kategoriFormu(k) }
    if (k.id != D.GENEL) Secenek("🗑️", "Kategoriyi sil", "İçindeki notlar silinmez, Genel'e taşınır", renk = rk.kirmizi) { kategoriSilSor(k) }
}

fun kategoriFormu(k0: DKategori?) = Uyg.ac {
    var ad by remember { mutableStateOf(k0?.ad ?: "") }
    var simge by remember { mutableStateOf(k0?.simge ?: D.SIMGELER[0]) }
    var renk by remember { mutableStateOf(k0?.renk ?: D.RENKLER[D.kategoriler(Uyg.v).size % D.RENKLER.size]) }
    var hata by remember { mutableStateOf<String?>(null) }
    SheetBaslik(if (k0 == null) "Yeni kategori" else "Kategoriyi düzenle", if (k0 == null) "Örneğin: Matematik, Türkçe, Alışveriş" else null)
    Etiketli("Adı") { Girdi(ad, "Kategori adı", buyuk = true, hata = hata != null) { ad = it.take(40); hata = null } }
    hata?.let { Yazi(it, 13.5.sp, renk = rk.kirmizi, modifier = Modifier.padding(start = 2.dp, top = 0.dp, bottom = 12.dp)) }
    Etiketli("Simge") { Secimler { for (s in D.SIMGELER) Secim(simge == s, s) { simge = s } } }
    Etiketli("Renk") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in D.RENKLER) Box(Modifier.size(30.dp).clip(CircleShape).background(hex(c)).border(3.dp, if (renk == c) rk.yazi else Color.Transparent, CircleShape).clickable { renk = c })
        }
    }
    Dugme("Kaydet") {
        val a = ad.trim()
        if (a.isEmpty()) { hata = "Bir ad yaz"; return@Dugme }
        val ayni = D.kategoriler(Uyg.v).find { it.ad.equals(a, ignoreCase = true) && it.id != k0?.id }
        if (ayni != null && k0 != null) { hata = "Bu adda bir kategori zaten var"; return@Dugme }
        if (k0 == null) {
            var yeni: DKategori? = null
            Uyg.degistir(if (ayni != null) null else "$a kategorisi açıldı") { yeni = D.kategoriEkle(Uyg.v, a, simge, renk) }
            yeni?.let { Defter.katAc(it.id) } ?: Uyg.kapat()
        } else {
            Uyg.kapat()
            Uyg.degistir("Kaydedildi") { D.kategoriDuzenle(Uyg.v, k0.id, a, simge, renk) }
        }
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

fun kategoriSilSor(k: DKategori) = Uyg.ac {
    val n = D.sayi(Uyg.v, k.id)
    SheetBaslik("${k.ad} silinsin mi?", if (n > 0) "İçindeki $n not silinmez, Genel kategorisine taşınır." else "Bu kategori boş.")
    Dugme("Evet, kategoriyi sil", tur = Tur.TEHLIKE) {
        Uyg.git("defter")
        Uyg.degistir("${k.ad} silindi${if (n > 0) ", notları Genel'de" else ""}") { D.kategoriSil(Uyg.v, k.id) }
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

// =====================================================================
// SİLİNENLER
// =====================================================================
@Composable
fun DefterSilSayfa() {
    Uyg.surum
    val v = Uyg.v; val r = rk; val s = Defter.simdi()
    val liste = D.silinenler(v)
    DefterBaslik("🗑️ ${liste.size} not", "Silinenler")
    Rehber("Silinen notlar burada 30 gün durur, sonra kendiliğinden silinir. İstersen geri getirebilirsin.")
    Spacer(Modifier.height(14.dp))
    if (liste.isEmpty()) Bos("🗑️", "Kutu boş", "Silinen not yok.")
    else Kart(ic = PaddingValues(6.dp)) {
        for (n in liste) key(n.id) {
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Yazi(D.baslik(n), 16.sp, K7, tekSatir = true)
                    Yazi("${D.kalanGun(n, s)} gün sonra silinecek", 13.sp, renk = r.soluk)
                }
                Dugme("Geri getir", tur = Tur.IKINCIL, tam = false, kucuk = true) { Uyg.degistir("Not geri geldi") { D.geriGetir(Uyg.v, n.id) } }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(r.kirmiziZ).clickable { kaliciSilSor(n) }, contentAlignment = Alignment.Center) {
                    Yazi("✕", 16.sp, K8, r.kirmizi)
                }
            }
        }
    }
}

fun kaliciSilSor(n: DNot) = Uyg.ac {
    SheetBaslik("Kalıcı olarak silinsin mi?", "\"${D.baslik(n)}\" tamamen silinir${if (n.fotolar.isNotEmpty()) ", fotoğraflarıyla birlikte" else ""}. Bu geri alınamaz.")
    Dugme("Evet, kalıcı sil", tur = Tur.TEHLIKE) {
        Uyg.kapat()
        Uyg.degistir("Not kalıcı olarak silindi", geriAlinir = false) { DefterDosya.sil(D.kaliciSil(Uyg.v, n.id)) }
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

// =====================================================================
// NOT SAYFASI (tam ekran, alt çubuklu)
// =====================================================================
@Composable
fun DefterNotSayfa(modifier: Modifier) {
    Uyg.surum
    Defter.degisim
    val v = Uyg.v; val r = rk
    val n = Defter.notId?.let { D.not(v, it) }
    if (n == null || n.silindi != null) { LaunchedEffect(Unit) { Defter.geri() }; return }
    val id = n.id
    val k = D.kategori(v, n.kategori)
    var baslik by remember(id, Defter.disDegisim) { mutableStateOf(n.baslik) }
    var yazi by remember(id, Defter.disDegisim) { mutableStateOf(n.yazi) }
    var maddeEkle by remember(id) { mutableStateOf(false) }
    val odak = remember { FocusRequester() }
    LaunchedEffect(id) { if (D.bosMu(n)) { delay(300); try { odak.requestFocus() } catch (_: Exception) {} } }
    // Yazarken her harfte değil, 1 saniye durunca diske yazılır; çıkarken de yazılır.
    LaunchedEffect(Defter.degisim) { if (Defter.bekleyen) { delay(1000); Defter.kaydetBekleyen() } }
    DisposableEffect(id) {
        onDispose {
            DefterSes.birak()
            Defter.kaydetBekleyen()
            val x = D.not(Uyg.v, id)
            // Hiçbir şey yazılmadan çıkılan yeni not saklanmaz
            if (x != null && x.silindi == null && D.bosMu(x) && D.hatirlatma(Uyg.v, x) == null && id !in DefterDosya.isleniyor) {
                if (x.guncelleme == x.olusturma) D.kaliciSil(Uyg.v, id) else D.sil(Uyg.v, id, Defter.simdi())
                Uyg.kaydet(); Uyg.yenile()
            }
        }
    }
    fun yaz() { if (D.notYaz(Uyg.v, id, baslik, yazi, Defter.simdi())) Defter.degisti() }
    // Mikrofon açıkken sözler bu notun yazısına eklenir
    if (DefterSes.acik) SideEffect { DefterSes.bagla { y -> yazi = y; yaz() } }

    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).kart(r, 14.dp).clickable { Defter.geri() }, contentAlignment = Alignment.Center) { Yazi("‹", 28.sp, K7) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { tasiSec(n) }) {
                Yazi("${k?.simge ?: ""} ${k?.ad ?: ""}".trim().uppercase(java.util.Locale("tr")), 13.5.sp, K7, r.soluk, tekSatir = true)
                Yazi(zamanYaz(n.guncelleme).let { if (it.isEmpty()) "yeni not" else "kaydedildi · $it" }, 12.5.sp, renk = r.soluk, tekSatir = true)
            }
            if (n.sabit) Yazi("📌", 20.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            BasicTextField(baslik, { baslik = it.replace("\n", " ").take(120); yaz() }, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                textStyle = TextStyle(fontSize = 24.sp, fontWeight = K8, color = r.yazi, lineHeight = 30.sp), cursorBrush = SolidColor(r.marka),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { try { odak.requestFocus() } catch (_: Exception) {} }),
                decorationBox = { ic -> Box { if (baslik.isEmpty()) Yazi("Başlık", 24.sp, K8, r.soluk); ic() } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (n.tamam) Box(Modifier.padding(bottom = 10.dp)) { Etiket("✓ Tamamlandı", r.yesilZ, r.yesil) }
                D.hatirlatmaYazi(v, n, Uyg.bugun())?.let { y -> Box(Modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(99.dp)).clickable { hatirlatmaFormu(n) }) { Etiket("$y · değiştir", r.markaZ, r.marka) } }
            }
            FotoIzgara(n)
            BasicTextField(yazi, { if (DefterSes.acik) DefterSes.birak(); yazi = it; yaz() }, Modifier.fillMaxWidth().heightIn(min = 200.dp).focusRequester(odak),
                textStyle = TextStyle(fontSize = 17.sp, color = r.yazi, lineHeight = 25.sp), cursorBrush = SolidColor(r.marka),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                decorationBox = { ic -> Box { if (yazi.isEmpty()) Yazi("Yazmaya başla… Ödevler, sayfa numaraları, uzun notlar.", 17.sp, renk = r.soluk); ic() } })
            MaddeListesi(n, maddeEkle) { maddeEkle = true }
            Spacer(Modifier.height(90.dp))
        }
        val dinle = DefterSes.acik
        Row(Modifier.align(Alignment.BottomEnd).padding(16.dp).clip(RoundedCornerShape(99.dp)).background(if (dinle) r.kirmizi else r.marka)
            .clickable { if (dinle) Ses.durdur() else DefterSes.baslat(yazi) { y -> yazi = y; yaz() } }.padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Yazi(if (dinle) "⏹" else "🎤", 18.sp, K8, Color.White); Spacer(Modifier.width(6.dp))
            Yazi(if (dinle) "Dinliyorum… bitir" else "Sesle yaz", 14.5.sp, K8, Color.White)
        }
        }
        Row(Modifier.fillMaxWidth().background(r.kart).navigationBarsPadding().imePadding().padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            AracDugme("📷", "Foto") { fotoMenu(n) }
            AracDugme("☑", "Madde", maddeEkle) { maddeEkle = true }
            AracDugme("⏰", "Hatırlat", D.hatirlatmaYazi(v, n, Uyg.bugun()) != null) { hatirlatmaFormu(n) }
            AracDugme("📌", if (n.sabit) "Sabit" else "Sabitle", n.sabit) {
                Uyg.degistir(if (n.sabit) "Sabitleme kaldırıldı" else "📌 Sabitlendi, listede en üstte durur") { D.sabitle(Uyg.v, id) }
            }
            AracDugme("✓", if (n.tamam) "Bitti" else "Bitirdim", n.tamam) {
                val yeni = !n.tamam
                Uyg.degistir(if (yeni) "Tamamlandı ✓" else "Tamamlandı işareti kalktı") { D.tamamla(Uyg.v, id, yeni, Defter.simdi()) }
            }
            AracDugme("⋯", "Diğer") { notMenusu(n) }
        }
    }
}

@Composable
fun RowScope.AracDugme(simge: String, ad: String, secili: Boolean = false, fn: () -> Unit) {
    val r = rk
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (secili) r.markaZ else Color.Transparent).clickable(onClick = fn).padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Yazi(simge, 20.sp); Yazi(ad, 11.5.sp, K7, if (secili) r.marka else r.soluk, tekSatir = true)
    }
}

/** Notun hatırlatması: gün ve saat seçilir; o saatte "deftere bak" bildirimi gelir. */
fun hatirlatmaFormu(n: DNot) = Uyg.ac {
    val c = androidx.compose.ui.platform.LocalContext.current
    val v = Uyg.v; val b = Uyg.bugun()
    val h = D.hatirlatma(v, n)
    val ilk = h?.tarih?.takeIf { it >= b } ?: M.gunEkle(b, 1)
    var gun by remember { mutableStateOf(if (ilk == b) "bugun" else if (ilk == M.gunEkle(b, 1)) "yarin" else "sec") }
    var secTarih by remember { mutableStateOf(ilk) }
    var saat by remember { mutableStateOf(h?.saat ?: "19:00") }
    var gecti by remember { mutableStateOf(false) }
    SheetBaslik("⏰ Hatırlat", "Seçtiğin saatte \"${D.baslik(n)} · deftere bak\" bildirimi gelir. Takvimde ve Bugün ekranında da görünür.")
    Spacer(Modifier.height(10.dp))
    Etiketli("Hangi gün?") {
        Secimler {
            Secim(gun == "bugun", "Bugün") { gun = "bugun"; gecti = false }
            Secim(gun == "yarin", "Yarın") { gun = "yarin"; gecti = false }
            Secim(gun == "sec", if (gun == "sec") "📅 ${M.kisaTarih(secTarih)}" else "📅 Gün seç") { gun = "sec"; tarihSec(c, secTarih, b) { secTarih = it; gecti = false } }
        }
    }
    Etiketli("Kaçta?") { SaatSec(saat) { saat = it; gecti = false } }
    if (gecti) Yazi("Bu saat geçti. Başka bir saat ya da gün seç.", 13.5.sp, K7, rk.kirmizi, Modifier.padding(bottom = 10.dp))
    Dugme(if (h == null) "Hatırlatmayı kur" else "Hatırlatmayı güncelle") {
        val t = when (gun) { "bugun" -> b; "yarin" -> M.gunEkle(b, 1); else -> secTarih }
        if (M.saatMs(t, saat) <= System.currentTimeMillis()) { gecti = true; return@Dugme }
        Uyg.kapat()
        Defter.kaydetBekleyen()
        Uyg.degistir("⏰ ${gunAdi(t)} ${saat}'de hatırlatacağım") { D.hatirlatmaKur(Uyg.v, n.id, t, saat) }
    }
    if (h != null) {
        Spacer(Modifier.height(10.dp))
        Dugme("Hatırlatmayı kaldır", tur = Tur.TEHLIKE) { Uyg.kapat(); Uyg.degistir("Hatırlatma kaldırıldı") { D.hatirlatmaSil(Uyg.v, n.id) } }
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

@Composable
fun MaddeListesi(n: DNot, ekleAcik: Boolean, ekleAc: () -> Unit) {
    Uyg.surum
    val r = rk
    if (n.maddeler.isEmpty() && !ekleAcik) return
    val (b, t) = D.maddeSayisi(n)
    Spacer(Modifier.height(16.dp))
    Yazi(if (t > 0) "☑ MADDELER · $b/$t" else "☑ MADDELER", 12.5.sp, K8, r.soluk, Modifier.padding(bottom = 6.dp))
    for (m in n.maddeler.toList()) key(m.id) { MaddeSatir(n, m) }
    if (ekleAcik) YeniMadde(n)
    else Yazi("＋ Madde ekle", 15.sp, K7, r.marka, Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = ekleAc).padding(6.dp, 10.dp))
}

@Composable
fun MaddeSatir(n: DNot, m: DMadde) {
    Uyg.surum
    val r = rk
    var y by remember(m.id, Defter.disDegisim) { mutableStateOf(m.yazi) }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(if (m.tamam) r.yesil else r.zemin2)
            .border(1.5.dp, if (m.tamam) r.yesil else r.cizgi, RoundedCornerShape(9.dp))
            .clickable { Uyg.degistir { D.maddeIsaretle(Uyg.v, n.id, m.id, Defter.simdi()) } }, contentAlignment = Alignment.Center) {
            if (m.tamam) Yazi("✓", 16.sp, K8, Color.White)
        }
        Spacer(Modifier.width(10.dp))
        BasicTextField(y, { s -> y = s.replace("\n", " ").take(300); if (y.isNotBlank()) { D.maddeYaz(Uyg.v, n.id, m.id, y, Defter.simdi()); Defter.degisti() } },
            Modifier.weight(1f), cursorBrush = SolidColor(r.marka),
            textStyle = TextStyle(fontSize = 16.sp, color = if (m.tamam) r.soluk else r.yazi, textDecoration = if (m.tamam) TextDecoration.LineThrough else null))
        Box(Modifier.size(36.dp).clip(CircleShape).clickable { Uyg.degistir("Madde silindi") { D.maddeSil(Uyg.v, n.id, m.id, Defter.simdi()) } },
            contentAlignment = Alignment.Center) { Yazi("✕", 14.sp, K7, r.soluk) }
    }
}

@Composable
fun YeniMadde(n: DNot) {
    val r = rk
    var y by remember { mutableStateOf("") }
    val odak = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(200); try { odak.requestFocus() } catch (_: Exception) {} }
    fun ekle() { val t = y.trim(); if (t.isNotEmpty()) { y = ""; Uyg.degistir { D.maddeEkle(Uyg.v, n.id, t, Defter.simdi()) } } }
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).border(1.5.dp, r.marka, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { Yazi("＋", 16.sp, K8, r.marka) }
        Spacer(Modifier.width(10.dp))
        BasicTextField(y, { y = it.replace("\n", "").take(300) }, Modifier.weight(1f).focusRequester(odak), singleLine = true, cursorBrush = SolidColor(r.marka),
            textStyle = TextStyle(fontSize = 16.sp, color = r.yazi),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { ekle() }),
            decorationBox = { ic -> Box { if (y.isEmpty()) Yazi("Madde yaz, Enter'a bas…", 16.sp, renk = r.soluk); ic() } })
        if (y.isNotBlank()) Box(Modifier.size(36.dp).clip(CircleShape).background(r.marka).clickable { ekle() }, contentAlignment = Alignment.Center) { Yazi("✓", 15.sp, K8, Color.White) }
    }
}

fun notMenusu(n: DNot) = Uyg.ac {
    SheetBaslik(D.baslik(n))
    Secenek("📤", "Paylaş", "WhatsApp, e-posta…" + if (n.fotolar.isNotEmpty()) " (yazı ve fotoğraflar)" else "") {
        Uyg.kapat(); Defter.kaydetBekleyen()
        val g = D.not(Uyg.v, n.id) ?: return@Secenek
        if (g.fotolar.isEmpty()) Ekran.notPaylas(D.paylasMetni(Uyg.v, g), emptyList()) else paylasSec(g)
    }
    if (!Verki.sunucu && n.fotolar.isNotEmpty()) Secenek("🦉", "Fotoğraftaki yazıyı nota ekle", "Verki okur, yazıya çevirir") { fotoOkuSor(n) }
    Secenek("📂", "Başka kategoriye taşı", "Şu an: ${D.kategori(Uyg.v, n.kategori)?.ad ?: "Genel"}") { tasiSec(n) }
    Secenek("🗑️", "Notu sil", "Silinenler'de 30 gün durur", renk = rk.kirmizi) {
        Uyg.kapat()
        Uyg.degistir("Not silindi · Silinenler'de 30 gün durur") { Defter.kaydetBekleyen(); D.sil(Uyg.v, n.id, Defter.simdi()) }
    }
}

fun fotoOkuSor(n: DNot) = Uyg.ac {
    if (!GeminiAnahtar.var_()) {
        SheetBaslik("Önce Verki'yi bağla", "Fotoğrafı okuyabilmem için Verki'ye kendi Gemini anahtarını eklemen gerekiyor.")
        Dugme("Verki'yi bağla") { anahtarFormu() }
        Spacer(Modifier.height(10.dp)); Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
        return@ac
    }
    val adet = minOf(5, n.fotolar.size)
    SheetBaslik("🦉 Fotoğraftaki yazıyı ekleyeyim mi?", "Notun ${if (n.fotolar.size > 5) "ilk 5" else "$adet"} fotoğrafı senin anahtarınla Google Gemini'ye gider, yazıya çevrilir ve notun sonuna eklenir.")
    Rehber("🔒 Öğrenci adı, yüzü ya da kişisel bilgisi görünen fotoğrafları gönderme (KVKK).")
    Spacer(Modifier.height(14.dp))
    Dugme("Evet, oku") { Uyg.kapat(); fotoOku(n.id) }
    Spacer(Modifier.height(10.dp)); Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

fun fotoOku(id: String) {
    Defter.kaydetBekleyen()
    val n = D.not(Uyg.v, id) ?: return
    val dosyalar = DefterDosya.yedekFotolari(Veri(defterNotlar = mutableListOf(n))).take(5)
    if (dosyalar.isEmpty()) { Uyg.goster("Fotoğraf bulunamadı"); return }
    Uyg.goster("🦉 Verki fotoğrafı okuyor…")
    Thread {
        val (kod, metin) = try { VerkiYerel.fotoOku(dosyalar) } catch (_: Throwable) { -1 to null }
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            val hala = D.not(Uyg.v, id)
            if (metin != null && (hala == null || hala.silindi != null)) Uyg.goster("Not silinmiş, yazıyı ekleyemedim")
            else if (metin != null) {
                if (DefterSes.acik) DefterSes.birak()
                Uyg.degistir("🦉 Fotoğraftaki yazıyı notun sonuna ekledim") {
                    D.not(Uyg.v, id)?.let { x -> D.notYaz(Uyg.v, id, x.baslik, x.yazi.trimEnd() + (if (x.yazi.isBlank()) "" else "\n\n") + "📷 Fotoğraftan:\n" + metin.trim(), System.currentTimeMillis()) }
                }
                Defter.disDegisim++
            } else Uyg.goster(when (kod) {
                VerkiYerel.ANAHTAR_GECERSIZ -> "Gemini anahtarın çalışmıyor. Ayarlar'dan yeniden bağla"
                429 -> "Bugünkü ücretsiz hakkın doldu, yarın tekrar dene"
                -1 -> "İnternet yok ya da zayıf, okuyamadım"
                else -> "Fotoğrafı okuyamadım, biraz sonra tekrar dene"
            })
        }
    }.start()
}

fun paylasSec(n: DNot) = Uyg.ac {
    SheetBaslik("Ne paylaşılsın?")
    Secenek("📝", "Yalnız yazı") { Uyg.kapat(); Ekran.notPaylas(D.paylasMetni(Uyg.v, n), emptyList()) }
    Secenek("🖼️", "Yazı ve ${n.fotolar.size} fotoğraf") { Uyg.kapat(); Ekran.notPaylas(D.paylasMetni(Uyg.v, n), DefterDosya.yedekFotolari(Veri(defterNotlar = mutableListOf(n)))) }
}

fun tasiSec(n: DNot) = Uyg.ac {
    SheetBaslik("Hangi kategoriye?", "Not seçtiğin kategoriye taşınır.")
    for (k in D.kategoriler(Uyg.v)) Secenek(k.simge, k.ad, if (k.id == n.kategori) "şu an burada" else null) {
        Uyg.kapat()
        if (k.id != n.kategori) { Uyg.degistir("${k.ad} kategorisine taşındı") { D.tasi(Uyg.v, n.id, k.id) }; Defter.kat = k.id }
    }
}

/** Not yazarken mikrofon: Verki'nin ses tanıyıcısını kullanır, sözler notun yazısına gider. */
object DefterSes {
    var acik by mutableStateOf(false)
    private var taban = ""
    private var hedef: ((String) -> Unit)? = null
    fun baslat(mevcut: String, yaz: (String) -> Unit) {
        if (acik) { Ses.durdur(); return }
        if (Verki.dinliyor) Ses.durdur()
        taban = mevcut; hedef = yaz; acik = true
        Ses.baslat()
    }
    /** Yalnız yazılacak yeri bağlar; başlangıç yazısı (taban) dinleme boyunca değişmez, sözler iki kez yazılmaz. */
    fun bagla(yaz: (String) -> Unit) { hedef = yaz }
    /** Yalnız deneme: tanıyıcıyı açmadan açık nota bağlanır. */
    fun denemeBaslat() { taban = Defter.notId?.let { D.not(Uyg.v, it)?.yazi } ?: ""; acik = true }
    fun ara(m: String) { hedef?.invoke(D.sesEkle(taban, m)) }
    fun birak() { if (acik) Ses.durdur(); hedef = null }
    fun bitti(h: String?) {
        acik = false; Verki.dinliyor = false; hedef = null
        when {
            h == null || h.isEmpty() -> {}
            h == "izin" -> Uyg.goster("Mikrofon izni verilmedi. Ayarlar'dan izin verebilirsin")
            h == "yok" -> Uyg.goster("Bu telefonda ses tanıma bulunamadı")
            Regex("^hata(1|2|4|11)$").matches(h) -> Uyg.goster("İnternet yok ya da zayıf, sesini yazıya çeviremedim")
            else -> Uyg.goster("Sesini tam alamadım, tekrar dener misin?")
        }
    }
}

/** Defter fotoğraf dosyaları: yalnız iPlan'ın kendi klasöründe (filesDir/defter), galeriye karışmaz. */
object DefterDosya {
    private const val EN = 1600 // en uzun kenar: tahtadaki yazı net, dosya ~300 KB
    fun klasor() = java.io.File(Uyg.baglam.filesDir, "defter").apply { mkdirs() }
    /** Fotoğraf eklenmekte olan notlar (o arada boş diye silinmesin). */
    val isleniyor = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    fun sil(adlar: List<String>) { for (a in adlar.mapNotNull { Yedek.guvenliAd(it) }) try { java.io.File(klasor(), a).delete(); onbellekSil(a) } catch (_: Exception) {} }
    fun yedekFotolari(v: Veri): List<java.io.File> = v.defterNotlar.flatMap { it.fotolar }.distinct().mapNotNull { Yedek.guvenliAd(it) }.map { java.io.File(klasor(), it) }.filter { it.isFile }
    /** Hiçbir notun kullanmadığı, 1 saatten eski dosyaları siler (yalnız açılışta). */
    fun sahipsizTemizle(v: Veri) {
        val k = klasor(); val adlar = k.list()?.toList() ?: return
        val sinir = System.currentTimeMillis() - 3_600_000
        sil(D.sahipsizFotolar(v, adlar).filter { java.io.File(k, it).lastModified() < sinir })
    }

    /** Fotoğrafları arka planda küçültüp nota ekler. kaynaklar: her biri dosyayı yeniden açan bir işlev. */
    fun ekle(id: String, kaynaklar: List<() -> java.io.InputStream?>, sonra: () -> Unit = {}) {
        Uyg.goster(if (kaynaklar.size > 1) "${kaynaklar.size} fotoğraf ekleniyor…" else "Fotoğraf ekleniyor…")
        isleniyor += id
        Thread {
            val adlar = mutableListOf<String>(); var bozuk = 0
            for (k in kaynaklar) { val a = try { kucult(k) } catch (_: Throwable) { null }; if (a != null) adlar += a else bozuk++ }
            try { sonra() } catch (_: Exception) {}
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                isleniyor -= id
                if (D.not(Uyg.v, id) == null) { sil(adlar); Uyg.goster("Not bulunamadı, fotoğraf eklenmedi"); return@post }
                val t = System.currentTimeMillis()
                var eklenen = listOf<String>()
                Uyg.degistir(null, false) { eklenen = adlar.filter { D.fotoEkle(Uyg.v, id, it, t) } }
                sil(adlar - eklenen.toSet())
                if (Uyg.ekran != "defterNot" || Defter.notId != id) Defter.notAc(id)
                Uyg.goster(when {
                    eklenen.isEmpty() && bozuk > 0 -> "Fotoğraf açılamadı"
                    eklenen.isEmpty() -> "Bu not dolu (en fazla ${D.FOTO_SINIR} fotoğraf)"
                    eklenen.size < adlar.size -> "${eklenen.size} fotoğraf eklendi, not doldu (en fazla ${D.FOTO_SINIR})"
                    eklenen.size == 1 -> "Fotoğraf eklendi 📷"
                    else -> "${eklenen.size} fotoğraf eklendi 📷"
                })
            }
        }.start()
    }

    /** Fotoğrafı doğru yöne çevirir, en uzun kenarı 1600 piksele indirir, JPEG olarak kaydeder. Dosya adını döner. */
    private fun kucult(ac: () -> java.io.InputStream?): String? {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (ac() ?: return null).use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= EN) s *= 2
        val ham = (ac() ?: return null).use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        val yon = try { (ac() ?: return null).use { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } } catch (_: Exception) { 1 }
        val m = android.graphics.Matrix()
        val oran = minOf(1f, EN.toFloat() / maxOf(ham.width, ham.height))
        if (oran < 1f) m.postScale(oran, oran)
        when (yon) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        }
        val bm = if (m.isIdentity) ham else android.graphics.Bitmap.createBitmap(ham, 0, 0, ham.width, ham.height, m, true).also { if (it !== ham) ham.recycle() }
        val ad = "f" + java.lang.Long.toString(System.currentTimeMillis(), 36) + (1000..9999).random() + ".jpg"
        java.io.FileOutputStream(java.io.File(klasor(), ad)).use { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it) }
        bm.recycle()
        return ad
    }

    // ---------- gösterim ----------
    private val onbellek = object : android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(24 shl 20) {
        override fun sizeOf(k: String, v: androidx.compose.ui.graphics.ImageBitmap) = v.width * v.height * 4
    }
    private fun onbellekSil(ad: String) { for (k in onbellek.snapshot().keys) if (k.startsWith("$ad@")) onbellek.remove(k) }
    fun onbellekte(ad: String, px: Int): androidx.compose.ui.graphics.ImageBitmap? = onbellek.get("$ad@$px")
    /** px: istenen en kısa kenar (küçük kare için ~360, tam ekran için 2000). */
    fun resim(ad: String, px: Int): androidx.compose.ui.graphics.ImageBitmap? {
        onbellek.get("$ad@$px")?.let { return it }
        val f = java.io.File(klasor(), ad); if (!f.isFile) return null
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, o)
        var s = 1
        while (minOf(o.outWidth, o.outHeight) / (s * 2) >= px) s *= 2
        val b = android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
        return b.asImageBitmap().also { onbellek.put("$ad@$px", it) }
    }
    fun kenar(f: java.io.File): Int { val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }; android.graphics.BitmapFactory.decodeFile(f.path, o); return maxOf(o.outWidth, o.outHeight) }
}

@Composable
fun FotoIzgara(n: DNot) {
    Uyg.surum
    val liste = n.fotolar.toList()
    if (liste.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((satir, parca) in liste.chunked(3).withIndex()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((j, ad) in parca.withIndex()) {
                val sira = satir * 3 + j
                key(ad) { FotoKare(ad, "Fotoğraf ${sira + 1}", Modifier.weight(1f).aspectRatio(1f)) { Defter.goruntu = n.id to sira } }
            }
            repeat(3 - parca.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
fun FotoKare(ad: String, aciklama: String, m: Modifier, fn: () -> Unit) {
    val r = rk
    val bm by produceState(DefterDosya.onbellekte(ad, 360), ad) {
        if (value == null) value = withContext(Dispatchers.IO) { try { DefterDosya.resim(ad, 360) } catch (_: Throwable) { null } }
    }
    Box(m.clip(RoundedCornerShape(14.dp)).background(r.zemin2).clickable(onClick = fn), contentAlignment = Alignment.Center) {
        val b = bm
        if (b != null) Image(b, aciklama, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Yazi("📷", 22.sp)
    }
}

/** Tam ekran fotoğraf: iki parmakla ya da çift dokunuşla büyütülür, oklarla geçilir. */
@Composable
fun FotoGoster(id: String, i0: Int) {
    Uyg.surum
    val n = D.not(Uyg.v, id)
    if (n == null || n.fotolar.isEmpty()) { LaunchedEffect(Unit) { Defter.goruntu = null }; return }
    val i = i0.coerceIn(0, n.fotolar.size - 1)
    val ad = n.fotolar[i]
    var olcek by remember(ad) { mutableFloatStateOf(1f) }
    var kay by remember(ad) { mutableStateOf(Offset.Zero) }
    val bm by produceState(DefterDosya.onbellekte(ad, 2000), ad) {
        if (value == null) value = withContext(Dispatchers.IO) { try { DefterDosya.resim(ad, 2000) } catch (_: Throwable) { null } }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)
        .pointerInput(ad) { detectTransformGestures { _, pan, zoom, _ -> olcek = (olcek * zoom).coerceIn(1f, 6f); kay = if (olcek <= 1f) Offset.Zero else kay + pan } }
        .pointerInput(ad) { detectTapGestures(onDoubleTap = { olcek = if (olcek > 1f) 1f else 2.5f; kay = Offset.Zero }) }) {
        val b = bm
        if (b != null) Image(b, "Büyük fotoğraf ${i + 1}", Modifier.fillMaxSize().graphicsLayer { scaleX = olcek; scaleY = olcek; translationX = kay.x; translationY = kay.y },
            contentScale = ContentScale.Fit)
        Row(Modifier.fillMaxWidth().background(Color(0x66000000)).statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Daire("✕") { Defter.goruntu = null }
            Yazi("${i + 1} / ${n.fotolar.size}", 16.sp, K8, Color.White, Modifier.weight(1f), ortala = true)
            Daire("🗑️") { fotoSilSor(id, ad) }
        }
        if (n.fotolar.size > 1) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Daire("‹", i > 0) { Defter.goruntu = id to i - 1 }
            Daire("›", i < n.fotolar.size - 1) { Defter.goruntu = id to i + 1 }
        }
    }
}

@Composable
fun Daire(yazi: String, etkin: Boolean = true, fn: () -> Unit) =
    Box(Modifier.size(52.dp).alpha(if (etkin) 1f else .3f).clip(CircleShape).background(Color(0x55FFFFFF)).clickable(enabled = etkin, onClick = fn), contentAlignment = Alignment.Center) {
        Yazi(yazi, 22.sp, K8, Color.White)
    }

fun fotoSilSor(id: String, ad: String) = Uyg.ac {
    SheetBaslik("Fotoğraf silinsin mi?", "Bu fotoğraf nottan ve telefondan silinir. Geri alınamaz.")
    Dugme("Evet, sil", tur = Tur.TEHLIKE) {
        Uyg.kapat()
        Uyg.degistir("Fotoğraf silindi", geriAlinir = false) { D.fotoCikar(Uyg.v, id, ad, Defter.simdi()) }
        DefterDosya.sil(listOf(ad))
        val kalan = D.not(Uyg.v, id)?.fotolar?.size ?: 0
        Defter.goruntu = if (kalan == 0) null else id to minOf(Defter.goruntu?.second ?: 0, kalan - 1)
    }
    Spacer(Modifier.height(10.dp))
    Dugme("Vazgeç", tur = Tur.SADE) { Uyg.kapat() }
}

fun fotoMenu(n: DNot) = Uyg.ac {
    val kalan = D.FOTO_SINIR - n.fotolar.size
    SheetBaslik("Fotoğraf ekle", "Bu notta ${n.fotolar.size} fotoğraf var (en fazla ${D.FOTO_SINIR}).")
    if (kalan <= 0) Rehber("Bu not doldu. Yeni fotoğraflar için yeni bir not aç.")
    else {
        Secenek("📷", "Fotoğraf çek", "Tahtayı, defteri, kitabı çek") { Uyg.kapat(); Ekran.fotoCek(n.id) }
        Secenek("🖼️", "Galeriden seç", "Birden fazla seçebilirsin") { Uyg.kapat(); Ekran.fotoSec(n.id) }
    }
}
