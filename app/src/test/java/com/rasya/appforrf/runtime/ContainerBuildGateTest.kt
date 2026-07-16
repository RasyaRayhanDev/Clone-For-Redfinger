package com.rasya.appforrf.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class ContainerBuildGateTest {
    @Test
    fun rejectsSecondBuildForTheSameContainer() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val firstResult = AtomicReference<String>()
        val worker = Thread {
            firstResult.set(
                ContainerBuildGate.run("container.one") {
                    entered.countDown()
                    release.await(2, TimeUnit.SECONDS)
                    "finished"
                }
            )
        }
        worker.start()
        assertTrue(entered.await(2, TimeUnit.SECONDS))

        val failure = runCatching {
            ContainerBuildGate.run("container.one") { "duplicate" }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(
            "This clone container is already being prepared.",
            failure?.message
        )
        release.countDown()
        worker.join(2_000)
        assertEquals("finished", firstResult.get())
    }

    @Test
    fun allowsDifferentContainersAtTheSameTime() {
        val result = ContainerBuildGate.run("container.one") {
            ContainerBuildGate.run("container.two") { "ok" }
        }

        assertEquals("ok", result)
    }
}
