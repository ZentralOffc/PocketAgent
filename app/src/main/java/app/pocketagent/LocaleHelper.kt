package app.pocketagent

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Per-app language without AppCompat. `lang` is "system", "en" or "in". */
object LocaleHelper {
    fun wrap(base: Context): Context {
        val lang = base.getSharedPreferences("pa_settings", Context.MODE_PRIVATE).getString("lang", "system") ?: "system"
        if (lang == "system") return base
        val locale = Locale(lang)
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        return base.createConfigurationContext(cfg)
    }
}
