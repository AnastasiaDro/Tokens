package domain.models

data class Token(
    val isChecked: Boolean,
    val checkedColor: Int,
    val id: String = randomTokenId(),
)

internal expect fun randomTokenId(): String
