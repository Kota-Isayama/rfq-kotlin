package io.github.kotaisayama.pricing.domain.rfq

import java.math.BigDecimal

@JvmInline
value class Quote(
    val chargeSpread: BigDecimal,
)

