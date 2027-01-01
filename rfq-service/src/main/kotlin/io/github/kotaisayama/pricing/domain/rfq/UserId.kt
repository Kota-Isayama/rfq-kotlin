package io.github.kotaisayama.pricing.domain.rfq

@JvmInline
value class UserId(
    val value: String
) {
    init {
        require(value.isNotBlank()) { "UserId value must not be blank" }
    }
}
