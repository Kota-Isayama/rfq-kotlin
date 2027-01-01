package io.github.kotaisayama.pricing.infrastructure.pricingsession.pricingsessionrepository.jooq

import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.keys.PRICING_SESSIONS_PKEY
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.records.PricingSessionsRecord
import org.jooq.DSLContext

import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.references.PRICING_SESSIONS

class JooqPricingSessionRepository(
    private val dslContext: DSLContext,
): PricingSessionRepository {
    override fun find(id: PricingRequestId): PricingSession? {
        TODO("Not yet implemented")
    }

    override fun save(session: PricingSession) {
        TODO("Not yet implemented")
    }

    override fun remove(id: PricingRequestId) {
        dslContext.deleteFrom<PricingSessionsRecord>(PRICING_SESSIONS)
            .where(PRICING_SESSIONS.REQUEST_ID.eq(id.value))
            .execute()
    }
}