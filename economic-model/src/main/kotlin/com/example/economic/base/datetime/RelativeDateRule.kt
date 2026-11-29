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

        require(days != 0) {
            "Days must be non-zero."
        }
    }
}


data class CalendarDayRelativeDateRule(
    val days: Int,
    val adjustments: BusinessDayAdjustments
): RelativeDateRule
