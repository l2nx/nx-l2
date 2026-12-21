/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence.fixture.loop;

import app.l2nx.engine.core.loop.StartupPass;
import java.util.function.IntSupplier;

public final class LoopJdbcFixtures {
    private LoopJdbcFixtures() {}

    public static final class ReadsOnTheLoop {
        private final RowRepository rows = new RowRepository();

        int count() {
            return rows.count();
        }
    }

    public static final class ReadsInALambda {
        private final RowRepository rows = new RowRepository();

        IntSupplier count() {
            return () -> rows.count();
        }
    }

    public static final class ReadsInTheStartupPass {
        private final RowRepository rows = new RowRepository();

        @StartupPass
        int load() {
            return rows.count();
        }
    }

    public static final class RowRepository {
        int count() {
            return 0;
        }
    }
}
