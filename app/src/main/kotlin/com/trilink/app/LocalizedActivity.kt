package com.trilink.app

import android.content.Context
import android.os.Build
import androidx.activity.ComponentActivity
import com.trilink.app.settings.AppLanguage
import com.trilink.app.settings.AppLocale

/**
 * Applies the saved app language to the activity context. Below API 33 this also recreates
 * screens that return from the back stack with a stale locale.
 */
abstract class LocalizedActivity : ComponentActivity() {
    private var appliedLanguage: AppLanguage = AppLanguage.SYSTEM

    override fun attachBaseContext(newBase: Context) {
        appliedLanguage = AppLocale.persisted(newBase)
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val current = AppLocale.persisted(this)
            if (current != appliedLanguage) {
                appliedLanguage = current
                recreate()
            }
        }
    }
}
