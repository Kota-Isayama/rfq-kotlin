package io.github.kotaisayama.pricing.domain.rfq

import java.math.BigDecimal
import java.time.Instant

data class ReferencePrice(
    val value: BigDecimal,
    val calculatedAt: Instant,
)

data class Execution(
    val reference: ReferencePrice,
    val price: BigDecimal,
    val executedAt: Instant,
)
