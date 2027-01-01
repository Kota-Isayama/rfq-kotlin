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
        return dslContext.selectFrom(PRICING_SESSIONS)
            .where(PRICING_SESSIONS.REQUEST_ID.eq(id.value))
            .fetchOne()
            ?.let{ PricingSessionRecordMapper().toDomain(it)}

    }

    override fun save(session: PricingSession) {
        val record = PricingSessionRecordMapper().toRecord(session)
        dslContext.insertInto(PRICING_SESSIONS).set(record).execute()
    }

    override fun remove(id: PricingRequestId) {
        dslContext.deleteFrom(PRICING_SESSIONS)
            .where(PRICING_SESSIONS.REQUEST_ID.eq(id.value))
            .execute()
    }
}