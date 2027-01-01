package io.github.kotaisayama.pricing.domain.pricingsession

data class PricingShard(
    val id: PricingShardId,
    val sessions: Set<PricingRequestId>
)
