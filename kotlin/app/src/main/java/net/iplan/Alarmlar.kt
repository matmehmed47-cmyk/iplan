package net.iplan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Uygulamanın hesapladığı bildirimleri telefonun kendi alarmıyla kurar. Telefon kapanıp açılınca yeniden kurar. */
object Alarmlar {
    private const val DOSYA = "alarmlar.json"
    private const val BITEN = "bitenler.txt"
    private const val OLAY = "olaylar.json"
    private const val GOSTERILEN = "gosterilen.txt"
    private val kilit = Any()

    private fun pi(c: Context, a: JSONObject, bayrak: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? {
        val i = Intent(c, AlarmAlici::class.java).setAction("net.iplan.ALARM." + a.getInt("id")).putExtra("alarm", a.toString())
        return PendingIntent.getBroadcast(c, a.getInt("id"), i, bayrak or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Saat simgesine dokununca iPlan açılsın. */
    private fun acilis(c: Context): PendingIntent =
        PendingIntent.getActivity(c, 1, Intent(c, AnaEkran::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun tamAlarmVar(c: Context): Boolean {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    /** Yeni listeyi kaydet: eskileri iptal et, yenileri kur. */
    fun kur(c: Context, json: String) = synchronized(kilit) {
        val f = File(c.filesDir, DOSYA)
        if (f.exists()) try { iptal(c, JSONArray(f.readText())) } catch (_: Exception) {}
        f.writeText(json)
        File(c.filesDir, BITEN).delete()
        File(c.filesDir, GOSTERILEN).delete()
        planla(c, JSONArray(json))
    }

    /** Telefon yeniden başlayınca ya da uygulama güncellenince kayıtlı listeyi yeniden kur. */
    fun yenidenKur(c: Context) = synchronized(kilit) {
        val f = File(c.filesDir, DOSYA)
        if (f.exists()) try { planla(c, JSONArray(f.readText())) } catch (_: Exception) {}
    }

    private fun planla(c: Context, liste: JSONArray) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val simdi = System.currentTimeMillis()
        val tam = tamAlarmVar(c)
        for (k in 0 until liste.length()) {
            val a = liste.getJSONObject(k)
            val zaman = a.getLong("zaman")
            if (zaman <= simdi) continue
            val p = pi(c, a) ?: continue
            // Saati olan işler çalar saat türüyle (telefon hiç ertelemez); özetler sessiz tam alarmla (saat simgesi kalabalık olmasın).
            val saatli = a.optString("tur") in setOf("is", "not", "eve")
            try {
                if (tam && saatli) am.setAlarmClock(AlarmManager.AlarmClockInfo(zaman, acilis(c)), p)
                else if (tam) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p)
            } catch (_: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, p)
            }
        }
    }

    private fun iptal(c: Context, liste: JSONArray) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (k in 0 until liste.length()) {
            val p = pi(c, liste.getJSONObject(k), PendingIntent.FLAG_NO_CREATE) ?: continue
            am.cancel(p); p.cancel()
        }
    }

    /** Deneme: bir dakika sonra (uygulama kapalıyken bile) bildirim. */
    fun denemeKur(c: Context) {
        val a = JSONObject().put("id", 999001).put("tur", "deneme").put("zaman", System.currentTimeMillis() + 60_000)
            .put("baslik", "Arka planda da çalışıyorum 🎉").put("metin", "Uygulama kapalıyken bile hatırlatmaların zamanında gelecek.")
            .put("ids", JSONArray()).put("eylemler", JSONArray())
        planla(c, JSONArray().put(a))
    }

    /** Gelen (ya da bilerek susturulan) her bildirimi not eder: gelmeyenleri sonra sayabilmek için. */
    fun gosterildi(c: Context, id: Int) = synchronized(kilit) { File(c.filesDir, GOSTERILEN).appendText("$id\n") }

    /** Son 2 günde zamanı geçtiği hâlde hiç gelmeyen hatırlatma sayısı (telefon uygulamayı kapattıysa olur). */
    fun kacanlar(c: Context): Int = synchronized(kilit) {
        val f = File(c.filesDir, DOSYA)
        if (!f.exists()) return@synchronized 0
        val gelen = File(c.filesDir, GOSTERILEN).let { if (it.exists()) it.readLines().toSet() else emptySet() }
        val simdi = System.currentTimeMillis()
        val liste = try { JSONArray(f.readText()) } catch (_: Exception) { return@synchronized 0 }
        (0 until liste.length()).map { liste.getJSONObject(it) }.count {
            val z = it.optLong("zaman"); it.optString("tur") != "deneme" &&
                z < simdi - 3 * 60_000 && z > simdi - 48 * 3600_000 && !gelen.contains(it.optInt("id").toString())
        }
    }

    /** Bildirimden "Yarına aktar": uygulama açılmasa da yarın aynı saatte yine hatırlatsın. */
    fun yarinaKur(c: Context, nid: Int) = synchronized(kilit) {
        val f = File(c.filesDir, DOSYA)
        val liste = try { JSONArray(f.readText()) } catch (_: Exception) { return@synchronized }
        for (k in 0 until liste.length()) {
            val a = liste.getJSONObject(k)
            if (a.optInt("id") != nid || a.optString("tur") !in setOf("is", "not")) continue
            val yeni = JSONObject(a.toString()).put("id", ((nid.toLong() * 31 + 7) % 2_000_000_000 + 1).toInt()).put("zaman", a.getLong("zaman") + 24 * 3600_000L)
            liste.put(yeni); f.writeText(liste.toString())
            planla(c, JSONArray().put(yeni))
            return@synchronized
        }
    }

    fun bitenler(c: Context): Set<String> = synchronized(kilit) {
        val f = File(c.filesDir, BITEN)
        if (f.exists()) f.readLines().filter { it.isNotBlank() }.toSet() else emptySet()
    }

    /** Bildirimden "Yaptım" ya da "Yarına aktar" basılınca: uygulama sonra açılınca okur. */
    fun olayEkle(c: Context, tur: String, ids: JSONArray) = synchronized(kilit) {
        val f = File(c.filesDir, OLAY)
        val dizi = try { if (f.exists()) JSONArray(f.readText()) else JSONArray() } catch (_: Exception) { JSONArray() }
        dizi.put(JSONObject().put("tur", tur).put("ids", ids).put("zaman", System.currentTimeMillis()))
        f.writeText(dizi.toString())
        val b = File(c.filesDir, BITEN)
        val sb = StringBuilder()
        for (k in 0 until ids.length()) sb.append(ids.getString(k)).append('\n')
        b.appendText(sb.toString())
    }

    fun olaylariAl(c: Context): String = synchronized(kilit) {
        val f = File(c.filesDir, OLAY)
        if (!f.exists()) return@synchronized "[]"
        val s = f.readText(); f.delete(); s
    }
}

class AlarmAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val a = try { JSONObject(i.getStringExtra("alarm") ?: return) } catch (_: Exception) { return }
        Alarmlar.gosterildi(c, a.optInt("id"))
        if (a.optBoolean("kosullu")) {
            // Akşam sorusu: işler bildirimden zaten yapıldıysa sorma
            val ids = a.optJSONArray("ids") ?: JSONArray()
            val biten = Alarmlar.bitenler(c)
            if (ids.length() > 0 && (0 until ids.length()).all { biten.contains(ids.getString(it)) }) return
        }
        Bildirim.goster(c, a)
    }
}

class EylemAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val tur = i.getStringExtra("tur") ?: return
        val ids = try { JSONArray(i.getStringExtra("ids") ?: "[]") } catch (_: Exception) { JSONArray() }
        Alarmlar.olayEkle(c, tur, ids)
        if (tur == "yarina") Alarmlar.yarinaKur(c, i.getIntExtra("nid", 0))
        Bildirim.kapat(c, i.getIntExtra("nid", 0))
        Bildirim.tesekkur(c, tur)
    }
}

class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { Alarmlar.yenidenKur(c) }
}
