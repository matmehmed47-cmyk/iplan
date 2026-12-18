package net.iplan

import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verki deftere tek seferde 15.000 harfe kadar yazabilmeli; fazlası kesilmeli. */
class UzunYaziTest {
    private fun defterYazisi(uzunluk: Int): String {
        val girdi = buildJsonObject {
            putJsonArray("defter") { addJsonObject { put("islem", "yeni"); put("kategori", "Genel"); put("yazi", "a".repeat(uzunluk)) } }
        }
        val e = VerkiYerel.islemler(girdi).single().jsonObject
        return e["yazi"]!!.jsonPrimitive.content
    }

    @Test fun onBesBinHarfTamKalir() = assertEquals(15000, defterYazisi(15000).length)

    @Test fun fazlasiKesilir() = assertEquals(15000, defterYazisi(20000).length)

    @Test fun eskiSinirArtikKesmez() = assertEquals(9000, defterYazisi(9000).length)
}
