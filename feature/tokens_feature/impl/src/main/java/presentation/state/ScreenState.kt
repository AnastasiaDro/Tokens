package presentation.state

import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import com.cerebus.tokens.data.reinforcement.ReinforcementSettings
import domain.repository.*
import kotlinx.coroutines.flow.combine

data class SettingsSnapshot(
    val board: TokenBoard,
    val effects: EffectsSettings,
    val reinforcement: ReinforcementSettings,
)

fun observeSettings(tokens: TokenBoardRepository, effects: WinEffectsRepository, reinforcement: ReinforcementRepository) =
    combine(tokens.board, effects.settings, reinforcement.settings, ::SettingsSnapshot)
