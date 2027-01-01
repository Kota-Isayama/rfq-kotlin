package io.github.kotaisayama.pricing.domain.rfq

import java.util.UUID

@JvmInline
value class RfqId(
    val value: UUID
) {
    companion object {
        fun new(): RfqId = RfqId(UUID.randomUUID())

        fun fromString(id: String): RfqId {
            return RfqId(UUID.fromString(id))
        }
    }

    override fun toString(): String {
        return value.toString()
    }
}

