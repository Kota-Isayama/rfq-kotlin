package com.example.economic.product.termination

import com.example.economic.observable.event.TriggerEvent
import com.example.economic.product.payout.PayoutId

data class KnockOutProvision(
    val condition: KnockOutCondition,
    val terminationDateRule: TerminationDateRule,
    val affectedPayoutIds: Set<PayoutId>,
    val effects: Set<TerminationEffect>
) {
    init {
        require(affectedPayoutIds.isNotEmpty()) { "AffectedPayoutIds must be non-empty" }

        when (condition) {
            is BarrierTriggerCondition -> {
                require(effects.all { !(it is TargetSettlementTreatment)}) {
                    "When BarrierTriggerCondition, TargetSettlement Treatment must not be specified."
                }
            }
            is TargetCondition -> {
                require(
                    effects.count { it is TargetSettlementTreatment } == 1
                ) {
                    "When TargetSettlementTreatment, exactly one TargetSettlement must be specified."
                }
            }
        }
    }
}


sealed interface KnockOutCondition


data class BarrierTriggerCondition(
    val triggerEvent: TriggerEvent,
): KnockOutCondition


data class TargetCondition(
    val target: TargetAccumulationRule
): KnockOutCondition