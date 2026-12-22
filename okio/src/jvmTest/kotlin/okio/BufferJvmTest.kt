/*
 * Copyright (C) 2014 Square, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package okio

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Arrays
import kotlin.text.Charsets.UTF_8
import okio.TestUtil.SEGMENT_SIZE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Tests buffer's JVM-only features.
 */
class BufferJvmTest {
  @Test
  fun copyToSpanningSegments() {
    val source = Buffer()
    source.writeUtf8("a".repeat(SEGMENT_SIZE * 2))
    source.writeUtf8("b".repeat(SEGMENT_SIZE * 2))
    val out = ByteArrayOutputStream()
    source.copyTo(out, 10, (SEGMENT_SIZE * 3).toLong())
    assertEquals(
      "a".repeat(SEGMENT_SIZE * 2 - 10) + "b".repeat(SEGMENT_SIZE + 10),
      out.toString(),
    )
    assertEquals(
      "a".repeat(SEGMENT_SIZE * 2) + "b".repeat(SEGMENT_SIZE * 2),
      source.readUtf8((SEGMENT_SIZE * 4).toLong()),
    )
  }

  @Test
  fun copyToStream() {
    val buffer = Buffer().writeUtf8("hello, world!")
    val out = ByteArrayOutputStream()
    buffer.copyTo(out)
    val outString = out.toByteArray().toString(UTF_8)
    assertEquals("hello, world!", outString)
    assertEquals("hello, world!", buffer.readUtf8())
  }

  @Test
  fun writeToSpanningSegments() {
    val buffer = Buffer()
    buffer.writeUtf8("a".repeat(SEGMENT_SIZE * 2))
    buffer.writeUtf8("b".repeat(SEGMENT_SIZE * 2))
    val out = ByteArrayOutputStream()
    buffer.skip(10)
    buffer.writeTo(out, (SEGMENT_SIZE * 3).toLong())
    assertEquals(
      "a".repeat(SEGMENT_SIZE * 2 - 10) + "b".repeat(SEGMENT_SIZE + 10),
      out.toString(),
    )
    assertEquals("b".repeat(SEGMENT_SIZE - 10), buffer.readUtf8(buffer.size))
  }

  @Test
  fun writeToStream() {
    val buffer = Buffer().writeUtf8("hello, world!")
    val out = ByteArrayOutputStream()
    buffer.writeTo(out)
    val outString = out.toByteArray().toString(UTF_8)
    assertEquals("hello, world!", outString)
    assertEquals(0, buffer.size)
  }

  @Test
  fun readFromStream() {
    val `in`: InputStream = ByteArrayInputStream("hello, world!".toByteArray(UTF_8))
    val buffer = Buffer()
    buffer.readFrom(`in`)
    val out = buffer.readUtf8()
    assertEquals("hello, world!", out)
  }

  @Test
  fun readFromSpanningSegments() {
    val `in`: InputStream = ByteArrayInputStream("hello, world!".toByteArray(UTF_8))
    val buffer = Buffer().writeUtf8("a".repeat(SEGMENT_SIZE - 10))
    buffer.readFrom(`in`)
    val out = buffer.readUtf8()
    assertEquals("a".repeat(SEGMENT_SIZE - 10) + "hello, world!", out)
  }

  @Test
  fun readFromStreamWithCount() {
    val `in`: InputStream = ByteArrayInputStream("hello, world!".toByteArray(UTF_8))
    val buffer = Buffer()
    buffer.readFrom(`in`, 10)
    val out = buffer.readUtf8()
    assertEquals("hello, wor", out)
  }

  @Test
  fun readFromDoesNotLeaveEmptyTailSegment() {
    val buffer = Buffer()
    buffer.readFrom(ByteArrayInputStream(ByteArray(SEGMENT_SIZE)))
    assertNoEmptySegments(buffer)
  }

  @Test
  fun bufferInputStreamByteByByte() {
    val source = Buffer()
    source.writeUtf8("abc")
    val `in` = source.inputStream()
    assertEquals(3, `in`.available().toLong())
    assertEquals('a'.code.toLong(), `in`.read().toLong())
    assertEquals('b'.code.toLong(), `in`.read().toLong())
    assertEquals('c'.code.toLong(), `in`.read().toLong())
    assertEquals(-1, `in`.read().toLong())
    assertEquals(0, `in`.available().toLong())
  }

  @Test
  fun bufferInputStreamBulkReads() {
    val source = Buffer()
    source.writeUtf8("abc")
    val byteArray = ByteArray(4)
    byteArray.fill(-5)
    val `in` = source.inputStream()
    assertEquals(3, `in`.read(byteArray).toLong())
    assertEquals("[97, 98, 99, -5]", Arrays.toString(byteArray))
    byteArray.fill(-7)
    assertEquals(-1, `in`.read(byteArray).toLong())
    assertEquals("[-7, -7, -7, -7]", Arrays.toString(byteArray))
  }
}
