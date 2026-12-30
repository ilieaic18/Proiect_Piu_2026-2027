package ro.solarcasa.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ro.solarcasa.MainActivity
import ro.solarcasa.R
import ro.solarcasa.SolarCasaApplication
import ro.solarcasa.data.Push
import ro.solarcasa.data.PushChannel

/**
 * Phone notifications. A tap opens the right screen (deep link through MainActivity).
 * 28_notification_permission: check `areNotificationsEnabled()` before a notification is sent.
 */
object Notifier {
    const val EXTRA_APPLIANCE = "appliance"
    const val EXTRA_NOTIFICATION = "notification"

    fun allowed(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Returns false when the user did not allow notifications. */
    fun post(context: Context, push: Push): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Two channels: the user can silence the information and keep the critical alerts.
        manager.createNotificationChannel(NotificationChannel("alerts", "Alerte critice", NotificationManager.IMPORTANCE_HIGH))
        manager.createNotificationChannel(NotificationChannel("info", "Aparate, mașină și reguli", NotificationManager.IMPORTANCE_DEFAULT))
        if (!allowed(context)) return false
        val critical = push.channel == PushChannel.Critical
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, push.open)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val builder = NotificationCompat.Builder(context, if (critical) "alerts" else "info")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(push.title)
            .setContentText(push.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(push.text))
            .setPriority(if (critical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (critical) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(PendingIntent.getActivity(context, push.id, open, flags))
            .setAutoCancel(true)
        push.cancelAppliance?.let { id ->
            val cancel = Intent(context, CancelReceiver::class.java).putExtra(EXTRA_APPLIANCE, id).putExtra(EXTRA_NOTIFICATION, push.id)
            builder.addAction(0, "Anulează programarea", PendingIntent.getBroadcast(context, push.id, cancel, flags))
        }
        manager.notify(push.id, builder.build())
        return true
    }
}

/** "Anulează programarea" in the notification (Sarcina 2, scenariul B, E2). It does not open the app. */
class CancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Notifier.EXTRA_APPLIANCE) ?: return
        (context.applicationContext as SolarCasaApplication).repository.cancelSchedule(id)
        NotificationManagerCompat.from(context).cancel(intent.getIntExtra(Notifier.EXTRA_NOTIFICATION, 0))
    }
}
