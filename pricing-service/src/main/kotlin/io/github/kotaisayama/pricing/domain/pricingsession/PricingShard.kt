package io.github.kotaisayama.pricing.domain.pricingsession

data class PricingShard(
    val id: PricingShardId,
    val sessions: Set<PricingRequestId>
) {
    fun withNewSession(requestId: PricingRequestId): PricingShard{
        return PricingShard(
            id = id,
            sessions = sessions + requestId
        )
    }

    fun withRemoved(requestId: PricingRequestId): PricingShard {
        return PricingShard(
            id = id,
            sessions = sessions - requestId
        )
    }

    fun allRequestIds(): Collection<PricingRequestId> {
        return sessions.toList()
    }
}
