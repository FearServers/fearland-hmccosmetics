plugins {
    `java-library`
    `maven-publish`
}

java {
    withJavadocJar()
    withSourcesJar()
}

dependencies {
    compileOnly(fileTree("${rootDir}/lib") { include("*.jar") })
    compileOnly(libs.paper.api)
    compileOnly(libs.annotations)
    compileOnly(libs.commons.io) // Shipped by the server, not by us
    compileOnly(libs.hibiscuscommons)
    compileOnly(libs.placeholderapi)
    // FearLand economy (Services, EconomyApi). The jars are installed in ~/.m2 by fearland-api; the server provides them at runtime.
    compileOnly("br.fearland:core:1.3.0")
    testImplementation("br.fearland:core:1.3.0") // the shared Rarity
    testImplementation("io.zonky.test:embedded-postgres:2.0.7")
    // -Pfearland.api.dir=<fearland-api worktree> compiles and tests against the API of a branch that changes it together with this plugin.
    val apiDir = findProperty("fearland.api.dir")
    if (apiDir != null) {
        compileOnly(files("$apiDir/paper/build/libs/fearland-api-1.3.0.jar"))
        testImplementation(files("$apiDir/paper/build/libs/fearland-api-1.3.0.jar"))
    } else {
        compileOnly("br.fearland:paper:1.3.0") { isTransitive = false } // Practice events (DuelEliminationEvent) and the shared Dialog engine (br.fearland.paper.dialog); optional at runtime for events, FearLandAPI provides it
        testImplementation("br.fearland:paper:1.3.0") { isTransitive = false }
    }
    compileOnly("net.luckperms:api:5.4") // legacy permission import reads the player's exact nodes; LuckPerms provides it at runtime
    // The preview packets (only PreviewPackets touches it). A separate plugin on lobby/practice/smp: never shaded.
    compileOnly("com.github.retrooper:packetevents-spigot:2.14.0")
    compileOnly(libs.modelengine)
    compileOnly(libs.nexo)
    compileOnly("net.kyori:examination-api:1.3.0") // Nexo's creative API references it; Paper 26 no longer exposes it
    compileOnly(libs.bundles.betterhud)
    compileOnly(libs.bettercommand) // BetterHud's api signatures reference it
    compileOnly(libs.worldguard) {
        exclude(group = "org.bukkit")
        exclude(group = "com.google.guava")
        exclude(group = "com.google.code.gson")
        exclude(group = "it.unimi.dsi")
        exclude(group = "com.sk89q.jnbt")
        exclude(group = "org.enginehub.lin-bus.format")
    }

    compileOnly(libs.hikari) // Loaded by the server (bukkit libraries)
    compileOnly(libs.postgresql)

    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    testImplementation(libs.junit)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(libs.hikari)
    testImplementation(libs.postgresql)
    testImplementation(libs.hibiscuscommons) { isTransitive = false } // shaded configurate, used by the FearLand effect parsers
    testImplementation(libs.paper.api) // the persistence classes reference Bukkit types
    testImplementation(libs.placeholderapi) // ChatPlaceholders extends PlaceholderExpansion

    implementation(libs.triumph.gui) { exclude("net.kyori") }
}

tasks.test {
    useJUnitPlatform()
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = "${rootProject.group}"
            artifactId = rootProject.name
            version = "${rootProject.version}"

            from(components["java"])
        }
    }

    repositories {
        maven {
            name = "HibiscusMCRepository"
            url = uri(hibiscusRepository())

            credentials {
                username = System.getenv("REPO_USERNAME")
                password = System.getenv("REPO_PASSWORD")
            }
        }
    }
}

/** Target repository picked from the branch being built, defaulting to releases for local publishes */
fun hibiscusRepository(): String {
    val branch = System.getenv("GITHUB_REF")?.removePrefix("refs/heads/") ?: "local"
    return when {
        branch == "master" || branch == "local" -> "https://repo.hibiscusmc.com/releases/"
        branch.startsWith("dev") -> "https://repo.hibiscusmc.com/development/"
        else -> "https://repo.hibiscusmc.com/snapshots/"
    }
}
