package io.github.kotaisayama.pricing.domain.pricingsession

interface PricingSessionRepository {
    fun find(id: PricingRequestId): PricingSession?
    fun save(session: PricingSession)
    fun remove(id: PricingRequestId)
}
