package net.iplan

import java.util.Locale

/** Defter: kategoriler, uzun notlar, maddeler, sabitleme, Silinenler kutusu, arama. Ekrandan bağımsız saf mantık. */
object D {
    const val GENEL = "genel"
    const val SILINEN_GUN = 30
    const val FOTO_SINIR = 30
    val SIMGELER = listOf("📁", "📐", "📖", "🧪", "🌍", "🇬🇧", "💻", "🎨", "🎵", "⚽", "🏠", "💼", "💡", "❤️", "🛒", "✈️")
    val RENKLER = listOf("#7c5cff", "#3b6cf6", "#1c9a5e", "#e39a0c", "#e0559b", "#e5484d", "#0ea5b7", "#6b7280")
    private val TR = Locale("tr", "TR")
    private const val GUN_MS = 24L * 3600_000L

    private fun kimlik(on: String) = M.kimlik(on)

    /** Genel kategorisi her zaman vardır ve en baştadır. */
    fun kategoriler(v: Veri): List<DKategori> {
        if (v.defter.none { it.id == GENEL }) v.defter.add(0, DKategori(GENEL, "Genel", "🗂️", "#6b7280"))
        val g = v.defter.first { it.id == GENEL }
        return listOf(g) + v.defter.filter { it.id != GENEL }
    }
    fun kategori(v: Veri, id: String): DKategori? = kategoriler(v).find { it.id == id }

    fun kategoriEkle(v: Veri, ad: String, simge: String = "📁", renk: String = RENKLER[0]): DKategori? {
        val a = ad.trim().take(40)
        if (a.isEmpty()) return null
        kategoriler(v)
        v.defter.find { it.ad.equals(a, ignoreCase = true) }?.let { return it }
        val k = DKategori(kimlik("k"), a, simge.ifEmpty { "📁" }, renk.ifEmpty { RENKLER[0] })
        v.defter.add(k)
        return k
    }
    fun kategoriDuzenle(v: Veri, id: String, ad: String, simge: String, renk: String): Boolean {
        val k = kategori(v, id) ?: return false
        val a = ad.trim().take(40)
        if (a.isEmpty()) return false
        k.ad = a; k.simge = simge.ifEmpty { k.simge }; k.renk = renk.ifEmpty { k.renk }
        return true
    }
    /** Kategori silinince notları Genel'e taşınır, hiçbiri silinmez. Genel silinemez. */
    fun kategoriSil(v: Veri, id: String): Int {
        if (id == GENEL || kategori(v, id) == null) return -1
        var n = 0
        for (x in v.defterNotlar) if (x.kategori == id) { x.kategori = GENEL; n++ }
        v.defter.removeAll { it.id == id }
        return n
    }

    fun not(v: Veri, id: String): DNot? = v.defterNotlar.find { it.id == id }
    fun notEkle(v: Veri, kategori: String, simdi: Long, baslik: String = "", yazi: String = ""): DNot {
        val k = if (kategori(v, kategori) != null) kategori else GENEL
        val n = DNot(id = kimlik("d"), kategori = k, baslik = baslik.trim().take(120), yazi = yazi, olusturma = simdi, guncelleme = simdi)
        v.defterNotlar.add(n)
        return n
    }
    /** Yazı değiştiyse kaydeder; değişmediyse güncelleme zamanı da değişmez. */
    fun notYaz(v: Veri, id: String, baslik: String, yazi: String, simdi: Long): Boolean {
        val n = not(v, id) ?: return false
        val b = baslik.take(120)
        if (n.baslik == b && n.yazi == yazi) return false
        n.baslik = b; n.yazi = yazi; n.guncelleme = simdi
        hatirlatma(v, n)?.let { it.baslik = hatirlatmaBaslik(n) }
        return true
    }
    fun bosMu(n: DNot) = n.baslik.isBlank() && n.yazi.isBlank() && n.maddeler.isEmpty() && n.fotolar.isEmpty()
    fun tasi(v: Veri, id: String, kategori: String): Boolean {
        val n = not(v, id) ?: return false
        if (kategori(v, kategori) == null) return false
        n.kategori = kategori; return true
    }
    fun sabitle(v: Veri, id: String): Boolean { val n = not(v, id) ?: return false; n.sabit = !n.sabit; return n.sabit }
    /** Not bitince bağlı hatırlatma da "yapıldı" sayılır (bildirimi gelmez); geri alınca yeniden bekler. */
    fun tamamla(v: Veri, id: String, tamam: Boolean, simdi: Long) {
        val n = not(v, id) ?: return
        n.tamam = tamam; n.guncelleme = simdi
        hatirlatma(v, n)?.let { h -> val k = "${h.id}|${h.tarih}"; if (tamam) v.notBitti[k] = DOGRU else v.notBitti.remove(k) }
    }

    // ---------- hatırlatma: takvimdeki bir Not'a bağlanır ----------
    fun hatirlatma(v: Veri, n: DNot): Not? = n.hatirlatma?.let { h -> v.notlar.find { it.id == h && it.defter == n.id } }
    fun hatirlatmaBaslik(n: DNot) = "📒 ${baslik(n)}"
    /** Notun hatırlatmasını kurar ya da değiştirir. Takvimde ve Bugün'de görünür, saatinde bildirim gelir. */
    fun hatirlatmaKur(v: Veri, id: String, tarih: String, saat: String): Not? {
        val n = not(v, id) ?: return null
        hatirlatmaSil(v, id)
        val kat = kategori(v, n.kategori)?.ad ?: "Genel"
        val h = Not(id = M.kimlik("n"), baslik = hatirlatmaBaslik(n), tarih = tarih, saat = saat, aciklama = "$kat defterine bak", hatirlat = true, defter = n.id)
        v.notlar.add(h); n.hatirlatma = h.id
        if (n.tamam) n.tamam = false
        return h
    }
    fun hatirlatmaSil(v: Veri, id: String) {
        val n = not(v, id)
        v.notlar.removeAll { it.defter == id }
        n?.hatirlatma = null
    }
    /** Listede görünen kısa yazı: "⏰ bugün 19:00", "⏰ yarın 08:30", "⏰ 24 Aralık 19:00". Geçmiş ya da yapılmışsa null. */
    fun hatirlatmaYazi(v: Veri, n: DNot, bugun: String): String? {
        val h = hatirlatma(v, n) ?: return null
        if (h.tarih < bugun || M.notDurum(v, h, h.tarih) != "bekliyor") return null
        val g = when (h.tarih) { bugun -> "bugün"; M.gunEkle(bugun, 1) -> "yarın"; else -> M.kisaTarih(h.tarih) }
        return "⏰ $g ${h.saat ?: ""}".trim()
    }

    // ---------- maddeler ----------
    fun maddeEkle(v: Veri, id: String, yazi: String, simdi: Long): DMadde? {
        val n = not(v, id) ?: return null
        val y = yazi.trim().take(300)
        if (y.isEmpty()) return null
        val m = DMadde(kimlik("m"), y)
        n.maddeler.add(m); n.guncelleme = simdi
        return m
    }
    fun maddeIsaretle(v: Veri, id: String, mid: String, simdi: Long): Boolean {
        val m = not(v, id)?.maddeler?.find { it.id == mid } ?: return false
        m.tamam = !m.tamam; not(v, id)!!.guncelleme = simdi
        return m.tamam
    }
    fun maddeYaz(v: Veri, id: String, mid: String, yazi: String, simdi: Long) {
        val n = not(v, id) ?: return
        val m = n.maddeler.find { it.id == mid } ?: return
        val y = yazi.take(300)
        if (y.isBlank()) n.maddeler.remove(m) else m.yazi = y
        n.guncelleme = simdi
    }
    fun maddeSil(v: Veri, id: String, mid: String, simdi: Long) { not(v, id)?.let { n -> if (n.maddeler.removeAll { it.id == mid }) n.guncelleme = simdi } }
    fun maddeSayisi(n: DNot): Pair<Int, Int> = n.maddeler.count { it.tamam } to n.maddeler.size

    // ---------- fotoğraf adları (dosya işi ekranda) ----------
    fun fotoEklenebilir(n: DNot) = n.fotolar.size < FOTO_SINIR
    fun fotoEkle(v: Veri, id: String, dosya: String, simdi: Long): Boolean {
        val n = not(v, id) ?: return false
        if (!fotoEklenebilir(n) || dosya in n.fotolar) return false
        n.fotolar.add(dosya); n.guncelleme = simdi; return true
    }
    fun fotoCikar(v: Veri, id: String, dosya: String, simdi: Long) { not(v, id)?.let { if (it.fotolar.remove(dosya)) it.guncelleme = simdi } }
    /** Hiçbir notun (silinenler dahil) kullanmadığı fotoğraf dosyaları: güvenle silinebilir. */
    fun sahipsizFotolar(v: Veri, dosyalar: Collection<String>): List<String> {
        val kullanilan = v.defterNotlar.flatMap { it.fotolar }.toSet()
        return dosyalar.filter { it !in kullanilan }
    }

    // ---------- listeler ----------
    private fun canli(v: Veri) = v.defterNotlar.filter { it.silindi == null }
    private val SIRA = compareByDescending<DNot> { it.sabit }.thenBy { it.tamam }.thenByDescending { it.guncelleme }
    fun notlar(v: Veri, kategori: String): List<DNot> = canli(v).filter { it.kategori == kategori }.sortedWith(SIRA)
    fun sayi(v: Veri, kategori: String) = canli(v).count { it.kategori == kategori }
    fun toplam(v: Veri) = canli(v).size
    fun sonNotlar(v: Veri, adet: Int = 5): List<DNot> = canli(v).sortedByDescending { it.guncelleme }.take(adet)

    fun baslik(n: DNot): String = n.baslik.trim().ifEmpty { n.yazi.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(60) ?: if (n.fotolar.isNotEmpty()) "Fotoğraflı not" else "Adsız not" }
    /** Liste satırındaki kısa önizleme: başlık yazıdan geliyorsa ilk satır atlanır. */
    fun onizleme(n: DNot, uzunluk: Int = 90): String {
        val satirlar = n.yazi.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val geri = if (n.baslik.isBlank()) satirlar.drop(1) else satirlar
        val s = geri.joinToString(" ")
        return if (s.length > uzunluk) s.take(uzunluk).trimEnd() + "…" else s
    }

    // ---------- Silinenler ----------
    fun sil(v: Veri, id: String, simdi: Long): DNot? { val n = not(v, id) ?: return null; hatirlatmaSil(v, id); n.silindi = simdi; n.sabit = false; return n }
    fun geriGetir(v: Veri, id: String): Boolean {
        val n = not(v, id) ?: return false
        if (n.silindi == null) return false
        n.silindi = null
        if (kategori(v, n.kategori) == null) n.kategori = GENEL
        return true
    }
    fun silinenler(v: Veri): List<DNot> = v.defterNotlar.filter { it.silindi != null }.sortedByDescending { it.silindi }
    fun kalanGun(n: DNot, simdi: Long): Int { val s = n.silindi ?: return SILINEN_GUN; return maxOf(0, SILINEN_GUN - ((simdi - s) / GUN_MS).toInt()) }
    /** Hemen kalıcı sil. Dönen liste: silinecek fotoğraf dosyaları. */
    fun kaliciSil(v: Veri, id: String): List<String> { val n = not(v, id) ?: return emptyList(); hatirlatmaSil(v, id); v.defterNotlar.remove(n); return n.fotolar.toList() }
    /** 30 günü dolan silinenleri kalıcı siler. Dönen liste: silinecek fotoğraf dosyaları. */
    fun temizle(v: Veri, simdi: Long): List<String> {
        val eski = v.defterNotlar.filter { val s = it.silindi; s != null && simdi - s >= SILINEN_GUN * GUN_MS }
        if (eski.isEmpty()) return emptyList()
        for (n in eski) hatirlatmaSil(v, n.id)
        v.defterNotlar.removeAll(eski.toSet())
        return eski.flatMap { it.fotolar }
    }

    // ---------- Verki ----------
    private val SIMGE_TAHMIN = listOf("matematik" to "📐", "türkçe" to "📖", "edebiyat" to "📖", "fen" to "🧪", "kimya" to "🧪", "fizik" to "🧪", "biyoloji" to "🧪",
        "ingilizce" to "🇬🇧", "sosyal" to "🌍", "tarih" to "🌍", "coğrafya" to "🌍", "bilişim" to "💻", "resim" to "🎨", "müzik" to "🎵", "beden" to "⚽",
        "alışveriş" to "🛒", "ev" to "🏠", "iş" to "💼", "fikir" to "💡", "seyahat" to "✈️", "tatil" to "✈️")
    fun simgeTahmin(ad: String): String { val k = kucuk(ad); return SIMGE_TAHMIN.firstOrNull { k.startsWith(kucuk(it.first)) }?.second ?: "📁" }
    private val TARIH = Regex("^\\d{4}-\\d{2}-\\d{2}$"); private val SAAT = Regex("^\\d{2}:\\d{2}$")
    /** Kategori adına göre bulur; yoksa açar (boşsa Genel). */
    fun kategoriAdla(v: Veri, ad: String?): DKategori {
        val a = (ad ?: "").trim()
        if (a.isEmpty() || kucuk(a) == "genel") return kategori(v, GENEL)!!
        return kategoriler(v).find { kucuk(it.ad) == kucuk(a) } ?: kategoriEkle(v, a.replaceFirstChar { it.titlecase(TR) }, simgeTahmin(a), RENKLER[kategoriler(v).size % RENKLER.size])!!
    }
    /** Kategorisi silinmiş (ör. geri alma sonrası) notları Genel'e taşır; hiçbir not kaybolmaz. */
    fun yetimleriGenele(v: Veri) { val k = kategoriler(v).map { it.id }.toSet(); v.defterNotlar.forEach { if (it.kategori !in k) it.kategori = GENEL } }
    /** Verki'nin defter isteğini uygular. Dönen çift: (simge, kullanıcıya gösterilecek kısa yazı); yapılamazsa null. */
    fun verkiIslem(v: Veri, islem: String?, notId: String?, kategori: String?, baslik: String?, yazi: String?, maddeler: List<String>,
                   tarih: String?, saat: String?, simdi: Long, bugun: String): Pair<String, String>? {
        val md = maddeler.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
        val y = (yazi ?: "").trim()
        // Tarih geçersizse (ör. 30 Şubat) hiçbir şey yapılmadan önce anlaşılır
        val tarihGecerli = tarih != null && TARIH.matches(tarih) && try { M.tarihOku(tarih); true } catch (_: Exception) { false }
        val hatirlatmaIstendi = !tarih.isNullOrBlank()
        fun hatirlat(n: DNot): String {
            if (!hatirlatmaIstendi) return ""
            val s = saat?.takeIf { SAAT.matches(it) } ?: "19:00"
            if (!tarihGecerli || tarih!! < bugun || M.saatMs(tarih, s) <= simdi) return " · ⚠️ hatırlatma kurulamadı (tarih ya da saat geçmiş)"
            hatirlatmaKur(v, n.id, tarih, s)
            return " · ⏰ ${if (tarih == bugun) "bugün" else if (tarih == M.gunEkle(bugun, 1)) "yarın" else M.kisaTarih(tarih)} $s"
        }
        val n = notId?.let { not(v, it) }?.takeIf { it.silindi == null }
        when (islem) {
            "yeni" -> {
                if ((baslik ?: "").isBlank() && y.isEmpty() && md.isEmpty()) return null
                val k = kategoriAdla(v, kategori)
                val x = notEkle(v, k.id, simdi, baslik ?: "", y)
                for (m in md) maddeEkle(v, x.id, m, simdi)
                return "📒" to "${k.ad} defterine yazdım: ${baslik(x)}${hatirlat(x)}"
            }
            "ekle" -> {
                if (n == null || (y.isEmpty() && md.isEmpty())) return null
                if (y.isNotEmpty()) notYaz(v, n.id, n.baslik, if (n.yazi.isBlank()) y else n.yazi.trimEnd() + "\n" + y, simdi)
                for (m in md) maddeEkle(v, n.id, m, simdi)
                return "📒" to "Nota ekledim: ${baslik(n)}${hatirlat(n)}"
            }
            "hatirlat" -> { if (n == null || !tarihGecerli) return null; val h = hatirlat(n); return if (!h.contains("⏰")) null else "⏰" to "Hatırlatacağım: ${baslik(n)}$h" }
            "bitir" -> { if (n == null) return null; tamamla(v, n.id, true, simdi); return "✅" to "Bitti: ${baslik(n)}" }
            "sil" -> { if (n == null) return null; sil(v, n.id, simdi); return "🗑️" to "Silinenler'e attım: ${baslik(n)}" }
            "tasi" -> { if (n == null || (kategori ?: "").isBlank()) return null; val k = kategoriAdla(v, kategori); tasi(v, n.id, k.id); return "📂" to "${k.ad} kategorisine taşıdım: ${baslik(n)}" }
        }
        return null
    }

    // ---------- paylaşma ve sesle yazma ----------
    /** WhatsApp vb. için düz yazı: başlık, kategori, yazı, maddeler. */
    fun paylasMetni(v: Veri, n: DNot): String {
        val b = StringBuilder("📒 ").append(baslik(n))
        kategori(v, n.kategori)?.let { if (it.id != GENEL) b.append(" (").append(it.ad).append(")") }
        val y = n.yazi.trim()
        if (y.isNotEmpty() && !(n.baslik.isBlank() && y.lineSequence().first().trim() == baslik(n) && y.lines().size == 1)) b.append("\n\n").append(y)
        if (n.maddeler.isNotEmpty()) { b.append("\n"); for (m in n.maddeler) b.append("\n").append(if (m.tamam) "☑ " else "☐ ").append(m.yazi) }
        return b.toString()
    }
    /** Sesle söylenen sözü mevcut yazının sonuna ekler; cümle başıysa ilk harf büyür. */
    fun sesEkle(taban: String, soz: String): String {
        val s = soz.trim()
        if (s.isEmpty()) return taban
        val bas = taban.isBlank() || taban.trimEnd().lastOrNull()?.let { it in ".!?" } == true || taban.endsWith("\n")
        val k = if (bas) s.replaceFirstChar { it.titlecase(TR) } else s
        return when { taban.isEmpty() -> k; taban.endsWith("\n") || taban.endsWith(" ") -> taban + k; else -> "$taban $k" }
    }

    // ---------- arama ----------
    /** Aramada büyük/küçük harf ve Türkçe karakter farkı gözetilmez: "sinav" yazınca "Sınav" da bulunur. */
    private val SADE = mapOf('ı' to 'i', 'ş' to 's', 'ç' to 'c', 'ğ' to 'g', 'ö' to 'o', 'ü' to 'u', 'â' to 'a', 'î' to 'i', 'û' to 'u')
    fun kucuk(s: String) = s.lowercase(TR).map { SADE[it] ?: it }.joinToString("")
    fun ara(v: Veri, sorgu: String): List<DNot> {
        val parcalar = kucuk(sorgu).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parcalar.isEmpty()) return emptyList()
        return canli(v).filter { n ->
            val metin = kucuk(n.baslik + "\n" + n.yazi + "\n" + n.maddeler.joinToString("\n") { it.yazi } + "\n" + (kategori(v, n.kategori)?.ad ?: ""))
            parcalar.all { metin.contains(it) }
        }.sortedWith(SIRA)
    }
}

/** Fotoğraflı yedek: tek .zip dosyası (veri.json + defter/ fotoğrafları). Saf Java, testle denenir. */
object Yedek {
    const val VERI = "veri.json"
    const val KLASOR = "defter/"
    private val AD = Regex("^[A-Za-z0-9._-]{1,80}$")
    /** Zip içindeki dosya adı güvenli mi (klasör dışına yazamasın). */
    fun guvenliAd(s: String): String? = s.takeIf { AD.matches(it) && it != "." && it != ".." }
    fun zipMi(bas: ByteArray) = bas.size >= 2 && bas[0] == 'P'.code.toByte() && bas[1] == 'K'.code.toByte()

    fun zipYaz(out: java.io.OutputStream, json: String, fotolar: List<java.io.File>) {
        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(out)).use { z ->
            z.setLevel(1) // fotoğraflar zaten sıkıştırılmış
            z.putNextEntry(java.util.zip.ZipEntry(VERI)); z.write(json.toByteArray(Charsets.UTF_8)); z.closeEntry()
            for (f in fotolar) {
                if (!f.isFile || guvenliAd(f.name) == null) continue
                z.putNextEntry(java.util.zip.ZipEntry(KLASOR + f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
            }
        }
    }

    /** veri.json metnini döner, fotoğrafları hedef klasöre yazar. Bozuk, çok büyük ya da veri.json'suz dosyada null. */
    fun zipOku(inp: java.io.InputStream, hedef: java.io.File, jsonSinir: Int = 50 shl 20, toplamSinir: Long = 2048L shl 20): String? {
        hedef.deleteRecursively(); hedef.mkdirs()
        var json: String? = null
        var toplam = 0L
        val buf = ByteArray(64 shl 10)
        java.util.zip.ZipInputStream(java.io.BufferedInputStream(inp)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                if (e.name == VERI) {
                    val o = java.io.ByteArrayOutputStream()
                    while (true) { val n = z.read(buf); if (n < 0) break; if (o.size() + n > jsonSinir) return null; o.write(buf, 0, n) }
                    json = String(o.toByteArray(), Charsets.UTF_8)
                } else if (e.name.startsWith(KLASOR)) {
                    val ad = guvenliAd(e.name.removePrefix(KLASOR)) ?: continue
                    java.io.File(hedef, ad).outputStream().use { o ->
                        while (true) { val n = z.read(buf); if (n < 0) break; toplam += n; if (toplam > toplamSinir) return null; o.write(buf, 0, n) }
                    }
                }
            }
        }
        return json
    }
}
