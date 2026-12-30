package ro.solarcasa.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ro.solarcasa.MainActivity
import ro.solarcasa.R
import ro.solarcasa.SolarCasaApplication
import ro.solarcasa.data.Balance
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.House

/** Home-screen widget "Balanța acum" (Etapa 5, sarcina 2): the answer in words, without opening the app. */
class BalanceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        update(context, (context.applicationContext as SolarCasaApplication).repository.house.value)

    companion object {
        fun update(context: Context, house: House) {
            val manager = AppWidgetManager.getInstance(context)
            val widget = ComponentName(context, BalanceWidget::class.java)
            if (manager.getAppWidgetIds(widget).isNotEmpty()) manager.updateAppWidget(widget, views(context, house))
        }

        private fun views(context: Context, h: House): RemoteViews {
            val f = EnergyMath.flows(h)
            val (title, background, sign) = when {
                h.gridDown -> Triple("Pană de curent. Casa este pe baterie.", R.drawable.widget_deficit, "!")
                f.balance == Balance.Surplus -> Triple("Produci mai mult decât consumi", R.drawable.widget_surplus, "+")
                f.balance == Balance.Even -> Triple("Producția acoperă consumul", R.drawable.widget_even, "=")
                else -> Triple("Consumi mai mult decât produci", R.drawable.widget_deficit, "−")
            }
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return RemoteViews(context.packageName, R.layout.widget_balance).apply {
                setTextViewText(R.id.widget_sign, sign)
                setTextViewText(R.id.widget_title, title)
                setTextViewText(R.id.widget_values, "Panouri ${f.solar.kw()} · Casa ${f.house.kw()} · Baterie ${h.batteryPercent}%")
                setInt(R.id.widget_root, "setBackgroundResource", background)
                setContentDescription(R.id.widget_root, spoken(title, f.solar, f.house, h.batteryPercent))
                setOnClickPendingIntent(R.id.widget_root, open)
            }
        }

        /** Full words for TalkBack: "kilowați", not "kW" (Etapa 5, sarcina 2, scenariul B). */
        fun spoken(title: String, solarKw: Double, houseKw: Double, battery: Int) =
            "$title. Panourile: ${solarKw.fmt()} kilowați. Casa: ${houseKw.fmt()} kilowați. Bateria: $battery la sută."
    }
}
