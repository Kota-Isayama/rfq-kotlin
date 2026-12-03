package com.example.economic.base.party

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class BuyerSellerTest {
    @Test
    fun `buyer and seller must be different`() {
        Assertions.assertThrows(IllegalArgumentException::class.java) {
            BuyerSeller(
                buyer= CounterpartyRole.PARTY1,
                seller = CounterpartyRole.PARTY1
            )
        }
    }
}