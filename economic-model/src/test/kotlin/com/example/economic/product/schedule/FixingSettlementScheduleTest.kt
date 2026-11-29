package com.example.economic.product.schedule

import com.example.economic.base.datetime.BusinessCenter
import com.example.economic.base.datetime.BusinessDayAdjustments
import com.example.economic.base.datetime.BusinessDayConvention
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FixingSettlementScheduleTest {
    @Test
    fun `ExplicitPairs rejects duplicated fixing dates`() {
        Assertions.assertThrows(IllegalArgumentException::class.java) {
            ExplicitPairs(
                dates = listOf(
                    ExplicitPairs.FixingSettlementDatePair(
                        unadjustedFixingDate = LocalDate.of(2021, 1, 1),
                        unadjustedSettlementDate = LocalDate.of(2021, 1, 3),
                    ),
                    ExplicitPairs.FixingSettlementDatePair(
                        unadjustedFixingDate = LocalDate.of(2021, 1, 1),
                        unadjustedSettlementDate = LocalDate.of(2021, 1, 3),
                    )
                ),
                fixingDateAdjustments = BusinessDayAdjustments.create(
                    convention = BusinessDayConvention.MODFOLLOWING,
                    centers = setOf(BusinessCenter("JPTO")),
                ),
                settlementAdjustments = BusinessDayAdjustments.create(
                    convention = BusinessDayConvention.MODFOLLOWING,
                    centers = setOf(BusinessCenter("JPTO")),
                )
            )
        }
    }
}