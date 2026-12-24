/*
 * Copyright (C) 2025 Square, Inc.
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

import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.Condition

/** Injectable sources of time and sleep for the [AsyncTimeout] watchdog. For tests. */
internal object AsyncTimeoutWatchdog {
  var nanoTime: () -> Long = System::nanoTime

  var awaitNanos: (Condition, Long) -> Unit = { condition, nanos ->
    if (nanos > 0) {
      condition.await(nanos, TimeUnit.NANOSECONDS)
    }
  }

  /** Called on the requesting thread after a timeout is enqueued. For tests. */
  var onEnter: ((AsyncTimeout) -> Unit)? = null

  /** Called on the requesting thread when [Timeout.awaitSignal] is about to wait. For tests. */
  var onAwaitSignal: ((Timeout) -> Unit)? = null
}
