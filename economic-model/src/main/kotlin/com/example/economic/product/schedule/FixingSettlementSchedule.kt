package com.example.economic.product.schedule

import com.example.economic.base.datetime.BusinessDayAdjustments
import com.example.economic.base.datetime.DateSchedule
import com.example.economic.base.datetime.RelativeDateRule
import java.time.LocalDate

sealed interface FixingSettlementSchedule


data class ExplicitPairs(
    val dates: List<FixingSettlementDatePair>,
    val fixingDateAdjustments: BusinessDayAdjustments,
    val settlementAdjustments: BusinessDayAdjustments
): FixingSettlementSchedule {
    data class FixingSettlementDatePair(
        val unadjustedFixingDate: LocalDate,
        val unadjustedSettlementDate: LocalDate,
    )

    init {
        require(
            dates.isNotEmpty()
        ) {
            "At least one date pair must be provided"
        }

        require(
            dates.zipWithNext().all { it.first.unadjustedFixingDate.isBefore(it.second.unadjustedFixingDate)}
        ) {
            "Fixing date must be strictly increasing."
        }
    }
}


data class FixingBased(
    val fixingDates: DateSchedule,
    val settlementDateRule: RelativeDateRule
) : FixingSettlementSchedule


data class SettlementBased(
    val settlementDates: DateSchedule,
    val fixingDateRule: RelativeDateRule,
): FixingSettlementSchedule
