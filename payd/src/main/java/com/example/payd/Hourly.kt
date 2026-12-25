package com.example.payd

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Hourly {
    private const val REQUEST = 1
    const val INTERVAL = 3_600_000L

    fun nightOnly(ctx: Context): Boolean =
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).getBoolean("night_only", true)

    fun setNightOnly(ctx: Context, on: Boolean) =
        ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit().putBoolean("night_only", on).apply()

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(
        ctx, REQUEST, Intent(ctx, AlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun start(ctx: Context) = schedule(ctx, System.currentTimeMillis() + INTERVAL)

    fun schedule(ctx: Context, at: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val p = pi(ctx)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        }
    }

    fun stop(ctx: Context) {
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(ctx))
    }

    fun inNightWindow(): Boolean {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return h >= 22 || h < 7
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Hourly.schedule(ctx, System.currentTimeMillis() + Hourly.INTERVAL)
        if (Hourly.nightOnly(ctx) && !Hourly.inNightWindow()) return
        WatchService.instance?.runNow()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pin = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
            .getString("pin", "") ?: ""
        if (pin.isNotEmpty()) Hourly.start(ctx)
    }
}