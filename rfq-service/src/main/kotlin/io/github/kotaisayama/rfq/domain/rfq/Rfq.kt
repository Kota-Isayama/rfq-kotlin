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
        private val VALIDITY_PERIOD_IN_SECONDS = Duration.ofMinutes(2)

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
                expiresAt = registeredAt.plus(VALIDITY_PERIOD_IN_SECONDS),  // Magic number...
            )
        }
    }
}


sealed interface Active: Rfq


data class Unquoted(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
): Active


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
): Active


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
): Active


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