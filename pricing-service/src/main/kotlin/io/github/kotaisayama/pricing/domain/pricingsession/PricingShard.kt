package io.github.kotaisayama.pricing.domain.pricingsession

data class PricingShard(
    val id: PricingShardId,
    private val sessions: Map<PricingRequestId, PricingSession>
)
