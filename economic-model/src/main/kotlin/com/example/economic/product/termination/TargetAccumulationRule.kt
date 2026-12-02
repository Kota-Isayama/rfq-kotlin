package com.example.economic.product.termination

import com.example.economic.base.datetime.DateSchedule
import com.example.economic.base.math.Currency
import com.example.economic.base.math.Dimensionless
import com.example.economic.base.math.Measure
import com.example.economic.base.math.OrdinalBasedSchedule
import com.example.economic.base.math.QuantitySchedule
import com.example.economic.base.math.ValueSchedule
import com.example.economic.observable.ForeignExchangeRateIndex
import com.example.economic.observable.event.Trigger
import java.math.BigDecimal

sealed interface TargetAccumulationRule


data class CountTarget(
    val observationSchedule: DateSchedule,
    val qualifyingCondition: Trigger,
    val targetCount: Int,
): TargetAccumulationRule {
    init {
        require(targetCount > 0) { "targetCount must be greater than 0" }
    }
}


enum class FxDifferencePart {
    POSITIVE_PART_OF_INDEX_MINUS_STRIKE,
    POSITIVE_PART_OF_STRIKE_MINUS_INDEX
}

data class FxDifferenceContribution(
    val index: ForeignExchangeRateIndex,
    val strike: ValueSchedule<BigDecimal>,
    val notional: QuantitySchedule<Currency, Dimensionless>,
    val fxDifferencePart: FxDifferencePart,
) {
    init {
        require(strike is OrdinalBasedSchedule) { "strike must be OrdinalBasedSchedule" }

        require(notional.measure.valueSchedule is OrdinalBasedSchedule) {
            "Notional measure is not an Ordinal based contribution"
        }

        require(notional.measure.unit == index.currencyPair.baseCurrency) {
            "Notional currency must be base currency"
        }
    }
}


data class AmountTarget(
    val observationSchedule: DateSchedule,
    val contributionRule: FxDifferenceContribution,
    val targetAmount: Measure<Currency>
): TargetAccumulationRule {
    init {
        require(
            contributionRule.index.currencyPair.quoteCurrency == targetAmount.unit
        ) {
            "Target Amount currency must be quote currency."
        }

        require(targetAmount.value > BigDecimal.ZERO) {
            "Target Amount must be positive."
        }
    }
}
