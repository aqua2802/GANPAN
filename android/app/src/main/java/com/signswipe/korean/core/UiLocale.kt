package com.signswipe.korean.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import java.util.Locale

/**
 * The language of the app's screens. It follows the language picked in the app (onboarding or settings), so
 * menus and settings switch together with the meanings (D-47). Until one is picked it is the first language
 * from the phone's list that has its own strings, else English: the phone's own fallback would keep that
 * language's plural rules and calendar on English screens (QA Q05).
 *
 * The pick is mirrored in plain SharedPreferences because the activity needs it before anything else runs.
 */
object UiLocale {
    /** languages with their own values-* strings; keep in step with res/xml/locales_config.xml */
    val SUPPORTED = setOf("en", "ja")

    private const val PREFS = "ui_locale"
    private const val KEY = "lang"

    private fun saved(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.takeIf { it in SUPPORTED }

    fun pick(context: Context): Locale {
        saved(context)?.let { return Locale.forLanguageTag(it) }
        val locales = context.resources.configuration.locales
        return (0 until locales.size()).map { locales[it] }.firstOrNull { it.language in SUPPORTED } ?: Locale.ENGLISH
    }

    /** [context] with the screen language applied, or [context] itself when it already has it */
    fun wrap(context: Context): Context {
        val locale = pick(context)
        if (context.resources.configuration.locales[0].language == locale.language) return context
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(config)
    }

    /** Uses [lang] for the screens from now on; redraws the activity at once when the language changes. */
    fun apply(context: Context, lang: String) {
        if (lang !in SUPPORTED) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang).commit()
        if (context.resources.configuration.locales[0].language != lang) context.findActivity()?.recreate()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
