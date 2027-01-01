package io.github.kotaisayama.pricing.infrastructure.pricingsession.pricingsessionrepository.jooq

import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository

class JooqPricingSessionRepository(): PricingSessionRepository {
    override fun find(id: PricingRequestId): PricingSession? {
        TODO("Not yet implemented")
    }

    override fun save(session: PricingSession) {
        TODO("Not yet implemented")
    }

    override fun remove(id: PricingRequestId) {
        TODO("Not yet implemented")
    }
}