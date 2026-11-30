package com.example.economic.product.settlement

import com.example.economic.base.datetime.DateSchedule

sealed interface SettlementPayoutTerms


data class PhysicalSettlementTerms(
    val settlementDates: DateSchedule
): SettlementPayoutTerms


//val class FxCashSettlementTerms(
//    val
//)