package io.github.kotaisayama.pricing.infrastructure.pricingsession.pricingsessionrepository.jooq

import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSessionRepository
import io.github.kotaisayama.pricing.fixtures.PricingSessionMother
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.references.PRICING_SESSIONS
import org.flywaydb.core.Flyway
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeAll
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@Testcontainers
class JooqPricingSessionRepositoryTest {
    companion object {
        @Container
        @JvmField
        val postgres = PostgreSQLContainer("postgres:18")

        @BeforeAll
        @JvmStatic
        fun migrate() {
            Flyway.configure()
                .dataSource(
                    postgres.jdbcUrl,
                    postgres.username,
                    postgres.password,
                )
                .locations("classpath:db/migration")
                .load()
                .migrate()
        }
    }

    private fun withRepository(
        block: (DSLContext, PricingSessionRepository) -> Unit
    ) {
        DriverManager.getConnection(
            postgres.jdbcUrl,
            postgres.username,
            postgres.password
        ).use { connection ->
            connection.autoCommit = false

            val dsl = DSL.using(connection, SQLDialect.POSTGRES)
            val repository = JooqPricingSessionRepository(dsl)

            try {
                block(dsl, repository)
            } finally {
                connection.rollback()
            }
        }
    }

    @Test
    fun `valid data survives round-trip`() {
        withRepository { dsl, repository ->
            val oisSession = PricingSessionMother.ois()

            repository.save(oisSession)

            val restored = repository.find(oisSession.requestId)

            assertEquals(oisSession, restored)
        }
    }

    @Test
    fun `remove deletes the session with the specified requestID`() {
        withRepository { dsl, repository ->
            val id = PricingRequestId("session-1")

            dsl.insertInto(PRICING_SESSIONS)
                .set(PRICING_SESSIONS.REQUEST_ID, id.value)
                .set(PRICING_SESSIONS.PRODUCT, JSONB.valueOf("{}"))
                .set(PRICING_SESSIONS.OBJECTIVE, JSONB.valueOf("{}"))
                .execute()

            repository.remove(id)

            val exists = dsl.fetchExists(
                dsl.selectFrom(PRICING_SESSIONS)
                    .where(PRICING_SESSIONS.REQUEST_ID.eq(id.value))
            )

            assertFalse(exists)
        }
    }
}