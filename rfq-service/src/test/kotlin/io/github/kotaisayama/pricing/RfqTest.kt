package io.github.kotaisayama.pricing.domain.rfq

import cdm.base.datetime.AdjustableDate
import cdm.base.datetime.AdjustableOrRelativeDate
import cdm.base.datetime.BusinessCenters
import cdm.base.datetime.BusinessDayAdjustments
import cdm.base.datetime.BusinessDayConventionEnum
import cdm.base.datetime.CalculationPeriodFrequency
import cdm.base.datetime.DayTypeEnum
import cdm.base.datetime.Frequency
import cdm.base.datetime.Offset
import cdm.base.datetime.PeriodEnum
import cdm.base.datetime.PeriodExtendedEnum
import cdm.base.datetime.RelativeDateOffset
import cdm.base.datetime.RollConventionEnum
import cdm.base.datetime.daycount.DayCountFractionEnum
import cdm.base.math.NonNegativeQuantitySchedule
import cdm.base.math.UnitType
import cdm.base.staticdata.asset.common.AssetClassEnum
import cdm.base.staticdata.asset.common.AssetIdTypeEnum
import cdm.base.staticdata.asset.common.AssetIdentifier
import cdm.base.staticdata.asset.common.AssetTypeEnum
import cdm.base.staticdata.asset.rates.FloatingRateIndexEnum
import cdm.base.staticdata.party.CounterpartyRoleEnum
import cdm.base.staticdata.party.PayerReceiver
import cdm.observable.asset.FloatingRateIndex
import cdm.observable.asset.InterestRateIndex
import cdm.observable.asset.PriceQuantity
import cdm.observable.asset.PriceSchedule
import cdm.observable.asset.PriceTypeEnum
import cdm.observable.asset.metafields.FieldWithMetaPriceSchedule
import cdm.observable.asset.metafields.ReferenceWithMetaPriceSchedule
import cdm.product.asset.FixedRateSpecification
import cdm.product.asset.FloatingRateSpecification
import cdm.product.asset.InterestRatePayout
import cdm.product.asset.RateSpecification
import cdm.product.common.schedule.CalculationPeriodDates
import cdm.product.common.schedule.PayRelativeToEnum
import cdm.product.common.schedule.PaymentDates
import cdm.product.common.schedule.RateSchedule
import cdm.product.common.schedule.ResetDates
import cdm.product.common.schedule.ResetFrequency
import cdm.product.common.schedule.ResetRelativeToEnum
import cdm.product.common.settlement.ResolvablePriceQuantity
import cdm.product.template.EconomicTerms
import cdm.product.template.NonTransferableProduct
import cdm.product.template.Payout
import cdm.product.template.TradableProduct
import cdm.product.template.TradeLot
import com.rosetta.model.lib.meta.Key
import com.rosetta.model.lib.meta.Reference
import com.rosetta.model.lib.records.Date
import com.rosetta.model.metafields.MetaFields
import org.junit.jupiter.api.Assertions.assertThrows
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


class PriceReferenceTest {
    @Test
    fun `changes only the referenced price without modifying the original product`() {
        val product = createProductWithPrices(
            "fixed-rate" to "0.05",
            "other-rate" to "0.07",
        )

        val target = Reference.builder()
            .setScope("DOCUMENT")
            .setReference("fixed-rate")
            .build()

        val updated = withPrice(product, target, BigDecimal("0.03"))

        val originalPrices = product.tradeLot[0].priceQuantity[0].price

        val updatedPrices = updated.tradeLot[0].priceQuantity[0].price

        assertEquals(BigDecimal("0.05"), originalPrices[0].value.value)
        assertEquals(BigDecimal("0.07"), originalPrices[1].value.value)

        assertEquals(BigDecimal("0.03"), updatedPrices[0].value.value)
        assertEquals(BigDecimal("0.07"), updatedPrices[1].value.value)

        assertEquals(product.product, updated.product)
    }

    @Test
    fun `rejects price modification when the target does not exist`() {
        val product = createProductWithPrices(
            "fixed-rate" to "0.05",
        )

        val target = Reference.builder()
            .setScope("DOCUMENT")
            .setReference("unknown-rate")
            .build()

        assertThrows(IllegalArgumentException::class.java) {
            withPrice(product, target, BigDecimal("0.03"))
        }
    }

    @Test
    fun `rejects price modification when multiple prices match the target`() {
        val product = createProductWithPrices(
            "fixed-rate" to "0.05",
            "fixed-rate" to "0.07",
        )

        val target = Reference.builder()
            .setScope("DOCUMENT")
            .setReference("fixed-rate")
            .build()

        assertThrows(IllegalArgumentException::class.java) {
            withPrice(product, target, BigDecimal("0.03"))
        }
    }

    @Test
    fun `other scope reference cannot effect product`() {
        val product = createProductWithPrices(
            "fixed-rate" to "0.05",
            "other-rate" to "0.07",
        )

        val target = Reference.builder()
            .setScope("OTHER-DOCUMENT")
            .setReference("fixed-rate")
            .build()

        assertThrows(IllegalArgumentException::class.java) {
            withPrice(product, target, BigDecimal("0.03"))
        }
    }

    private fun createProductWithPrices(
        vararg prices: Pair<String, String>,
    ): TradableProduct {
        val rateReference = ReferenceWithMetaPriceSchedule.builder()
            .setReference(
                Reference.builder()
                    .setScope("DOCUMENT")
                    .setReference("fixed-rate")
            )
            .build()

        val economicTerms = EconomicTerms.builder()
            .addPayout(
                Payout.builder()
                    .setInterestRatePayout(
                        createFixedLegWithReferencedRate(rateReference)
                    )
            )
            .addPayout(
                Payout.builder()
                    .setInterestRatePayout(createFloatingLeg())
            )
            .build()

        val priceQuantity = PriceQuantity.builder()

        for ((key, value) in prices) {
            priceQuantity.addPrice(
                FieldWithMetaPriceSchedule.builder()
                    .setMeta(
                        MetaFields.builder()
                            .addKey(
                                Key.builder()
                                    .setScope("DOCUMENT")
                                    .setKeyValue(key)
                            )
                    )
                    .setValue(
                        PriceSchedule.builder()
                            .setValue(BigDecimal(value))
                            .setUnit(
                                UnitType.builder().setCurrencyValue("JPY")
                            )
                            .setPerUnitOf(
                                UnitType.builder().setCurrencyValue("JPY")
                            )
                            .setPriceType(PriceTypeEnum.INTEREST_RATE)
                    )
            )
        }

        return TradableProduct.builder()
            .setProduct(
                NonTransferableProduct.builder()
                    .setEconomicTerms(economicTerms)
            )
            .addTradeLot(
                TradeLot.builder()
                    .addPriceQuantity(priceQuantity)
            )
            .build()
    }

    private fun createFixedLeg(): InterestRatePayout {
        val payerReceiver = PayerReceiver.builder()
            .setPayer(CounterpartyRoleEnum.PARTY_1)
            .setReceiver(CounterpartyRoleEnum.PARTY_2)
            .build()

        val calculationPeriodDates = CalculationPeriodDates.builder()
            .setEffectiveDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(Date.parse("2026-01-01"))
                            .setDateAdjustments(
                                BusinessDayAdjustments.builder()
                                    .setBusinessDayConvention(
                                        BusinessDayConventionEnum.MODFOLLOWING
                                    )
                                    .setBusinessCenters(
                                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                                    )
                            )
                    )
            )
            .setTerminationDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(Date.parse("2031-01-01"))
                            .setDateAdjustments(
                                BusinessDayAdjustments.builder()
                                    .setBusinessDayConvention(
                                        BusinessDayConventionEnum.MODFOLLOWING
                                    )
                                    .setBusinessCenters(
                                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                                    )
                            )
                    )
            )
            .setCalculationPeriodFrequency(
                CalculationPeriodFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
                    .setRollConvention(RollConventionEnum._1)
            )
            .setCalculationPeriodDatesAdjustments(
                BusinessDayAdjustments.builder()
                    .setBusinessDayConvention(
                        BusinessDayConventionEnum.MODFOLLOWING
                    )
                    .setBusinessCenters(
                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                    )
            )
            .build()

        val paymentDates = PaymentDates.builder()
            .setPayRelativeTo(PayRelativeToEnum.CALCULATION_PERIOD_END_DATE)
            .setPaymentDaysOffset(
                Offset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(2)
                    .setDayType(DayTypeEnum.BUSINESS)
            )
            .setPaymentDatesAdjustments(
                BusinessDayAdjustments.builder()
                    .setBusinessDayConvention(
                        BusinessDayConventionEnum.NONE
                    )
                    .setBusinessCenters(
                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                    )
            )
            .setPaymentFrequency(
                Frequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .build()

        val quantityS = NonNegativeQuantitySchedule.builder()
            .setValue(BigDecimal.valueOf(1000000))
            .setUnit(UnitType.builder().setCurrencyValue("JPY"))
            .build()

        val fixedRateSpecification = FixedRateSpecification.builder()
            .setRateSchedule(
                RateSchedule.builder()
                    .setPriceValue(
                        PriceSchedule.builder()
                            .setValue(
                                BigDecimal("0.05")
                            )
                            .setUnit(UnitType.builder().setCurrencyValue("JPY"))
                            .setPerUnitOf(UnitType.builder().setCurrencyValue("JPY"))
                            .setPriceType(PriceTypeEnum.INTEREST_RATE)
                    )
            ).build()

        return InterestRatePayout.builder()
            .setPayerReceiver(payerReceiver)
            .setDayCountFractionValue(DayCountFractionEnum.ACT_365_FIXED)
            .setCalculationPeriodDates(calculationPeriodDates)
            .setPaymentDates(paymentDates)
            .setPriceQuantity(
                ResolvablePriceQuantity.builder()
                    .setQuantityScheduleValue(
                        quantityS
                    )
            )
            .setRateSpecification(
                RateSpecification.builder()
                    .setFixedRateSpecification(fixedRateSpecification)
            )
            .build()
    }

    private fun createFloatingLeg(): InterestRatePayout {
        val payerReceiver = PayerReceiver.builder()
            .setPayer(CounterpartyRoleEnum.PARTY_2)
            .setReceiver(CounterpartyRoleEnum.PARTY_1)
            .build()

        val businessDayAdjustments = BusinessDayAdjustments.builder()
            .setBusinessDayConvention(BusinessDayConventionEnum.MODFOLLOWING)
            .setBusinessCenters(BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO")))
            .build()

        val calculationPeriodDates = CalculationPeriodDates.builder()
            .setEffectiveDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(
                                Date.parse("2026-01-01")
                            )
                            .setDateAdjustments(
                                businessDayAdjustments
                            )
                    )
            )
            .setTerminationDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(
                                Date.parse("2031-01-01")
                            )
                            .setDateAdjustments(businessDayAdjustments)
                    )
            )
            .setCalculationPeriodFrequency(
                CalculationPeriodFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
                    .setRollConvention(RollConventionEnum._1)
            )
            .setCalculationPeriodDatesAdjustments(businessDayAdjustments)
            .build()

        val paymentDates = PaymentDates.builder()
            .setPaymentFrequency(
                Frequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .setPaymentDatesAdjustments(businessDayAdjustments)
            .setPayRelativeTo(PayRelativeToEnum.CALCULATION_PERIOD_END_DATE)
            .setPaymentDaysOffset(
                Offset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(2)
                    .setDayType(DayTypeEnum.BUSINESS)
            )
            .build()

        val resolvablePriceQuantity = ResolvablePriceQuantity.builder()
            .setQuantityScheduleValue(
                NonNegativeQuantitySchedule.builder()
                    .setValue(BigDecimal.valueOf(1000000))
                    .setUnit(UnitType.builder().setCurrencyValue("JPY"))
            )
            .build()

        val floatingRateSpecification = FloatingRateSpecification.builder()
            .setRateOptionValue(
                InterestRateIndex.builder()
                    .setFloatingRateIndex(
                        FloatingRateIndex.builder()
                            .setFloatingRateIndexValue(
                                FloatingRateIndexEnum.JPY_TONA_OIS_COMPOUND
                            )
                            .setAssetClass(AssetClassEnum.INTEREST_RATE)
                            .setAssetType(AssetTypeEnum.OTHER)
                            .addIdentifier(
                                AssetIdentifier.builder()
                                    .setIdentifierValue("JPY-TONA-OIS Compound")
                                    .setIdentifierType(AssetIdTypeEnum.OTHER)
                            )
                    )
            )
            .build()

        val resetDates = ResetDates.builder()
            .setResetFrequency(
                ResetFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .setResetRelativeTo(
                ResetRelativeToEnum.CALCULATION_PERIOD_END_DATE
            )
            .setResetDatesAdjustments(
                businessDayAdjustments
            )
            .setFixingDates(
                RelativeDateOffset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(0)
                    .setBusinessDayConvention(BusinessDayConventionEnum.MODFOLLOWING)
                    .setBusinessCenters(BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO")))
            )
            .build()

        return InterestRatePayout.builder()
            .setPayerReceiver(payerReceiver)
            .setCalculationPeriodDates(calculationPeriodDates)
            .setPaymentDates(paymentDates)
            .setPriceQuantity(resolvablePriceQuantity)
            .setDayCountFractionValue(DayCountFractionEnum.ACT_365_FIXED)
            .setRateSpecification(
                RateSpecification.builder()
                    .setFloatingRateSpecification(floatingRateSpecification)
            )
            .setResetDates(resetDates)
            .build()
    }

    private fun createFixedLegWithReferencedRate(
        rateToReference: ReferenceWithMetaPriceSchedule
    ): InterestRatePayout {
        val baseLeg = createFixedLeg()

        return baseLeg.toBuilder()
            .setRateSpecification(
                baseLeg.rateSpecification.toBuilder()
                    .setFixedRateSpecification(
                        baseLeg.rateSpecification.fixedRateSpecification.toBuilder()
                            .setRateSchedule(
                                RateSchedule.builder()
                                    .setPrice(rateToReference)
                            )
                    )
            )
            .build()
    }
}