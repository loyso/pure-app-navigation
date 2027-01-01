import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.process.CommandLineArgumentProvider

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "purenav.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "purenav.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            isPseudoLocalesEnabled = true
        }
        release {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        managedDevices {
            localDevices {
                create("pixel6api34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp"
                    testedAbi = "x86_64"
                }
            }
        }
    }
}

kotlin {
    jvmToolchain(21)
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

dependencies {
    implementation(project(":core:nav"))
    implementation(project(":core:data"))
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.datastore.preferences)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui.compose.material3)
    implementation(libs.navigation3.ui)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.room3.runtime)
    implementation(libs.sqlite.bundled)
    testImplementation(kotlin("test-junit"))
    testImplementation(project(":core:testing"))
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    kspTest(libs.kotlin.metadata.jvm)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.junit)
}

abstract class ShippedGroups : CommandLineArgumentProvider {
    @get:Input
    abstract val groups: SetProperty<String>

    override fun asArguments() = listOf("-Dshipped.groups=${groups.get().joinToString(",")}")
}

val transitionGoldenTests = "purenav.app.transition.TransitionGoldenTest"
val wikiPictureTests = "purenav.app.wiki.WikiPicturesTest"

afterEvaluate {
    val unitTests = tasks.named<Test>("testDebugUnitTest")
    val shippedGroups = objects.newInstance<ShippedGroups>().apply {
        groups.set(
            configurations.named("releaseRuntimeClasspath").flatMap { it.incoming.resolutionResult.rootComponent }.map { root ->
                generateSequence(setOf<ResolvedComponentResult>(root)) { found ->
                    (found + found.flatMap { it.dependencies }.filterIsInstance<ResolvedDependencyResult>().map { it.selected }).takeIf { it.size > found.size }
                }.last().mapNotNull { (it.id as? ModuleComponentIdentifier)?.group }.toSortedSet()
            },
        )
    }
    unitTests.configure {
        maxHeapSize = "1g"
        jvmArgumentProviders.add(shippedGroups)
        filter.excludeTestsMatching(transitionGoldenTests)
        filter.excludeTestsMatching(wikiPictureTests)
    }
    fun registerInItsOwnProcess(name: String, tests: String, about: String, record: Boolean) = tasks.register<Test>(name) {
        val source = unitTests.get()
        description = about
        testClassesDirs = source.testClassesDirs
        classpath = source.classpath
        javaLauncher.set(source.javaLauncher)
        jvmArgs(source.jvmArgs.orEmpty())
        jvmArgumentProviders.addAll(source.jvmArgumentProviders)
        systemProperties(source.systemProperties)
        systemProperty("roborazzi.test.record", record)
        systemProperty("roborazzi.test.verify", !record)
        filter.includeTestsMatching(tests)
        dependsOn(source.dependsOn)
        mustRunAfter(source)
    }
    val transitionGoldens = registerInItsOwnProcess(
        "transitionGoldens",
        transitionGoldenTests,
        "Transition golden images, in a test process of their own.",
        record = providers.gradleProperty("roborazzi.test.record").getOrElse("false").toBoolean(),
    )
    transitionGoldens.configure { group = "verification" }
    registerInItsOwnProcess("wikiPictures", wikiPictureTests, "Takes the wiki's pictures of movement again, from the real app.", record = true).configure {
        group = "documentation"
        outputs.upToDateWhen { false }
    }
    tasks.named("check") { dependsOn(transitionGoldens, "compileReleaseKotlin", "compileDebugAndroidTestKotlin") }
}
