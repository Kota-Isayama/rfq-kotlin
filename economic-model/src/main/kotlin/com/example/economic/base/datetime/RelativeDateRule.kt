package com.example.economic.base.datetime

sealed interface RelativeDateRule


data class BusinessDayRelativeDateRule(
    val days: Int,
    val businessCenters: Set<BusinessCenter>
): RelativeDateRule {
    init {
        require(businessCenters.isNotEmpty()) {
            "Business centers cannot be empty"
        }
    }
}


data class CalendarDayRelativeDateRule(
    val days: Int,
    val adjustments: BusinessDayAdjustments
): RelativeDateRule
