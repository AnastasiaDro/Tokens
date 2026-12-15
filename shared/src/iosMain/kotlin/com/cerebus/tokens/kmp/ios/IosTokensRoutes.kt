package com.cerebus.tokens.kmp.ios

import androidx.navigation.NavController
import navigation.TokensRoutes

internal object IosTokensRoutes : TokensRoutes {
    override fun openSettings(nav: NavController) {
        nav.navigate(Settings) { launchSingleTop = true }
    }

    override fun openCount(nav: NavController, count: Int) { nav.navigate(IosCountDestination(count)) }
    override fun openColor(nav: NavController) { nav.navigate(IosColorDestination) }
    override fun openPhoto(nav: NavController) {
        nav.navigate(IosPhotoDestination) { launchSingleTop = true }
    }
}
