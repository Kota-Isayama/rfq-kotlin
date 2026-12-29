import cdm.product.template.TradableProduct
import com.rosetta.model.lib.meta.Reference
import io.github.kotaisayama.rfq.domain.rfq.Execution
import io.github.kotaisayama.rfq.domain.rfq.Quote
import io.github.kotaisayama.rfq.domain.rfq.RfqId
import io.github.kotaisayama.rfq.domain.rfq.UserId
import java.time.Instant

sealed interface Rfq {
    val id: RfqId
    val product: TradableProduct
    val quoteTarget: Reference
    val salesId: UserId
    val traderId: UserId
    val registeredAt: Instant
    val expiresAt: Instant

    private

    companion object {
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
                expiresAt = registeredAt.plusSeconds(120),  // Magic number...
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