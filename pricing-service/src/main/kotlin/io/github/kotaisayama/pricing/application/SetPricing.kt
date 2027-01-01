package io.github.kotaisayama.pricing.application

import cdm.product.template.TradableProduct
import io.github.kotaisayama.pricing.domain.pricingsession.PricingObjective
import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository

class SetPricing(
    private val repository: PricingSessionRepository
) {
    data class SetPricingCommand(
        val requestId: PricingRequestId,
        val product: TradableProduct,
        val objective: PricingObjective
    )
    
    fun execute(
        command: SetPricingCommand
    ): PricingSession {
        val session = PricingSession(
            requestId = command.requestId,
            product = command.product,
            objective = command.objective
        )

        repository.save(session)

        return session
    }
}