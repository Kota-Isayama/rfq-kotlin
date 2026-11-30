package com.example.economic.product.payout

import com.example.economic.base.datetime.BusinessCenter
import com.example.economic.base.datetime.BusinessDayAdjustments
import com.example.economic.base.datetime.BusinessDayConvention
import com.example.economic.base.datetime.DayCountFraction
import com.example.economic.base.datetime.DayOfMonth
import com.example.economic.base.datetime.Frequency
import com.example.economic.base.datetime.PeriodUnit
import com.example.economic.base.datetime.ScheduleFrequency
import com.example.economic.base.math.Constant
import com.example.economic.base.math.Currency
import com.example.economic.base.math.DateBasedSchedule
import com.example.economic.base.math.Dimensionless
import com.example.economic.base.math.Measure
import com.example.economic.base.math.MeasureSchedule
import com.example.economic.base.math.OrdinalBasedSchedule
import com.example.economic.base.math.QuantitySchedule
import com.example.economic.base.party.CounterpartyRole
import com.example.economic.base.party.PayerReceiver
import com.example.economic.observable.RateIndex
import com.example.economic.product.rate.Compounding
import com.example.economic.product.rate.FloatingRateSpecification
import com.example.economic.product.rate.NoShift
import com.example.economic.product.schedule.CalculationPeriodDates
import com.example.economic.base.datetime.DayType
import com.example.economic.product.schedule.NoneStub
import com.example.economic.product.schedule.PayRelativeTo
import com.example.economic.product.schedule.PaymentDates
import com.example.economic.base.datetime.DaysOffset
import com.example.economic.observable.Cash
import com.example.economic.observable.CurrencyPair
import com.example.economic.observable.ForeignExchangeRateIndex
import com.example.economic.observable.FxSpotRateSource
import com.example.economic.observable.InformationProvider
import com.example.economic.observable.price.PriceQuantity
import com.example.economic.observable.price.PriceSchedule
import com.example.economic.product.schedule.ExplicitPairs
import com.example.economic.product.schedule.FixingSettlementSchedule
import com.example.economic.product.settlement.PairCurrencyCashSettlementTerms
import com.example.economic.product.settlement.SettlementPayoutTerms
import com.example.economic.product.settlement.ThirdCurrencyCashSettlementTerms
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate

class PayoutTest {
    @Test
    fun `Notional rejects non-positive initial value`() {
        val payer = CounterpartyRole.PARTY1
        val receiver = CounterpartyRole.PARTY2
        val notional = QuantitySchedule(
            measure = MeasureSchedule(
                valueSchedule = OrdinalBasedSchedule(
                    initialValue = BigDecimal("-1000000"),
                    steps = listOf(
                        OrdinalBasedSchedule.OrdinalStep(
                            fromOrdinal = 2,
                            value = BigDecimal("2000000"),
                        )
                    ),
                ),
                unit = Currency.JPY,
            ),
            multiplier = Measure(
                value = BigDecimal.ONE,
                unit = Dimensionless,
            ),
        )
        val calculationPeriodDates = CalculationPeriodDates(
            unadjustedEffectiveDate = LocalDate.parse("2020-04-01"),
            unadjustedTerminationDate = LocalDate.parse("2025-04-01"),
            scheduleFrequency = ScheduleFrequency(
                frequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
                rollConvention = DayOfMonth(day = 1),
            ),
            calculationPeriodDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO")),
            ),
            stub = NoneStub,
        )
        val paymentDates = PaymentDates(
            paymentFrequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
            payRelativeTo = PayRelativeTo.CALCULATION_PERIOD_END_DATE,
            paymentDateOffset = DaysOffset(dayType = DayType.BUSINESS, days = 2),
            paymentDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO"))
            )
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) {
            InterestRatePayout(
                payoutId = PayoutId("floating-rate"),
                payerReceiver = PayerReceiver(payer = receiver, receiver = payer),
                notional = notional,
                calculationPeriodDates = calculationPeriodDates,
                paymentDates = paymentDates,
                dayCountFraction = DayCountFraction.ACT_365_FIXED,
                rateSpecification = FloatingRateSpecification(
                    index = RateIndex.JPY_TONA,
                    spread = Constant(value = BigDecimal("0")),
                    multiplier = OrdinalBasedSchedule(
                        initialValue = BigDecimal("1.0"),
                        steps = listOf(
                            OrdinalBasedSchedule.OrdinalStep(
                                fromOrdinal = 2,
                                value = BigDecimal("2.0"),
                            )
                        )
                    ),
                    floor = null,
                    cap = DateBasedSchedule(
                        initialValue = BigDecimal("4.0"),
                        steps = listOf(
                            DateBasedSchedule.DatedStep(
                                date = LocalDate.parse("2021-04-01"),
                                value = BigDecimal("8.0"),
                            )
                        ),
                        stepDateAdjustments = BusinessDayAdjustments.create(
                            convention = BusinessDayConvention.MODFOLLOWING,
                            centers = setOf(BusinessCenter("JPTO")),
                        )
                    ),
                    floatingRateDetermination = Compounding(
                        observationRule = NoShift,
                        businessCenters = setOf(BusinessCenter("JPTO")),
                    )
                )
            )
        }
    }

    @Test
    fun `Notional rejects non-positive date-based step value`() {
        val payer = CounterpartyRole.PARTY1
        val receiver = CounterpartyRole.PARTY2
        val notional = QuantitySchedule(
            measure = MeasureSchedule(
                valueSchedule = DateBasedSchedule(
                    initialValue = BigDecimal("1000000"),
                    steps = listOf(
                        DateBasedSchedule.DatedStep(
                            date = LocalDate.parse("2021-04-01"),
                            value = BigDecimal("-500000"),
                        )
                    ),
                    stepDateAdjustments = BusinessDayAdjustments.create(
                        convention = BusinessDayConvention.MODFOLLOWING,
                        centers = setOf(BusinessCenter("JPTO")),
                    )
                ),
                unit = Currency.JPY,
            ),
            multiplier = Measure(
                value = BigDecimal.ONE,
                unit = Dimensionless,
            ),
        )
        val calculationPeriodDates = CalculationPeriodDates(
            unadjustedEffectiveDate = LocalDate.parse("2020-04-01"),
            unadjustedTerminationDate = LocalDate.parse("2025-04-01"),
            scheduleFrequency = ScheduleFrequency(
                frequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
                rollConvention = DayOfMonth(day = 1),
            ),
            calculationPeriodDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO")),
            ),
            stub = NoneStub,
        )
        val paymentDates = PaymentDates(
            paymentFrequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
            payRelativeTo = PayRelativeTo.CALCULATION_PERIOD_END_DATE,
            paymentDateOffset = DaysOffset(dayType = DayType.BUSINESS, days = 2),
            paymentDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO"))
            )
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) {
            InterestRatePayout(
                payoutId = PayoutId("floating-rate"),
                payerReceiver = PayerReceiver(payer = receiver, receiver = payer),
                notional = notional,
                calculationPeriodDates = calculationPeriodDates,
                paymentDates = paymentDates,
                dayCountFraction = DayCountFraction.ACT_365_FIXED,
                rateSpecification = FloatingRateSpecification(
                    index = RateIndex.JPY_TONA,
                    spread = Constant(value = BigDecimal("0")),
                    multiplier = OrdinalBasedSchedule(
                        initialValue = BigDecimal("1.0"),
                        steps = listOf(
                            OrdinalBasedSchedule.OrdinalStep(
                                fromOrdinal = 2,
                                value = BigDecimal("2.0"),
                            )
                        )
                    ),
                    floor = null,
                    cap = DateBasedSchedule(
                        initialValue = BigDecimal("4.0"),
                        steps = listOf(
                            DateBasedSchedule.DatedStep(
                                date = LocalDate.parse("2021-04-01"),
                                value = BigDecimal("8.0"),
                            )
                        ),
                        stepDateAdjustments = BusinessDayAdjustments.create(
                            convention = BusinessDayConvention.MODFOLLOWING,
                            centers = setOf(BusinessCenter("JPTO")),
                        )
                    ),
                    floatingRateDetermination = Compounding(
                        observationRule = NoShift,
                        businessCenters = setOf(BusinessCenter("JPTO")),
                    )
                )
            )
        }
    }

    @Test
    fun `Notional rejects non-positive period-based step value`() {
        val payer = CounterpartyRole.PARTY1
        val receiver = CounterpartyRole.PARTY2
        val notional = QuantitySchedule(
            measure = MeasureSchedule(
                valueSchedule = OrdinalBasedSchedule(
                    initialValue = BigDecimal("1000000"),
                    steps = listOf(
                        OrdinalBasedSchedule.OrdinalStep(
                            fromOrdinal = 2,
                            value = BigDecimal("-500000"),
                        )
                    ),
                ),
                unit = Currency.JPY,
            ),
            multiplier = Measure(
                value = BigDecimal.ONE,
                unit = Dimensionless,
            ),
        )
        val calculationPeriodDates = CalculationPeriodDates(
            unadjustedEffectiveDate = LocalDate.parse("2020-04-01"),
            unadjustedTerminationDate = LocalDate.parse("2025-04-01"),
            scheduleFrequency = ScheduleFrequency(
                frequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
                rollConvention = DayOfMonth(day = 1),
            ),
            calculationPeriodDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO")),
            ),
            stub = NoneStub,
        )
        val paymentDates = PaymentDates(
            paymentFrequency = Frequency(periodMultiplier = 1, periodUnit = PeriodUnit.YEAR),
            payRelativeTo = PayRelativeTo.CALCULATION_PERIOD_END_DATE,
            paymentDateOffset = DaysOffset(dayType = DayType.BUSINESS, days = 2),
            paymentDatesAdjustments = BusinessDayAdjustments.create(
                convention = BusinessDayConvention.MODFOLLOWING,
                centers = setOf(BusinessCenter("JPTO"))
            )
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) {
            InterestRatePayout(
                payoutId = PayoutId("floating-rate"),
                payerReceiver = PayerReceiver(payer = receiver, receiver = payer),
                notional = notional,
                calculationPeriodDates = calculationPeriodDates,
                paymentDates = paymentDates,
                dayCountFraction = DayCountFraction.ACT_365_FIXED,
                rateSpecification = FloatingRateSpecification(
                    index = RateIndex.JPY_TONA,
                    spread = Constant(value = BigDecimal("0")),
                    multiplier = OrdinalBasedSchedule(
                        initialValue = BigDecimal("1.0"),
                        steps = listOf(
                            OrdinalBasedSchedule.OrdinalStep(
                                fromOrdinal = 2,
                                value = BigDecimal("2.0"),
                            )
                        )
                    ),
                    floor = null,
                    cap = DateBasedSchedule(
                        initialValue = BigDecimal("4.0"),
                        steps = listOf(
                            DateBasedSchedule.DatedStep(
                                date = LocalDate.parse("2021-04-01"),
                                value = BigDecimal("8.0"),
                            )
                        ),
                        stepDateAdjustments = BusinessDayAdjustments.create(
                            convention = BusinessDayConvention.MODFOLLOWING,
                            centers = setOf(BusinessCenter("JPTO")),
                        )
                    ),
                    floatingRateDetermination = Compounding(
                        observationRule = NoShift,
                        businessCenters = setOf(BusinessCenter("JPTO")),
                    )
                )
            )
        }
    }
}


class SettlementPayoutTermsTest {
    @Test
    fun `rejects cash settlement in a third currency outside the fixing pair`() {
        val noAdjustments = BusinessDayAdjustments.create(
            convention = BusinessDayConvention.NONE,
            centers = emptySet(),
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) {
            PairCurrencyCashSettlementTerms(
                fixingIndex = ForeignExchangeRateIndex(
                    currencyPair = CurrencyPair(Currency.USD, Currency.JPY),
                    fixingSource = FxSpotRateSource(InformationProvider.REFINITIV),
                ),
                settlementCurrency = Currency.EUR,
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
        }
    }
}


class SettlementPayoutCurrencyConsistencyTest {
    private val noAdjustments = BusinessDayAdjustments.create(
        convention = BusinessDayConvention.NONE,
        centers = emptySet(),
    )

    private val fixingSettlementSchedule: FixingSettlementSchedule = ExplicitPairs(
        dates = listOf(
            ExplicitPairs.FixingSettlementDatePair(
                unadjustedFixingDate = LocalDate.of(2027, 1, 13),
                unadjustedSettlementDate = LocalDate.of(2027, 1, 15),
            ),
        ),
        fixingDateAdjustments = noAdjustments,
        settlementAdjustments = noAdjustments,
    )

    private fun index(base: Currency, quote: Currency): ForeignExchangeRateIndex =
        ForeignExchangeRateIndex(
            currencyPair = CurrencyPair(base, quote),
            fixingSource = FxSpotRateSource(InformationProvider.REFINITIV),
        )

    // Contract: receive 1,000,000 USD and pay 150 JPY per USD.
    private fun payout(terms: SettlementPayoutTerms): SettlementPayout = SettlementPayout(
        payoutId = PayoutId("fx-forward"),
        payerReceiver = PayerReceiver(
            payer = CounterpartyRole.PARTY1,
            receiver = CounterpartyRole.PARTY2,
        ),
        underlier = ObservableUnderlier(Cash(Currency.USD)),
        priceQuantity = PriceQuantity(
            price = PriceSchedule(
                measure = MeasureSchedule(
                    valueSchedule = Constant(BigDecimal("150")),
                    unit = Currency.JPY,
                ),
                perUnitOf = Currency.USD,
            ),
            quantity = QuantitySchedule(
                measure = MeasureSchedule(
                    valueSchedule = Constant(BigDecimal("1000000")),
                    unit = Currency.USD,
                ),
                multiplier = Measure(BigDecimal.ONE, Dimensionless),
            ),
        ),
        settlementTerms = terms,
    )

    @Test
    fun `accepts reverse USD per JPY fixing pair for pair currency cash settlement`() {
        for (settlementCurrency in listOf(Currency.JPY, Currency.USD)) {
            val terms = PairCurrencyCashSettlementTerms(
                settlementCurrency = settlementCurrency,
                fixingIndex = index(Currency.JPY, Currency.USD),
                fixingSettlementSchedule = fixingSettlementSchedule,
            )

            Assertions.assertDoesNotThrow { payout(terms) }
        }
    }

    @Test
    fun `accepts all fixing quote directions for third currency EUR settlement`() {
        val underlierPairs = listOf(
            Currency.USD to Currency.EUR,
            Currency.EUR to Currency.USD,
        )
        val pricePairs = listOf(
            Currency.JPY to Currency.EUR,
            Currency.EUR to Currency.JPY,
        )

        for ((underlierBase, underlierQuote) in underlierPairs) {
            for ((priceBase, priceQuote) in pricePairs) {
                val terms = ThirdCurrencyCashSettlementTerms(
                    settlementCurrency = Currency.EUR,
                    underlierCurrencyIndex = index(underlierBase, underlierQuote),
                    priceCurrencyIndex = index(priceBase, priceQuote),
                    fixingSettlementSchedule = fixingSettlementSchedule,
                )

                Assertions.assertDoesNotThrow { payout(terms) }
            }
        }
    }

    @Test
    fun `rejects pair currency fixing index with unrelated contract currency`() {
        val terms = PairCurrencyCashSettlementTerms(
            settlementCurrency = Currency.JPY,
            fixingIndex = index(Currency.EUR, Currency.JPY),
            fixingSettlementSchedule = fixingSettlementSchedule,
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) { payout(terms) }
    }

    @Test
    fun `rejects third currency settlement with unrelated underlier currency fixing`() {
        val terms = ThirdCurrencyCashSettlementTerms(
            settlementCurrency = Currency.EUR,
            underlierCurrencyIndex = index(Currency.AUD, Currency.EUR),
            priceCurrencyIndex = index(Currency.JPY, Currency.EUR),
            fixingSettlementSchedule = fixingSettlementSchedule,
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) { payout(terms) }
    }

    @Test
    fun `rejects third currency settlement with unrelated price currency fixing`() {
        val terms = ThirdCurrencyCashSettlementTerms(
            settlementCurrency = Currency.EUR,
            underlierCurrencyIndex = index(Currency.USD, Currency.EUR),
            priceCurrencyIndex = index(Currency.AUD, Currency.EUR),
            fixingSettlementSchedule = fixingSettlementSchedule,
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) { payout(terms) }
    }

    @Test
    fun `rejects third currency terms when settlement currency equals contract price currency`() {
        val terms = ThirdCurrencyCashSettlementTerms(
            settlementCurrency = Currency.JPY,
            underlierCurrencyIndex = index(Currency.USD, Currency.JPY),
            priceCurrencyIndex = index(Currency.EUR, Currency.JPY),
            fixingSettlementSchedule = fixingSettlementSchedule,
        )

        Assertions.assertThrows(IllegalArgumentException::class.java) { payout(terms) }
    }
}

