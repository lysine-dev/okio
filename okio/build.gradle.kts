import aQute.bnd.gradle.BundleTaskExtension
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinMultiplatform
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import kotlinx.validation.ApiValidationExtension
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTargetWithTests
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.plugin.mpp.TestExecutable
import org.jetbrains.kotlin.konan.target.Family

plugins {
  kotlin("multiplatform")
  id("de.infix.testBalloon")
  id("org.jetbrains.dokka")
  id("com.vanniktech.maven.publish.base")
  id("build-support")
  id("binary-compatibility-validator")
}

/*
 * Here's the main hierarchy of variants. Any `expect` functions in one level of the tree are
 * `actual` functions in a (potentially indirect) child node.
 *
 * ```
 *   common
 *   |-- js
 *   |-- jvm
 *   |-- native
 *   |   |-- mingw
 *   |   |   '-- mingwX64
 *   |   '-- unix
 *   |       |-- apple
 *   |       |   |-- iosArm64
 *   |       |   |-- iosX64
 *   |       |   |-- macosX64
 *   |       |   |-- tvosArm64
 *   |       |   |-- tvosX64
 *   |       |   |-- watchosArm32
 *   |       |   '-- watchosArm64
 *   |       '-- linux
 *   |           |-- linuxX64
 *   |           '-- linuxArm64
 *   '-- wasm
 *       '-- wasmJs
 *       '-- wasmWasi
 * ```
 *
 * The `nonJvm`, `nonJs`, `nonApple`, etc. source sets exclude the corresponding platforms.
 *
 * The `hashFunctions` source set builds on all platforms. It ships as a main source set on non-JVM
 * platforms and as a test source set on the JVM platform.
 *
 * The `systemFileSystem` source set is used on jvm and native targets, and provides the FileSystem.SYSTEM property.
 */
kotlin {
  configureOrCreateOkioPlatforms()

  @OptIn(ExperimentalKotlinGradlePluginApi::class)
  applyHierarchyTemplate {
    common {
      group("js") { withJs() }
      group("jvm") { withJvm() }
      group("native") {
        group("mingw") { withMingw() }
        group("unix") {
          group("linux") { withLinux() }
          group("apple") {
            withApple()
            group("appleNonMacosX64") {
              withApple()
              excludeCompilations { it.target.name == "macosX64" }
            }
          }
        }
      }
      group("wasm") {
        withWasmJs()
        withWasmWasi()
      }
      group("nonJs") {
        group("jvm")
        group("native")
        group("wasm")
      }
      group("nonJvm") {
        group("js")
        group("native")
        group("wasm")
      }
      group("nonWasm") {
        group("js")
        group("jvm")
        group("native")
      }
      // TODO Rename or refactor this group because it also excludes the JVM.
      group("nonApple") {
        group("js")
        group("linux")
        group("mingw")
        group("wasm")
      }
      group("systemFileSystem") {
        group("jvm")
        group("native")
      }
      group("zlib") {
        group("jvm")
        group("native")
      }
      group("hashFunctions") {
        group("nonJvm")
        //TODO Required because nonApple is not nested under nonJvm.
        group("nonApple")
      }
    }
  }

  sourceSets {
    all {
      languageSettings.apply {
        // Required for CPointer etc. since Kotlin 1.9.
        optIn("kotlinx.cinterop.ExperimentalForeignApi")
        // Required for Contract API. since Kotlin 1.3.
        optIn("kotlin.contracts.ExperimentalContracts")
      }
    }
    matching { it.name.endsWith("Test") }.all {
      languageSettings {
        optIn("kotlin.time.ExperimentalTime")
      }
    }

    commonTest {
      dependencies {
        implementation(libs.kotlin.test)
        implementation(projects.okioTestingSupport)
      }
    }

    if (kmpJsEnabled || kmpNativeEnabled || kmpWasmEnabled) {
      named("hashFunctionsMain") {
        kotlin.srcDir("src/hashFunctions/kotlin")
      }
    }

    named("nonWasmTest") {
      dependencies {
        implementation(libs.kotlin.time)
        implementation(projects.okioFakefilesystem)
      }
    }

    named("zlibTest") {
      dependencies {
        implementation(libs.test.assertk)
      }
    }

    jvmTest {
      kotlin.srcDir("src/hashFunctions/kotlin")
      dependencies {
        implementation(libs.test.junit5)
        implementation(libs.test.jimfs)
      }
    }
  }

  targets.withType<KotlinNativeTarget> {
    if (konanTarget.family == Family.LINUX) {
      compilations["main"].cinterops.create("linux") {
        packageName("okio.internal.linux")
        headers(
          File(project.projectDir, "src/linuxMain/headers/include/uapi/linux/stat.h"),
          File(project.projectDir, "src/linuxMain/headers/okio_statx.h"),
        )
      }
    }
  }
  targets.withType<KotlinNativeTargetWithTests<*>> {
    binaries {
      // Configure a separate test where code runs in background
      test("background", setOf(NativeBuildType.DEBUG)) {
        freeCompilerArgs += "-trw"
      }
    }
    testRuns {
      val background by creating {
        setExecutionSourceFrom(binaries.getByName("backgroundDebugTest") as TestExecutable)
      }
    }
  }
}

tasks {
  val jvmJar by getting(Jar::class) {
    // BundleTaskExtension() crashes unless there's a 'main' source set.
    sourceSets.create(SourceSet.MAIN_SOURCE_SET_NAME)
    val bndExtension = BundleTaskExtension(this)
    bndExtension.setBnd(
      """
      Export-Package: okio
      Automatic-Module-Name: okio
      Bundle-SymbolicName: com.squareup.okio
      """,
    )
    // Call the extension when the task has finished to modify the jar to contain OSGi metadata.
    doLast {
      bndExtension.buildAction()
        .execute(this)
    }
  }
}

configure<MavenPublishBaseExtension> {
  configure(
    KotlinMultiplatform(javadocJar = JavadocJar.Empty()),
  )
}

plugins.withId("binary-compatibility-validator") {
  configure<ApiValidationExtension> {
    ignoredProjects += "jmh"
  }
}
