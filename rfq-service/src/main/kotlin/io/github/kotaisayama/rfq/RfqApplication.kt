package io.github.kotaisayama.rfq

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class RfqApplication

fun main(args: Array<String>) {
    runApplication<RfqApplication>(*args)
}