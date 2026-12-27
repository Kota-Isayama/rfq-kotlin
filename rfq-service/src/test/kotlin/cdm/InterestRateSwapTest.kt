package cdm

import cdm.base.datetime.AdjustableDate
import cdm.base.datetime.AdjustableOrRelativeDate
import cdm.base.datetime.BusinessCenters
import cdm.base.datetime.BusinessDayAdjustments
import cdm.base.datetime.BusinessDayConventionEnum
import cdm.base.datetime.CalculationPeriodFrequency
import cdm.base.datetime.DayTypeEnum
import cdm.base.datetime.Frequency
import cdm.base.datetime.Offset
import cdm.base.datetime.PeriodEnum
import cdm.base.datetime.PeriodExtendedEnum
import cdm.base.datetime.RelativeDateOffset
import cdm.base.datetime.RollConventionEnum
import cdm.base.datetime.daycount.DayCountFractionEnum
import cdm.base.math.NonNegativeQuantitySchedule
import cdm.base.math.UnitType
import cdm.base.staticdata.asset.common.AssetClassEnum
import cdm.base.staticdata.asset.common.AssetIdTypeEnum
import cdm.base.staticdata.asset.common.AssetIdentifier
import cdm.base.staticdata.asset.common.AssetTypeEnum
import cdm.base.staticdata.asset.rates.FloatingRateIndexEnum
import cdm.base.staticdata.party.CounterpartyRoleEnum
import cdm.base.staticdata.party.PayerReceiver
import cdm.event.common.Trade
import cdm.event.common.TradeState
import cdm.observable.asset.FloatingRateIndex
import cdm.observable.asset.InterestRateIndex
import cdm.observable.asset.PriceQuantity
import cdm.observable.asset.PriceSchedule
import cdm.observable.asset.PriceTypeEnum
import cdm.observable.asset.metafields.FieldWithMetaPriceSchedule
import cdm.observable.asset.metafields.ReferenceWithMetaPriceSchedule
import cdm.product.asset.FixedRateSpecification
import cdm.product.asset.FloatingRateSpecification
import cdm.product.asset.InterestRatePayout
import cdm.product.asset.RateSpecification
import cdm.product.common.schedule.CalculationPeriodDates
import cdm.product.common.schedule.PayRelativeToEnum
import cdm.product.common.schedule.PaymentDates
import cdm.product.common.schedule.RateSchedule
import cdm.product.common.schedule.ResetDates
import cdm.product.common.schedule.ResetFrequency
import cdm.product.common.schedule.ResetRelativeToEnum
import cdm.product.common.settlement.ResolvablePriceQuantity
import cdm.product.template.EconomicTerms
import cdm.product.template.NonTransferableProduct
import cdm.product.template.Payout
import cdm.product.template.TradeLot
import com.google.inject.Guice
import com.regnosys.rosetta.common.hashing.ReferenceResolverProcessStep
import com.regnosys.rosetta.common.validation.RosettaTypeValidator
import com.rosetta.model.lib.meta.Key
import com.rosetta.model.lib.meta.Reference
import com.rosetta.model.lib.records.Date
import com.rosetta.model.metafields.MetaFields
import org.finos.cdm.CdmRuntimeModule
import org.finos.cdm.reference.CdmReferenceConfig
import org.finos.rune.mapper.RuneJsonObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.nio.file.Files
import java.nio.file.Path

class InterestRateSwapTest {
    private val injector = Guice.createInjector(CdmRuntimeModule())

    private val validator = injector.getInstance(RosettaTypeValidator::class.java)

    private val mapper = RuneJsonObjectMapper()

    private val resolver = ReferenceResolverProcessStep(CdmReferenceConfig.get())

    @Test
    fun createInterestRateSwap() {
        val economicTerms = EconomicTerms.builder()
            .addPayout(Payout.builder().setInterestRatePayout(createFixedLeg()))
            .addPayout(Payout.builder().setInterestRatePayout(createFloatingLeg()))
            .build()

        val report = validator.runProcessStep(
            EconomicTerms::class.java,
            economicTerms,
        )

        assertTrue(
            report.success(),
            report.validationFailures().joinToString("\n")
        )
    }

    @Test
    fun invalidPaymentOffset() {
        var fixedLeg = createFixedLeg()
        fixedLeg = fixedLeg.toBuilder()
            .setPaymentDates(
                fixedLeg.paymentDates.toBuilder()
                    .setPaymentDaysOffset(
                        fixedLeg.paymentDates.paymentDaysOffset.toBuilder()
                            .setPeriodMultiplier(0)
                    )
            )
            .build()

        val economicTerms = EconomicTerms.builder()
            .addPayout(Payout.builder().setInterestRatePayout(fixedLeg))
            .addPayout(Payout.builder().setInterestRatePayout(createFloatingLeg()))

        val report = validator.runProcessStep(
            EconomicTerms::class.java,
            economicTerms,
        )

        assertTrue(
            report.validationFailures().any {
                it.name == "PaymentDatesNonZeroPeriodMultiplier"
            }
        )
    }

    @Test
    fun createInterestRateSwapWithReferencedRate() {
        val rate = PriceSchedule.builder()
            .setValue(BigDecimal("0.05"))
            .setUnit(UnitType.builder().setCurrencyValue("JPY"))
            .setPerUnitOf(UnitType.builder().setCurrencyValue("JPY"))
            .setPriceType(PriceTypeEnum.INTEREST_RATE)
            .build()

        val rateField = FieldWithMetaPriceSchedule.builder()
            .setMeta(
                MetaFields.builder()
                    .addKey(
                        Key.builder()
                            .setScope("DOCUMENT")
                            .setKeyValue("fixed-rate")
                    )
            )
            .setValue(rate)
            .build()

        val rateReference = ReferenceWithMetaPriceSchedule.builder()
            .setReference(
                Reference.builder()
                    .setScope("DOCUMENT")
                    .setReference("fixed-rate")
            )
            .build()

        val economicTerms = EconomicTerms.builder()
            .addPayout(Payout.builder().setInterestRatePayout(createFixedLegWithReferencedRate(rateReference)))
            .addPayout(Payout.builder().setInterestRatePayout(createFloatingLeg()))
            .build()

        val tradeState = TradeState.builder()
            .setTrade(
                Trade.builder()
                    .setProduct(
                        NonTransferableProduct.builder()
                            .setEconomicTerms(economicTerms)
                    )
                    .addTradeLot(
                        TradeLot.builder()
                            .addPriceQuantity(
                                PriceQuantity.builder()
                                    .addPrice(rateField)
                            )
                    )
            )
            .build()

        println(tradeState.trade.product.economicTerms.payout[0].interestRatePayout.rateSpecification.fixedRateSpecification.rateSchedule.price)
        val resolved = resolver.runProcessStep(
            TradeState::class.java,
            tradeState,
        ).resultObject as TradeState

        println(resolved.trade.product.economicTerms.payout[0].interestRatePayout.rateSpecification.fixedRateSpecification.rateSchedule.price)

        val builder = tradeState.toBuilder()
        println(builder.trade.product.economicTerms.payout[0].interestRatePayout.rateSpecification.fixedRateSpecification.rateSchedule.price)
//        builder.trade
//            .tradeLot[0]
//            .priceQuantity[0]
//            .price[0]
//            .value
//            .setValue(BigDecimal("0.03"))

        val updated = builder.build()

        println(updated.trade.product.economicTerms.payout[0].interestRatePayout.rateSpecification.fixedRateSpecification.rateSchedule.price)

        val updated_resolved = resolver.runProcessStep(
            TradeState::class.java,
            updated,
        ).resultObject as TradeState

        println(updated_resolved.trade.product.economicTerms.payout[0].interestRatePayout.rateSpecification.fixedRateSpecification.rateSchedule.price)
    }

    @Test
    fun interestRateSwapSurvivesRoundTrip() {
        val economicTerms = EconomicTerms.builder()
            .addPayout(Payout.builder().setInterestRatePayout(createFixedLeg()))
            .addPayout(Payout.builder().setInterestRatePayout(createFloatingLeg()))
            .build()

        val report = validator.runProcessStep(
            EconomicTerms::class.java,
            economicTerms,
        )

        assertTrue(
            report.success(),
            report.validationFailures().joinToString("\n")
        )

        val json = mapper.writeValueAsString(economicTerms)
        val restored = mapper.readValue(json, EconomicTerms::class.java)

        assertEquals(
            economicTerms,
            restored
        )
    }

    private fun createFixedLeg(): InterestRatePayout {
        val payerReceiver = PayerReceiver.builder()
            .setPayer(CounterpartyRoleEnum.PARTY_1)
            .setReceiver(CounterpartyRoleEnum.PARTY_2)
            .build()

        val calculationPeriodDates = CalculationPeriodDates.builder()
            .setEffectiveDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(Date.parse("2026-01-01"))
                            .setDateAdjustments(
                                BusinessDayAdjustments.builder()
                                    .setBusinessDayConvention(
                                        BusinessDayConventionEnum.MODFOLLOWING
                                    )
                                    .setBusinessCenters(
                                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                                    )
                            )
                    )
            )
            .setTerminationDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(Date.parse("2031-01-01"))
                            .setDateAdjustments(
                                BusinessDayAdjustments.builder()
                                    .setBusinessDayConvention(
                                        BusinessDayConventionEnum.MODFOLLOWING
                                    )
                                    .setBusinessCenters(
                                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                                    )
                            )
                    )
            )
            .setCalculationPeriodFrequency(
                CalculationPeriodFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
                    .setRollConvention(RollConventionEnum._1)
            )
            .setCalculationPeriodDatesAdjustments(
                BusinessDayAdjustments.builder()
                    .setBusinessDayConvention(
                        BusinessDayConventionEnum.MODFOLLOWING
                    )
                    .setBusinessCenters(
                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                    )
            )
            .build()

        val paymentDates = PaymentDates.builder()
            .setPayRelativeTo(PayRelativeToEnum.CALCULATION_PERIOD_END_DATE)
            .setPaymentDaysOffset(
                Offset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(2)
                    .setDayType(DayTypeEnum.BUSINESS)
            )
            .setPaymentDatesAdjustments(
                BusinessDayAdjustments.builder()
                    .setBusinessDayConvention(
                        BusinessDayConventionEnum.NONE
                    )
                    .setBusinessCenters(
                        BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO"))
                    )
            )
            .setPaymentFrequency(
                Frequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .build()

        val quantityS = NonNegativeQuantitySchedule.builder()
            .setValue(BigDecimal.valueOf(1000000))
            .setUnit(UnitType.builder().setCurrencyValue("JPY"))
            .build()

        val fixedRateSpecification = FixedRateSpecification.builder()
            .setRateSchedule(
                RateSchedule.builder()
                    .setPriceValue(
                        PriceSchedule.builder()
                            .setValue(
                                BigDecimal("0.05")
                            )
                            .setUnit(UnitType.builder().setCurrencyValue("JPY"))
                            .setPerUnitOf(UnitType.builder().setCurrencyValue("JPY"))
                            .setPriceType(PriceTypeEnum.INTEREST_RATE)
                    )
            ).build()

        return InterestRatePayout.builder()
            .setPayerReceiver(payerReceiver)
            .setDayCountFractionValue(DayCountFractionEnum.ACT_365_FIXED)
            .setCalculationPeriodDates(calculationPeriodDates)
            .setPaymentDates(paymentDates)
            .setPriceQuantity(
                ResolvablePriceQuantity.builder()
                    .setQuantityScheduleValue(
                        quantityS
                    )
            )
            .setRateSpecification(
                RateSpecification.builder()
                    .setFixedRateSpecification(fixedRateSpecification)
            )
            .build()
    }

    private fun createFloatingLeg(): InterestRatePayout {
        val payerReceiver = PayerReceiver.builder()
            .setPayer(CounterpartyRoleEnum.PARTY_2)
            .setReceiver(CounterpartyRoleEnum.PARTY_1)
            .build()

        val businessDayAdjustments = BusinessDayAdjustments.builder()
            .setBusinessDayConvention(BusinessDayConventionEnum.MODFOLLOWING)
            .setBusinessCenters(BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO")))
            .build()

        val calculationPeriodDates = CalculationPeriodDates.builder()
            .setEffectiveDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(
                                Date.parse("2026-01-01")
                            )
                            .setDateAdjustments(
                                businessDayAdjustments
                            )
                    )
            )
            .setTerminationDate(
                AdjustableOrRelativeDate.builder()
                    .setAdjustableDate(
                        AdjustableDate.builder()
                            .setUnadjustedDate(
                                Date.parse("2031-01-01")
                            )
                            .setDateAdjustments(businessDayAdjustments)
                    )
            )
            .setCalculationPeriodFrequency(
                CalculationPeriodFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
                    .setRollConvention(RollConventionEnum._1)
            )
            .setCalculationPeriodDatesAdjustments(businessDayAdjustments)
            .build()

        val paymentDates = PaymentDates.builder()
            .setPaymentFrequency(
                Frequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .setPaymentDatesAdjustments(businessDayAdjustments)
            .setPayRelativeTo(PayRelativeToEnum.CALCULATION_PERIOD_END_DATE)
            .setPaymentDaysOffset(
                Offset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(2)
                    .setDayType(DayTypeEnum.BUSINESS)
            )
            .build()

        val resolvablePriceQuantity = ResolvablePriceQuantity.builder()
            .setQuantityScheduleValue(
                NonNegativeQuantitySchedule.builder()
                    .setValue(BigDecimal.valueOf(1000000))
                    .setUnit(UnitType.builder().setCurrencyValue("JPY"))
            )
            .build()

        val floatingRateSpecification = FloatingRateSpecification.builder()
            .setRateOptionValue(
                InterestRateIndex.builder()
                    .setFloatingRateIndex(
                        FloatingRateIndex.builder()
                            .setFloatingRateIndexValue(
                                FloatingRateIndexEnum.JPY_TONA_OIS_COMPOUND
                            )
                            .setAssetClass(AssetClassEnum.INTEREST_RATE)
                            .setAssetType(AssetTypeEnum.OTHER)
                            .addIdentifier(
                                AssetIdentifier.builder()
                                    .setIdentifierValue("JPY-TONA-OIS Compound")
                                    .setIdentifierType(AssetIdTypeEnum.OTHER)
                            )
                    )
            )
            .build()

        val resetDates = ResetDates.builder()
            .setResetFrequency(
                ResetFrequency.builder()
                    .setPeriod(PeriodExtendedEnum.Y)
                    .setPeriodMultiplier(1)
            )
            .setResetRelativeTo(
                ResetRelativeToEnum.CALCULATION_PERIOD_END_DATE
            )
            .setResetDatesAdjustments(
                businessDayAdjustments
            )
            .setFixingDates(
                RelativeDateOffset.builder()
                    .setPeriod(PeriodEnum.D)
                    .setPeriodMultiplier(0)
                    .setBusinessDayConvention(BusinessDayConventionEnum.MODFOLLOWING)
                    .setBusinessCenters(BusinessCenters.builder().setBusinessCenterValue(listOf("JPTO")))
            )
            .build()

        return InterestRatePayout.builder()
            .setPayerReceiver(payerReceiver)
            .setCalculationPeriodDates(calculationPeriodDates)
            .setPaymentDates(paymentDates)
            .setPriceQuantity(resolvablePriceQuantity)
            .setDayCountFractionValue(DayCountFractionEnum.ACT_365_FIXED)
            .setRateSpecification(
                RateSpecification.builder()
                    .setFloatingRateSpecification(floatingRateSpecification)
            )
            .setResetDates(resetDates)
            .build()
    }

    private fun createFixedLegWithReferencedRate(
        rateToReference: ReferenceWithMetaPriceSchedule
    ): InterestRatePayout {
        val baseLeg = createFixedLeg()

        return baseLeg.toBuilder()
            .setRateSpecification(
                baseLeg.rateSpecification.toBuilder()
                    .setFixedRateSpecification(
                        baseLeg.rateSpecification.fixedRateSpecification.toBuilder()
                            .setRateSchedule(
                                RateSchedule.builder()
                                    .setPrice(rateToReference)
                            )
                    )
            )
            .build()
    }
}