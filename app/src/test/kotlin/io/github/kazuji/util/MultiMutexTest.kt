package io.github.kazuji.util

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.kazuji.core.util.MultiMutex

class MultiMutexTest {

	@Test
	fun singleLock() = runTest {
		val mutex = MultiMutex<Int>()
		mutex.lock(1)
		mutex.lock(2)
		mutex.unlock(1)
		assertEquals(1, mutex.size)
		mutex.unlock(2)
		assertTrue(mutex.isEmpty())
	}

	@Test
	fun doubleLock() = runTest {
		val mutex = MultiMutex<Int>()
		val entered = CompletableDeferred<Unit>()
		val release = CompletableDeferred<Unit>()
		mutex.lock(1)
		val second = launch(start = CoroutineStart.UNDISPATCHED) {
			mutex.withLock(1) {
				entered.complete(Unit)
				release.await()
			}
		}
		assertFalse(entered.isCompleted)
		assertEquals(1, mutex.size)
		mutex.unlock(1)
		entered.await()
		val third = launch(start = CoroutineStart.UNDISPATCHED) {
			mutex.withLock(1) { assertTrue(release.isCompleted) }
		}
		assertFalse(third.isCompleted)
		release.complete(Unit)
		second.join()
		third.join()
		assertTrue(mutex.isEmpty())
	}

	@Test
	fun cancellation() = runTest {
		val mutex = MultiMutex<Int>()
		mutex.lock(1)
		val job = launch(start = CoroutineStart.UNDISPATCHED) {
			mutex.withLock(1) { error("A cancelled waiter must not enter the locked section") }
		}
		job.cancelAndJoin()
		assertEquals(1, mutex.size)
		mutex.unlock(1)
		assertTrue(mutex.isEmpty())
	}
}
