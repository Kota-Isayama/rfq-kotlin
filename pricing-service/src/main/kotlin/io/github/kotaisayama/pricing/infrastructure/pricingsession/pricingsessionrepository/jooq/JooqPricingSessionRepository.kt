package io.github.kotaisayama.pricing.infrastructure.pricingsession.pricingsessionrepository.jooq

import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.keys.PRICING_SESSIONS_PKEY
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.records.PricingSessionsRecord
import org.jooq.DSLContext

import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.references.PRICING_SESSIONS
import org.jooq.impl.DSL.excluded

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
        dslContext.insertInto(PRICING_SESSIONS)
            .set(record)
            .onConflict(PRICING_SESSIONS.REQUEST_ID)
            .doUpdate()
            .set(PRICING_SESSIONS.PRODUCT, excluded(PRICING_SESSIONS.PRODUCT))
            .set(PRICING_SESSIONS.OBJECTIVE, excluded(PRICING_SESSIONS.OBJECTIVE))
            .execute()
    }

    override fun remove(id: PricingRequestId) {
        dslContext.deleteFrom(PRICING_SESSIONS)
            .where(PRICING_SESSIONS.REQUEST_ID.eq(id.value))
            .execute()
    }
}