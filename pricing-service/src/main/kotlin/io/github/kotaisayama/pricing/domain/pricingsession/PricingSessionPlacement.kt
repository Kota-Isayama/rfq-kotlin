package io.github.kotaisayama.pricing.domain.pricingsession

data class PricingSessionPlacement(
    val requestId: PricingRequestId,
    val shardId: PricingShardId,
)
