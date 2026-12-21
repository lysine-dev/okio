/*
 * Copyright (C) 2022 Square, Inc.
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
import kotlin.test.assertTrue

val ForwardingSourceTest by testSuite {
  testFixture {
    object {
      val source = Buffer().writeUtf8("Delegate")
    }
  } asContextForEach {
    test("testForwardingSourceOverrides") {
      val forwarder = "Forwarder"
      val newSource = Buffer().writeUtf8(forwarder)
      val forwardingSource = object : ForwardingSource(source) {
        override fun read(sink: Buffer, byteCount: Long): Long {
          return newSource.read(sink, byteCount)
        }
      }

      assertEquals("Forwarder", forwardingSource.buffer().readUtf8())
    }

    test("testForwardingSourceDelegates") {
      val forwardingSource = object : ForwardingSource(source) {
      }

      assertEquals("Delegate", forwardingSource.buffer().readUtf8())
    }

    test("testToString") {
      val forwardingSource = object : ForwardingSource(source) {
      }

      assertTrue(forwardingSource.toString().endsWith("([text=Delegate])"))
    }
  }
}
