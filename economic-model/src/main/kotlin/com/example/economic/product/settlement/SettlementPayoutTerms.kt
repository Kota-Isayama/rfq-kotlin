package com.example.economic.product.settlement

import com.example.economic.base.datetime.DateSchedule
import com.example.economic.base.math.Currency
import com.example.economic.observable.CurrencyPair
import com.example.economic.observable.ForeignExchangeRateIndex
import com.example.economic.product.schedule.FixingSettlementSchedule

sealed interface SettlementPayoutTerms


data class PhysicalSettlementTerms(
    val settlementDates: DateSchedule
): SettlementPayoutTerms


data class PairCurrencyCashSettlementTerms(
    val settlementCurrency: Currency,
    val fixingIndex: ForeignExchangeRateIndex,
    val fixingSettlementSchedule: FixingSettlementSchedule
): SettlementPayoutTerms {
    init {
        require(
            settlementCurrency == fixingIndex.currencyPair.baseCurrency
                    || settlementCurrency == fixingIndex.currencyPair.quoteCurrency
        ) {
            "Settlement currency must be Index base currency or index quote currency."
        }
    }
}


data class ThirdCurrencyCashSettlementTerms(
    val settlementCurrency: Currency,
    val underlierCurrencyIndex: ForeignExchangeRateIndex,
    val priceCurrencyIndex: ForeignExchangeRateIndex,
    val fixingSettlementSchedule: FixingSettlementSchedule
): SettlementPayoutTerms {
    init {
        require(
            settlementCurrency == underlierCurrencyIndex.currencyPair.baseCurrency
                    || settlementCurrency == underlierCurrencyIndex.currencyPair.quoteCurrency
        ) {
            "Settlement currency must be base currency or index quote currency of underlier index.."
        }

        require(
            settlementCurrency == priceCurrencyIndex.currencyPair.baseCurrency
            || settlementCurrency == priceCurrencyIndex.currencyPair.quoteCurrency
        ) {
            "Settlement currency must be base currency or quote currency of Index for price."
        }

        require(
            setOf(underlierCurrencyIndex.currencyPair.baseCurrency, underlierCurrencyIndex.currencyPair.quoteCurrency)
             != setOf(priceCurrencyIndex.currencyPair.baseCurrency, priceCurrencyIndex.currencyPair.quoteCurrency)
        ) {
            "Underlier index and price index must have different currency pairs."
        }
    }
}
