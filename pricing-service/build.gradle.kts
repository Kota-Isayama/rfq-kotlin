import org.jooq.meta.jaxb.*

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.jooq.codegen)
}

group = rootProject.group
version = rootProject.version

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(platform(libs.spring.boot.bom))

    implementation("org.springframework.boot:spring-boot-starter")
    implementation(kotlin("reflect"))

    implementation(libs.cdm.java)

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    implementation("org.springframework.boot:spring-boot-starter-jdbc")

    implementation("org.springframework.boot:spring-boot-starter-jooq")
    runtimeOnly("org.postgresql:postgresql")
    jooqCodegen(platform(libs.spring.boot.bom))
    jooqCodegen("org.postgresql:postgresql")

    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-postgresql")

    testImplementation("org.flywaydb:flyway-core")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
}

tasks.test {
    useJUnitPlatform()
}

val jooqOutputDir = layout.buildDirectory.dir("generated-sources/jooq")

jooq {
    configuration {
        jdbc {
            driver = "org.postgresql.Driver"
            url = "jdbc:postgresql://localhost:5433/pricing"
            user = "pricing"
            password = System.getenv("PRICING_DB_PASSWORD") ?: "pricing-local"
        }

        generator {
            name = "org.jooq.codegen.KotlinGenerator"

            database {
                name = "org.jooq.meta.postgres.PostgresDatabase"
                inputSchema = "public"
                excludes = "flyway_schema_history"
            }

            target {
                packageName = "io.github.kotaisayama.pricing.infrastructure.jooq.generated"
                directory = jooqOutputDir.get().asFile.absolutePath
            }
        }
    }
}

kotlin.sourceSets.named("main") {
    kotlin.srcDir(jooqOutputDir)
}