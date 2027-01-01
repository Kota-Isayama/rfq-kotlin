package io.github.kotaisayama.pricing.application

import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository

class StopPricing(
    private val repository: PricingSessionRepository
) {
    data class Command(
        val id: PricingRequestId
    )

    fun execute(command: Command): PricingRequestId {
        repository.remove(command.id)

        return command.id
    }
}
