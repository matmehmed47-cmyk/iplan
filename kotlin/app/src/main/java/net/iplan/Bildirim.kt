package net.iplan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import org.json.JSONArray
import org.json.JSONObject

object Bildirim {
    const val KANAL = "hatirlatma"
    const val KANAL_OZET = "ozet"

    fun kanallar(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Planındaki işler ve takvim notların"; enableVibration(true); enableLights(true); lightColor = Color.parseColor("#5A4BD8")
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_OZET, "Özet ve bilgiler", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Haftalık özet ve uygulama bilgileri"
        })
    }

    private fun ac(c: Context, ekran: String, istek: Int, gunsec: String? = null, defter: String? = null): PendingIntent {
        val i = Intent(c, AnaEkran::class.java).putExtra("ekran", ekran).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (gunsec != null) i.putExtra("gunsec", gunsec)
        if (defter != null) i.putExtra("defternot", defter)
        return PendingIntent.getActivity(c, istek, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun goster(c: Context, a: JSONObject) {
        kanallar(c)
        val nid = a.getInt("id")
        val tur = a.optString("tur")
        val ozet = tur == "ozet" || tur == "yenile"
        val b = Notification.Builder(c, if (ozet) KANAL_OZET else KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setColor(Color.parseColor("#5A4BD8"))
            .setContentTitle(a.optString("baslik"))
            .setContentText(a.optString("metin"))
            .setStyle(Notification.BigTextStyle().bigText(a.optString("metin")))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(a.optString("defter").takeIf { it.isNotEmpty() }?.let { ac(c, "defter", nid, defter = it) } ?: ac(c, if (tur == "ozet") "hafta" else "bugun", nid))
        val eylemler = a.optJSONArray("eylemler") ?: JSONArray()
        val ids = (a.optJSONArray("ids") ?: JSONArray()).toString()
        val simge = Icon.createWithResource(c, R.drawable.ic_bildirim)
        for (k in 0 until eylemler.length()) {
            val e = eylemler.getString(k)
            val tekIs = (a.optJSONArray("ids")?.length() ?: 0) == 1
            val ad = when (e) { "yapildi" -> "Yaptım ✓"; "yarina" -> "Yarına aktar"; "bugune" -> if (tekIs) "Bugüne al ✓" else "Hepsini bugüne al"; "birak" -> "Aktarma ✕"; else -> e }
            val i = Intent(c, EylemAlici::class.java).setAction("net.iplan.EYLEM.$nid.$e").putExtra("tur", e).putExtra("ids", ids).putExtra("nid", nid)
            val p = PendingIntent.getBroadcast(c, nid * 7 + k + 1, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(simge, ad, p).build())
        }
        val idDizi = a.optJSONArray("ids") ?: JSONArray()
        val tekId = if (idDizi.length() == 1) idDizi.optString(0).takeIf { !it.startsWith("not|") } else null
        if (eylemler.length() > 0 && (tur != "sabah" || tekId != null)) b.addAction(Notification.Action.Builder(simge, "Gün seç 📅", ac(c, "bugun", nid * 7 + 6, tekId)).build())
        try { c.getSystemService(NotificationManager::class.java).notify(nid, b.build()) } catch (_: SecurityException) {}
    }

    fun kapat(c: Context, nid: Int) { c.getSystemService(NotificationManager::class.java).cancel(nid) }

    fun tesekkur(c: Context, tur: String) {
        kanallar(c)
        val metin = when (tur) { "yapildi" -> "Harika, işaretledim ✅"; "bugune" -> "Bugüne aldım 📌"; "birak" -> "Tamam, aktarmadım"; else -> "Yarına aktardım ➡️" }
        val b = Notification.Builder(c, KANAL_OZET).setSmallIcon(R.drawable.ic_bildirim).setColor(Color.parseColor("#5A4BD8"))
            .setContentTitle(metin).setAutoCancel(true).setTimeoutAfter(4000)
        try { c.getSystemService(NotificationManager::class.java).notify(999002, b.build()) } catch (_: SecurityException) {}
    }

    fun hemen(c: Context, baslik: String, metin: String) {
        goster(c, JSONObject().put("id", 999000).put("tur", "deneme").put("baslik", baslik).put("metin", metin))
    }
}
