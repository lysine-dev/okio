package okio

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertNull
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

val UseTest by testSuite {
  test("closesWithUseBlock") {
    val fakeFileSystem = FakeFileSystem(clock = FakeClock()).also { it.emulateUnix() }
    val base = "/cache".toPath().also { fakeFileSystem.createDirectories(it) }

    fun testMethodWithUse() {
      val sink = fakeFileSystem.sink(base / "all-files-includes-file")

      sink.use {
        return@testMethodWithUse
      }
    }

    testMethodWithUse()

    fakeFileSystem.checkNoOpenFiles()
  }

  test("acceptsNullReturn") {
    val result = object : Closeable {
      override fun close() {}
    }.use { null }

    assertNull(result)
  }
}
