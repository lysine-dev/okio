/*
 * Copyright (C) 2019 Square, Inc.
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

val CommonOkioKotlinTest by testSuite {
  test("sourceBuffer") {
    val source = Buffer().writeUtf8("a")
    val buffered = (source as Source).buffer()
    assertEquals("a", buffered.readUtf8())
    assertEquals(0L, source.size)
  }

  test("sinkBuffer") {
    val sink = Buffer()
    val buffered = (sink as Sink).buffer()
    buffered.writeUtf8("a")
    assertEquals(0L, sink.size)
    buffered.flush()
    assertEquals(1L, sink.size)
  }

  test("blackhole") {
    blackholeSink().write(Buffer().writeUtf8("a"), 1L)
  }
}
