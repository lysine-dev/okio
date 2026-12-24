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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.Condition
import kotlin.concurrent.Volatile
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds

/**
 * Runs Okio timeouts with a controllable clock, similar to OkHttp's `TaskFaker`.
 *
 * Use [assertTimesOutAfter] to assert timeout duration without wall-clock flakiness.
 */
class AsyncTimeoutFaker : AutoCloseable {
  private val previousNanoTime = AsyncTimeoutWatchdog.nanoTime
  private val previousAwaitNanos = AsyncTimeoutWatchdog.awaitNanos
  private val previousOnEnter = AsyncTimeoutWatchdog.onEnter
  private val previousOnAwaitSignal = AsyncTimeoutWatchdog.onAwaitSignal

  @Volatile private var nanoTime: Long = 0L

  init {
    AsyncTimeoutWatchdog.nanoTime = { nanoTime }
    AsyncTimeoutWatchdog.awaitNanos = { condition, nanos -> awaitWithFakeTime(condition, nanos) }
  }

  /** Advances the fake clock and signals any threads waiting on timeouts. */
  fun advanceUntil(newNanoTime: Long) {
    AsyncTimeout().advanceWatchdogNanoTimeForTests(
      newNanoTime = newNanoTime,
      getNanoTime = { nanoTime },
      setNanoTime = { value -> nanoTime = value },
    )
  }

  private fun awaitWithFakeTime(condition: Condition, nanos: Long) {
    val deadline = nanoTime + nanos
    while (nanoTime < deadline) {
      val remaining = deadline - nanoTime
      val parkNanos = minOf(remaining, 1_000_000L)
      if (parkNanos > 0) {
        condition.awaitNanos(parkNanos)
      }
    }
  }

  /**
   * Asserts [block] throws after about [expected], measuring elapsed
   * time on the fake clock.
   */
  fun assertTimesOutAfter(
    expected: Duration,
    slack: Duration = 250.milliseconds,
    block: () -> Unit,
  ) {
    val entered = CountDownLatch(1)
    val workerRef = AtomicReference<Thread>()
    val previousOnEnter = AsyncTimeoutWatchdog.onEnter
    val previousOnAwaitSignal = AsyncTimeoutWatchdog.onAwaitSignal
    fun markEnteredIfWorker() {
      val worker = workerRef.get() ?: return
      if (Thread.currentThread() === worker && entered.count > 0) entered.countDown()
    }
    AsyncTimeoutWatchdog.onEnter = { markEnteredIfWorker() }
    AsyncTimeoutWatchdog.onAwaitSignal = { markEnteredIfWorker() }
    try {
      val failure = AtomicReference<Throwable?>(null)
      val worker =
        thread {
          workerRef.set(Thread.currentThread())
          try {
            block()
          } catch (e: Throwable) {
            failure.set(e)
          }
        }

      check(entered.await(5, TimeUnit.SECONDS)) { "timeout not entered" }
      val start = nanoTime
      val endNanoTime = start + (expected + slack).inWholeNanoseconds
      var next = start
      while (worker.isAlive && next < endNanoTime) {
        next = minOf(next + 50_000_000L, endNanoTime)
        advanceUntil(next)
        Thread.sleep(5)
      }
      val hangDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
      while (worker.isAlive && System.nanoTime() < hangDeadline) {
        Thread.sleep(10)
      }
      failure.get()?.let { throw it }
      check(!worker.isAlive) { "operation hung" }

      val elapsed = (nanoTime - start).nanoseconds
      assertThat(elapsed).isBetween(expected - slack, expected + slack)
    } finally {
      AsyncTimeoutWatchdog.onEnter = previousOnEnter
      AsyncTimeoutWatchdog.onAwaitSignal = previousOnAwaitSignal
    }
  }

  override fun close() {
    AsyncTimeoutWatchdog.nanoTime = previousNanoTime
    AsyncTimeoutWatchdog.awaitNanos = previousAwaitNanos
    AsyncTimeoutWatchdog.onEnter = previousOnEnter
    AsyncTimeoutWatchdog.onAwaitSignal = previousOnAwaitSignal
  }

  companion object {
    private val installLock = Any()

    fun assertTimesOutAfter(
      expected: Duration,
      slack: Duration = 250.milliseconds,
      block: () -> Unit,
    ) = synchronized(installLock) {
      AsyncTimeoutFaker().use { it.assertTimesOutAfter(expected, slack, block) }
    }
  }
}
