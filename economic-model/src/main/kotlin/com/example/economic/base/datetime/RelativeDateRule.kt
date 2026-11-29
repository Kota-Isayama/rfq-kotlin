package com.example.economic.base.datetime

sealed interface RelativeDateRule


data class BusinessDayRelativeDateRule(
    val days: Int,
    val businessCenters: Set<BusinessCenter>
): RelativeDateRule


data class CalendarDayRelativeDateRule(
    val days: Int,
    val adjustments: BusinessDayAdjustments
): RelativeDateRule
