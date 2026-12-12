package com.kkulevel

import org.springframework.boot.fromApplication
import org.springframework.boot.with

fun main(args: Array<String>) {
    fromApplication<KkulevelApplication>().with(TestcontainersConfiguration::class).run(*args)
}
