package com.siam38.livesubpro.ui.l10n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val LocalUiStrings = staticCompositionLocalOf<UiStrings> { UiStrings.EMPTY }

@Composable
fun UiStringsProvider(container: com.siam38.livesubpro.di.AppContainer, content: @Composable () -> Unit) {
    val l10nState = container.uiLocalization.state.collectAsStateWithLifecycle()
    val layoutDirection = if (l10nState.value.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalUiStrings provides l10nState.value.strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        content()
    }
}

@Composable
fun rememberUiStrings(): UiStrings = LocalUiStrings.current
