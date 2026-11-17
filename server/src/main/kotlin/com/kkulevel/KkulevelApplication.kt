package com.kkulevel

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import java.util.TimeZone

@SpringBootApplication
@ConfigurationPropertiesScan
class KkulevelApplication

fun main(args: Array<String>) {
    // OffsetDateTime.now() 같은 코드가 서버 OS 시간대와 상관없이 +09:00을 쓰게 해요
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
    runApplication<KkulevelApplication>(*args)
}
