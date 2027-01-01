package io.github.kotaisayama.pricing.domain.pricingsession

import cdm.product.template.TradableProduct

data class PricingSession(
    val requestId: PricingRequestId,
    val product: TradableProduct,
    val objective: PricingObjective
) {
    fun changed(
        product: TradableProduct,
        objective: PricingObjective
    ): PricingSession {
        return this.copy(product = product, objective = objective)
    }
}
