package net.iplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

/** Bir hatırlatmaya birden çok saat: her saat bildirim, "Yaptım" o günün kalanını susturur. */
class CokSaatTest {
    private val gun = "2026-12-21" // Pazartesi
    private fun veri() = M.yeniVeri("2026-12-01").also { it.kurulum = true }
    private fun ilac(tekrar: String = "gun", onceden: List<Int>? = null) =
        Not("n1", "💊 İlaç", gun, "09:00", tekrar, emptyList(), "", true, onceden, ekSaatler = listOf("21:00", "14:00"))
    private fun notAlarmlari(v: Veri, simdi: Long): List<JSONObject> {
        val a = M.alarmlar(v, simdi, 3)
        return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.getString("tur") == "not" }
    }

    @Test fun saatlerDuzenlenir() {
        assertEquals("08:00" to listOf("12:30", "21:00"), M.notSaatDuzen(listOf("21:00", "08:00", "12:30", "08:00", "25:00", "9:00", "")))
        assertEquals(5, M.notSaatDuzen(listOf("01:00", "02:00", "03:00", "04:00", "05:00", "06:00", "07:00")).let { listOfNotNull(it.first) + it.second }.size)
        assertEquals(null to emptyList<String>(), M.notSaatDuzen(emptyList()))
        val n = ilac()
        assertEquals(listOf("09:00", "14:00", "21:00"), M.notSaatleri(n))
        assertEquals("09:00 · 14:00 · 21:00", M.notSaatYazi(n))
        assertEquals(emptyList<String>(), M.notSaatleri(n.copy(saat = null))) // saatsiz hatırlatmada ek saat sayılmaz
    }

    @Test fun herSaatIcinBildirim() {
        val v = veri(); v.notlar.add(ilac())
        val a = notAlarmlari(v, M.saatMs(gun, "07:00")).filter { M.tarihMs(it.getLong("zaman")) == gun }
        assertEquals(listOf("09:00", "14:00", "21:00"), a.map { M.saatStr(it.getLong("zaman")) })
        assertEquals(3, a.map { it.getInt("id") }.distinct().size) // her bildirimin kimliği ayrı
        assertTrue(a[1].getString("metin").startsWith("⏰ 14:00 (2/3)"))
        // Uygulama kapalıyken bildirimden "Yaptım" denirse telefon sonraki saatleri çalmadan önce bakar
        a.forEach { assertTrue(it.optBoolean("kosullu")) }
        a.forEach { assertEquals("[\"not|n1|$gun\"]", it.getJSONArray("ids").toString()) } // hepsi aynı günü işaretler
        // Tekrarlı: ertesi gün yine üç saat
        assertEquals(3, notAlarmlari(v, M.saatMs(gun, "07:00")).count { M.tarihMs(it.getLong("zaman")) == M.gunEkle(gun, 1) })
    }

    @Test fun yaptimDeyinceGununKalaniSusar() {
        val v = veri(); v.notlar.add(ilac())
        // 09:00 bildirimindeki "Yaptım"
        M.olaylariUygula(v, "[{\"tur\":\"yapildi\",\"zaman\":${M.saatMs(gun, "09:01")},\"ids\":[\"not|n1|$gun\"]}]")
        val a = notAlarmlari(v, M.saatMs(gun, "09:02"))
        assertEquals(0, a.count { M.tarihMs(it.getLong("zaman")) == gun }) // 14:00 ve 21:00 gelmez
        assertEquals(3, a.count { M.tarihMs(it.getLong("zaman")) == M.gunEkle(gun, 1) }) // yarın yine gelir
        assertEquals("yapildi", M.notDurum(v, v.notlar[0], gun))
    }

    @Test fun oncedenHaberHerSaatte() {
        val v = veri(); v.notlar.add(ilac("yok", listOf(10)))
        val a = notAlarmlari(v, M.saatMs(gun, "07:00"))
        assertEquals(listOf("08:50", "09:00", "13:50", "14:00", "20:50", "21:00"), a.map { M.saatStr(it.getLong("zaman")) })
        assertEquals(6, a.map { it.getInt("id") }.distinct().size)
        // Yaptım dedikten sonra önceden haberler de gelmez
        v.notBitti["n1|$gun"] = DOGRU
        assertEquals(0, notAlarmlari(v, M.saatMs(gun, "07:00")).size)
    }

    @Test fun gecenSaatlerAtlanir() {
        val v = veri(); v.notlar.add(ilac("yok"))
        val a = notAlarmlari(v, M.saatMs(gun, "15:00"))
        assertEquals(listOf("21:00"), a.map { M.saatStr(it.getLong("zaman")) })
        assertEquals("21:00", M.notGorunenSaat(v.notlar[0], gun, gun, "15:00")) // listede sıradaki saat
        assertEquals("09:00", M.notGorunenSaat(v.notlar[0], gun, gun, "08:00"))
        assertEquals("21:00", M.notGorunenSaat(v.notlar[0], gun, gun, "23:00")) // hepsi geçtiyse sonuncu
        assertEquals("09:00", M.notGorunenSaat(v.notlar[0], gun, "2026-12-20", "23:00")) // başka gün: ilki
    }

    @Test fun eskiTekSaatliHatirlatmaAyniKalir() {
        val v = veri()
        v.notlar.add(Not("e1", "Dişçi", gun, "15:30", "yok", emptyList(), "", true, null))
        val a = notAlarmlari(v, M.saatMs(gun, "07:00")).single()
        assertEquals(M.sayiId("note1$gun"), a.getInt("id")) // eski kimlik: telefonda kurulu alarm bozulmaz
        assertEquals("⏰ 15:30", a.getString("metin")) // "(1/1)" yazmaz
        assertEquals("15:30", M.notGorunenSaat(v.notlar[0], gun, gun, "20:00"))
    }

    @Test fun eskiVeriVeYedek() {
        val v = veri(); v.notlar.add(Not("e1", "Dişçi", gun, "15:30", "yok", emptyList(), "", true, null))
        val eski = v.yazi().replace(",\"ekSaatler\":[]", "")
        val geri = veriOku(eski)
        assertNotNull(geri) // ek saati olmayan eski veri açılır
        assertEquals(emptyList<String>(), geri!!.notlar[0].ekSaatler)
        v.notlar.add(ilac())
        val geri2 = veriOku(v.yazi())!!
        assertEquals(listOf("09:00", "14:00", "21:00"), M.notSaatleri(geri2.notlar[1])) // yedekten aynen gelir
    }
}
