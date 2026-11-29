package com.example.economic.base.datetime;

import com.example.economic.product.termination.RelativePaymentDate
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test;

public class RelativeDateTest {
    @Test
    fun `BusinessDaysRelativeDateRule rejects business day offset without business centers`() {
        Assertions.assertThrows(IllegalArgumentException::class.java) {
            BusinessDayRelativeDateRule(
                days=2,
                businessCenters = emptySet(),
            )
        }
    }

    @Test
    fun `BusinessDayRelativeDateRule rejects zero day offset`() {
        Assertions.assertThrows(IllegalArgumentException::class.java) {
            BusinessDayRelativeDateRule(
                days=0,
                businessCenters = setOf(BusinessCenter("JPTO")),
            )
        }
    }
}
