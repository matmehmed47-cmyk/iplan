package net.iplan

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File

/** Telefonla ilgili işler: dış bağlantı, paylaşma, dosya seçme. Etkin pencere üzerinden çalışır. */
object Ekran {
    var etkin: AnaEkran? = null
    var onde = false
    fun disAc(u: String) { etkin?.ayarAc(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
    fun paylas(ad: String, metin: String) { etkin?.paylas(ad, metin) }
    fun dosyaSec() { etkin?.dosyaSec() }
    fun fotoCek(id: String) { etkin?.fotoCek(id) }
    fun fotoSec(id: String) { etkin?.fotoSec(id) }
    fun yedekZip(ad: String, json: String, fotolar: List<File>) { etkin?.yedekZip(ad, json, fotolar) }
    fun notPaylas(metin: String, fotolar: List<File>) { etkin?.notPaylas(metin, fotolar) }
}

/** Bildirim izinleri: durum ve ayar ekranları. */
object Izin {
    var surum by mutableIntStateOf(0)
    private fun c() = Uyg.baglam
    fun bildirim(): Boolean {
        val izin = Build.VERSION.SDK_INT < 33 || c().checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val nm = c().getSystemService(android.app.NotificationManager::class.java)
        return izin && nm.areNotificationsEnabled() && (nm.getNotificationChannel(Bildirim.KANAL)?.importance ?: 1) != android.app.NotificationManager.IMPORTANCE_NONE
    }
    fun kanalKapali(): Boolean {
        val nm = c().getSystemService(android.app.NotificationManager::class.java)
        return nm.areNotificationsEnabled() && nm.getNotificationChannel(Bildirim.KANAL)?.importance == android.app.NotificationManager.IMPORTANCE_NONE
    }
    fun tamAlarm() = Alarmlar.tamAlarmVar(c())
    fun pil() = (c().getSystemService(android.content.Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c().packageName)
    @Composable
    fun sorunVar(): Boolean { surum; return try { !(bildirim() && tamAlarm() && pil()) } catch (_: Exception) { false } }
    fun sorunMetni(): String = when {
        kanalKapali() -> "Hatırlatmalar kanalı kapalı, bildirim gelmez."
        !bildirim() -> "Bildirimler kapalı, hatırlatma alamazsın."
        !tamAlarm() -> "Tam saatli alarm izni kapalı, hatırlatmalar gecikebilir."
        else -> "Pil tasarrufu iPlan'ı uyutabilir, hatırlatmalar gelmeyebilir."
    }
}

/** Sesle yazma: Android'in konuşma tanıması, tr-TR, sessizlikte yeniden başlayan sürekli dinleme. */
object Ses {
    fun baslat() { Ekran.etkin?.sesBasla() }
    fun durdur() { Ekran.etkin?.sesDurdur() }
}

val MARKA_REHBER: Map<String, Pair<String, List<String>>> = run {
    val tecno = "Tecno" to listOf("Aşağıdaki \"Otomatik başlatma\" düğmesine bas.", "Listede iPlan'ı bul ve anahtarını aç.",
        "Telefon Yöneticisi (Phone Master) açılırsa: Uygulama başlatma yönetimi → iPlan → \"Otomatik başlat\", \"İkincil başlatma\" ve \"Arka planda çalış\" açık olsun.",
        "Son olarak son uygulamalar ekranında iPlan'ı aşağı çekip kilitle (🔒).", "Phone Master'daki \"Hızlandır / Temizle\" iPlan'ı kapatır: Ayarlarından iPlan'ı beyaz listeye (hariç tutulanlara) ekle.")
    val xiaomi = "Xiaomi" to listOf("\"Otomatik başlatma\" düğmesine bas, iPlan'ı aç.", "Ayarlar → Uygulamalar → iPlan → Pil tasarrufu → \"Kısıtlama yok\" seç.", "Son uygulamalarda iPlan'ı aşağı çekip kilitle (🔒).")
    val oppo = "Oppo / Realme" to listOf("Ayarlar → Pil → Daha fazla ayar → Uygulama hızlı dondurma: iPlan kapalı olsun.", "Ayarlar → Uygulamalar → iPlan → Pil kullanımı: \"Arka planda çalışmasına izin ver\" açık.")
    val huawei = "Huawei / Honor" to listOf("Ayarlar → Pil → Uygulama başlatma → iPlan.", "Otomatik yönetimi kapat, üç seçeneği de aç.")
    linkedMapOf("tecno" to tecno, "infinix" to tecno, "itel" to tecno, "xiaomi" to xiaomi, "redmi" to xiaomi, "poco" to xiaomi,
        "samsung" to ("Samsung" to listOf("Ayarlar → Pil → Arka plan kullanım sınırları.", "\"Hiç uyumayan uygulamalar\" listesine iPlan'ı ekle.", "iPlan \"Uyuyan uygulamalar\" listesindeyse oradan çıkar.")),
        "oppo" to oppo, "realme" to oppo, "huawei" to huawei, "honor" to huawei)
}

@Composable
fun IzinPaneli() {
    Izin.surum
    val r = rk
    val e = Ekran.etkin
    @Composable
    fun satir(simge: String, ad: String, alt: String, tamam: Boolean, fn: () -> Unit) =
        AyarSatir(simge, ad, alt) {
            if (tamam) Box(Modifier.clip(RoundedCornerShape(99.dp)).background(r.yesilZ).padding(10.dp, 6.dp)) { Yazi("✓ Açık", 13.sp, K8, r.yesil) }
            else Dugme("Aç", tam = false, kucuk = true) { fn() }
        }
    satir("🔔", "Bildirim izni", "Hatırlatmaların gelmesi için", Izin.bildirim()) { e?.bildirimIste() }
    Cizgi()
    satir("⏰", "Tam saatinde hatırlatma", "Bildirim geç kalmasın", Izin.tamAlarm()) { e?.tamAlarmAc() }
    Cizgi()
    satir("🔋", "Pil kısıtlaması yok", "Telefon iPlan'ı uyutmasın", Izin.pil()) { e?.pilAc() }
    val marka = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
    val rehber = MARKA_REHBER.entries.find { marka.contains(it.key) }?.value
    if (rehber != null) Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(r.zemin2).padding(14.dp)) {
        Yazi("📱 ${rehber.first} telefonlar için ek ayar", 15.sp, K7)
        Kucuk("Bu marka pil tasarrufu için arka plandaki uygulamaları kapatabiliyor. Bir kere yapman yeter:")
        rehber.second.forEachIndexed { i, a -> Yazi("${i + 1}. $a", 14.5.sp, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(10.dp))
        Dugme("Otomatik başlatma ayarını aç", tur = Tur.IKINCIL) { if (e?.otoBaslatAc() != true) e?.uygulamaAyarAc() }
    }
    Spacer(Modifier.height(14.dp))
    Dugme("🔔 Deneme bildirimi gönder", tur = Tur.YESIL) {
        val c = Uyg.baglam
        Bildirim.hemen(c, "iPlan çalışıyor 🎉", "Bildirimler sorunsuz geliyor. Şimdi uygulamayı kapat; 1 dakika sonra bir tane daha gelecek.")
        Alarmlar.denemeKur(c)
        Uyg.goster("Bildirim gönderildi. Uygulamayı kapat, 1 dakika sonra bir tane daha gelecek.")
    }
}

// =====================================================================
// KURULUM
// =====================================================================
@Composable
fun Kurulum() {
    Uyg.surum
    val v = Uyg.v; val r = rk
    val adim = Uyg.kurulumAdim
    var ad by remember { mutableStateOf(v.ad) }
    Column(Modifier.fillMaxWidth().padding(top = 30.dp)) {
        @Composable
        fun ozellik(s: String, b: String, a: String) = Row(Modifier.padding(vertical = 8.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(r.markaZ), contentAlignment = Alignment.Center) { Yazi(s, 22.sp) }
            Spacer(Modifier.width(14.dp)); Column { Yazi(b, 16.sp, K8); Yazi(a, 14.sp, renk = r.soluk) }
        }
        @Composable
        fun noktalar() = Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i -> Box(Modifier.padding(horizontal = 4.dp).size(if (i == adim) 24.dp else 8.dp, 8.dp).clip(RoundedCornerShape(4.dp)).background(if (i <= adim) r.marka else r.cizgi)) }
        }
        when (adim) {
            0 -> {
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(gecis(r.marka, r.marka2)), contentAlignment = Alignment.Center) { Yazi("✓", 44.sp, K9, Color.White) }
                Spacer(Modifier.height(18.dp))
                Yazi("iPlan'a hoş geldin", 30.sp, K8)
                Yazi("Planlarını yaz, gününü unutma. Ben de sana zamanında hatırlatayım.", 16.sp, renk = r.soluk, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                ozellik("📅", "Ekle", "Alttaki ＋ ile ne yapacağını yaz, istediğin saatte bildirim gelsin.")
                ozellik("✅", "Planım", "Haftalık programın. Yaptıkça işaretle, kaçırdığını başka güne aktar.")
                ozellik("🔥", "Seri", "Her gün biraz. Hasta olduğunda ara ver, serin bozulmaz.")
                Spacer(Modifier.height(18.dp))
                Yazi("Sana nasıl hitap edeyim?", 14.sp, K7, r.soluk, Modifier.padding(bottom = 8.dp))
                Girdi(ad, "Adın") { ad = it.take(30) }
                Spacer(Modifier.height(14.dp))
                Kart(ic = PaddingValues(14.dp)) {
                    Yazi("📥 Eski iPlan'dan mı geçiyorsun?", 15.sp, K7)
                    Kucuk("Eski uygulamada Ayarlar → Yedek al de, sonra buradan o dosyayı seç. Bütün planların ve işaretlerin gelir.")
                    Spacer(Modifier.height(10.dp))
                    Dugme("Yedeği yükle", tur = Tur.IKINCIL) { Ekran.dosyaSec() }
                }
                noktalar()
                Dugme("Başlayalım") { Uyg.v.ad = ad.trim(); Uyg.kurulumAdim = 1; Uyg.kaydet() }
            }
            1 -> {
                Yazi("Hatırlatmalar 🔔", 30.sp, K8)
                Yazi("iPlan'ın işe yaraması için bildirimlerin zamanında gelmesi lazım. Kırmızı olanların yanındaki \"Aç\" düğmesine bas.", 16.sp, renk = r.soluk, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                Kart { IzinPaneli() }
                noktalar()
                Dugme("Devam") { Uyg.kurulumAdim = 2 }
            }
            else -> {
                val oe = M.plan(v, "oe")
                Yazi(if (oe != null) "Open English planın hazır 🇬🇧" else "Her şey hazır ✨", 30.sp, K8)
                Yazi(if (oe != null) "Konuştuğumuz program bu. Her gün 12:30'da hatırlatır, akşam 21:00'de \"Yaptın mı?\" diye sorar." else "Hatırlatmalar her gün 12:30'da ve akşam 21:00'de gelir. Saatleri Ayarlar'dan değiştirebilirsin.",
                    16.sp, renk = r.soluk, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp))
                if (oe != null) {
                    Kart {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Yazi(oe.simge, 30.sp); Spacer(Modifier.width(12.dp)); Column { Yazi(oe.ad, 18.sp, K8); Yazi("Günde 15-25 dakika", 14.sp, renk = r.soluk) }
                        }
                        oe.gorevler.forEach { g ->
                            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                                Yazi(g.ad, 15.sp, K7, modifier = Modifier.weight(1f))
                                Yazi("${g.gunler.joinToString(" · ") { M.KISA[it] }} · ${g.dk} dk", 13.5.sp, renk = r.soluk)
                            }
                        }
                    }
                    Kucuk("Pazar dinlenme günü. Günleri ve süreleri istediğin zaman \"Planım\" bölümünden değiştirebilirsin.")
                } else {
                    ozellik("✍️", "Kendi planını kur", "Spor, kitap, ders… \"Planım\" bölümünden bir plan yap; günlerini ve süresini sen seç.")
                    ozellik("📅", "Ya da sadece takvimi kullan", "Randevularını ve yapacaklarını yaz, saatinde hatırlatayım.")
                }
                noktalar()
                Dugme(if (oe != null) "Hadi başlayalım" else "Uygulamaya geç") { Uyg.degistir { Uyg.v.kurulum = true }; Uyg.ekran = if (oe != null) "ana" else "plan" }
            }
        }
    }
}

// =====================================================================
// ANA PENCERE
// =====================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Uygulama() {
    val r = rk
    val v = Uyg.v.also { Uyg.surum }
    val kaydir = rememberScrollState()
    val ekran = Uyg.ekran
    LaunchedEffect(ekran) { kaydir.scrollTo(0) }
    LaunchedEffect(Verki.mesajlar.size, Verki.bekliyor) { if (ekran == "verki") kaydir.animateScrollTo(kaydir.maxValue) }
    // Dakikada bir: gece yarısı geçtiyse günü çevir, "sıradaki iş" güncellensin
    LaunchedEffect(Unit) {
        var gun = Uyg.bugun()
        while (true) {
            delay(60_000)
            if (Uyg.tabaka != null) continue
            if (gun != Uyg.bugun()) { gun = Uyg.bugun(); Uyg.tazele() } else if (Uyg.ekran == "ana") Uyg.yenile()
        }
    }
    BackHandler(enabled = Defter.goruntu != null || Uyg.hikaye != null || Uyg.tabaka != null || (v.kurulum && ekran != "ana")) {
        when {
            Uyg.tabaka == null && Defter.goruntu != null -> Defter.goruntu = null
            Uyg.hikaye != null -> Uyg.hikaye = null
            Uyg.tabaka != null -> Uyg.kapat()
            else -> if (!Defter.geri()) Uyg.git("ana")
        }
    }
    Box(Modifier.fillMaxSize().background(r.zemin)) {
        Column(Modifier.fillMaxSize()) {
            val notSayfa = v.kurulum && ekran == "defterNot"
            if (notSayfa) DefterNotSayfa(Modifier.weight(1f))
            else Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(kaydir).statusBarsPadding().padding(horizontal = 16.dp).padding(bottom = if (v.kurulum && ekran != "verki") 110.dp else 20.dp)) {
                if (!v.kurulum) Kurulum()
                else when (ekran) {
                    "bugun" -> BugunSayfa()
                    "hafta" -> HaftaSayfa()
                    "takvim" -> TakvimSayfa()
                    "plan" -> PlanSayfa()
                    "ayarlar" -> AyarlarSayfa()
                    "verki" -> VerkiSayfa()
                    "defter" -> DefterSayfa()
                    "defterKat" -> DefterKatSayfa()
                    "defterSil" -> DefterSilSayfa()
                    else -> AnaSayfa()
                }
            }
            if (v.kurulum && ekran == "verki") Box(Modifier.navigationBarsPadding().imePadding()) { VerkiCubuk() }
        }
        val altMenu = v.kurulum && ekran != "verki" && ekran != "defterNot"
        if (altMenu) AltMenu(Modifier.align(Alignment.BottomCenter))
        Yudum(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (altMenu) 100.dp else 80.dp))
        val h = Uyg.hikaye
        AnimatedVisibility(h != null, enter = fadeIn(), exit = fadeOut()) { if (h != null) Hikaye(h.first, h.second) }
        Defter.goruntu?.let { FotoGoster(it.first, it.second) }
    }
    val icerik = Uyg.tabaka
    if (icerik != null) {
        val durum = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { Uyg.kapat() }, modifier = Modifier.statusBarsPadding(), sheetState = durum, containerColor = r.kart, contentColor = r.yazi,
            dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 14.dp).size(42.dp, 5.dp).clip(RoundedCornerShape(99.dp)).background(r.cizgi)) }) {
            key(Uyg.tabakaNo) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 26.dp).imePadding()) { icerik() }
            }
        }
    }
}

@Composable
fun AltMenu(modifier: Modifier) {
    val r = rk; val e = Uyg.ekran
    Box(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().align(Alignment.BottomCenter).background(r.kart.copy(alpha = .96f)).navigationBarsPadding().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MenuDugme(Modifier.weight(1f), "🏠", "Ana sayfa", e != "takvim") { Uyg.git("ana") }
            Spacer(Modifier.width(96.dp))
            MenuDugme(Modifier.weight(1f), "📅", "Takvim", e == "takvim") { if (Uyg.secGun == null) Uyg.secGun = Uyg.bugun(); Uyg.git("takvim") }
        }
        Box(Modifier.align(Alignment.TopCenter).navigationBarsPadding().padding(bottom = 34.dp).size(66.dp).shadow(10.dp, RoundedCornerShape(22.dp), spotColor = r.marka)
            .clip(RoundedCornerShape(22.dp)).background(gecis(r.marka, r.marka2))
            .clickable { val s = Uyg.secGun; ekleFormu(null, if (e == "takvim" && s != null && s >= Uyg.bugun()) s else Uyg.bugun()) }, contentAlignment = Alignment.Center) {
            Yazi("＋", 34.sp, K8, Color.White)
        }
    }
}

@Composable
fun MenuDugme(modifier: Modifier, simge: String, ad: String, acik: Boolean, fn: () -> Unit) {
    val r = rk
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = fn).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clip(RoundedCornerShape(99.dp)).background(if (acik) r.markaZ else Color.Transparent).padding(16.dp, 3.dp)) { Yazi(simge, 20.sp) }
        Yazi(ad, 13.sp, K7, if (acik) r.marka else r.soluk)
    }
}

@Composable
fun Yudum(modifier: Modifier) {
    val y = Uyg.yudum
    LaunchedEffect(y?.kimlik) { if (y != null) { delay(if (y.geriAl != null) 5000 else 3200); if (Uyg.yudum?.kimlik == y.kimlik) Uyg.yudum = null } }
    AnimatedVisibility(y != null, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        val son = remember { mutableStateOf(y) }
        if (y != null) son.value = y
        val g = son.value ?: return@AnimatedVisibility
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF1D2230)).padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Yazi(g.mesaj, 14.5.sp, K6, Color.White, Modifier.weight(1f))
            val geri = g.geriAl
            if (geri != null) Yazi("Geri al", 14.5.sp, K8, Color(0xFFB39BFF), Modifier.clip(RoundedCornerShape(10.dp)).clickable { Uyg.yudum = null; geri() }.padding(10.dp, 6.dp))
        }
    }
}

class AnaEkran : ComponentActivity() {
    private var arkaZaman = 0L
    private val dosyaSecici = registerForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u == null) return@registerForActivityResult
        val bas = try { contentResolver.openInputStream(u)?.use { it.readNBytesUyumlu(2) } } catch (_: Exception) { null }
        if (bas != null && Yedek.zipMi(bas)) { zipYedekOku(u); return@registerForActivityResult }
        // Yedek en çok 50 MB olabilir; daha büyüğü yedek değildir, belleği doldurup çökertmesin.
        val sinir = 50 * 1024 * 1024
        val b = try { contentResolver.openInputStream(u)?.use { it.readNBytesUyumlu(sinir + 1) } } catch (_: Exception) { null }
        when {
            b == null -> Uyg.goster("Dosya açılamadı")
            b.size > sinir -> Uyg.goster("Bu dosya çok büyük, iPlan yedeği olamaz")
            else -> yedekGeldi(String(b, Charsets.UTF_8))
        }
    }
    private val izinIste = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Izin.surum++ }
    private val mikIzin = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) sesBasla() else sesSon("izin") }
    /** Ses tanıyıcının sözleri: defterde not yazılıyorsa nota, değilse Verki'ye gider. */
    fun sesYaz(m: String) { if (DefterSes.acik) DefterSes.ara(m) else Verki.sesAra(m) }
    fun sesSon(h: String?) { if (DefterSes.acik) DefterSes.bitti(h) else Verki.sesBitti(h) }
    private val sesPencere = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { s ->
        val metin = if (s.resultCode == RESULT_OK) s.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "" else ""
        sesYaz(metin); sesBitir(null)
    }

    // ---------- Defter fotoğrafları ----------
    // Telefonun kendi kamerası çeker: iPlan'a kamera izni gerekmez. Bekleyen iş kaydedilir; telefon iPlan'ı kapatsa bile fotoğraf kaybolmaz.
    private fun tercih() = getSharedPreferences("a", MODE_PRIVATE)
    private val kamera = registerForActivityResult(ActivityResultContracts.TakePicture()) { tamam ->
        val p = tercih(); val id = p.getString("kameraNot", null); val yol = p.getString("kameraDosya", null)
        p.edit().remove("kameraNot").remove("kameraDosya").apply()
        if (id == null || yol == null) return@registerForActivityResult
        val f = File(yol)
        if (tamam && f.length() > 0) DefterDosya.ekle(id, listOf({ f.inputStream() })) { f.delete() } else f.delete()
    }
    private val galeri = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(D.FOTO_SINIR)) { liste ->
        val p = tercih(); val id = p.getString("galeriNot", null); p.edit().remove("galeriNot").apply()
        if (id == null || liste.isEmpty()) return@registerForActivityResult
        DefterDosya.ekle(id, liste.map { u -> { contentResolver.openInputStream(u) } })
    }
    fun fotoCek(id: String) {
        try {
            val f = File(File(cacheDir, "kamera").apply { mkdirs() }, "c${System.currentTimeMillis()}.jpg")
            tercih().edit().putString("kameraNot", id).putString("kameraDosya", f.path).commit()
            kamera.launch(FileProvider.getUriForFile(this, "$packageName.dosya", f))
        } catch (_: Exception) { tercih().edit().remove("kameraNot").remove("kameraDosya").apply(); Uyg.goster("Kamera açılamadı") }
    }
    fun fotoSec(id: String) {
        try {
            tercih().edit().putString("galeriNot", id).commit()
            galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: Exception) { tercih().edit().remove("galeriNot").apply(); Uyg.goster("Galeri açılamadı") }
    }
    /** Defter notunu paylaş: yazı, istenirse fotoğraflarıyla. */
    fun notPaylas(metin: String, fotolar: List<File>) {
        try {
            val i = if (fotolar.isEmpty()) Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, metin)
            else {
                val u = ArrayList(fotolar.map { FileProvider.getUriForFile(this, "$packageName.dosya", it) })
                Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").putParcelableArrayListExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, metin)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).also { x ->
                        val c = android.content.ClipData.newRawUri("", u[0]); for (k in 1 until u.size) c.addItem(android.content.ClipData.Item(u[k])); x.clipData = c
                    }
            }
            startActivity(Intent.createChooser(i, "Notu nereye göndereyim?"))
        } catch (_: Exception) { Uyg.goster("Paylaşılamadı") }
    }
    /** Fotoğraflı yedek: veriler + fotoğraflar tek .zip dosyasında. */
    fun yedekZip(ad: String, json: String, fotolar: List<File>) {
        Uyg.goster("Yedek hazırlanıyor…")
        Thread {
            val f = try { File(File(cacheDir, "paylas").apply { mkdirs() }, ad).also { z -> z.outputStream().use { Yedek.zipYaz(it, json, fotolar) } } } catch (_: Throwable) { null }
            runOnUiThread {
                if (f == null) { Uyg.goster("Yedek hazırlanamadı"); return@runOnUiThread }
                try {
                    val u = FileProvider.getUriForFile(this, "$packageName.dosya", f)
                    val i = Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, u)
                        .putExtra(Intent.EXTRA_SUBJECT, "iPlan yedeği").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(Intent.createChooser(i, "Yedeği nereye kaydedeyim?"))
                } catch (_: Exception) { Uyg.goster("Paylaşılamadı") }
            }
        }.start()
    }
    private fun zipYedekOku(u: Uri) {
        Uyg.goster("Yedek açılıyor…")
        Thread {
            val hedef = File(cacheDir, "yedek-foto")
            val json = try { contentResolver.openInputStream(u)?.use { Yedek.zipOku(it, hedef) } } catch (_: Throwable) { null }
            runOnUiThread { if (json == null) Uyg.goster("Bu dosya bir iPlan yedeği değil ya da bozuk") else yedekGeldi(json, hedef) }
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Önceki "Yedek al" paylaşımından kalan kopyayı sil (paylaşım çoktan bitti).
        try { File(cacheDir, "paylas").deleteRecursively() } catch (_: Exception) {}
        Ekran.etkin = this
        Bildirim.kanallar(this)
        val kurtarildi = Uyg.yukle(this)
        Verki.temizle()
        ekranAc(intent)
        setContent {
            TemaSagla(isSystemInDarkTheme()) { Uygulama() }
        }
        if (kurtarildi) Uyg.goster("Veri dosyan bozulmuştu. Bir önceki hâline döndürdüm ✓")
        if (Uyg.kayitKilit) veriOkunamadi()
    }

    private fun veriOkunamadi() = Uyg.ac {
        SheetBaslik("Verilerin okunamadı", "Telefondaki iPlan dosyası bozulmuş. Silmedim, kenarda duruyor. Elinde bir yedek dosyası varsa onu yükle. Yoksa sıfırdan başlayabilirsin.")
        Dugme("Yedek dosyası yükle") { Uyg.kayitKilit = false; Uyg.kapat(); Ekran.dosyaSec() }
        Spacer(Modifier.height(10.dp))
        Dugme("Sıfırdan başla", tur = Tur.SADE) { Uyg.kayitKilit = false; Uyg.kapat(); Uyg.tazele() }
    }

    private fun ekranAc(i: Intent?) {
        if (BuildConfig.DEBUG && i?.getBooleanExtra("demo", false) == true) { Uyg.demo(); Uyg.hikaye = null; Uyg.kapat() }
        val e = i?.getStringExtra("ekran")
        if (e != null && Uyg.v.kurulum) Uyg.git(if (e == "planlar") "plan" else e)
        // Defter hatırlatması: bildirime dokununca not açılır
        i?.getStringExtra("defternot")?.let { id -> i!!.removeExtra("defternot"); if (Uyg.v.kurulum) { val n = D.not(Uyg.v, id); if (n != null && n.silindi == null) { Defter.goruntu = null; Uyg.kapat(); Defter.notAc(id) } } }
        // Bildirimdeki "Gün seç": o iş için gün seçme ekranı açılır
        i?.getStringExtra("gunsec")?.let { id -> i!!.removeExtra("gunsec"); if (Uyg.v.kurulum) { val o = M.ornek(Uyg.v, id); if (o.durum == "bekliyor") gunSec(o) } }
        if (BuildConfig.DEBUG) when (i?.getStringExtra("ac")) {
            "rapor" -> ayRaporu(Uyg.bugun().take(7))
            "ozet" -> hikayeAc(M.yilOzeti(Uyg.v, M.tarihOku(Uyg.bugun()).year, Uyg.bugun()), "yil")
            "ekle" -> ekleFormu(null, Uyg.bugun())
            "planform" -> planFormu(M.plan(Uyg.v, "oe"))
            "anahtar" -> anahtarFormu()
            "ornekFoto" -> ornekFoto(i.getIntExtra("adet", 1))
            "yedekDene" -> yedekDene()
            // Yalnız deneme: başlığı verilen notu doğrudan açar (testin yanlış nota düşmemesi için)
            "notAc" -> Uyg.v.defterNotlar.find { it.silindi == null && it.baslik.startsWith(i.getStringExtra("baslik") ?: "\u0000") }?.let { Defter.goruntu = null; Uyg.kapat(); Defter.notAc(it.id) }
            // Yalnız deneme: ses tanıyıcıdan sözler gelmiş gibi açık nota yazdırır (gerçek yol: sesYaz/sesSon)
            "sesDene" -> if (DefterSes.acik || Defter.notId != null) {
                if (!DefterSes.acik) DefterSes.denemeBaslat()
                window.decorView.postDelayed({ sesYaz("öğretmen 80. sayfayı"); sesYaz("öğretmen 80. sayfayı da ödev verdi"); sesSon(null) }, 800)
            }
            "defterBildirim" -> Uyg.v.defterNotlar.find { it.baslik.startsWith("Sayfa 75") }?.let { n ->
                val h = D.hatirlatmaKur(Uyg.v, n.id, Uyg.bugun(), M.simdiSaat()) ?: return@let
                Uyg.yenile()
                M.alarmlar(Uyg.v, System.currentTimeMillis() - 60_000).let { d -> (0 until d.length()).map { d.getJSONObject(it) }.find { it.optString("defter") == n.id && it.optString("ids").contains(h.id) } }
                    ?.let { Bildirim.goster(this, it) }
            }
            "sabah" -> { val b = Uyg.bugun(); M.sabahAlarmi(Uyg.v, b, System.currentTimeMillis(), M.sabahIsleri(Uyg.v, b, b))?.let { Bildirim.goster(this, it) } }
        }
    }
    /** Yalnız deneme: tahta görünümlü bir fotoğraf üretir ve gerçek ekleme yolundan "Sayfa 75-76 ödevi" notuna ekler. */
    private fun ornekFoto(adet: Int) {
        val n = Uyg.v.defterNotlar.find { it.baslik.startsWith("Sayfa 75") } ?: return
        val f = File(File(cacheDir, "kamera").apply { mkdirs() }, "ornek.jpg")
        val bm = android.graphics.Bitmap.createBitmap(3000, 2000, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bm); c.drawColor(0xFF1E5631.toInt())
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 230f }
        c.drawText("Sayfa 75-76", 220f, 700f, p); c.drawText("1/2 + 1/4 = 3/4", 220f, 1250f, p)
        f.outputStream().use { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }; bm.recycle()
        DefterDosya.ekle(n.id, List(adet) { { f.inputStream() } })
    }
    /** Yalnız deneme: fotoğraflı yedeği yazar, geri açar, sonucu ekranda söyler. */
    private fun yedekDene() = Thread {
        val fot = DefterDosya.yedekFotolari(Uyg.v)
        val z = File(cacheDir, "deneme.zip"); z.outputStream().use { Yedek.zipYaz(it, Uyg.v.yazi(), fot) }
        val h = File(cacheDir, "deneme-acik"); val json = z.inputStream().use { Yedek.zipOku(it, h) }
        val tamam = json != null && veriOku(json) != null
        val acilan = h.listFiles()?.toList() ?: emptyList()
        val kenar = acilan.maxOfOrNull { DefterDosya.kenar(it) } ?: 0
        val ort = if (acilan.isEmpty()) 0 else acilan.sumOf { it.length() } / acilan.size / 1024
        runOnUiThread { Uyg.goster("Yedek denemesi: ${if (tamam) "veri tamam" else "veri YOK"} · ${acilan.size} fotoğraf · kenar $kenar · ortalama $ort KB") }
    }.start()

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); ekranAc(intent) }

    override fun onResume() {
        super.onResume()
        Ekran.etkin = this; Ekran.onde = true
        if (arkaZaman > 0 && System.currentTimeMillis() - arkaZaman > 10 * 60_000 && !Verki.bekliyor) Verki.temizle()
        arkaZaman = 0
        Izin.surum++
        Uyg.tazele()
    }
    override fun onPause() {
        super.onPause()
        Ekran.onde = false; arkaZaman = System.currentTimeMillis()
        Defter.kaydetBekleyen()
        if (Verki.dinliyor) sesDurdur()
    }
    override fun onDestroy() { if (Ekran.etkin === this) Ekran.etkin = null; dinleyici?.destroy(); super.onDestroy() }

    // ---------- ayarlar ----------
    fun ayarAc(i: Intent): Boolean = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
    fun uygulamaAyarAc(): Boolean = ayarAc(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    fun bildirimAyarAc() { ayarAc(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) || uygulamaAyarAc() }
    fun bildirimIste() {
        val p = getSharedPreferences("a", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED && !p.getBoolean("soruldu", false)) {
            p.edit().putBoolean("soruldu", true).apply()
            izinIste.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else bildirimAyarAc()
    }
    fun tamAlarmAc() { if (Build.VERSION.SDK_INT >= 31) ayarAc(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) || uygulamaAyarAc() }
    @SuppressLint("BatteryLife")
    // Google Play, "pil iyileştirmesini kapat" iznini (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) hatırlatma uygulamalarına çoğu zaman vermiyor.
    // Bu yüzden izin istemeden telefonun pil ayarı listesini açarız; olmazsa uygulamanın bilgi sayfasını.
    fun pilAc() {
        if (!ayarAc(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) ayarAc(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        else Uyg.goster("Listede iPlan'ı bul, \"Kısıtlama yok\" ya da \"İyileştirme\" kapalı yap")
    }
    fun otoBaslatAc(): Boolean {
        val adaylar = listOf(
            "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
            "com.transsion.phonemanager" to "com.itel.autobootmanager.activity.AutoBootMgrActivity",
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        )
        for ((p, s) in adaylar) if (ayarAc(Intent().setComponent(ComponentName(p, s)))) return true
        return false
    }
    fun paylas(ad: String, metin: String) {
        try {
            val klasor = File(cacheDir, "paylas").apply { mkdirs() }
            val f = File(klasor, ad); f.writeText(metin)
            val u = FileProvider.getUriForFile(this, "$packageName.dosya", f)
            val i = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, u)
                .putExtra(Intent.EXTRA_SUBJECT, "iPlan yedeği").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Yedeği nereye kaydedeyim?"))
        } catch (_: Exception) { Uyg.goster("Paylaşılamadı") }
    }
    fun dosyaSec() { try { dosyaSecici.launch("*/*") } catch (_: Exception) { Uyg.goster("Dosya seçici açılamadı") } }

    // ---------- ses ----------
    private var dinleyici: SpeechRecognizer? = null
    private var sesBirikmis = ""
    private fun birlestir(a: String, b: String) = listOf(a.trim(), b.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    private fun sesNiyet() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        .putExtra("android.speech.extra.ENABLE_FORMATTING", "quality")
        .putStringArrayListExtra("android.speech.extra.BIASING_STRINGS", ArrayList(Verki.ipuclari()))

    private fun sesServisi(): ComponentName? {
        val hepsi = try { packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0) } catch (_: Exception) { emptyList() }
        for (paket in listOf("com.google.android.googlequicksearchbox", "com.google.android.tts", "com.google.android.as"))
            hepsi.firstOrNull { it.serviceInfo.packageName == paket }?.let { return ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        return null
    }

    fun sesBasla() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { mikIzin.launch(Manifest.permission.RECORD_AUDIO); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            try { Verki.dinliyor = true; sesPencere.launch(sesNiyet()) } catch (_: Exception) { sesSon("yok") }
            return
        }
        sesBirikmis = ""; Verki.dinliyor = true
        dinleyici?.destroy()
        val servis = sesServisi()
        dinleyici = (if (servis != null) SpeechRecognizer.createSpeechRecognizer(this, servis) else SpeechRecognizer.createSpeechRecognizer(this)).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { Verki.dinliyor = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(r: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(t: Int, p: Bundle?) {}
                override fun onPartialResults(p: Bundle?) {
                    val k = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                    sesYaz(birlestir(sesBirikmis, k))
                }
                override fun onResults(p: Bundle?) {
                    val k = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                    sesBirikmis = birlestir(sesBirikmis, k)
                    sesYaz(sesBirikmis)
                    if (Verki.dinliyor) yenidenDinle() else sesBitir(null)
                }
                override fun onError(hata: Int) {
                    val sessiz = hata == SpeechRecognizer.ERROR_NO_MATCH || hata == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (Verki.dinliyor && sessiz) { yenidenDinle(); return }
                    sesBitir(if (sessiz || hata == SpeechRecognizer.ERROR_CLIENT) "" else if (hata == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) "izin" else "hata$hata")
                }
            })
            startListening(sesNiyet())
        }
    }
    private fun yenidenDinle() {
        window.decorView.postDelayed({ if (Verki.dinliyor) try { dinleyici?.startListening(sesNiyet()) } catch (_: Exception) { sesBitir("") } }, 50)
    }
    /** Kullanıcı ⏹'e bastı: son sözler gelsin diye tanıyıcıyı durdurur, sonuç gelince biter. */
    fun sesDurdur() {
        if (dinleyici == null) { sesBitir(null); return }
        Verki.dinliyor = false
        try { dinleyici?.stopListening() } catch (_: Exception) { sesBitir(null) }
        window.decorView.postDelayed({ if (dinleyici != null) sesBitir(null) }, 2500)
    }
    private fun sesBitir(hata: String?) {
        try { dinleyici?.destroy() } catch (_: Exception) {}
        dinleyici = null
        sesSon(hata?.ifEmpty { null })
    }

    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); enableEdgeToEdge() }
}

/** En çok n bayt okur (Android 8'de readNBytes yok). */
private fun java.io.InputStream.readNBytesUyumlu(n: Int): ByteArray {
    val cikti = java.io.ByteArrayOutputStream()
    val tampon = ByteArray(64 * 1024)
    while (cikti.size() < n) {
        val k = read(tampon, 0, minOf(tampon.size, n - cikti.size()))
        if (k < 0) break
        cikti.write(tampon, 0, k)
    }
    return cikti.toByteArray()
}
