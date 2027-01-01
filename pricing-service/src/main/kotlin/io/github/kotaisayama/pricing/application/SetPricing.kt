package io.github.kotaisayama.pricing.application

import cdm.product.template.TradableProduct
import io.github.kotaisayama.pricing.domain.pricingsession.PricingObjective
import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository

class SetPricing(
    private val repository: PricingSessionRepository
) {
    fun execute(
        requestId: PricingRequestId,
        product: TradableProduct,
        objective: PricingObjective
    ): PricingSession {
        val session = PricingSession(
            requestId = requestId,
            product = product,
            objective = objective
        )

        repository.save(session)

        return session
    }
}