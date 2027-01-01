package io.github.kotaisayama.pricing.domain.pricingsession

class AssignedPricingShards {
    private val shards = mutableMapOf<PricingShardId, PricingShard>()

    fun assign(shard: PricingShard) {
        if (shard.id in shards) {
            throw IllegalArgumentException("Pricing shard ${shard.id} has already been assigned")
        }
        shards[shard.id] = shard
    }

    fun revoke(id: PricingShardId) {
        shards.remove(id)
    }

    fun find(id: PricingShardId): PricingShard? {
        return shards[id]
    }

    fun findAll(): Collection<PricingShard> {
        return shards.values.toList()
    }

    fun isAssigned(shardId: PricingShardId): Boolean {
        return shards.containsKey(shardId)
    }
}
