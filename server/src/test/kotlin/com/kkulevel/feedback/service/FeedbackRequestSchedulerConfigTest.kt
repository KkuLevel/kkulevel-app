package com.kkulevel.feedback.service

import com.kkulevel.appointment.service.AppointmentService
import com.kkulevel.common.config.SchedulingConfig
import com.kkulevel.notify.service.NotifyService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock
import java.time.ZoneOffset

class FeedbackRequestSchedulerConfigTest {
    private val contextRunner =
        ApplicationContextRunner().withUserConfiguration(
            SchedulingConfig::class.java,
            FeedbackRequestScheduler::class.java,
            Dependencies::class.java,
        )

    @Test
    fun `기본 설정에서는 Clock과 스케줄러를 등록한다`() {
        contextRunner.run { context ->
            assertThat(context).hasSingleBean(Clock::class.java).hasSingleBean(FeedbackRequestScheduler::class.java)
            assertThat(context.getBean(Clock::class.java).zone).isEqualTo(ZoneOffset.UTC)
        }
    }

    @Test
    fun `enabled가 false면 스케줄러를 등록하지 않는다`() {
        contextRunner.withPropertyValues("kkulevel.feedback.scheduler.enabled=false").run { context ->
            assertThat(context).hasSingleBean(Clock::class.java).doesNotHaveBean(FeedbackRequestScheduler::class.java)
        }
    }

    @Configuration(proxyBeanMethods = false)
    class Dependencies {
        @Bean
        fun appointmentService(): AppointmentService = mock(AppointmentService::class.java)

        @Bean
        fun notifyService(): NotifyService = mock(NotifyService::class.java)
    }
}
