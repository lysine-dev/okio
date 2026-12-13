/*
 * Copyright (C) 2016 Square, Inc.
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

import de.infix.testBalloon.framework.core.testSuite
import kotlin.test.assertEquals
import okio.HashingSink.Companion.hmacSha1
import okio.HashingSink.Companion.hmacSha256
import okio.HashingSink.Companion.hmacSha512
import okio.HashingSink.Companion.sha1
import okio.HashingSink.Companion.sha256
import okio.HashingSink.Companion.sha512

val HashingSinkTest by testSuite {
  with(HashingTestConstants) {
    testFixture {
      object {
        val source = Buffer()
        val sink = Buffer()
      }
    } asContextForEach {
      test("md5") {
        val hashingSink: HashingSink = HashingSink.md5(sink)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(MD5_abc, hashingSink.hash)
      }

      test("sha1") {
        val hashingSink = sha1(sink)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(SHA1_abc, hashingSink.hash)
      }

      test("sha256") {
        val hashingSink = sha256(sink)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(SHA256_abc, hashingSink.hash)
      }

      test("sha512") {
        val hashingSink = sha512(sink)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(SHA512_abc, hashingSink.hash)
      }

      test("hmacSha1") {
        val hashingSink = hmacSha1(sink, HMAC_KEY)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(HMAC_SHA1_abc, hashingSink.hash)
      }

      test("hmacSha256") {
        val hashingSink = hmacSha256(sink, HMAC_KEY)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(HMAC_SHA256_abc, hashingSink.hash)
      }

      test("hmacSha512") {
        val hashingSink = hmacSha512(sink, HMAC_KEY)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        assertEquals(HMAC_SHA512_abc, hashingSink.hash)
      }

      test("multipleWrites") {
        val hashingSink = sha256(sink)
        source.writeUtf8("a")
        hashingSink.write(source, 1L)
        source.writeUtf8("b")
        hashingSink.write(source, 1L)
        source.writeUtf8("c")
        hashingSink.write(source, 1L)
        assertEquals(SHA256_abc, hashingSink.hash)
      }

      test("multipleHashesSha256") {
        val hashingSink = sha256(sink)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        val hash_abc = hashingSink.hash
        assertEquals(SHA256_abc, hash_abc)
        source.writeUtf8("def")
        hashingSink.write(source, 3L)
        assertEquals(SHA256_def, hashingSink.hash)
        assertEquals(SHA256_abc, hash_abc)
      }

      test("multipleHashesHmacSha256") {
        val hashingSink = hmacSha256(sink, HashingTest.HMAC_KEY)
        source.writeUtf8("abc")
        hashingSink.write(source, 3L)
        val hash_abc = hashingSink.hash
        assertEquals(HashingTest.HMAC_SHA256_abc, hash_abc)
        source.writeUtf8("def")
        hashingSink.write(source, 3L)
        assertEquals(HashingTest.HMAC_SHA256_def, hashingSink.hash)
        assertEquals(HashingTest.HMAC_SHA256_abc, hash_abc)
      }

      test("multipleSegments") {
        val hashingSink = sha256(sink)
        source.write(r32k)
        hashingSink.write(source, r32k.size.toLong())
        assertEquals(SHA256_r32k, hashingSink.hash)
      }

      test("readFromPrefixOfBuffer") {
        source.writeUtf8("z")
        source.write(r32k)
        source.skip(1)
        source.writeUtf8("z".repeat(Segment.SIZE * 2 - 1))
        val hashingSink = sha256(sink)
        hashingSink.write(source, r32k.size.toLong())
        assertEquals(SHA256_r32k, hashingSink.hash)
      }
    }
  }
}
