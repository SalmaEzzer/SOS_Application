package com.supmti.sos_application.core

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class Language(val tag: String) {
    French("fr-MA"), Arabic("ar-MA");

    companion object {
        fun from(tag: String?) = entries.firstOrNull { it.tag == tag } ?: French
    }
}

class LanguageStore(initial: String?, private val persist: (String) -> Unit) {
    private val current = MutableStateFlow(Language.from(initial))
    val language = current.asStateFlow()

    fun select(value: Language) {
        persist(value.tag)
        current.value = value
    }

    companion object {
        fun open(context: Context): LanguageStore {
            val prefs = context.getSharedPreferences("sos_language", Context.MODE_PRIVATE)
            return LanguageStore(prefs.getString("locale", null)) {
                prefs.edit().putString("locale", it).apply()
            }
        }
    }
}

@Composable
fun LocalizedContent(store: LanguageStore, content: @Composable () -> Unit) {
    val language by store.language.collectAsState()
    val base = LocalContext.current
    val config = LocalConfiguration.current
    val localized = remember(base, config, language) {
        val locale = Locale.forLanguageTag(language.tag)
        base.createConfigurationContext(Configuration(config).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        })
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
        LocalResources provides localized.resources,
        LocalLayoutDirection provides if (language == Language.Arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}
