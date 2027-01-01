package io.github.kotaisayama.pricing.infrastructure.pricingsession.pricingsessionrepository.jooq

import cdm.product.template.TradableProduct
import com.fasterxml.jackson.databind.ObjectMapper
import com.rosetta.model.lib.meta.Reference
import io.github.kotaisayama.pricing.domain.pricingsession.FairPrice
import io.github.kotaisayama.pricing.domain.pricingsession.PresentValue
import io.github.kotaisayama.pricing.domain.pricingsession.PricingObjective
import io.github.kotaisayama.pricing.domain.pricingsession.PricingRequestId
import io.github.kotaisayama.pricing.domain.pricingsession.PricingSession
import io.github.kotaisayama.pricing.infrastructure.jooq.generated.tables.records.PricingSessionsRecord
import org.finos.rune.mapper.RuneJsonObjectMapper
import org.jooq.JSONB

class PricingSessionRecordMapper {
    private val cdmMapper = RuneJsonObjectMapper()
    private val jsonMapper = ObjectMapper()

    fun toRecord(session: PricingSession): PricingSessionsRecord {
        val record = PricingSessionsRecord()
        record.requestId = session.requestId.value
        val productJson = cdmMapper.writeValueAsString(session.product)

        println(productJson)

        record.product = JSONB.valueOf(productJson)
        record.objective = JSONB.valueOf(jsonMapper.writeValueAsString(objectiveToJson(session.objective)))

        return record
    }

    fun toDomain(record: PricingSessionsRecord): PricingSession {
        val requestId = PricingRequestId(record.requestId as String)
        val product = cdmMapper.readValue(record.product?.data() as String, TradableProduct::class.java)
        val objective = jsonToObjective(record.objective?.data() as String)

        return PricingSession(
            requestId = requestId,
            product = product,
            objective = objective
        )
    }

    private fun objectiveToJson(objective: PricingObjective): Map<String, Any> {
        when (objective) {
            PresentValue -> return mapOf(
                "type" to "PRESENT_VALUE"
            )

            is FairPrice -> return mapOf(
                "type" to "FAIR_PRICE",
                "target" to mapOf(
                    "reference" to objective.target.reference,
                )
            )
        }
    }

    private fun jsonToObjective(json: String): PricingObjective {
        val data = jsonMapper.readValue(json, Map::class.java)
        if (data["type"] == "PRESENT_VALUE") {
            return PresentValue
        } else if (data["type"] == "FAIR_PRICE") {
            return FairPrice(
                target = Reference.builder()
                    .setReference((data["target"] as Map<String, String>)["reference"] as String)
                    .build()
            )
        } else {
            throw IllegalArgumentException("Unsupported type ${data["type"]}")
        }
    }
}