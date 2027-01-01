package io.github.kotaisayama.pricing.domain.pricingsession

import com.rosetta.model.lib.meta.Reference

sealed interface PricingObjective


data object PresentValue: PricingObjective


data class FairPrice(
    val target: Reference
): PricingObjective
