plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("plugin.jpa") version "2.4.21"
    id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
}

group = "com.kkulevel"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencyLocking {
    lockAllConfigurations()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-security")
    // 로그인 세션을 PostgreSQL에 저장해요. 세션 ID를 Authorization: Bearer 헤더로 주고받아요 (common/auth)
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    // 카카오·구글 ID Token 검증 (NimbusJwtDecoder). 우리 서비스 토큰(세션)에는 쓰지 않아요
    implementation("org.springframework.security:spring-security-oauth2-jose")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1")
    // 로그인·회원가입 요청 횟수 제한(common/auth/LoginRateLimitFilter). 토큰 버킷을 직접 짜지 않으려고 써요. 의존성 없는 core만
    implementation("com.bucket4j:bucket4j_jdk17-core:8.23.0")
    // swagger-core는 Jackson 2로 스키마를 만들어요. Kotlin의 isMe 같은 Boolean 이름도 실제 JSON과 맞춰요
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    // FCM 발송(notify)에만 써요. Firestore, Cloud Storage 클라이언트는 쓰지 않아서 뺐어요
    implementation("com.google.firebase:firebase-admin:9.12.0") {
        exclude(group = "com.google.cloud", module = "google-cloud-firestore")
        exclude(group = "com.google.cloud", module = "google-cloud-storage")
    }
    // 서비스 계정 키를 읽을 때(FirebaseOptions) 필요해요. 위에서 뺀 라이브러리를 따라 들어오던 의존성이라 직접 넣어요
    implementation("com.google.http-client:google-http-client-jackson2:2.2.0")
    constraints {
        // firebase-admin을 따라 들어오는 guava 33.6.0에 High 취약점(GHSA-xxph-c9ww-hj94)이 있어서 고친 버전으로 올려요.
        // firebase-admin이 이 버전 이상을 쓰게 되면 지워요 (security.yml의 osv-scanner가 알려 줘요)
        implementation("com.google.guava:guava:33.8.0-jre") {
            because("GHSA-xxph-c9ww-hj94")
        }
    }
    implementation("tools.jackson.module:jackson-module-kotlin")
    runtimeOnly("org.postgresql:postgresql")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-session-jdbc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property", "-Xemit-jvm-type-annotations")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

ktlint {
    version = "1.8.0"
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// 배포 이미지(server/Dockerfile)가 build/libs/app.jar 하나만 복사해요. 실행할 수 없는 plain jar는 만들지 않아요
tasks.bootJar {
    archiveFileName = "app.jar"
}

tasks.jar {
    enabled = false
}
