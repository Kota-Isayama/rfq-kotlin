package com.example.economic.observable.price

import com.example.economic.base.datetime.DateSchedule
import com.example.economic.base.math.Constant
import com.example.economic.base.math.DateBasedSchedule
import com.example.economic.base.math.Measure
import com.example.economic.base.math.MeasureSchedule
import com.example.economic.base.math.OrdinalBasedSchedule
import com.example.economic.base.math.UnitType
import java.math.BigDecimal

data class Price<out U: UnitType, out V: UnitType>(
    val measure: Measure<U>,
    val perUnitOf: V
)


data class PriceSchedule<out U: UnitType, out V: UnitType>(
    val measure: MeasureSchedule<U>,
    val perUnitOf: V,
) {
    fun isAlwaysGreaterThan(value: BigDecimal): Boolean {
        return when (measure.valueSchedule) {
            is Constant -> measure.valueSchedule.value > value
            is DateBasedSchedule -> {
                measure.valueSchedule.initialValue > BigDecimal.ZERO && measure.valueSchedule.steps.all { it.value > value }
            }
            is OrdinalBasedSchedule -> {
                measure.valueSchedule.initialValue > BigDecimal.ZERO && measure.valueSchedule.steps.all { it.value > value }
            }
        }
    }
}
