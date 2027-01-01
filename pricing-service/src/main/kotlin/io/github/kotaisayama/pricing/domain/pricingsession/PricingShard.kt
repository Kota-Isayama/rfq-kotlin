package io.github.kotaisayama.pricing.domain.pricingsession

class PricingShard(
    val id: PricingShardId
) {
    private val sessions = mutableMapOf<PricingRequestId, PricingSession>()

    fun set(session: PricingSession) {
        sessions[session.requestId] = session
    }

    fun remove(id: PricingRequestId) {
        sessions.remove(id)
    }

    fun find(id: PricingRequestId): PricingSession? {
        return sessions.get(id)
    }

    fun findAll(): Collection<PricingSession> {
        return sessions.values.toList()
    }
}
