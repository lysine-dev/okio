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

import assertk.assertThat
import assertk.assertions.isBetween
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.Condition
import kotlin.concurrent.thread
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds

/**
 * Runs [AsyncTimeout]'s watchdog with a controllable clock, similar to OkHttp's `TaskFaker`.
 *
 * Use [assertTimesOutAfter] to assert timeout duration without wall-clock flakiness.
 */
class AsyncTimeoutFaker : AutoCloseable {
  private val previousNanoTime = AsyncTimeoutWatchdog.nanoTime
  private val previousAwaitNanos = AsyncTimeoutWatchdog.awaitNanos
  private val previousOnEnter = AsyncTimeoutWatchdog.onEnter

  var nanoTime: Long = 0L
    private set

  init {
    AsyncTimeoutWatchdog.nanoTime = { nanoTime }
    AsyncTimeoutWatchdog.awaitNanos = { condition, nanos -> awaitWithFakeTime(condition, nanos) }
  }

  /** Advances the fake clock and signals the watchdog thread. */
  fun advanceUntil(newNanoTime: Long) {
    AsyncTimeout().advanceWatchdogNanoTimeForTests(
      newNanoTime = newNanoTime,
      getNanoTime = { nanoTime },
      setNanoTime = { nanoTime = it },
    )
  }

  private fun awaitWithFakeTime(condition: Condition, nanos: Long) {
    val deadline = nanoTime + nanos
    while (nanoTime < deadline) {
      condition.await()
    }
  }

  /**
   * Asserts [block] fails with [InterruptedIOException] after about [expected], measuring elapsed
   * time on the fake clock.
   */
  fun assertTimesOutAfter(
    expected: Duration,
    slack: Duration = 250.milliseconds,
    block: () -> Unit,
  ) {
    val entered = CountDownLatch(1)
    val previousOnEnter = AsyncTimeoutWatchdog.onEnter
    AsyncTimeoutWatchdog.onEnter = { entered.countDown() }
    try {
      val failure = AtomicReference<Throwable?>(null)
      val worker =
        thread {
          try {
            assertFailsWith<InterruptedIOException> { block() }
          } catch (e: Throwable) {
            failure.set(e)
          }
        }

      check(entered.await(5, TimeUnit.SECONDS)) { "timeout not entered" }
      val start = nanoTime
      advanceUntil(start + expected + slack)
      worker.join(5000)
      failure.get()?.let { throw it }
      check(!worker.isAlive) { "operation hung" }

      val elapsed = (nanoTime - start).nanoseconds
      assertThat(elapsed).isBetween(expected - slack, expected + slack)
    } finally {
      AsyncTimeoutWatchdog.onEnter = previousOnEnter
    }
  }

  override fun close() {
    AsyncTimeoutWatchdog.nanoTime = previousNanoTime
    AsyncTimeoutWatchdog.awaitNanos = previousAwaitNanos
    AsyncTimeoutWatchdog.onEnter = previousOnEnter
  }
}