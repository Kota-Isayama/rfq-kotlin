package io.github.kotaisayama.rfq.domain.rfq

import cdm.product.template.TradableProduct
import com.rosetta.model.lib.meta.Reference
import java.time.Duration
import java.time.Instant

sealed interface Rfq {
    val id: RfqId
    val product: TradableProduct
    val quoteTarget: Reference
    val salesId: UserId
    val traderId: UserId
    val registeredAt: Instant
    val expiresAt: Instant

    companion object {
        private val VALIDITY_PERIOD = Duration.ofMinutes(2)

        fun new(
            id: RfqId,
            product: TradableProduct,
            quoteTarget: Reference,
            salesId: UserId,
            traderId: UserId,
            registeredAt: Instant,
        ): Unquoted {
            return Unquoted(
                id = id,
                product = product,
                quoteTarget = quoteTarget,
                salesId = salesId,
                traderId = traderId,
                registeredAt = registeredAt,
                expiresAt = registeredAt.plus(VALIDITY_PERIOD),  // Magic number...
            )
        }
    }
}


sealed interface Active: Rfq {
    fun cancelled(
        cancelledAt: Instant,
        actorId: UserId,
    ): Cancelled {
        require(cancelledAt < expiresAt) {
            "RFQ must be cancelled before expiresAt: $expiresAt"
        }
        require(actorId == salesId) {
            "RFQ must be cancelled by $salesId, but by $actorId"
        }

        return Cancelled(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            cancelledAt = cancelledAt,
        )
    }

    fun expired(): Expired {
        return Expired(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
        )
    }
}


data class Unquoted(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
): Active {
    fun quoted(
        quote: Quote,
        quotedAt: Instant,
        actorId: UserId,
    ): Quoted {
        require(quotedAt < expiresAt) {
            "RFQ must be quoted before expiresAt: $quotedAt"
        }
        require(actorId == traderId) {
            "RFQ must be quoted by $traderId, but by $actorId"
        }

        return Quoted(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            quote = quote,
            quotedAt = quotedAt,
        )
    }
}


data class Quoted(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val quote: Quote,
    val quotedAt: Instant,
): Active {
    fun reQuoted(
        quote: Quote,
        quotedAt: Instant,
        actorId: UserId
    ): Quoted {
        require(quotedAt < expiresAt) {
            "RFQ must be quoted before expiresAt: $quotedAt"
        }

        require(actorId == traderId) {
            "RFQ must be quoted by $traderId, but by $actorId"
        }

        return Quoted(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            quote = quote,
            quotedAt = quotedAt,
        )
    }

    fun doneRequested(
        doneRequestedAt: Instant,
        actorId: UserId,
    ): DoneRequested {
        require(doneRequestedAt < expiresAt) {
            "RFQ must be requested to be made as done before expiresAt: $doneRequestedAt"
        }

        require(actorId == salesId) {
            "RFQ must be requested to be done by $salesId, but by $actorId"
        }

        return DoneRequested(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            quote = quote,
            quotedAt = quotedAt,
            doneRequestedAt = doneRequestedAt,
        )
    }
}


data class DoneRequested(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val quote: Quote,
    val quotedAt: Instant,
    val doneRequestedAt: Instant,
): Active {
    fun executed(
        referencePrice: ReferencePrice,
        executedAt: Instant,
        actorId: UserId,
    ): Done {
        require(executedAt < expiresAt) {
            "RFQ must be executed before expiresAt: $executedAt"
        }

        require(actorId == traderId) {
            "RFQ must be executed by assigned trader $traderId, but executed by $actorId"
        }

        return Done(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            quote = quote,
            quotedAt = quotedAt,
            doneRequestedAt = doneRequestedAt,
            execution = Execution(
                reference = referencePrice,
                price = referencePrice.value + quote.chargeSpread,
                executedAt = executedAt,
            )
        )
    }

    fun rejected(
        rejectedAt: Instant,
    ): Rejected {
        require(rejectedAt < expiresAt) {
            "RFQ must be rejected before expiresAt: $rejectedAt"
        }

        return Rejected(
            id = id,
            product = product,
            quoteTarget = quoteTarget,
            salesId = salesId,
            traderId = traderId,
            registeredAt = registeredAt,
            expiresAt = expiresAt,
            rejectedAt = rejectedAt,
        )
    }
}


data class Done(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val quote: Quote,
    val quotedAt: Instant,
    val doneRequestedAt: Instant,
    val execution: Execution,
): Rfq


data class Rejected(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val rejectedAt: Instant,
): Rfq


data class Cancelled(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val cancelledAt: Instant,
): Rfq


data class Expired(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
): Rfq