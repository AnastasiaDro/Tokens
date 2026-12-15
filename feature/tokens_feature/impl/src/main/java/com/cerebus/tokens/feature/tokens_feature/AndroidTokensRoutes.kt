package com.cerebus.tokens.feature.tokens_feature

import androidx.navigation.NavController
import com.cerebus.tokens.feature.tokens_feature.api.TokensSettings
import com.cerebus.tokens.reinforcement_photo.api.ReinforcementPhotoMediator
import navigation.TokensRoutes

internal class AndroidTokensRoutes(private val photoMediator: Lazy<ReinforcementPhotoMediator>) : TokensRoutes {
    override fun openSettings(nav: NavController) {
        nav.navigate(TokensSettings) { launchSingleTop = true }
    }

    override fun openCount(nav: NavController, count: Int) { nav.navigate(CountDestination(count)) }
    override fun openColor(nav: NavController) { nav.navigate(ColorDestination) }
    override fun openPhoto(nav: NavController) { photoMediator.value.open(nav) }
}
