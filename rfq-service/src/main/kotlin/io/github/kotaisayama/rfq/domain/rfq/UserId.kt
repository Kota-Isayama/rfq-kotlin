package io.github.kotaisayama.rfq.domain.rfq

value class UserId(
    val value: String
) {
    init {
        require(value.isNotBlank()) { "UserId value must not be blank" }
    }
}
