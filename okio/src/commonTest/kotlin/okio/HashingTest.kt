/*
 * Copyright 2014 Square Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package okio

import assertk.assertThat
import assertk.assertions.isEqualTo
import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8
import okio.Hashes.HMAC_KEY
import okio.Hashes.HMAC_SHA1_abc
import okio.Hashes.HMAC_SHA256_abc
import okio.Hashes.HMAC_SHA256_empty
import okio.Hashes.HMAC_SHA512_abc
import okio.Hashes.HMAC_SHA512_empty
import okio.Hashes.MD5_abc
import okio.Hashes.SHA1_abc
import okio.Hashes.SHA256_abc
import okio.Hashes.SHA256_def
import okio.Hashes.SHA256_empty
import okio.Hashes.SHA256_r32k
import okio.Hashes.SHA512_abc
import okio.Hashes.SHA512_empty
import okio.Hashes.r32k

val HashingTestSuite by testSuite {
  test("byteStringMd5") {
    assertEquals(MD5_abc, "abc".encodeUtf8().md5())
  }

  test("byteStringSha1") {
    assertEquals(SHA1_abc, "abc".encodeUtf8().sha1())
  }

  test("byteStringSha256") {
    assertEquals(SHA256_abc, "abc".encodeUtf8().sha256())
  }

  test("byteStringSha512") {
    assertEquals(SHA512_abc, "abc".encodeUtf8().sha512())
  }

  test("byteStringHmacSha1") {
    assertEquals(HMAC_SHA1_abc, "abc".encodeUtf8().hmacSha1(HMAC_KEY))
  }

  test("byteStringHmacSha256") {
    assertEquals(HMAC_SHA256_abc, "abc".encodeUtf8().hmacSha256(HMAC_KEY))
  }

  test("byteStringHmacSha512") {
    assertEquals(HMAC_SHA512_abc, "abc".encodeUtf8().hmacSha512(HMAC_KEY))
  }

  test("bufferMd5") {
    assertEquals(MD5_abc, Buffer().writeUtf8("abc").md5())
  }

  test("bufferSha1") {
    assertEquals(SHA1_abc, Buffer().writeUtf8("abc").sha1())
  }

  test("bufferSha256") {
    assertEquals(SHA256_abc, Buffer().writeUtf8("abc").sha256())
  }

  test("bufferSha512") {
    assertEquals(SHA512_abc, Buffer().writeUtf8("abc").sha512())
  }

  test("hashEmptySha256Buffer") {
    assertEquals(SHA256_empty, Buffer().sha256())
  }

  test("hashEmptySha512Buffer") {
    assertEquals(SHA512_empty, Buffer().sha512())
  }

  test("bufferHmacSha1") {
    assertEquals(HMAC_SHA1_abc, Buffer().writeUtf8("abc").hmacSha1(HMAC_KEY))
  }

  test("bufferHmacSha256") {
    assertEquals(HMAC_SHA256_abc, Buffer().writeUtf8("abc").hmacSha256(HMAC_KEY))
  }

  test("bufferHmacSha512") {
    assertEquals(HMAC_SHA512_abc, Buffer().writeUtf8("abc").hmacSha512(HMAC_KEY))
  }

  test("hmacSha256EmptyBuffer") {
    assertEquals(HMAC_SHA256_empty, Buffer().hmacSha256(HMAC_KEY))
  }

  test("hmacSha512EmptyBuffer") {
    assertEquals(HMAC_SHA512_empty, Buffer().hmacSha512(HMAC_KEY))
  }

  test("bufferHashIsNotDestructive") {
    val buffer = Buffer()

    buffer.writeUtf8("abc")
    assertEquals(SHA256_abc, buffer.sha256())
    assertEquals("abc", buffer.readUtf8())

    buffer.writeUtf8("def")
    assertEquals(SHA256_def, buffer.sha256())
    assertEquals("def", buffer.readUtf8())

    buffer.write(r32k)
    assertEquals(SHA256_r32k, buffer.sha256())
    assertEquals(r32k, buffer.readByteString())
  }

  // We had a bug report where our HMAC implementation grabbed the wrong key if the key was a
  // [SegmentedByteString].
  for (byteStringFactory in ByteStringFactory.entries) {
    val lengthToHmacValues = listOf(
      1 to "bbdff571f85b4e5f7ce108f19f01f3ea42b5317e07d50ac285a24dd9ba2cfe9b".decodeHex(),
      64 to "d8571baa7dcc97aa93a6378f04b48f8688cc4d0c074000f31f3a45569aaac652".decodeHex(),
      65 to "fc235b74fa1de57abb495ca0dcec074a0982540c103fb0350d7e9662ccdef62e".decodeHex(),
      10_000 to "b915f34e5fe7dca941409aec20032fce9eead2035bdf633ad748ccccf84990d6".decodeHex(),
    )
    for ((length, expectedHmac) in lengthToHmacValues) {
      test("hmacKeyIsSegmentedByteString $byteStringFactory $length)") {
        val key = byteStringFactory.decodeHex(randomBytes(length).hex())
        val input = randomBytes(1024 * 1024)

        assertThat(input.hmacSha256(key)).isEqualTo(expectedHmac)
        assertThat(Buffer().write(input).hmacSha256(key)).isEqualTo(expectedHmac)

        val hashingSource = HashingSource.hmacSha256(Buffer().write(input), key)
        hashingSource.buffer().readByteString()
        assertThat(hashingSource.hash).isEqualTo(expectedHmac)

        val hashingSink = HashingSink.hmacSha256(Buffer(), key)
        hashingSink.write(Buffer().write(input), input.size.toLong())
        assertThat(hashingSink.hash).isEqualTo(expectedHmac)
      }
    }
  }
}
