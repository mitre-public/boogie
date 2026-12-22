plugins {
    id("java-library")
    id("maven-publish")
    id("signing")
}


repositories {
    mavenCentral()
}

publishing {
    publications {
        create<MavenPublication>(project.name) {
            group = "org.mitre.tdp"
            artifactId = project.name

            from(components["java"])

            pom {
                name.set(project.name)
                description.set("Boogie - A dependency-light software project for navigation data parsing, route expansion, and conformance.")
                url.set("https://github.com/mitre-public/boogie")
                organization {
                    name.set("The MITRE Corporation TDP")
                    url.set("https://github.com/mitre-public")
                }
                licenses {
                    license {
                        name.set("Apache License 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0")
                    }
                }
                developers {
                    developer {
                        id.set("dbaker")
                        name.set("David Baker")
                        email.set("dbaker@mitre.org")
                    }
                    developer {
                        id.set("mpollock")
                        name.set("Matthew Pollock")
                        email.set("mpollock@mitre.org")
                    }
                    developer {
                        id.set("stellarsunset")
                        name.set("Alex Cramer")
                        url.set("https://github.com/stellarsunset")
                    }
                }
                scm {
                    connection.set("scm:git:ssh://git@github.com:mitre-public/boogie.git")
                    developerConnection.set("scm:git:ssh://git@github.com:mitre-public/boogie.git")
                    url.set("https://github.com/mitre-public/boogie")
                    tag.set("HEAD")
                }
            }
        }
    }

    val ghprToken: String? = providers.gradleProperty("ghprToken").orNull
    repositories {
        maven {
            name = "boogie-public"
            url = uri("https://maven.pkg.github.com/mitre-public/boogie")
            credentials(HttpHeaderCredentials::class) {
                name = "Authorization"
                value = "Bearer ${ghprToken}"
            }
            authentication {
                create<HttpHeaderAuthentication>("header")
            }
        }
    }
}

configure<JavaPluginExtension> {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }

    withSourcesJar()
    withJavadocJar()
}

tasks.named<Test>("test") {
    useJUnitPlatform {}

    maxHeapSize = "3G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("unit") {
    group = "verification"
    useJUnitPlatform {
        excludeTags("INTEGRATION")
        excludeTags("LIDO")
        excludeTags("DAFIF")
        excludeTags("CIFP")
        excludeTags("ASSIGNMENT")
        excludeTags("XML")
    }

    maxHeapSize = "1G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("cifp-integration") {
    group = "verification"
    useJUnitPlatform {
        includeTags("INTEGRATION")
        includeTags("CIFP")
        excludeTags("LIDO")
        excludeTags("DAFIF")
        excludeTags("ASSIGNMENT")
        excludeTags("XML")
    }

    maxHeapSize = "2G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("assignment-integration") {
    group = "verification"
    useJUnitPlatform {
        includeTags("INTEGRATION")
        includeTags("ASSIGNMENT")
        excludeTags("DAFIF")
        excludeTags("CIFP")
        excludeTags("LIDO")
        excludeTags("XML")
    }

    maxHeapSize = "3G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("lido-integration") {
    group = "verification"
    useJUnitPlatform {
        includeTags("LIDO")
        includeTags("INTEGRATION")
        excludeTags("DAFIF")
        excludeTags("CIFP")
        excludeTags("ASSIGNMENT")
        excludeTags("XML")
    }

    maxHeapSize = "3G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("dafif-integration") {
    group = "verification"
    useJUnitPlatform {
        includeTags("DAFIF")
        includeTags("INTEGRATION")
        excludeTags("LIDO")
        excludeTags("CIFP")
        excludeTags("ASSIGNMENT")
        excludeTags("XML")
    }

    maxHeapSize = "3G"

    testLogging {
        events("passed", "skipped", "failed") // Log these events
    }
}

tasks.register<Test>("xml-integration") {
    description = "Validates XML fixtures and EXI exports using the XML integration test data."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform {
        includeTags("XML")
    }
    maxHeapSize = "3G"
    testLogging {
        events("passed", "skipped", "failed")
    }
}
