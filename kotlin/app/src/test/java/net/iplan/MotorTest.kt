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

    // ---------- dünden kalan işler: sabah sorusu, üç düğme, Pazar ayarı ----------
    private fun sporVeri(): Veri = M.yeniVeri(pzt).also { v ->
        v.kurulum = true; v.olusturma = pzt
        M.planEkle(v, Plan(id = "spor", ad = "Spor", simge = "🏃", baslangic = pzt, gorevler = mutableListOf(Gorev(id = "yur", ad = "Yürüyüş", dk = 30, gunler = listOf(0, 1, 2, 3, 4, 5, 6)))), pzt)
    }

    @Test fun kalanIsBugunTasininCaPlanDegismez() {
        val v = sporVeri()
        v.sonKontrol = M.gunEkle(pzt, -1)
        M.gunDonumu(v, "2026-12-08") // pazartesinin yürüyüşü yapılmadı
        val kal = M.kalanlar(v)
        assertEquals(1, kal.size)
        val gorevlerOnce = M.plan(v, "spor")!!.gorevler.toString()
        M.tasi(v, kal[0].id, "2026-12-10") // istediği güne (çarşamba)
        assertEquals("2026-12-10", M.ornek(v, kal[0].id).tarih)
        assertEquals(gorevlerOnce, M.plan(v, "spor")!!.gorevler.toString()) // plan aynı
        assertEquals(1, M.gunIsleri(v, "2026-12-14").count { it.gorevId == "yur" }) // gelecek pazartesi yine yürüyüş
        assertEquals(2, M.gunIsleri(v, "2026-12-10").count { it.gorevId == "yur" }) // çarşamba: kendi işi + taşınan
    }

    @Test fun sabahSorusu() {
        val v = sporVeri()
        val ids = M.sabahIsleri(v, pzt, "2026-12-08") // salı sabahı: pazartesinin bekleyen işi
        assertEquals(listOf(M.ornekId("spor", "yur", pzt)), ids)
        val a = M.sabahAlarmi(v, "2026-12-08", 0L, ids)!!
        assertEquals("sabah", a.getString("tur"))
        assertTrue(a.getString("baslik").contains("Yürüyüş"))
        assertEquals("[\"bugune\",\"birak\"]", a.getJSONArray("eylemler").toString())
        assertTrue(a.optBoolean("kosullu"))
        val alarmlar = M.alarmlar(v, M.saatMs(pzt, "07:00"))
        val sabahlar = (0 until alarmlar.length()).map { alarmlar.getJSONObject(it) }.filter { it.getString("tur") == "sabah" }
        assertTrue(sabahlar.any { it.getLong("zaman") == M.saatMs("2026-12-08", "08:30") })
        M.isaretle(v, M.ornekId("spor", "yur", pzt), "yapildi", pzt)
        assertTrue(M.sabahIsleri(v, pzt, "2026-12-08").isEmpty()) // yapıldıysa sormaz
        v.ayar.sabahAcik = false
        val kapali = M.alarmlar(v, M.saatMs(pzt, "07:00"))
        assertTrue((0 until kapali.length()).none { kapali.getJSONObject(it).getString("tur") == "sabah" })
    }

    @Test fun birdenFazlaKalanIcinHepsi() {
        val v = sporVeri()
        M.planEkle(v, Plan(id = "kit", ad = "Kitap", baslangic = pzt, gorevler = mutableListOf(Gorev(id = "oku", ad = "Okuma", gunler = listOf(0)))), pzt)
        val ids = M.sabahIsleri(v, pzt, "2026-12-08")
        assertEquals(2, ids.size)
        val a = M.sabahAlarmi(v, "2026-12-08", 0L, ids)!!
        assertEquals("[\"bugune\"]", a.getJSONArray("eylemler").toString())
        assertTrue(a.getString("baslik").contains("2 iş"))
    }

    @Test fun bildirimdenBuguneAlVeAktarma() {
        val v = sporVeri()
        val id = M.ornekId("spor", "yur", pzt)
        val z = M.saatMs("2026-12-08", "08:31")
        M.olaylariUygula(v, """[{"tur":"bugune","ids":["$id"],"zaman":$z}]""")
        assertEquals("2026-12-08", M.ornek(v, id).tarih)
        val id2 = M.ornekId("spor", "yur", "2026-12-08")
        M.olaylariUygula(v, """[{"tur":"birak","ids":["$id2"],"zaman":${M.saatMs("2026-12-09", "08:31")}}]""")
        assertEquals("birakildi", M.ornek(v, id2).durum)
        v.sonKontrol = M.gunEkle(pzt, -1)
        M.gunDonumu(v, "2026-12-09")
        assertTrue(M.kalanlar(v).none { it.id == id2 }) // aktarılmadı, kalanlara düşmez
    }

    @Test fun pazarDinlenmeAyari() {
        val v = sporVeri()
        v.sonKontrol = "2026-12-12"
        M.gunDonumu(v, "2026-12-14") // pazar yapılmadı, açıkken borç olmaz
        assertTrue(M.kalanlar(v).none { it.asil == "2026-12-13" })
        assertEquals("2026-12-14", M.yarin("2026-12-12", v))
        val w = sporVeri(); w.ayar.pazarDinlenme = false
        w.sonKontrol = "2026-12-12"
        M.gunDonumu(w, "2026-12-14") // kapalıyken pazar da sıradan gün
        assertTrue(M.kalanlar(w).any { it.asil == "2026-12-13" })
        assertEquals("2026-12-13", M.yarin("2026-12-12", w))
        assertTrue(M.sabahIsleri(w, "2026-12-13", "2026-12-14").isNotEmpty())
        assertTrue(M.sabahIsleri(v, "2026-12-13", "2026-12-14").isEmpty())
    }
}
