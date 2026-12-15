package presentation.tokens_screen

import navigation.AppNavigation
import navigation.TokensRoutes

interface TokensNavigator {
    fun selectCount(count: Int)
    fun settings()
    fun photo()
}

internal class AppTokensNavigator(
    private val navigation: AppNavigation,
    private val entryId: String,
    private val routes: TokensRoutes,
) : TokensNavigator {
    override fun selectCount(count: Int) { navigation.dispatch(entryId) { routes.openCount(it, count) } }
    override fun settings() { navigation.dispatch(entryId, routes::openSettings) }
    override fun photo() { navigation.dispatch(entryId, routes::openPhoto) }
}
