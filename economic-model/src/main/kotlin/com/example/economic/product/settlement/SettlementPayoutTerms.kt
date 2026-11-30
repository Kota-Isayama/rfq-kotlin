package com.example.economic.product.settlement

import com.example.economic.base.datetime.DateSchedule
import com.example.economic.base.math.Currency
import com.example.economic.observable.ForeignExchangeRateIndex
import com.example.economic.product.schedule.FixingSettlementSchedule

sealed interface SettlementPayoutTerms


data class PhysicalSettlementTerms(
    val settlementDates: DateSchedule
): SettlementPayoutTerms


data class FxCashSettlementTerms(
    val fixingIndex: ForeignExchangeRateIndex,
    val settlementCurrency: Currency,
    val fixingSettlementSchedule: FixingSettlementSchedule,
): SettlementPayoutTerms {
    init {
        require(
            settlementCurrency == fixingIndex.currencyPair.baseCurrency ||
                    settlementCurrency == fixingIndex.currencyPair.quoteCurrency
        ) {
            "Settlement currency must belong to fixing currency pair"
        }
    }
}
