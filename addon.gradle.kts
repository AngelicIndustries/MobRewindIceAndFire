// Behavioral game tests for Mob Rewind: Ice and Fire live in their own source set, so they never ship in the mod's jar.
val sourceSets = the<SourceSetContainer>()
val gameTest = sourceSets.create("gametest") {
    compileClasspath += sourceSets["main"].output + sourceSets["main"].compileClasspath
    runtimeClasspath += output + compileClasspath
}
// Jabel and the rest of the main compile's javac plugins.
configurations[gameTest.annotationProcessorConfigurationName].extendsFrom(configurations["annotationProcessor"])

tasks.withType<JavaExec>().configureEach {
    if (name.startsWith("runServer")) {
        // -PgameTests[=pattern] runs Behavioral's game tests, these among them, headless in a fresh world and
        // exits with their result.
        val gameTests = providers.gradleProperty("gameTests").orNull
        val withTweaker = providers.gradleProperty("withModTweaker").isPresent
        val gameTestDir = layout.projectDirectory.dir(if (withTweaker) "run/gametest-tweaker" else "run/gametest").asFile
        val forgeScript = layout.projectDirectory.file("src/gametest/scripts/dragonforge.zs").asFile
        // -PgameTestPort=N when another mod's game tests hold the default port
        val gameTestPort = providers.gradleProperty("gameTestPort").getOrElse("25787")
        if (gameTests != null) {
            systemProperty("behavioral.gametest", gameTests.ifEmpty { "all" })
            dependsOn(gameTest.classesTaskName)
            classpath(gameTest.output)
        }
        doFirst("stripClientOnlyMods") {
            // Declared inside the action so the configuration cache can serialize it
            val clientOnlyModIds = listOf("angelica", "ModularUI2")
            classpath = classpath.filter { file ->
                clientOnlyModIds.none { file.name.contains(it, ignoreCase = true) }
            }
        }
        doFirst("prepareGameTestServer") {
            if (gameTests != null) {
                gameTestDir.mkdirs()
                if (withTweaker) {
                    forgeScript.copyTo(java.io.File(gameTestDir, "scripts/dragonforge.zs"), overwrite = true)
                }
                java.io.File(gameTestDir, "world").deleteRecursively()
                java.io.File(gameTestDir, "eula.txt").writeText("eula=true\n")
                java.io.File(gameTestDir, "server.properties").writeText(
                    listOf(
                        "online-mode=false",
                        "server-ip=127.0.0.1",
                        "server-port=$gameTestPort",
                        "level-type=FLAT",
                        "generate-structures=false",
                    ).joinToString("\n", postfix = "\n")
                )
                workingDir = gameTestDir
            }
        }
    }
}
