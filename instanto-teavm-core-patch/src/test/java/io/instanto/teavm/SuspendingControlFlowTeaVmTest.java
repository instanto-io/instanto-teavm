/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.AsyncEnabled;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/**
 * Control flow around a call that suspends, under Wasm GC. TeaVM 0.17.0 produces modules the
 * browser rejects for each shape here ("br_on_cast must target a branch of arity at least 1",
 * "not enough arguments on the stack for block"); fixes from TeaVM main are backported.
 */
@RunWith(TeaVMTestRunner.class)
@AsyncEnabled
@SkipJVM
public class SuspendingControlFlowTeaVmTest {
  private final Object lock = new Object();
  private boolean closed;
  private Runnable pending;
  private int ran;

  @Test
  public void waitingLoopWithInterruptHandlerRunsWorkAndStops() throws InterruptedException {
    var worker = new Thread(this::loop);
    worker.start();
    synchronized (lock) {
      pending = () -> ran++;
      lock.notifyAll();
    }
    Thread.sleep(20);
    synchronized (lock) {
      closed = true;
      lock.notifyAll();
    }
    worker.join();
    assertEquals(1, ran);
  }

  @Test
  public void conditionalAfterSuspendingOperand() {
    assertEquals(24, nested(true, true));
    assertEquals(25, nested(false, true));
    assertEquals(46, nested(false, false));
    assertEquals(24, shortCircuit(true, true));
    assertEquals(25, shortCircuit(false, true));
    assertEquals(26, shortCircuit(false, false));
  }

  @Test
  public void earlyExitFromSuspendingBranch() {
    assertEquals(1, choose(true, true));
    assertEquals(2, choose(true, false));
    assertEquals(3, choose(false, true));
  }

  private void loop() {
    for (; ; ) {
      Runnable task = null;
      synchronized (lock) {
        while (!closed) {
          if (pending == null) {
            try {
              lock.wait();
            } catch (InterruptedException interrupted) {
              if (closed) {
                Thread.currentThread().interrupt();
                return;
              }
            }
            continue;
          }
          task = pending;
          pending = null;
          break;
        }
        if (closed || task == null) {
          return;
        }
      }
      try {
        task.run();
      } catch (RuntimeException failure) {
        if (closed) {
          return;
        }
      }
    }
  }

  private static int nested(boolean first, boolean second) {
    return suspended(23) + (first ? 1 : (second ? 2 : suspended(23)));
  }

  private static int shortCircuit(boolean first, boolean second) {
    return suspended(23) + (first ? 1 : (second && suspended(23) > 1 ? 2 : 3));
  }

  private static int choose(boolean first, boolean early) {
    int result;
    done:
    {
      if (first) {
        suspended(-1);
        result = 1;
        if (early) {
          break done;
        }
        result = 2;
      } else {
        result = 3;
      }
    }
    return result;
  }

  private static int suspended(int value) {
    try {
      Thread.sleep(1);
    } catch (InterruptedException e) {
      throw new IllegalStateException(e);
    }
    return value;
  }
}
