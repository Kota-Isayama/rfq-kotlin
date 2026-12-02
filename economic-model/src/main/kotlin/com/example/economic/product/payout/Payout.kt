package com.example.economic.product.payout

import com.example.economic.product.rate.RateSpecification
import com.example.economic.base.datetime.DayCountFraction
import com.example.economic.base.math.Currency
import com.example.economic.base.math.DateBasedSchedule
import com.example.economic.base.math.Dimensionless
import com.example.economic.base.math.OrdinalBasedSchedule
import com.example.economic.base.math.QuantitySchedule
import com.example.economic.base.party.PayerReceiver
import com.example.economic.observable.Cash
import com.example.economic.observable.Observable
import com.example.economic.observable.price.PriceQuantity
import com.example.economic.product.schedule.CalculationPeriodDates
import com.example.economic.product.schedule.PaymentDates
import com.example.economic.product.settlement.PairCurrencyCashSettlementTerms
import com.example.economic.product.settlement.PhysicalSettlementTerms
import com.example.economic.product.settlement.SettlementPayoutTerms
import com.example.economic.product.settlement.ThirdCurrencyCashSettlementTerms
import java.math.BigDecimal


@JvmInline
value class PayoutId(val value: String) {
    init {
        require(value.isNotBlank()) {
            "PayoutId must not be blank"
        }
    }
}


sealed interface Payout {
    val payoutId: PayoutId
}


data class InterestRatePayout(
    override val payoutId: PayoutId,
    val payerReceiver: PayerReceiver,
    val notional: QuantitySchedule<Currency, Dimensionless>,
    val calculationPeriodDates: CalculationPeriodDates,
    val paymentDates: PaymentDates,
    val dayCountFraction: DayCountFraction,
    val rateSpecification: RateSpecification,
): Payout {
    init {
        require(notional.measure.valueSchedule is OrdinalBasedSchedule) {
            "Notional measure must be ordinary."
        }

        require(is_notional_always_positive()) {
            "Notional must be always positive in the terms."
        }
    }

    private fun is_notional_always_positive(): Boolean {
        return when (notional.measure.valueSchedule) {
            is DateBasedSchedule<BigDecimal> -> {
                notional.measure.valueSchedule.initialValue > BigDecimal.ZERO
                        && notional.measure.valueSchedule.steps.all { it.value > BigDecimal.ZERO }
            }
            is OrdinalBasedSchedule<BigDecimal> -> {
                notional.measure.valueSchedule.initialValue > BigDecimal.ZERO
                        && notional.measure.valueSchedule.steps.all { it.value > BigDecimal.ZERO }
            }
        }
    }
}


sealed interface Underlier


data class ObservableUnderlier(
    val observable: Observable
): Underlier


data class SettlementPayout(
    override val payoutId: PayoutId,
    val payerReceiver: PayerReceiver,
    val underlier: ObservableUnderlier,
    val priceQuantity: PriceQuantity<Currency, Currency, Currency, Dimensionless>,
    val settlementTerms: SettlementPayoutTerms
): Payout {
    init {
        require(
            underlier.observable is Cash
        ) {
            "Underlier must be cash in the underlier"
        }

        require(
            priceQuantity.price.measure.valueSchedule is OrdinalBasedSchedule
                    && priceQuantity.quantity.measure.valueSchedule is OrdinalBasedSchedule
        ){
            "Settlement payout's price and quantity must be ordinary."
        }

        require (
            underlier.observable.currency == priceQuantity.quantity.effectiveUnit
        ) {
            "Underlier currency and quantity effective unit must be same."
        }

        require(
            priceQuantity.price.measure.unit != priceQuantity.price.perUnitOf
        ) {
            "Base currency and Quote currency must be different."
        }

        require(
            priceQuantity.isPriceAlwaysGreaterThan(BigDecimal.ZERO)
        ){
            "Price must be always greater than zero."
        }

        require(
            priceQuantity.isQuantityAlwaysGreaterThan(BigDecimal.ZERO)
        ) {
            "Quantity must be always greater than zero."
        }

        require(
            when (settlementTerms) {
                is PhysicalSettlementTerms -> {
                    true
                }
                is PairCurrencyCashSettlementTerms -> {
                    settlementTerms.fixingIndex.currencyPair.containsExactly(
                        priceQuantity.price.measure.unit,
                        priceQuantity.price.perUnitOf,
                    )
                }
                is ThirdCurrencyCashSettlementTerms -> {
                    settlementTerms.underlierCurrencyIndex.currencyPair.containsExactly(
                        priceQuantity.price.perUnitOf,
                        settlementTerms.settlementCurrency,
                    ) && settlementTerms.priceCurrencyIndex.currencyPair.containsExactly(
                        priceQuantity.price.measure.unit,
                        settlementTerms.settlementCurrency
                    )
                }
            }
        )
    }
}
