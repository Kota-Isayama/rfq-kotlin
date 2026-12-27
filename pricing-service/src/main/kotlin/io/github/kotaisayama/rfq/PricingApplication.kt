package io.github.kotaisayama.rfq

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class PricingApplication

fun main(args: Array<String>) {
    runApplication<PricingApplication>(*args)
}