package io.github.kotaisayama.pricing.fixtures

import cdm.product.template.TradableProduct
import com.rosetta.model.lib.meta.Reference
import io.github.kotaisayama.pricing.domain.pricingsession.FairPrice
import io.github.kotaisayama.pricing.domain.pricingsession.PricingObjective
import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession

object PricingSessionMother {

    fun ois(
        requestId: PricingRequestId = PricingRequestId("session-1"),
        product: TradableProduct = TradableProductMother.ois(),
        objective: PricingObjective = FairPrice(
            Reference.builder()
                .setReference("fixed-rate")
                .build()
        ),
    ): PricingSession {
        return PricingSession(
            requestId = requestId,
            product = product,
            objective = objective,
        )
    }
}