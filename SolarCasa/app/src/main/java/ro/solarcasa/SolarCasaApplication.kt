package ro.solarcasa

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ro.solarcasa.data.AppSettings
import ro.solarcasa.data.FamilyMember
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.PushChannel
import ro.solarcasa.ui.BalanceWidget
import ro.solarcasa.ui.Notifier

/** Manual dependency injection: one repository for the whole app. It also connects the data layer to Android. */
class SolarCasaApplication : Application() {
    val repository by lazy { HouseRepository() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        repository.set { it.copy(settings = loadSettings(it.settings)) }
        scope.launch {
            repository.pushes.collect { push ->
                val s = repository.house.value.settings
                val wanted = push.channel == PushChannel.Critical ||
                    (if (push.id in 80..89) s.notifyCar else if (push.id in 20..29) s.notifyAppliances else true)
                // Without the permission, the same text appears inside the app.
                if (wanted && !Notifier.post(this@SolarCasaApplication, push)) repository.show("${push.title}. ${push.text}")
            }
        }
        scope.launch { repository.house.collect { BalanceWidget.update(this@SolarCasaApplication, it) } }
        scope.launch { repository.house.map { it.settings }.distinctUntilChanged().drop(1).collect(::saveSettings) }
    }

    private val prefs get() = getSharedPreferences("settings", MODE_PRIVATE)

    private fun loadSettings(default: AppSettings) = with(prefs) {
        AppSettings(
            largeText = getBoolean("largeText", default.largeText),
            highContrast = getBoolean("highContrast", default.highContrast),
            reduceMotion = getBoolean("reduceMotion", default.reduceMotion),
            notifyAppliances = getBoolean("notifyAppliances", default.notifyAppliances),
            notifyCar = getBoolean("notifyCar", default.notifyCar),
            family = getString("family", null)?.lines()?.mapNotNull { line ->
                line.split('|').takeIf { it.size == 4 }?.let { (id, name, role, notify) -> FamilyMember(id, name, role, notify == "true") }
            } ?: default.family,
        )
    }

    private fun saveSettings(s: AppSettings) = prefs.edit()
        .putBoolean("largeText", s.largeText)
        .putBoolean("highContrast", s.highContrast)
        .putBoolean("reduceMotion", s.reduceMotion)
        .putBoolean("notifyAppliances", s.notifyAppliances)
        .putBoolean("notifyCar", s.notifyCar)
        .putString("family", s.family.joinToString("\n") { "${it.id}|${it.name.replace('|', '/')}|${it.role}|${it.notify}" })
        .apply()
}
