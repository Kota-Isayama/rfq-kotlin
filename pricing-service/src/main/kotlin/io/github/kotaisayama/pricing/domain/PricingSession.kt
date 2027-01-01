package io.github.kotaisayama.pricing.domain

import cdm.product.template.TradableProduct

data class PricingSession(
    val requestId: PricingRequestId,
    val product: TradableProduct,
    val pricingSession: PricingObjective
)
