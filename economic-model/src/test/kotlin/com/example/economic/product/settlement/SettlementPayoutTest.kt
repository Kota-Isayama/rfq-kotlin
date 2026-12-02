package com.example.economic.product.payout

import com.example.economic.base.datetime.BusinessDayAdjustments
import com.example.economic.base.datetime.BusinessDayConvention
import com.example.economic.base.datetime.ExplicitDateSchedule
import com.example.economic.base.math.Currency
import com.example.economic.base.math.DateBasedSchedule
import com.example.economic.base.math.Dimensionless
import com.example.economic.base.math.Measure
import com.example.economic.base.math.MeasureSchedule
import com.example.economic.base.math.OrdinalBasedSchedule
import com.example.economic.base.math.QuantitySchedule
import com.example.economic.base.math.ValueSchedule
import com.example.economic.base.party.CounterpartyRole
import com.example.economic.base.party.PayerReceiver
import com.example.economic.observable.AssetIdentifier
import com.example.economic.observable.Cash
import com.example.economic.observable.CurrencyPair
import com.example.economic.observable.ForeignExchangeRateIndex
import com.example.economic.observable.FxSpotRateSource
import com.example.economic.observable.InformationProvider
import com.example.economic.observable.Security
import com.example.economic.observable.price.PriceQuantity
import com.example.economic.observable.price.PriceSchedule
import com.example.economic.product.schedule.ExplicitPairs
import com.example.economic.product.settlement.PairCurrencyCashSettlementTerms
import com.example.economic.product.settlement.PhysicalSettlementTerms
import com.example.economic.product.settlement.SettlementPayoutTerms
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class SettlementPayoutTest {
    private val noAdjustments = BusinessDayAdjustments.create(
        convention = BusinessDayConvention.NONE,
        centers = emptySet(),
    )

    private val physicalTerms = PhysicalSettlementTerms(
        settlementDates = ExplicitDateSchedule(
            unadjustedDates = listOf(LocalDate.of(2027, 1, 15)),
            dateAdjustments = noAdjustments,
        ),
    )

    private fun payout(
        underlier: ObservableUnderlier = ObservableUnderlier(Cash(Currency.USD)),
        rate: ValueSchedule<BigDecimal> = OrdinalBasedSchedule(BigDecimal("150")),
        quoteCurrency: Currency = Currency.JPY,
        settlementTerms: SettlementPayoutTerms = physicalTerms,
    ): SettlementPayout = SettlementPayout(
        payoutId = PayoutId("fx-forward"),
        payerReceiver = PayerReceiver(
            payer = CounterpartyRole.PARTY1,
            receiver = CounterpartyRole.PARTY2,
        ),
        underlier = underlier,
        priceQuantity = PriceQuantity(
            price = PriceSchedule(
                measure = MeasureSchedule(
                    valueSchedule = rate,
                    unit = quoteCurrency,
                ),
                perUnitOf = Currency.USD,
            ),
            quantity = QuantitySchedule(
                measure = MeasureSchedule(
                    valueSchedule = OrdinalBasedSchedule(BigDecimal("1000000")),
                    unit = Currency.USD,
                ),
                multiplier = Measure(BigDecimal.ONE, Dimensionless),
            ),
        ),
        settlementTerms = settlementTerms,
    )

    @Test
    fun `accepts a physical USD JPY forward with a cash underlier`() {
        assertDoesNotThrow { payout() }
    }

    @Test
    fun `accepts an FX cash-settled forward with matching fixing currencies`() {
        val cashTerms = PairCurrencyCashSettlementTerms(
            fixingIndex = ForeignExchangeRateIndex(
                currencyPair = CurrencyPair(Currency.USD, Currency.JPY),
                fixingSource = FxSpotRateSource(InformationProvider.REFINITIV),
            ),
            settlementCurrency = Currency.JPY,
            fixingSettlementSchedule = ExplicitPairs(
                dates = listOf(
                    ExplicitPairs.FixingSettlementDatePair(
                        unadjustedFixingDate = LocalDate.of(2027, 1, 13),
                        unadjustedSettlementDate = LocalDate.of(2027, 1, 15),
                    ),
                ),
                fixingDateAdjustments = noAdjustments,
                settlementAdjustments = noAdjustments,
            ),
        )

        assertDoesNotThrow { payout(settlementTerms = cashTerms) }
    }

    @Test
    fun `rejects a security underlier for a currency exchange`() {
        val security = Security(
            identifier = AssetIdentifier("JP0000000001", AssetIdentifier.AssetIdentifierType.ISIN),
            securityType = Security.SecurityType.EQUITY,
        )

        assertThrows(IllegalArgumentException::class.java) {
            payout(underlier = ObservableUnderlier(security))
        }
    }

    @Test
    fun `rejects a cash underlier whose currency differs from quantity`() {
        assertThrows(IllegalArgumentException::class.java) {
            payout(underlier = ObservableUnderlier(Cash(Currency.EUR)))
        }
    }

    @Test
    fun `rejects a contract price using the same currency on both sides`() {
        assertThrows(IllegalArgumentException::class.java) {
            payout(quoteCurrency = Currency.USD)
        }
    }

    @Test
    fun `rejects a zero contract FX rate`() {
        assertThrows(IllegalArgumentException::class.java) {
            payout(rate = OrdinalBasedSchedule(BigDecimal.ZERO))
        }
    }

    @Test
    fun `rejects a negative initial FX rate even when later date-based steps are positive`() {
        val rate = DateBasedSchedule(
            initialValue = BigDecimal("-1"),
            steps = listOf(
                DateBasedSchedule.DatedStep(LocalDate.of(2027, 1, 10), BigDecimal("150")),
            ),
            stepDateAdjustments = noAdjustments,
        )

        assertThrows(IllegalArgumentException::class.java) {
            payout(rate = rate)
        }
    }

    @Test
    fun `rejects a zero initial FX rate even when later ordinal steps are positive`() {
        val rate = OrdinalBasedSchedule(
            initialValue = BigDecimal.ZERO,
            steps = listOf(OrdinalBasedSchedule.OrdinalStep(fromOrdinal = 2, value = BigDecimal("150"))),
        )

        assertThrows(IllegalArgumentException::class.java) {
            payout(rate = rate)
        }
    }

    @Test
    fun `rejects a zero date-based step FX rate`() {
        val rate = DateBasedSchedule(
            initialValue = BigDecimal("150"),
            steps = listOf(
                DateBasedSchedule.DatedStep(LocalDate.of(2027, 1, 10), BigDecimal.ZERO),
            ),
            stepDateAdjustments = noAdjustments,
        )

        assertThrows(IllegalArgumentException::class.java) {
            payout(rate = rate)
        }
    }

    @Test
    fun `rejects a negative ordinal step FX rate`() {
        val rate = OrdinalBasedSchedule(
            initialValue = BigDecimal("150"),
            steps = listOf(OrdinalBasedSchedule.OrdinalStep(fromOrdinal = 2, value = BigDecimal("-1"))),
        )

        assertThrows(IllegalArgumentException::class.java) {
            payout(rate = rate)
        }
    }
}


class SettlementPayoutQuantityTest {
    private val noAdjustments = BusinessDayAdjustments.create(
        convention = BusinessDayConvention.NONE,
        centers = emptySet(),
    )

    private val settlementTerms = PhysicalSettlementTerms(
        settlementDates = ExplicitDateSchedule(
            unadjustedDates = listOf(
                LocalDate.of(2027, 1, 15),
                LocalDate.of(2027, 2, 15),
            ),
            dateAdjustments = noAdjustments,
        ),
    )

    private fun payout(quantityValues: ValueSchedule<BigDecimal>): SettlementPayout = SettlementPayout(
        payoutId = PayoutId("quantity-validation"),
        payerReceiver = PayerReceiver(
            payer = CounterpartyRole.PARTY2,
            receiver = CounterpartyRole.PARTY1,
        ),
        underlier = ObservableUnderlier(Cash(Currency.USD)),
        priceQuantity = PriceQuantity(
            price = PriceSchedule(
                measure = MeasureSchedule(
                    valueSchedule = OrdinalBasedSchedule(BigDecimal("150")),
                    unit = Currency.JPY,
                ),
                perUnitOf = Currency.USD,
            ),
            quantity = QuantitySchedule(
                measure = MeasureSchedule(
                    valueSchedule = quantityValues,
                    unit = Currency.USD,
                ),
                multiplier = Measure(BigDecimal.ONE, Dimensionless),
            ),
        ),
        settlementTerms = settlementTerms,
    )

    private fun assertQuantityRejected(values: ValueSchedule<BigDecimal>) {
        val error = assertThrows(IllegalArgumentException::class.java) {
            payout(values)
        }
        assertEquals("Quantity must be always greater than zero.", error.message)
    }

    @Test
    fun `accepts a positive OrdinalBasedSchedule quantity`() {
        assertDoesNotThrow { payout(OrdinalBasedSchedule(BigDecimal("1000000"))) }
    }

    @Test
    fun `rejects zero and negative OrdinalBasedSchedule quantities`() {
        for (value in listOf("0", "-1")) {
            assertQuantityRejected(OrdinalBasedSchedule(BigDecimal(value)))
        }
    }

    @Test
    fun `accepts positive initial and step quantities in both schedule types`() {
        val dateBased = DateBasedSchedule(
            initialValue = BigDecimal("1000000"),
            steps = listOf(
                DateBasedSchedule.DatedStep(LocalDate.of(2027, 1, 20), BigDecimal("500000")),
            ),
            stepDateAdjustments = noAdjustments,
        )
        val ordinalBased = OrdinalBasedSchedule(
            initialValue = BigDecimal("1000000"),
            steps = listOf(
                OrdinalBasedSchedule.OrdinalStep(fromOrdinal = 2, value = BigDecimal("500000")),
            ),
        )

        for (values in listOf(dateBased, ordinalBased)) {
            assertDoesNotThrow { payout(values) }
        }
    }

    @Test
    fun `rejects zero and negative date based initial quantities`() {
        for (initial in listOf("0", "-1")) {
            val values = DateBasedSchedule(
                initialValue = BigDecimal(initial),
                steps = listOf(
                    DateBasedSchedule.DatedStep(LocalDate.of(2027, 1, 20), BigDecimal("500000")),
                ),
                stepDateAdjustments = noAdjustments,
            )
            assertQuantityRejected(values)
        }
    }

    @Test
    fun `rejects zero and negative date based step quantities`() {
        for (step in listOf("0", "-1")) {
            val values = DateBasedSchedule(
                initialValue = BigDecimal("1000000"),
                steps = listOf(
                    DateBasedSchedule.DatedStep(LocalDate.of(2027, 1, 20), BigDecimal(step)),
                ),
                stepDateAdjustments = noAdjustments,
            )
            assertQuantityRejected(values)
        }
    }

    @Test
    fun `rejects zero and negative ordinal based initial quantities`() {
        for (initial in listOf("0", "-1")) {
            val values = OrdinalBasedSchedule(
                initialValue = BigDecimal(initial),
                steps = listOf(
                    OrdinalBasedSchedule.OrdinalStep(fromOrdinal = 2, value = BigDecimal("500000")),
                ),
            )
            assertQuantityRejected(values)
        }
    }

    @Test
    fun `rejects zero and negative ordinal based step quantities`() {
        for (step in listOf("0", "-1")) {
            val values = OrdinalBasedSchedule(
                initialValue = BigDecimal("1000000"),
                steps = listOf(
                    OrdinalBasedSchedule.OrdinalStep(fromOrdinal = 2, value = BigDecimal(step)),
                ),
            )
            assertQuantityRejected(values)
        }
    }
}
