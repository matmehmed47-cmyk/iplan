package net.iplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorTest {
    private val pzt = "2026-12-07" // Pazartesi

    private fun oeVeri(bas: String = pzt): Veri = M.yeniVeri(bas).also { it.planlar.add(M.oePlani(bas)); it.kurulum = true; it.olusturma = bas }

    @Test fun tarihler() {
        assertEquals(0, M.haftaGunu(pzt))
        assertEquals(6, M.haftaGunu("2026-12-13"))
        assertEquals(pzt, M.haftaBasi("2026-12-11"))
        assertEquals("2026-12-14", M.yarin("2026-12-12")) // Cumartesiden sonra pazar atlanır
    }

    @Test fun oeGunleri() {
        val v = oeVeri()
        assertEquals(listOf("canli"), M.gunIsleri(v, pzt).map { it.gorevId })
        assertEquals(setOf("unite", "tekrar"), M.gunIsleri(v, "2026-12-08").map { it.gorevId }.toSet())
        assertTrue(M.gunIsleri(v, "2026-12-13").map { it.gorevId }.contains("unite"))
    }

    @Test fun isaretleVeSeri() {
        val v = oeVeri()
        for (d in listOf(pzt, "2026-12-08", "2026-12-09")) M.gunIsleri(v, d).forEach { M.isaretle(v, it.id, "yapildi", d) }
        assertEquals(3, M.seri(v, "2026-12-09"))
        val k = M.isaretle(v, M.ornekId("oe", "canli", "2026-12-11"), "kisa", "2026-12-11")
        assertEquals("yapildi", k.durum) // canlı ders kısaltılamaz
    }

    @Test fun gunDonumuKalanlar() {
        val v = oeVeri()
        v.sonKontrol = M.gunEkle(pzt, -1)
        M.gunDonumu(v, "2026-12-09")
        val kal = M.kalanlar(v)
        assertTrue(kal.any { it.gorevId == "unite" && it.asil == "2026-12-08" })
        val o = kal.first { it.gorevId == "unite" }
        M.tasi(v, o.id, "2026-12-09")
        assertTrue(M.gunIsleri(v, "2026-12-09").any { it.id == o.id })
    }

    @Test fun notlar() {
        val n = Not("n1", "Su iç", "2026-12-01", "10:00", "gun")
        assertTrue(M.notGunuMu(n, pzt))
        val ay = Not("n2", "Kira", "2026-01-31", null, "ay")
        assertTrue(M.notGunuMu(ay, "2026-02-28")) // ayın son günü
        val v = oeVeri(); v.notlar.add(Not("n3", "Dişçi", "2026-12-10", "15:30"))
        assertEquals("n3", M.yaklasanlar(v, pzt).first().first.id)
    }

    @Test fun eskiVeriOkunur() {
        val ham = """{"surum":1,"ad":"Mehmetnur","kurulum":true,"ayar":{"ogle":"12:30","aksam":"21:00","eveDk":30,"gunlukSinir":3,"ozet":true},
            "planlar":[{"id":"oe","ad":"Open English","simge":"🇬🇧","renk":"#3b6cf6","baslangic":"2026-11-01","aktif":true,"bitis":null,
              "gorevler":[{"id":"canli","ad":"Canlı ders","dk":25,"gunler":[0,2,4],"kisalmaz":true,"aylikSinir":12,"aciklama":"x"}]}],
            "ornekler":{"oe|canli|2026-11-02":{"id":"oe|canli|2026-11-02","planId":"oe","gorevId":"canli","asil":"2026-11-02","tarih":"2026-11-02","durum":"yapildi","bitis":"2026-11-02","ad":"Canlı ders"}},
            "notlar":[{"id":"n1","baslik":"Dişçi","tarih":"2026-12-20","saat":"15:00","tekrar":"yok","istisna":[]}],
            "notBitti":{"n1|2026-12-01":true,"n2|2026-12-02":"atla"},"ara":null,"eve":null,"sonKontrol":"2026-12-10","olusturma":"2026-11-01",
            "verki":[{"rol":"kullanici","metin":"selam"}],"gocler":{"unitePazar":true}}"""
        val v = veriOku(ham)
        assertNotNull(v)
        v!!
        assertEquals("Mehmetnur", v.ad)
        assertEquals("yapildi", v.ornekler.values.first().durum)
        assertEquals("yapildi", M.notDurum(v, Not("n1", tarih = "2026-12-01", tekrar = "gun"), "2026-12-01"))
        assertEquals("yapilmadi", M.notDurum(v, Not("n2", tarih = "2026-12-02"), "2026-12-02"))
        val geri = veriOku(v.yazi())!!
        assertEquals(v.yazi(), geri.yazi())
        val r = M.ayOzeti(v, "2026-11", "2026-12-11")
        assertEquals(1, r.toplam)
        assertEquals(25, r.dakika)
    }

    @Test fun planGuncelleGecmisiKorur() {
        val v = oeVeri("2026-11-30")
        val p = M.plan(v, "oe")!!
        val yeni = p.copy(gorevler = p.gorevler.map { if (it.id == "canli") it.copy(gunler = listOf(1, 3)) else it }.toMutableList())
        M.planGuncelle(v, "oe", yeni, pzt)
        assertTrue(M.gunIsleri(v, "2026-12-02").any { it.gorevId == "canli" }) // eski gün (çarşamba) geçmişte kalır
        assertTrue(M.gunIsleri(v, "2026-12-08").any { it.gorevId == "canli" }) // yeni gün (salı)
        assertTrue(M.gunIsleri(v, "2026-12-09").none { it.gorevId == "canli" })
    }
}
