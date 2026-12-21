import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("net.fabricmc.fabric-loom")
    id("org.jetbrains.kotlin.jvm")
}

version = property("mod_version") as String
group = property("maven_group") as String
base.archivesName = property("archives_base_name") as String

val minecraftVersion = property("minecraft_version") as String

repositories {
    maven("https://masa.dy.fi/maven/sakura-ryoko")
    maven("https://maven.fallenbreath.me/releases") // MaLiLib dependency: conditional-mixin
    maven("https://maven.terraformersmc.com/releases/")
}

loom {
    splitEnvironmentSourceSets()
    accessWidenerPath = file("src/main/resources/bedrock-miner.accesswidener")

    mods {
        register("bedrock-miner") {
            sourceSet(sourceSets.main.get())
            sourceSet(sourceSets.getByName("client"))
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")

    implementation("net.fabricmc:fabric-loader:${property("fabric_loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")
    implementation("fi.dy.masa.malilib:malilib-fabric-$minecraftVersion:${property("malilib_version")}")
    compileOnly("com.terraformersmc:modmenu:${property("modmenu_version")}")
}

tasks.processResources {
    val props = mapOf("version" to project.version, "minecraft" to minecraftVersion)
    inputs.properties(props)
    filesMatching("fabric.mod.json") { expand(props) }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
    }
}

tasks.jar {
    from("LICENSE") {
        rename { "${it}_bedrock-miner" }
    }
}
