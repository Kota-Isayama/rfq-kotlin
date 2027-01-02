package io.github.kotaisayama.pricing.domain.pricingsession

interface PricingShardRepository {
    fun find(id: PricingShardId): PricingShard?

    fun findAll(): List<PricingShard>

    fun save(shard: PricingShard)
}
