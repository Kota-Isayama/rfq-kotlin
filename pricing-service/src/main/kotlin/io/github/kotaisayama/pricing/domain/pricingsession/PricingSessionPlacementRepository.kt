package io.github.kotaisayama.pricing.domain.pricingsession

interface PricingSessionPlacementRepository {
    fun find(requestId: PricingRequestId): PricingSessionPlacement?

    fun findAll(shardId: PricingShardId): Collection<PricingSessionPlacement>

    fun save(palacement: PricingSessionPlacement)
}