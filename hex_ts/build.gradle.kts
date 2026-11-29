plugins {
    base
    idea
}

val themeName = "hex2"
val themeNamespace = "mcui"
val packDescription = "Default theme for MCUI, scripted in TypeScript"

val sourcesDir = layout.projectDirectory.dir("src")
val tsDir = sourcesDir.dir("main/ts")
val resourcesDir = sourcesDir.dir("main/resources")
val typingsDir = layout.projectDirectory.dir("node_modules/@mcui/types")

val prepareTypings = tasks.register("prepareTypings", Copy::class) {
    dependsOn(":common:assembleNpmTypings")
    from(project.findProject(":common")!!.layout.buildDirectory.dir("npm-typings")) {
        exclude("*.tgz")
    }
    into(typingsDir)
}

val pnpmInstall = tasks.register("pnpmInstall", Exec::class) {
    workingDir = project.projectDir
    isIgnoreExitValue = false
    // Prefer frozen lockfile if present
    commandLine = if (file("pnpm-lock.yaml").exists()) listOf("pnpm", "install", "--frozen-lockfile") else listOf(
        "pnpm",
        "install"
    )
}

val buildLua = tasks.register("buildLua", Exec::class) {
    workingDir = project.projectDir
    dependsOn(prepareTypings)
    dependsOn(pnpmInstall)
    commandLine = listOf("pnpm", "run", "build")

    // Declare inputs/outputs so Gradle can skip the TSTL build when nothing changed.
    inputs.dir(tsDir).withPropertyName("tsSources").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files("package.json", "tsconfig.json", "pnpm-lock.yaml").withPropertyName("tsConfig")
    // Typings generated from :common's API (copied by prepareTypings)
    inputs.dir(typingsDir).withPropertyName("typings").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(layout.projectDirectory.dir("dist")).withPropertyName("luaDist")
}

val buildPackMeta = tasks.register("buildPackMeta") {
    val packMeta = layout.buildDirectory.dir("tmp").get().file("pack.mcmeta").asFile
    outputs.file(packMeta)
    doLast {
        packMeta.writeText(
            """
            {
              "pack": {
                "pack_format": 13,
                "description": "$packDescription"
              }
            }
        """.trimIndent()
        )
    }
}

tasks.assemble {
    dependsOn(buildLua)
}

tasks.build {
    dependsOn(buildLua)
}

// Package this theme (its own XML/textures/theme metadata plus the compiled TS) into a distributable
// zip, for installing as a standalone resourcepack instead of relying on the copy that :common
// bundles into the mod jar (optional - nothing depends on this by default).
val luaDist = layout.buildDirectory.dir("dist")
val distZip = tasks.register("distZip", Zip::class) {
    dependsOn(buildLua, buildPackMeta)
    val themeRoot = "assets/$themeNamespace/themes/$themeName"
    from(resourcesDir) {
        into(themeRoot)
    }
    from("dist") {
        // .lua.map ships alongside its .lua so LuaSourceMaps can translate error locations back to
        // the original TS source - see be.bluexin.mcui.themes.scripting.LuaSourceMaps.
        include("**/*.lua", "**/*.lua.map")
        into("$themeRoot/scripts")
    }
    from(buildPackMeta.get().outputs.files)

    destinationDirectory.set(luaDist)
    archiveBaseName.set(themeName)
}

// Dev-only: an unpacked resourcepack (folder) kept in sync with the theme's sources + compiled Lua.
// Symlink build/devpack into the game's resourcepacks folder (see linkDevPack) and enable it
// in-game: a pack overrides the copy bundled in the mod jar, and F3+T picks up changes after
// `./gradlew :hex_ts:devPack`, with no need to rebuild :common's jar or relaunch.
val devPackDir = layout.buildDirectory.dir("devpack")
val devPack = tasks.register("devPack", Sync::class) {
    dependsOn(buildLua, buildPackMeta)
    val themeRoot = "assets/$themeNamespace/themes/$themeName"
    from(resourcesDir) {
        into(themeRoot)
    }
    from("dist") {
        include("**/*.lua", "**/*.lua.map")
        into("$themeRoot/scripts")
    }
    from(buildPackMeta.get().outputs.files)
    into(devPackDir)
}

// One-time setup: symlinks build/devpack into a run dir's resourcepacks folder.
// Usage: ./gradlew :hex_ts:linkDevPack [-PrunDir=fabric/run]
tasks.register("linkDevPack") {
    val runDir = providers.gradleProperty("runDir").orElse("fabric/run")
    doLast {
        val link = rootProject.file("${runDir.get()}/resourcepacks/$themeName-dev").toPath()
        java.nio.file.Files.createDirectories(link.parent)
        java.nio.file.Files.deleteIfExists(link)
        java.nio.file.Files.createSymbolicLink(link, devPackDir.get().asFile.toPath())
        logger.lifecycle("Linked $link -> ${devPackDir.get().asFile}")
    }
}

val cleanGenerated = tasks.register(/* name = */ "cleanGenerated") {
    group = LifecycleBasePlugin.CLEAN_TASK_NAME
    delete(layout.projectDirectory.dir("dist"), typingsDir)
}

tasks.clean {
    dependsOn(cleanGenerated)
}

idea {
    module {
        sourceDirs.add(tsDir.asFile)
        resourceDirs.add(resourcesDir.asFile)
        generatedSourceDirs.add(typingsDir.asFile)
    }
}
