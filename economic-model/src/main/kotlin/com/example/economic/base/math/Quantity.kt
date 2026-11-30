package com.example.economic.base.math

import java.math.BigDecimal

data class Quantity<out U: UnitType, out V: UnitType>(
    val measure: Measure<U>,
    val multiplier: Measure<V>
) {
    init {
        require(multiplier.value > BigDecimal.ZERO) {
            "Multiplier must be positive"
        }
    }
}


data class QuantitySchedule<out U: UnitType, out V: UnitType>(
    val measure: MeasureSchedule<U>,
    val multiplier: Measure<V>
) {
    init {
        require(multiplier.value > BigDecimal.ZERO) {
            "Multiplier must be positive"
        }
    }

    val effectiveUnit: UnitType
        get() = if (multiplier.unit == Dimensionless) {
            measure.unit
        } else {
            multiplier.unit
        }

    fun isAlwaysGreaterThan(value: BigDecimal): Boolean {
        return when (measure.valueSchedule) {
            is Constant ->  measure.valueSchedule.value > value
            is DateBasedSchedule -> measure.valueSchedule.initialValue > value
                    && measure.valueSchedule.steps.all { it.value > value }
            is OrdinalBasedSchedule -> measure.valueSchedule.initialValue > value
                    && measure.valueSchedule.steps.all { it.value > value }
        }
    }
}