package net.iplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefterTest {
    private val GUN = 24L * 3600_000L
    private val t0 = 1_800_000_000_000L
    private fun veri() = M.yeniVeri("2026-12-17").also { it.kurulum = true }

    @Test fun genelHepVarVeSilinmez() {
        val v = veri()
        assertEquals(listOf("genel"), D.kategoriler(v).map { it.id })
        assertEquals("Genel", D.kategoriler(v)[0].ad)
        assertEquals(-1, D.kategoriSil(v, "genel"))
        assertEquals(1, D.kategoriler(v).size)
    }

    @Test fun kategoriEkleAyniAdTekrarlanmaz() {
        val v = veri()
        val m = D.kategoriEkle(v, "  Matematik ", "📐")!!
        assertEquals("Matematik", m.ad)
        assertEquals(m.id, D.kategoriEkle(v, "matematik")!!.id)
        assertNull(D.kategoriEkle(v, "   "))
        assertEquals(listOf("Genel", "Matematik"), D.kategoriler(v).map { it.ad })
    }

    @Test fun kategoriSilinceNotlarGeneleGider() {
        val v = veri()
        val m = D.kategoriEkle(v, "Matematik")!!
        val n1 = D.notEkle(v, m.id, t0, "Ödev", "Sayfa 75-76")
        val n2 = D.notEkle(v, m.id, t0 + 1)
        assertEquals(2, D.kategoriSil(v, m.id))
        assertEquals("genel", D.not(v, n1.id)!!.kategori)
        assertEquals("genel", D.not(v, n2.id)!!.kategori)
        assertEquals(2, D.sayi(v, "genel"))
        assertNull(D.kategori(v, m.id))
    }

    @Test fun uzunYaziVeBaslik() {
        val v = veri()
        val uzun = (1..200).joinToString("\n\n") { "Paragraf $it: Kesirlerde toplama yaparken paydalar eşitlenir." }
        val n = D.notEkle(v, "genel", t0, "", uzun)
        assertEquals(uzun, D.not(v, n.id)!!.yazi) // hiçbir şey kırpılmaz
        assertEquals("Paragraf 1: Kesirlerde toplama yaparken paydalar eşitlenir.", D.baslik(n))
        assertTrue(D.onizleme(n).startsWith("Paragraf 2"))
        val bos = D.notEkle(v, "genel", t0)
        assertEquals("Adsız not", D.baslik(bos))
        assertTrue(D.bosMu(bos))
        assertFalse(D.notYaz(v, n.id, "", uzun, t0 + 5)) // değişmediyse kaydetmez
        assertEquals(t0, D.not(v, n.id)!!.guncelleme)
        assertTrue(D.notYaz(v, n.id, "Kesirler", uzun, t0 + 5))
        assertEquals("Kesirler", D.baslik(D.not(v, n.id)!!))
    }

    @Test fun siralamaSabitOnce() {
        val v = veri()
        val a = D.notEkle(v, "genel", t0, "A")
        val b = D.notEkle(v, "genel", t0 + 10, "B")
        val c = D.notEkle(v, "genel", t0 + 20, "C")
        assertEquals(listOf("C", "B", "A"), D.notlar(v, "genel").map { it.baslik })
        assertTrue(D.sabitle(v, a.id))
        assertEquals(listOf("A", "C", "B"), D.notlar(v, "genel").map { it.baslik })
        D.tamamla(v, c.id, true, t0 + 30)
        assertEquals(listOf("A", "B", "C"), D.notlar(v, "genel").map { it.baslik }) // tamamlanan alta iner
        assertFalse(D.sabitle(v, a.id))
        assertEquals(b.id, D.notlar(v, "genel")[0].id)
    }

    @Test fun maddeler() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Ödev")
        val m1 = D.maddeEkle(v, n.id, "Sayfa 75", t0)!!
        D.maddeEkle(v, n.id, "Sayfa 76", t0)
        assertNull(D.maddeEkle(v, n.id, "  ", t0))
        assertEquals(0 to 2, D.maddeSayisi(D.not(v, n.id)!!))
        assertTrue(D.maddeIsaretle(v, n.id, m1.id, t0 + 1))
        assertEquals(1 to 2, D.maddeSayisi(D.not(v, n.id)!!))
        D.maddeYaz(v, n.id, m1.id, "", t0 + 2) // boşaltılan madde silinir
        assertEquals(0 to 1, D.maddeSayisi(D.not(v, n.id)!!))
    }

    @Test fun silinenler30Gun() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Ödev")
        D.fotoEkle(v, n.id, "a.jpg", t0)
        D.sabitle(v, n.id)
        D.sil(v, n.id, t0)
        assertEquals(0, D.notlar(v, "genel").size)
        assertEquals(1, D.silinenler(v).size)
        assertEquals(30, D.kalanGun(n, t0))
        assertEquals(1, D.kalanGun(n, t0 + 29 * GUN))
        assertTrue(D.temizle(v, t0 + 29 * GUN).isEmpty()) // henüz değil
        assertTrue(D.geriGetir(v, n.id))
        assertEquals(1, D.notlar(v, "genel").size)
        D.sil(v, n.id, t0)
        assertEquals(listOf("a.jpg"), D.temizle(v, t0 + 30 * GUN)) // 30 gün doldu: kalıcı silinir, fotoğrafı da
        assertNull(D.not(v, n.id))
    }

    @Test fun geriGetirKategoriYoksaGenele() {
        val v = veri()
        val m = D.kategoriEkle(v, "Fen")!!
        val n = D.notEkle(v, m.id, t0, "Deney")
        D.sil(v, n.id, t0)
        D.kategoriSil(v, m.id) // silinmiş not da Genel'e taşınır
        assertTrue(D.geriGetir(v, n.id))
        assertEquals("genel", D.not(v, n.id)!!.kategori)
    }

    @Test fun fotoSiniri() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0)
        for (i in 1..D.FOTO_SINIR) assertTrue(D.fotoEkle(v, n.id, "f$i.jpg", t0))
        assertFalse(D.fotoEkle(v, n.id, "fazla.jpg", t0))
        assertEquals(30, D.not(v, n.id)!!.fotolar.size)
        assertEquals("Fotoğraflı not", D.baslik(D.notEkle(v, "genel", t0).also { D.fotoEkle(v, it.id, "x.jpg", t0) }))
        assertEquals(listOf("yok.jpg"), D.sahipsizFotolar(v, listOf("f1.jpg", "yok.jpg")))
    }

    @Test fun aramaTurkceHarfler() {
        val v = veri()
        val m = D.kategoriEkle(v, "Matematik")!!
        D.notEkle(v, m.id, t0, "Ödev", "Sayfa 75-76 KESİRLER")
        D.notEkle(v, "genel", t0, "Alışveriş", "Süt, ekmek")
        val n3 = D.notEkle(v, "genel", t0, "Sınav")
        D.maddeEkle(v, n3.id, "Işık konusu", t0)
        assertEquals(listOf("Ödev"), D.ara(v, "kesirler").map { it.baslik })
        assertEquals(listOf("Ödev"), D.ara(v, "sayfa 75").map { it.baslik })
        assertEquals(listOf("Ödev"), D.ara(v, "matematik").map { it.baslik }) // kategori adı da aranır
        assertEquals(listOf("Sınav"), D.ara(v, "ışık").map { it.baslik }) // madde içi
        assertEquals(listOf("Sınav"), D.ara(v, "isik").map { it.baslik })
        assertEquals(listOf("Sınav"), D.ara(v, "SINAV").map { it.baslik })
        assertEquals(listOf("Alışveriş"), D.ara(v, "alisveris").map { it.baslik })
        assertEquals(listOf("Ödev"), D.ara(v, "odev").map { it.baslik })
        assertTrue(D.ara(v, "  ").isEmpty())
        D.sil(v, D.ara(v, "süt")[0].id, t0)
        assertTrue(D.ara(v, "süt").isEmpty()) // silinenler aramaya girmez
    }

    @Test fun eskiVeriVeYedekOkunur() {
        val eski = M.yeniVeri("2026-12-01").yazi().replace(",\"defter\":[]", "").replace(",\"defterNotlar\":[]", "")
        assertFalse(eski.contains("defter"))
        val v = veriOku(eski)
        assertNotNull(v) // defteri olmayan eski veri sorunsuz açılır
        assertEquals(0, D.toplam(v!!))
        val m = D.kategoriEkle(v, "Matematik", "📐")!!
        val n = D.notEkle(v, m.id, t0, "Ödev", "Satır 1\nSatır 2 \"tırnak\" ve ünlem!")
        D.maddeEkle(v, n.id, "Sayfa 75", t0); D.fotoEkle(v, n.id, "a.jpg", t0); D.sabitle(v, n.id)
        val geri = veriOku(v.yazi())!!
        assertEquals(v.yazi(), geri.yazi()) // yedekten aynen geri gelir
        assertEquals("Satır 1\nSatır 2 \"tırnak\" ve ünlem!", D.not(geri, n.id)!!.yazi)
        assertTrue(D.not(geri, n.id)!!.sabit)
    }

    @Test fun fotografliYedekZip() {
        val gecici = java.nio.file.Files.createTempDirectory("yedek").toFile()
        val kaynak = java.io.File(gecici, "kaynak").apply { mkdirs() }
        val f1 = java.io.File(kaynak, "fa1.jpg").apply { writeBytes(ByteArray(300_000) { (it % 251).toByte() }) }
        val f2 = java.io.File(kaynak, "fb2.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Tahta")
        D.fotoEkle(v, n.id, f1.name, t0); D.fotoEkle(v, n.id, f2.name, t0)
        val zip = java.io.File(gecici, "y.zip")
        zip.outputStream().use { Yedek.zipYaz(it, v.yazi(), listOf(f1, f2)) }
        assertTrue(Yedek.zipMi(zip.readBytes().copyOf(2)))
        assertFalse(Yedek.zipMi("{\"ayar\"".toByteArray()))
        val hedef = java.io.File(gecici, "acik")
        val json = zip.inputStream().use { Yedek.zipOku(it, hedef) }
        assertNotNull(json)
        val geri = veriOku(json!!)!!
        assertEquals(listOf("fa1.jpg", "fb2.jpg"), D.not(geri, n.id)!!.fotolar)
        assertTrue(f1.readBytes().contentEquals(java.io.File(hedef, "fa1.jpg").readBytes())) // fotoğraf bozulmadan geldi
        assertTrue(f2.readBytes().contentEquals(java.io.File(hedef, "fb2.jpg").readBytes()))
        gecici.deleteRecursively()
    }

    @Test fun zararliZipGirisleriAtlanir() {
        val gecici = java.nio.file.Files.createTempDirectory("yedek2").toFile()
        val zip = java.io.File(gecici, "k.zip")
        java.util.zip.ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(java.util.zip.ZipEntry("veri.json")); z.write(M.yeniVeri("2026-12-17").yazi().toByteArray()); z.closeEntry()
            z.putNextEntry(java.util.zip.ZipEntry("defter/../../kotu.jpg")); z.write(byteArrayOf(9)); z.closeEntry()
            z.putNextEntry(java.util.zip.ZipEntry("defter/iyi.jpg")); z.write(byteArrayOf(7)); z.closeEntry()
        }
        val hedef = java.io.File(gecici, "acik")
        assertNotNull(zip.inputStream().use { Yedek.zipOku(it, hedef) })
        assertEquals(listOf("iyi.jpg"), hedef.list()!!.toList())
        assertFalse(java.io.File(gecici, "kotu.jpg").exists())
        assertNull(Yedek.guvenliAd("../a.jpg")); assertNull(Yedek.guvenliAd("..")); assertEquals("a-1.jpg", Yedek.guvenliAd("a-1.jpg"))
        // veri.json'suz zip yedek sayılmaz
        val bos = java.io.File(gecici, "b.zip")
        java.util.zip.ZipOutputStream(bos.outputStream()).use { z -> z.putNextEntry(java.util.zip.ZipEntry("defter/x.jpg")); z.write(byteArrayOf(1)); z.closeEntry() }
        assertNull(bos.inputStream().use { Yedek.zipOku(it, hedef) })
        gecici.deleteRecursively()
    }

    @Test fun hatirlatmaKurulurVeBildirimGelir() {
        val v = veri()
        val m = D.kategoriEkle(v, "Matematik")!!
        val n = D.notEkle(v, m.id, t0, "Sayfa 75-76 ödevi")
        val h = D.hatirlatmaKur(v, n.id, "2026-12-18", "19:00")!!
        assertEquals("📒 Sayfa 75-76 ödevi", h.baslik)
        assertEquals("Matematik defterine bak", h.aciklama)
        assertEquals(n.id, h.defter)
        assertEquals(1, v.notlar.size) // takvimde bir hatırlatma
        val alarmlar = M.alarmlar(v, M.saatMs("2026-12-17", "12:00"))
        val a = (0 until alarmlar.length()).map { alarmlar.getJSONObject(it) }.single { it.optString("defter") == n.id }
        assertEquals(M.saatMs("2026-12-18", "19:00"), a.getLong("zaman"))
        assertEquals("📒 Sayfa 75-76 ödevi", a.getString("baslik"))
        assertTrue(a.getString("metin").contains("Matematik defterine bak"))
        assertEquals("[\"yapildi\"]", a.getJSONArray("eylemler").toString())
        assertEquals("⏰ yarın 19:00", D.hatirlatmaYazi(v, n, "2026-12-17"))
        assertEquals("⏰ bugün 19:00", D.hatirlatmaYazi(v, n, "2026-12-18"))
        assertNull(D.hatirlatmaYazi(v, n, "2026-12-19")) // geçti
        // Yeniden kurunca eskisi gider, tek hatırlatma kalır
        D.hatirlatmaKur(v, n.id, "2026-12-20", "08:30")
        assertEquals(1, v.notlar.size)
        assertEquals("⏰ 20 Aralık 08:30", D.hatirlatmaYazi(v, n, "2026-12-17"))
        // Başlık değişince hatırlatmanın adı da değişir
        D.notYaz(v, n.id, "Kesir ödevi", "", t0 + 1)
        assertEquals("📒 Kesir ödevi", v.notlar[0].baslik)
    }

    @Test fun bildirimdenYaptimNotuBitirir() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Ödev")
        val h = D.hatirlatmaKur(v, n.id, "2026-12-18", "19:00")!!
        M.olaylariUygula(v, "[{\"tur\":\"yapildi\",\"zaman\":${M.saatMs("2026-12-18", "19:01")},\"ids\":[\"not|${h.id}|2026-12-18\"]}]")
        assertTrue(D.not(v, n.id)!!.tamam) // defterdeki not da bitti
        assertEquals("yapildi", M.notDurum(v, h, "2026-12-18"))
    }

    @Test fun notBitinceHatirlatmaGelmez() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Ödev")
        val h = D.hatirlatmaKur(v, n.id, "2026-12-18", "19:00")!!
        D.tamamla(v, n.id, true, t0)
        assertEquals("yapildi", M.notDurum(v, h, "2026-12-18"))
        val alarmlar = M.alarmlar(v, M.saatMs("2026-12-17", "12:00"))
        assertTrue((0 until alarmlar.length()).none { alarmlar.getJSONObject(it).optString("defter") == n.id })
        assertNull(D.hatirlatmaYazi(v, n, "2026-12-17"))
        D.tamamla(v, n.id, false, t0) // geri alınca hatırlatma yeniden bekler
        assertEquals("bekliyor", M.notDurum(v, h, "2026-12-18"))
    }

    @Test fun bitmisNotunTasinanHatirlatmasiGelmez() {
        val v = veri()
        val n = D.notEkle(v, "genel", t0, "Ödev")
        val h = D.hatirlatmaKur(v, n.id, "2026-12-18", "19:00")!!
        D.tamamla(v, n.id, true, t0)
        h.tarih = "2026-12-20" // takvimden başka güne taşındı
        val alarmlar = M.alarmlar(v, M.saatMs("2026-12-17", "12:00"))
        assertTrue((0 until alarmlar.length()).none { alarmlar.getJSONObject(it).optString("defter") == n.id })
    }

    @Test fun guvenliOlmayanFotoAdiReddedilir() {
        assertNull(Yedek.guvenliAd("../veri.json"))
        assertNull(Yedek.guvenliAd(".."))
        assertNull(Yedek.guvenliAd("a/b.jpg"))
        assertEquals("f_123.jpg", Yedek.guvenliAd("f_123.jpg"))
    }

    @Test fun notSilinceHatirlatmaDaSilinir() {
        val v = veri()
        val a = D.notEkle(v, "genel", t0, "A"); D.hatirlatmaKur(v, a.id, "2026-12-18", "19:00")
        val b = D.notEkle(v, "genel", t0, "B"); D.hatirlatmaKur(v, b.id, "2026-12-18", "20:00")
        v.notlar.add(Not("baska", "Dişçi", "2026-12-18", "10:00")) // defterle ilgisiz takvim notu
        D.sil(v, a.id, t0)
        assertEquals(listOf("📒 B", "Dişçi"), v.notlar.map { it.baslik })
        D.kaliciSil(v, b.id)
        assertEquals(listOf("Dişçi"), v.notlar.map { it.baslik })
        val c = D.notEkle(v, "genel", t0, "C"); D.hatirlatmaKur(v, c.id, "2026-12-18", "19:00")
        D.hatirlatmaSil(v, c.id)
        assertEquals(listOf("Dişçi"), v.notlar.map { it.baslik })
        assertNull(D.not(v, c.id)!!.hatirlatma)
    }

    @Test fun paylasmaMetni() {
        val v = veri()
        val m = D.kategoriEkle(v, "Matematik")!!
        val n = D.notEkle(v, m.id, t0, "Sayfa 75-76 ödevi", "Perşembeye kadar çöz.")
        D.maddeEkle(v, n.id, "Sayfa 75", t0); val b = D.maddeEkle(v, n.id, "Sayfa 76", t0)!!
        D.maddeIsaretle(v, n.id, b.id, t0)
        assertEquals("📒 Sayfa 75-76 ödevi (Matematik)\n\nPerşembeye kadar çöz.\n\n☐ Sayfa 75\n☑ Sayfa 76", D.paylasMetni(v, n))
        val g = D.notEkle(v, "genel", t0, "", "Tek satır")
        assertEquals("📒 Tek satır", D.paylasMetni(v, g)) // başlık yoksa yazı iki kez yazılmaz
    }

    @Test fun sesleYazmaEklenir() {
        assertEquals("Öğretmen ödev verdi", D.sesEkle("", "öğretmen ödev verdi"))
        assertEquals("Sayfa 75 bitti. İkinci soru zor", D.sesEkle("Sayfa 75 bitti.", "ikinci soru zor"))
        assertEquals("Sayfa 75 ve 76", D.sesEkle("Sayfa 75", "ve 76"))
        assertEquals("Başlık\nİlk satır", D.sesEkle("Başlık\n", "ilk satır"))
        assertEquals("Aynı", D.sesEkle("Aynı", "   "))
    }

    @Test fun verkiDefterIslemleri() {
        val v = veri()
        val simdi = M.saatMs("2026-12-17", "12:00"); val b = "2026-12-17"
        // "Matematik defterime yaz: sayfa 75-76 ödev, perşembe hatırlat" → kategori açılır, not ve hatırlatma kurulur
        val r1 = D.verkiIslem(v, "yeni", null, "matematik", "Sayfa 75-76 ödevi", "Kesirlerde toplama.", listOf("Sayfa 75", " ", "Sayfa 76"), "2026-12-18", "", simdi, b)!!
        assertEquals("📒" to "Matematik defterine yazdım: Sayfa 75-76 ödevi · ⏰ yarın 19:00", r1)
        val k = D.kategoriler(v).single { it.id != "genel" }
        assertEquals("📐", k.simge) // simgesi adından tahmin edildi
        val n = D.notlar(v, k.id).single()
        assertEquals(2, n.maddeler.size)
        assertEquals("⏰ yarın 19:00", D.hatirlatmaYazi(v, n, b))
        // Aynı kategori adı büyük harfle gelirse yeni kategori açılmaz
        D.verkiIslem(v, "yeni", null, "MATEMATİK", "İkinci", "", emptyList(), null, null, simdi, b)
        assertEquals(2, D.kategoriler(v).size)
        // Ekle: yazının altına eklenir
        assertNotNull(D.verkiIslem(v, "ekle", n.id, null, null, "Öğretmen 80. sayfayı da verdi.", emptyList(), null, null, simdi, b))
        assertEquals("Kesirlerde toplama.\nÖğretmen 80. sayfayı da verdi.", D.not(v, n.id)!!.yazi)
        // Geçmiş saate hatırlatma kurulmaz
        assertNull(D.verkiIslem(v, "hatirlat", n.id, null, null, null, emptyList(), "2026-12-17", "08:00", simdi, b))
        // Bitir, taşı, sil
        assertEquals("✅", D.verkiIslem(v, "bitir", n.id, null, null, null, emptyList(), null, null, simdi, b)!!.first)
        assertTrue(D.not(v, n.id)!!.tamam)
        D.verkiIslem(v, "tasi", n.id, "Genel", null, null, emptyList(), null, null, simdi, b)
        assertEquals("genel", D.not(v, n.id)!!.kategori)
        D.verkiIslem(v, "sil", n.id, null, null, null, emptyList(), null, null, simdi, b)
        assertNotNull(D.not(v, n.id)!!.silindi)
        // Olmayan not, boş istek, bilinmeyen işlem: hiçbir şey yapılmaz
        assertNull(D.verkiIslem(v, "ekle", "yok", null, null, "x", emptyList(), null, null, simdi, b))
        assertNull(D.verkiIslem(v, "sil", n.id, null, null, null, emptyList(), null, null, simdi, b)) // zaten silinmiş
        assertNull(D.verkiIslem(v, "yeni", null, null, "", "", emptyList(), null, null, simdi, b))
        assertNull(D.verkiIslem(v, "kotu", null, null, "a", "b", emptyList(), null, null, simdi, b))
        // Geçersiz tarih (30 Şubat) hata vermez; not açılır, hatırlatma kurulamadığı söylenir
        val r2 = D.verkiIslem(v, "yeni", null, "Genel", "Şubat", "x", emptyList(), "2027-02-30", "10:00", simdi, b)!!
        assertTrue(r2.second.contains("hatırlatma kurulamadı"))
        assertNull(D.verkiIslem(v, "hatirlat", n.id, null, null, null, emptyList(), "2027-02-30", "10:00", simdi, b))
        // Kategorisi kaybolan not Genel'e döner
        val yetim = D.notEkle(v, "genel", simdi, "Yetim"); yetim.kategori = "silinmis-kategori"; D.yetimleriGenele(v)
        assertEquals("genel", D.not(v, yetim.id)!!.kategori)
        assertEquals("🧪", D.simgeTahmin("Fen bilimleri")); assertEquals("📁", D.simgeTahmin("Hobiler"))
    }
}
