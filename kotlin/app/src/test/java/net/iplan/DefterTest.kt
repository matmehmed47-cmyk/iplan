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
}
