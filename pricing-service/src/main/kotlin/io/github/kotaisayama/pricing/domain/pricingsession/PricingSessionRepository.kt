package io.github.kotaisayama.pricing.domain.pricingsession

interface PricingSessionRepository {
    fun find(id: PricingRequestId): PricingSession?

    /**
     * Saves the session.
     *
     * If a session with the same request ID already exists,
     * replaces its product and pricing objective.
     * Otherwise, creates a new session.
     */
    fun save(session: PricingSession)

    fun remove(id: PricingRequestId)
}
