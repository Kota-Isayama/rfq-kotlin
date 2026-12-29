package io.github.kotaisayama.rfq.domain.rfq

import cdm.product.template.TradableProduct
import com.rosetta.model.lib.meta.Reference
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class RfqTest {
    // Product validation and Reference resolution are outside these state-transition tests.
    private val product = mock(TradableProduct::class.java)
    private val quoteTarget = mock(Reference::class.java)
    private val rfqId = RfqId(UUID.fromString("00000000-0000-0000-0000-000000000001"))
    private val salesId = UserId("sales-1")
    private val traderId = UserId("trader-1")
    private val unrelatedUserId = UserId("other-user")

    private val registeredAt = Instant.parse("2026-01-01T00:00:00Z")
    private val quotedAt = registeredAt.plusSeconds(20)
    private val requotedAt = registeredAt.plusSeconds(30)
    private val doneRequestedAt = registeredAt.plusSeconds(40)
    private val executedAt = registeredAt.plusSeconds(60)
    private val expiresAt = registeredAt.plusSeconds(120)

    private val quote = Quote(BigDecimal("0.0002"))
    private val revisedQuote = Quote(BigDecimal("0.0003"))
    private val referencePrice = ReferencePrice(
        value = BigDecimal("0.0150"),
        calculatedAt = executedAt.minusSeconds(1),
    )

    @Test
    fun `new RFQ starts unquoted and expires two minutes after registration`() {
        val rfq = Rfq.new(
            id = rfqId,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
        )

        assertEquals(rfqId, rfq.id)
        assertSame(product, rfq.product)
        assertSame(quoteTarget, rfq.quoteTarget)
        assertEquals(salesId, rfq.salesId)
        assertEquals(traderId, rfq.traderId)
        assertEquals(registeredAt, rfq.registeredAt)
        assertEquals(expiresAt, rfq.expiresAt)
    }

    @Test
    fun `assigned trader can quote an RFQ during its validity period`() {
        val before = unquoted()

        val after = before.quoted(quote, expiresAt.minusNanos(1), traderId)

        assertEquals(quote, after.quote)
        assertEquals(expiresAt.minusNanos(1), after.quotedAt)
        assertRegistrationUnchanged(before, after)
    }

    @Test
    fun `a quote can be provided at the registration instant`() {
        val after = unquoted().quoted(quote, registeredAt, traderId)

        assertEquals(registeredAt, after.quotedAt)
    }

    @Test
    fun `successive actions may share the same timestamp without reversing event order`() {
        val reference = referencePrice.copy(calculatedAt = registeredAt)
        val after = unquoted()
            .quoted(quote, registeredAt, traderId)
            .reQuoted(revisedQuote, registeredAt, traderId)
            .doneRequested(registeredAt, salesId)
            .executed(reference, registeredAt, traderId)

        assertEquals(registeredAt, after.quotedAt)
        assertEquals(registeredAt, after.doneRequestedAt)
        assertEquals(registeredAt, after.execution.executedAt)
        assertEquals(revisedQuote, after.quote)
        assertEquals(BigDecimal("0.0153"), after.execution.price)
    }

    @Test
    fun `only the assigned trader can provide the initial quote`() {
        val before = unquoted()

        listOf(salesId, unrelatedUserId).forEach { actor ->
            assertFailsWith<IllegalArgumentException> {
                before.quoted(quote, quotedAt, actor)
            }
        }
    }

    @Test
    fun `a quote cannot be provided before registration`() {
        assertFailsWith<IllegalArgumentException> {
            unquoted().quoted(quote, registeredAt.minusNanos(1), traderId)
        }
    }

    @Test
    fun `a quote cannot be provided at or after expiry`() {
        listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException>("quotedAt = $time") {
                unquoted().quoted(quote, time, traderId)
            }
        }
    }

    @Test
    fun `requote replaces the current quote and updates its timestamp without changing the previous RFQ`() {
        val before = quoted()

        val after = before.reQuoted(revisedQuote, requotedAt, traderId)

        assertEquals(revisedQuote, after.quote)
        assertEquals(requotedAt, after.quotedAt)
        assertEquals(quote, before.quote)
        assertEquals(quotedAt, before.quotedAt)
        assertRegistrationUnchanged(before, after)
    }

    @Test
    fun `only the assigned trader can revise a quote`() {
        val before = quoted()

        listOf(salesId, unrelatedUserId).forEach { actor ->
            assertFailsWith<IllegalArgumentException> {
                before.reQuoted(revisedQuote, requotedAt, actor)
            }
        }
    }

    @Test
    fun `requoting cannot move the quote timestamp backwards`() {
        assertFailsWith<IllegalArgumentException> {
            quoted().reQuoted(revisedQuote, quotedAt.minusNanos(1), traderId)
        }
    }

    @Test
    fun `requoting is not allowed at or after expiry`() {
        listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException>("requotedAt = $time") {
                quoted().reQuoted(revisedQuote, time, traderId)
            }
        }
    }

    @Test
    fun `registering sales can request done while preserving the latest quote`() {
        val before = quoted().reQuoted(revisedQuote, requotedAt, traderId)

        val after = before.doneRequested(doneRequestedAt, salesId)

        assertEquals(revisedQuote, after.quote)
        assertEquals(requotedAt, after.quotedAt)
        assertEquals(doneRequestedAt, after.doneRequestedAt)
        assertRegistrationUnchanged(before, after)
    }

    @Test
    fun `only the registering sales can request done`() {
        val before = quoted()

        listOf(traderId, unrelatedUserId).forEach { actor ->
            assertFailsWith<IllegalArgumentException> {
                before.doneRequested(doneRequestedAt, actor)
            }
        }
    }

    @Test
    fun `done cannot be requested before the latest quote`() {
        val before = quoted().reQuoted(revisedQuote, requotedAt, traderId)

        assertFailsWith<IllegalArgumentException> {
            before.doneRequested(requotedAt.minusNanos(1), salesId)
        }
    }

    @Test
    fun `done cannot be requested at or after expiry`() {
        listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException>("doneRequestedAt = $time") {
                quoted().doneRequested(time, salesId)
            }
        }
    }

    @Test
    fun `assigned trader executes at the reference price plus the agreed charge and preserves the execution basis`() {
        val before = doneRequested()

        val after = before.executed(referencePrice, executedAt, traderId)

        assertEquals(quote, after.quote)
        assertEquals(quotedAt, after.quotedAt)
        assertEquals(doneRequestedAt, after.doneRequestedAt)
        assertEquals(referencePrice, after.execution.reference)
        assertEquals(BigDecimal("0.0152"), after.execution.price)
        assertEquals(executedAt, after.execution.executedAt)
        assertRegistrationUnchanged(before, after)
    }

    @Test
    fun `a negative agreed charge decreases the execution price`() {
        val negativeQuote = Quote(BigDecimal("-0.0002"))
        val before = unquoted()
            .quoted(negativeQuote, quotedAt, traderId)
            .doneRequested(doneRequestedAt, salesId)

        val after = before.executed(referencePrice, executedAt, traderId)

        assertEquals(negativeQuote, after.quote)
        assertEquals(BigDecimal("0.0148"), after.execution.price)
    }

    @Test
    fun `only the assigned trader can execute an RFQ`() {
        val before = doneRequested()

        listOf(salesId, unrelatedUserId).forEach { actor ->
            assertFailsWith<IllegalArgumentException> {
                before.executed(referencePrice, executedAt, actor)
            }
        }
    }

    @Test
    fun `execution cannot precede the done request`() {
        val invalidTime = doneRequestedAt.minusNanos(1)
        val earlierReference = referencePrice.copy(calculatedAt = invalidTime.minusNanos(1))

        assertFailsWith<IllegalArgumentException> {
            doneRequested().executed(earlierReference, invalidTime, traderId)
        }
    }

    @Test
    fun `execution is not allowed at or after expiry`() {
        listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException>("executedAt = $time") {
                doneRequested().executed(referencePrice, time, traderId)
            }
        }
    }

    @Test
    fun `assigned trader can reject a done request before expiry`() {
        val before = doneRequested()

        val after = before.rejected(expiresAt.minusNanos(1), traderId)

        assertEquals(expiresAt.minusNanos(1), after.rejectedAt)
        assertRegistrationUnchanged(before, after)
    }

    @Test
    fun `only the assigned trader can reject a done request`() {
        val before = doneRequested()

        listOf(salesId, unrelatedUserId).forEach { actor ->
            assertFailsWith<IllegalArgumentException> {
                before.rejected(executedAt, actor)
            }
        }
    }

    @Test
    fun `rejection cannot precede the done request`() {
        assertFailsWith<IllegalArgumentException> {
            doneRequested().rejected(doneRequestedAt.minusNanos(1), traderId)
        }
    }

    @Test
    fun `rejection is not allowed at or after expiry`() {
        listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException>("rejectedAt = $time") {
                doneRequested().rejected(time, traderId)
            }
        }
    }

    @Test
    fun `registering sales can cancel every active state without changing registration attributes`() {
        activeStates().forEach { before ->
            val after = before.cancelled(expiresAt.minusNanos(1), salesId)

            assertEquals(expiresAt.minusNanos(1), after.cancelledAt)
            assertRegistrationUnchanged(before, after)
        }
    }

    @Test
    fun `only the registering sales can cancel any active state`() {
        activeStates().forEach { before ->
            listOf(traderId, unrelatedUserId).forEach { actor ->
                assertFailsWith<IllegalArgumentException> {
                    before.cancelled(executedAt, actor)
                }
            }
        }
    }

    @Test
    fun `cancellation cannot precede the most recent event of an active state`() {
        val cases = listOf(
            unquoted() to registeredAt,
            quoted() to quotedAt,
            doneRequested() to doneRequestedAt,
        )

        cases.forEach { (before, lastEventAt) ->
            assertFailsWith<IllegalArgumentException> {
                before.cancelled(lastEventAt.minusNanos(1), salesId)
            }
        }
    }

    @Test
    fun `cancellation is not allowed at or after expiry in any active state`() {
        activeStates().forEach { before ->
            listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
                assertFailsWith<IllegalArgumentException>("cancelledAt = $time") {
                    before.cancelled(time, salesId)
                }
            }
        }
    }

    @Test
    fun `all active states can expire at the deadline or later without changing registration attributes`() {
        activeStates().forEach { before ->
            listOf(expiresAt, expiresAt.plusNanos(1)).forEach { time ->
                val after = before.expired(time)

                assertRegistrationUnchanged(before, after)
            }
        }
    }

    @Test
    fun `no active state can expire before its deadline`() {
        activeStates().forEach { before ->
            assertFailsWith<IllegalArgumentException> {
                before.expired(expiresAt.minusNanos(1))
            }
        }
    }

    @Test
    fun `unquoted and expired snapshots require a deadline strictly after registration`() {
        val unquoted = unquoted()
        val expired = unquoted.expired(expiresAt)

        listOf(registeredAt, registeredAt.minusNanos(1)).forEach { time ->
            assertFailsWith<IllegalArgumentException> { unquoted.copy(expiresAt = time) }
            assertFailsWith<IllegalArgumentException> { expired.copy(expiresAt = time) }
        }
    }

    @Test
    fun `a quoted snapshot cannot be constructed with a quote outside its validity period`() {
        val state = quoted()

        assertFailsWith<IllegalArgumentException> {
            state.copy(quotedAt = registeredAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(quotedAt = expiresAt)
        }
    }

    @Test
    fun `a done requested snapshot requires ordered timestamps within its validity period`() {
        val state = doneRequested()

        assertFailsWith<IllegalArgumentException> {
            state.copy(quotedAt = registeredAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(doneRequestedAt = quotedAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(doneRequestedAt = expiresAt)
        }
    }

    @Test
    fun `a done snapshot requires ordered timestamps and execution before expiry`() {
        val state = doneRequested().executed(referencePrice, executedAt, traderId)

        assertFailsWith<IllegalArgumentException> {
            state.copy(quotedAt = registeredAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(doneRequestedAt = quotedAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(
                execution = state.execution.copy(
                    executedAt = doneRequestedAt.minusNanos(1),
                    reference = referencePrice.copy(calculatedAt = doneRequestedAt.minusNanos(2)),
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(execution = state.execution.copy(executedAt = expiresAt))
        }
    }

    @Test
    fun `a rejected snapshot requires a rejection timestamp within its validity period`() {
        val state = doneRequested().rejected(executedAt, traderId)

        assertFailsWith<IllegalArgumentException> {
            state.copy(rejectedAt = registeredAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(rejectedAt = expiresAt)
        }
    }

    @Test
    fun `a cancelled snapshot requires a cancellation timestamp within its validity period`() {
        val state = unquoted().cancelled(executedAt, salesId)

        assertFailsWith<IllegalArgumentException> {
            state.copy(cancelledAt = registeredAt.minusNanos(1))
        }
        assertFailsWith<IllegalArgumentException> {
            state.copy(cancelledAt = expiresAt)
        }
    }

    private fun unquoted(): Unquoted = Rfq.new(
        id = rfqId,
        product = product,
        quoteTarget = quoteTarget,
        salesId = salesId,
        traderId = traderId,
        registeredAt = registeredAt,
    )

    private fun quoted(): Quoted =
        unquoted().quoted(quote, quotedAt, traderId)

    private fun doneRequested(): DoneRequested =
        quoted().doneRequested(doneRequestedAt, salesId)

    private fun activeStates(): List<Active> =
        listOf(unquoted(), quoted(), doneRequested())

    private fun assertRegistrationUnchanged(before: Rfq, after: Rfq) {
        assertEquals(before.id, after.id, "id")
        assertSame(before.product, after.product, "product")
        assertSame(before.quoteTarget, after.quoteTarget, "quoteTarget")
        assertEquals(before.salesId, after.salesId, "salesId")
        assertEquals(before.traderId, after.traderId, "traderId")
        assertEquals(before.registeredAt, after.registeredAt, "registeredAt")
        assertEquals(before.expiresAt, after.expiresAt, "expiresAt")
    }
}
