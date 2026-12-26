/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture.fixture;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Disabled;

public final class TestCodeFixtures {
    private TestCodeFixtures() {}

    @Disabled
    public static final class DisabledClass {
        void test() {}
    }

    public static final class DisabledMethod {
        @Disabled
        void test() {}
    }

    public static final class ThreadSleep {
        void pause() throws InterruptedException {
            Thread.sleep(1);
        }
    }

    public static final class ThreadSleepInALambda {
        final AutoCloseable pause = () -> Thread.sleep(1);
    }

    public static final class TimeUnitSleep {
        void pause() throws InterruptedException {
            TimeUnit.MILLISECONDS.sleep(1);
        }
    }

    public static final class SleepByReference {
        interface Pause {
            void of(long millis) throws InterruptedException;
        }

        final Pause pause = Thread::sleep;
    }

    public static final class WaitsForACondition {
        void await(Thread other) throws InterruptedException {
            other.join(1);
        }
    }
}
