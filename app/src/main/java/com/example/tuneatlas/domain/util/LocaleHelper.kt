package com.example.tuneatlas.domain.util

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import com.example.R
import com.example.tuneatlas.domain.model.AppLanguageMode
import java.util.Locale

data class LocalizedEnvironment(
    val context: Context,
    val configuration: Configuration,
    val isRtl: Boolean,
    val languageTag: String
)

/**
 * Resolves a localized [Context], [Configuration], and the language's `is_rtl` boolean flag
 * from `res/values-<lang>/strings.xml` so all screens, placeholders, and previews adapt cleanly
 * whenever a new language resource folder is added.
 */
object LocaleHelper {

    fun resolveEnvironment(baseContext: Context, languageMode: AppLanguageMode): LocalizedEnvironment {
        val targetLocale = when (val tag = languageMode.languageTag) {
            null -> baseContext.resources.configuration.locales.get(0) ?: Locale.getDefault()
            else -> Locale.forLanguageTag(tag)
        }

        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val localizedContext = baseContext.createConfigurationContext(config)
        val isRtl = runCatching {
            localizedContext.resources.getBoolean(R.bool.is_rtl)
        }.getOrDefault(false)

        return LocalizedEnvironment(
            context = localizedContext,
            configuration = config,
            isRtl = isRtl,
            languageTag = targetLocale.language
        )
    }

    fun getString(
        baseContext: Context,
        languageMode: AppLanguageMode,
        @StringRes resId: Int,
        vararg formatArgs: Any
    ): String {
        val env = resolveEnvironment(baseContext, languageMode)
        return if (formatArgs.isEmpty()) {
            env.context.getString(resId)
        } else {
            env.context.getString(resId, *formatArgs)
        }
    }
}
