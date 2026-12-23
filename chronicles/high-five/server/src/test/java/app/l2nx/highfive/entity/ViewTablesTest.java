/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ViewTablesTest {
    private static final int CROWD = 200;

    private static final class Seen extends ViewTables.Seen {
        private int slots() {
            return n;
        }
    }

    private static final class Told extends ViewTables.Told {
        private int slots() {
            return n;
        }
    }

    @Test
    void remove_shouldLeaveTheSizeOfTheTableToTrim() {
        final Seen seen = new Seen();
        final Told told = new Told();
        final List<WorldObject> crowd =
                Stream.generate(() -> mock(WorldObject.class)).limit(CROWD).toList();
        for (int i = 0; i < CROWD; i++) {
            seen.add(crowd.get(i));
            told.put(i, i);
        }
        final int most = seen.slots();
        assertThat(most).isGreaterThan(CROWD);

        for (int i = 1; i < CROWD; i++) {
            seen.remove(crowd.get(i));
            told.remove(i);
        }

        assertThat(seen.isTooLarge()).isTrue();
        assertThat(seen.slots()).isEqualTo(most);
        assertThat(told.slots()).isEqualTo(most);
        assertThat(seen).containsExactly(crowd.getFirst());
        assertThat(told.get(0)).isZero();

        seen.trim();
        told.trim();

        assertThat(seen.isTooLarge()).isFalse();
        assertThat(seen.slots()).isLessThan(most);
        assertThat(told.slots()).isLessThan(most);
        assertThat(seen).containsExactly(crowd.getFirst());
        assertThat(told).containsOnlyKeys(0);
    }
}
