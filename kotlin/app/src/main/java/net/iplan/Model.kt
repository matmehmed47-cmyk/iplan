package net.iplan

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/*
 * iPlan'ın verisi. Web sürümüyle aynı JSON biçimi: eski yedekler ve veri.json olduğu gibi okunur.
 * Tarihler 'YYYY-MM-DD', saatler 'SS:DD' metni.
 */

@Serializable
data class Ayar(
    var ogle: String = "12:30",
    var aksam: String = "21:00",
    var eveDk: Int = 30,
    var gunlukSinir: Int = 3,
    var ozet: Boolean = true,
    var sabah: String = "08:30",
    var sabahAcik: Boolean = true,
    var pazarDinlenme: Boolean = true,
)

@Serializable
data class Degisim(var tarih: String = "", var eski: List<Int> = emptyList())

@Serializable
data class Aralik(var bas: String = "", var bit: String = "")

@Serializable
data class Gorev(
    var id: String = "",
    var ad: String = "",
    var dk: Int = 0,
    var gunler: List<Int> = emptyList(),
    var saat: String? = null,
    var ekSaatler: List<String> = emptyList(),
    var tekrarDk: Int = 0,
    var aciklama: String = "",
    var kisalmaz: Boolean = false,
    var aylikSinir: Int? = null,
    var baslangic: String? = null,
    var degisim: Degisim? = null,
)

@Serializable
data class Plan(
    var id: String = "",
    var ad: String = "",
    var simge: String = "⭐",
    var renk: String = "#7c5cff",
    var baslangic: String = "",
    var aktif: Boolean = true,
    var bitis: String? = null,
    var gorevler: MutableList<Gorev> = mutableListOf(),
    var durdu: String? = null,
    var duraklar: List<Aralik> = emptyList(),
)

@Serializable
data class Ornek(
    var id: String = "",
    var planId: String = "",
    var gorevId: String = "",
    var asil: String = "",
    var tarih: String? = null,
    var durum: String = "bekliyor",
    var bitis: String? = null,
    var ad: String? = null,
    var birikti: Int? = null,
)

@Serializable
data class Not(
    var id: String = "",
    var baslik: String = "",
    var tarih: String = "",
    var saat: String? = null,
    var tekrar: String = "yok",
    var istisna: List<String> = emptyList(),
    var aciklama: String = "",
    var hatirlat: Boolean = true,
    var onceden: List<Int>? = null,
    var bitis: String? = null,
    /** Defter notunun hatırlatmasıysa o notun kimliği */
    var defter: String? = null,
    /** Aynı günün diğer hatırlatma saatleri (ilk saat `saat`ta). "Yaptım" o günün hepsini susturur. */
    var ekSaatler: List<String> = emptyList(),
)

@Serializable
data class Ara(var neden: String = "diger", var bas: String = "", var bit: String? = null, var notSus: Boolean = false)

@Serializable
data class Eve(var tarih: String = "", var zaman: Long = 0)

@Serializable
data class Donus(var neden: String = "", var tarih: String = "")

@Serializable
data class Veri(
    var surum: Int = 1,
    var ad: String = "",
    var kurulum: Boolean = false,
    var ayar: Ayar = Ayar(),
    var planlar: MutableList<Plan> = mutableListOf(),
    var ornekler: MutableMap<String, Ornek> = mutableMapOf(),
    var notlar: MutableList<Not> = mutableListOf(),
    /** "notId|tarih" -> true (yapıldı) ya da "atla" (yapılmadı) */
    var notBitti: MutableMap<String, JsonPrimitive> = mutableMapOf(),
    var ara: Ara? = null,
    var aralar: List<Ara> = emptyList(),
    var eve: Eve? = null,
    var sonKontrol: String? = null,
    var olusturma: String = "",
    var gocler: MutableMap<String, Boolean> = mutableMapOf(),
    var aradanDondu: Donus? = null,
    var sonBirakilan: Int = 0,
    var sonYedek: String? = null,
    var cihaz: String? = null,
    var verkiGizlilik: Boolean = false,
    /** 2: defter de Verki'ye gittiği için uyarı bir kez daha gösterildi */
    var verkiGizlilikSurum: Int = 0,
    var ozetGizli: String? = null,
    /** Defter: kategoriler ve uzun notlar (fotoğraflar filesDir/defter/ klasöründe, burada yalnız dosya adları) */
    var defter: MutableList<DKategori> = mutableListOf(),
    var defterNotlar: MutableList<DNot> = mutableListOf(),
)

@Serializable
data class DKategori(var id: String = "", var ad: String = "", var simge: String = "📁", var renk: String = "#7c5cff")

@Serializable
data class DMadde(var id: String = "", var yazi: String = "", var tamam: Boolean = false)

@Serializable
data class DNot(
    var id: String = "",
    var kategori: String = "genel",
    var baslik: String = "",
    var yazi: String = "",
    var maddeler: MutableList<DMadde> = mutableListOf(),
    var fotolar: MutableList<String> = mutableListOf(),
    var sabit: Boolean = false,
    var tamam: Boolean = false,
    var olusturma: Long = 0,
    var guncelleme: Long = 0,
    /** Silinenler kutusuna atıldığı an (30 gün sonra kalıcı silinir) */
    var silindi: Long? = null,
    /** Bağlı takvim hatırlatmasının (Not) kimliği */
    var hatirlatma: String? = null,
)

val JSON = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
    isLenient = true
}

fun Veri.kopya(): Veri = JSON.decodeFromString(Veri.serializer(), JSON.encodeToString(Veri.serializer(), this))
private val GUZEL = Json(JSON) { prettyPrint = true }
fun Veri.yazi(guzel: Boolean = false): String = (if (guzel) GUZEL else JSON).encodeToString(Veri.serializer(), this)
fun veriOku(s: String): Veri? = try {
    val e = JSON.parseToJsonElement(s)
    if (e !is kotlinx.serialization.json.JsonObject || e["ayar"] == null || e["planlar"] !is kotlinx.serialization.json.JsonArray) null
    else JSON.decodeFromJsonElement(Veri.serializer(), e)
} catch (_: Exception) { null }

val DOGRU = JsonPrimitive(true)
val ATLA = JsonPrimitive("atla")
