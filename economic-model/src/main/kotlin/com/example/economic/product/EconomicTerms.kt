package com.example.economic.product

import com.example.economic.product.payout.InterestRatePayout
import com.example.economic.product.payout.Payout
import com.example.economic.product.payout.PayoutId
import com.example.economic.product.termination.AccruedInterestTreatment
import com.example.economic.product.termination.KnockOutProvision

data class EconomicTerms(
    val payouts: List<Payout>,
    val knockOutProvision: KnockOutProvision?
) {
    init {
        require(payouts.isNotEmpty()) {
            "payouts must not be empty"
        }

        require(
            payouts.map {it.payoutId}.toSet().size == payouts.size
        ) {
            "Payout IDs must be unique."
        }

        validateAccruedInterestTreatments()

        validateKnockOutProvision()
    }

    private fun validateAccruedInterestTreatments() {
        if (knockOutProvision == null) {
            return  // There are no requirements when KO is not specified.
        }

        val requiredIds = payouts
            .filterIsInstance<InterestRatePayout>()
            .map { it.payoutId }
            .toSet()

        require(requiredIds.containsAll(knockOutProvision.affectedPayoutIds)) {
            "Affected payouts must not be required IDs."
        }

        val counts = knockOutProvision.effects
            .filterIsInstance<AccruedInterestTreatment>()
            .flatMap { it.payoutIds }
            .groupingBy { it }
            .eachCount()

        require(counts.keys.all {it in requiredIds}) {
            "Accrued interest treatments must reference InterestRatePayouts."
        }

        require(counts.values.all { it == 1}) {
            "A payout may have at most one accrued interest treatment."
        }
    }

    private fun validateKnockOutProvision() {
        if (knockOutProvision == null) {
            return
        }

        require(
            payouts.map { it.payoutId }.toSet().containsAll(knockOutProvision.affectedPayoutIds)
        ) {
            "Knock out provision affected payout must be exists."
        }
    }
}