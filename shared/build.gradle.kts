import at.asitplus.gradle.envExtra
import at.asitplus.gradle.exportXCFramework
import at.asitplus.gradle.ktor
import at.asitplus.gradle.kmmresult
import at.asitplus.gradle.napier
import at.asitplus.gradle.serialization
import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
    id("at.asitplus.gradle.conventions")
    id("kotlin-parcelize")
    kotlin("plugin.serialization")
    id("de.infix.testBalloon")
}

configurations.configureEach {
    exclude(group = "org.jetbrains.compose.material", module = "material-icons-extended")
    exclude(group = "androidx.compose.material", module = "material-icons-extended")
    exclude(group = "androidx.compose.material", module = "material-icons-extended-android")
}

val disableAppleTargets by envExtra
val iosLinkerOpts = listOf("-lsqlite3")

// Kotlin/Native 2.4.10 miscompiles some type checks in its OptimizeCasts phase: an `as?` or `is` check of an interface
// placed after an inlined loop with an early return (e.g. `firstNotNullOfOrNull { … } ?: (this as? I)`) is dropped, so
// the cast always succeeds and the following interface call dispatches into an unrelated method (segfault in
// MetadataCredentialRenderingTest). The phase runs when linking a binary, over all code including VC-K and Signum.
// Remove once a Kotlin release fixes it.
val iosBinaryCompilerArgs = listOf("-Xdisable-phases=OptimizeCasts")

kotlin {
    jvmToolchain(17)

    targets.withType<KotlinMultiplatformAndroidLibraryTarget>().configureEach {
        namespace = "at.asitplus.wallet.app.common"

        packaging {
            resources.excludes += ("META-INF/versions/9/OSGI-INF/MANIFEST.MF")
            resources.excludes.add("**/attach_hotspot_windows.dll")
            resources.excludes.add("META-INF/licenses/**")
            resources.excludes.add("META-INF/AL2.0")
            resources.excludes.add("META-INF/LGPL2.1")
            resources.excludes.add("META-INF/LICENSE.md")
        }

        androidResources {
            enable = true
        }

        withHostTest {
            isIncludeAndroidResources = true
        }

        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunnerArguments["timeout_msec"] = "2400000"
            managedDevices {
                localDevices {
                    create("pixel2api35") {
                        device = "Pixel 2"
                        apiLevel = 35
                        systemImageSource = "aosp-atd"
                    }
                }
            }
        }
    }

    if ("true" != disableAppleTargets) {
        iosArm64().binaries.all {
            freeCompilerArgs += iosBinaryCompilerArgs
            linkerOpts(*iosLinkerOpts.toTypedArray())
        }

        iosSimulatorArm64().binaries.all {
            freeCompilerArgs += iosBinaryCompilerArgs
            linkerOpts(
                "-lsqlite3",
                "-rpath",
                "/usr/lib/swift",
            )
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.datetime.compat)

            implementation(libs.compose.components.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.back.handler)
            implementation(libs.navigation.event.compose)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.core)
            api(libs.vck.openid.ktor)
            implementation(libs.vck.longfellow)
            api(libs.atomicfu)
            // All credential data classes are bundled in vck core or resolved from remote type metadata now.
            api(napier())
            api(kmmresult())
            implementation(serialization("json"))
            implementation(ktor("client-core"))
            implementation(ktor("client-cio"))
            implementation(ktor("client-logging"))
            implementation(ktor("client-content-negotiation"))
            implementation(ktor("serialization-kotlinx-json"))
            implementation(libs.datastore.preferences.core)
            implementation(libs.datastore.core.okio)
            implementation(libs.multipaz)
            implementation(libs.multipaz.compose)
            implementation(libs.multipaz.doctypes)
            implementation(libs.navigation.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.semver)
            implementation(libs.qrose)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.koin.compose.viewmodel.navigation)
            implementation(libs.authcheckkit)
            api(libs.warden.supreme)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(kotlin("test-common"))
            implementation(libs.compose.ui.test)
            implementation(libs.koin.test)
            implementation(libs.testballoon)
            implementation(libs.testballoon.framework.core)
            implementation(ktor("client-mock"))
        }

        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation("uk.uuid.slf4j:slf4j-android:1.7.30-0")
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.view)
            implementation(libs.accompanist.permissions)
            implementation(libs.barcode.scanning)
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.registry.provider)
            implementation(libs.androidx.registry.provider.play.services)
            implementation(libs.androidx.browser)
            implementation(libs.app.update)
        }

        getByName("androidDeviceTest").dependencies {
            implementation("androidx.compose.ui:ui-test-junit4")
            implementation("androidx.compose.ui:ui-test-manifest")
        }

        // Guarded like the target declarations above: the `iosMain` accessor creates the source set
        // on demand, so referencing it unconditionally would leave a dangling source set behind
        // (belonging to no compilation) whenever the Apple targets are disabled.
        if ("true" != disableAppleTargets) {
            iosMain.dependencies {
                api(project(":interop"))
                implementation(ktor("client-darwin"))
            }
        }
    }
}

compose.resources {
    packageOfResClass = "at.asitplus.valera.resources"
}

exportXCFramework(
    name = "shared",
    transitiveExports = false,
    static = true,
    additionalExports = arrayOf(
        libs.vck,
        libs.vck.openid,
        libs.vck.openid.ktor,
        kmmresult(),
        napier()
    )
) {
    binaryOption("bundleId", "at.asitplus.wallet.shared")
    freeCompilerArgs += listOf("-Xoverride-konan-properties=minVersion.ios=18.5;minVersionSinceXcode15.ios=18.5")
}

// Device is intentionally left unset here: KotlinNativeSimulatorTest.device falls back to
// Kotlin's own convention, which queries `xcrun simctl list devices available` and picks
// whatever the runner actually has installed. Hardcoding a device name (e.g. "iPhone 16")
// breaks as soon as a machine's Xcode/simulator runtimes no longer ship that exact device.

tasks.register("findDependency") {
    group = "help"
    description = "Lists every configuration that resolves the given module"
    val target = project.providers.gradleProperty("module")

    doLast {
        val wanted = target.getOrElse("").takeIf { it.isNotBlank() }
            ?: error("Pass -Pmodule=<group:name>")

        configurations
            .filter { it.isCanBeResolved }
            .forEach { cfg ->
                val result = cfg.incoming.resolutionResult.allComponents
                    .any { c -> c.moduleVersion?.let { "${it.group}:${it.name}" } == wanted }

                if (result) println("${project.path}:${cfg.name}")
            }
    }
}

//work no stand-alone needs manual booting and we manually shutdown
val shutdownIosSimulator by tasks.registering {
    doLast {
        // Shut down whichever device iosSimulatorArm64Test actually booted (see below),
        // not a hardcoded name that may not exist on this machine/runner.
        val device = tasks.named("iosSimulatorArm64Test", KotlinNativeSimulatorTest::class.java).get().device.get()
        providers.exec {
            commandLine("xcrun", "simctl", "shutdown", device)
            isIgnoreExitValue = true
        }.result.get()
    }
}

//remove --standalon from simulator to cast out demons. but then we need to boot manually
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    standalone.set(false)

    doFirst {
        providers.exec {
            commandLine("xcrun", "simctl", "boot", device.get())
            isIgnoreExitValue = true
        }.result.get()

        providers.exec {
            commandLine("xcrun", "simctl", "bootstatus", device.get(), "-b")
        }.result.get().assertNormalExitValue()
    }

    finalizedBy(shutdownIosSimulator)
}
