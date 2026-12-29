package io.github.kotaisayama.rfq.domain.rfq

import java.math.BigDecimal

@JvmInline
value class Quote(
    val chargeSpread: BigDecimal,
)

