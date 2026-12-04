package com.lvs.controlyourstar;

import com.lvs.controlyourstar.bridge.RemoteCastContext;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RemoteCastContextTest {

    @Test
    void setsAndClearsContextNormally() {
        assertFalse(RemoteCastContext.isActive());
        assertNull(RemoteCastContext.current());

        var target = new RemoteCastContext.TargetOverride(123.5, 64.0, -456.5, true);
        String result = RemoteCastContext.withRemoteTarget(target, () -> {
            assertTrue(RemoteCastContext.isActive());
            assertEquals(target, RemoteCastContext.current());
            return "ok";
        });

        assertEquals("ok", result);
        assertFalse(RemoteCastContext.isActive());
        assertNull(RemoteCastContext.current());
    }

    @Test
    void clearsContextEvenOnExceptionAndSupportsNesting() {
        var outer = new RemoteCastContext.TargetOverride(10.0, 70.0, 20.0, false);
        var inner = new RemoteCastContext.TargetOverride(99.0, 80.0, -99.0, true);

        assertThrows(IllegalStateException.class, () ->
                RemoteCastContext.withRemoteTarget(outer, () -> {
                    assertEquals(outer, RemoteCastContext.current());
                    assertThrows(RuntimeException.class, () ->
                            RemoteCastContext.withRemoteTarget(inner, () -> {
                                assertEquals(inner, RemoteCastContext.current());
                                throw new RuntimeException("boom");
                            })
                    );
                    assertEquals(outer, RemoteCastContext.current());
                    throw new IllegalStateException("outer boom");
                })
        );

        assertFalse(RemoteCastContext.isActive());
        assertNull(RemoteCastContext.current());
    }

    @Test
    void isolatesContextPerThread() throws InterruptedException {
        var target = new RemoteCastContext.TargetOverride(500.0, 64.0, 500.0, true);
        CountDownLatch insideOuter = new CountDownLatch(1);
        CountDownLatch workerChecked = new CountDownLatch(1);
        AtomicReference<RemoteCastContext.TargetOverride> seenByWorker = new AtomicReference<>();

        Thread worker = new Thread(() -> {
            try {
                insideOuter.await();
                seenByWorker.set(RemoteCastContext.current());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                workerChecked.countDown();
            }
        });
        worker.start();

        RemoteCastContext.withRemoteTarget(target, () -> {
            insideOuter.countDown();
            try {
                workerChecked.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            assertEquals(target, RemoteCastContext.current());
        });

        worker.join();
        assertNull(seenByWorker.get());
        assertNull(RemoteCastContext.current());
    }
}
