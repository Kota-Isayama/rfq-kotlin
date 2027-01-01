package io.github.kotaisayama.rfq.domain.rfq

import cdm.observable.asset.PriceSchedule
import cdm.product.template.TradableProduct
import com.regnosys.rosetta.common.hashing.ReferenceConfig
import com.regnosys.rosetta.common.util.SimpleBuilderProcessor
import com.regnosys.rosetta.common.util.SimpleProcessor
import com.rosetta.model.lib.GlobalKey
import com.rosetta.model.lib.RosettaModelObject
import com.rosetta.model.lib.RosettaModelObjectBuilder
import com.rosetta.model.lib.meta.FieldWithMeta
import com.rosetta.model.lib.meta.Reference
import com.rosetta.model.lib.path.RosettaPath
import com.rosetta.model.lib.process.AttributeMeta
import com.rosetta.model.lib.process.BuilderProcessor
import java.math.BigDecimal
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
        require(actorId == salesId) {
            "RFQ must be cancelled by $salesId, but by $actorId"
        }
        val lastEventAt = when (this) {
            is Unquoted -> registeredAt
            is Quoted -> quotedAt
            is DoneRequested -> doneRequestedAt
        }
        require(cancelledAt >= lastEventAt) {
            "RFQ must be cancelled at or after the last event: $lastEventAt"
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

    fun expired(now: Instant): Expired {
        require(now >= expiresAt) {
            "RFQ must be expired at or after expiresAt: $expiresAt"
        }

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
    init {
        require(registeredAt < expiresAt) {
            "RFQ must expire after registeredAt: $registeredAt"
        }
    }

    fun quoted(
        quote: Quote,
        quotedAt: Instant,
        actorId: UserId,
    ): Quoted {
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
    init {
        require(quotedAt >= registeredAt) {
            "RFQ must be quoted at or after registeredAt: $registeredAt"
        }
        require(quotedAt < expiresAt) {
            "RFQ must be quoted before expiresAt: $expiresAt"
        }
    }

    fun reQuoted(
        quote: Quote,
        quotedAt: Instant,
        actorId: UserId
    ): Quoted {
        require(quotedAt >= this.quotedAt) {
            "RFQ must be requoted at or after the previous quotedAt: ${this.quotedAt}"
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
    init {
        require(quotedAt >= registeredAt) {
            "RFQ must be quoted at or after registeredAt: $registeredAt"
        }
        require(doneRequestedAt >= quotedAt) {
            "Done must be requested at or after quotedAt: $quotedAt"
        }
        require(doneRequestedAt < expiresAt) {
            "Done must be requested before expiresAt: $expiresAt"
        }
    }

    fun executed(
        referencePrice: ReferencePrice,
        executedAt: Instant,
        actorId: UserId,
    ): Done {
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
        actorId: UserId,
    ): Rejected {
        require(actorId == traderId) {
            "RFQ must be rejected by assigned trader $traderId, but rejected by $actorId"
        }
        require(rejectedAt >= doneRequestedAt) {
            "RFQ must be rejected at or after doneRequestedAt: $doneRequestedAt"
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
): Rfq {
    init {
        require(quotedAt >= registeredAt) {
            "RFQ must be quoted at or after registeredAt: $registeredAt"
        }
        require(doneRequestedAt >= quotedAt) {
            "Done must be requested at or after quotedAt: $quotedAt"
        }
        require(execution.executedAt >= doneRequestedAt) {
            "RFQ must be executed at or after doneRequestedAt: $doneRequestedAt"
        }
        require(execution.executedAt < expiresAt) {
            "RFQ must be executed before expiresAt: $expiresAt"
        }
    }
}


data class Rejected(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val rejectedAt: Instant,
): Rfq {
    init {
        require(rejectedAt >= registeredAt) {
            "RFQ must be rejected at or after registeredAt: $registeredAt"
        }
        require(rejectedAt < expiresAt) {
            "RFQ must be rejected before expiresAt: $expiresAt"
        }
    }
}


data class Cancelled(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
    val cancelledAt: Instant,
): Rfq {
    init {
        require(cancelledAt >= registeredAt) {
            "RFQ must be cancelled at or after registeredAt: $registeredAt"
        }
        require(cancelledAt < expiresAt) {
            "RFQ must be cancelled before expiresAt: $expiresAt"
        }
    }
}


data class Expired(
    override val id: RfqId,
    override val product: TradableProduct,
    override val quoteTarget: Reference,
    override val salesId: UserId,
    override val traderId: UserId,
    override val registeredAt: Instant,
    override val expiresAt: Instant,
): Rfq {
    init {
        require(registeredAt < expiresAt) {
            "RFQ must expire after registeredAt: $registeredAt"
        }
    }
}

fun withPrice(
    product: TradableProduct,
    target: Reference,
    price: BigDecimal
): TradableProduct {
    val builderCollector = TargetBuilderCollector(target, PriceSchedule::class.java)
    val path = RosettaPath.valueOf(product.type.simpleName)
    val builder = product.toBuilder()
    builder.process(
        path,
        builderCollector
    )
    val matches = builderCollector.report().matches

    require (matches.size == 1) {
        "The number of target Builder must be 1."
    }

    (matches.first() as PriceSchedule.PriceScheduleBuilder).setValue(price)

    return builder.build()
}


private class TargetBuilderCollector(
    private val target: Reference,
    private val expectedType: Class<*>,
): SimpleBuilderProcessor() {
    private val targetBuilders: MutableList<RosettaModelObjectBuilder> = mutableListOf()

    data class TargetReport(
        val matches: List<RosettaModelObjectBuilder>
    ): BuilderProcessor.Report

    override fun report(): TargetReport {
        return TargetReport(targetBuilders.toList())
    }

    override fun <R : RosettaModelObject?> processRosetta(
        path: RosettaPath?,
        rosettaType: Class<R?>?,
        builder: RosettaModelObjectBuilder?,
        parent: RosettaModelObjectBuilder?,
        vararg metas: AttributeMeta?
    ): Boolean {
        if (path == null) return false

        if (builder is GlobalKey) {
            val valueType = getValueType(builder)

            if (
                expectedType.isAssignableFrom(valueType) &&
                matchesKey(builder)
            ) {
                targetBuilders.add(getValueBuilder(builder))
            }
        }

        return true
    }

    private fun getValueBuilder(
        builder: RosettaModelObjectBuilder,
    ): RosettaModelObjectBuilder {
        return if (builder is FieldWithMeta<*>) {
            builder.value as RosettaModelObjectBuilder
        } else {
            builder
        }
    }

    private fun getValueType(
        builder: RosettaModelObjectBuilder,
    ): Class<*> {
        return if (builder is FieldWithMeta<*>) {
            builder.valueType
        } else {
            builder.type
        }
    }

    private fun matchesKey(
        builder: GlobalKey,
    ): Boolean {
        return builder.meta.key.any {
            it.keyValue == target.reference &&
                    it.scope == target.scope
        }
    }
}