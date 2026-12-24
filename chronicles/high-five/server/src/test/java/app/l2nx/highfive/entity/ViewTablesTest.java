/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ViewTablesTest {
    private static final int CROWD = 200;

    private static final int FIRST_ID = 0x10000000;

    private static final class Seen extends ViewTables.Seen {
        private Seen(int viewerId) {
            super(viewerId);
        }

        private int slots() {
            return n;
        }
    }

    private static final class Told extends ViewTables.Told {
        private Told(int viewerId) {
            super(viewerId);
        }

        private int slots() {
            return n;
        }
    }

    @Test
    void remove_shouldLeaveTheSizeOfTheTableToTrim() {
        final Seen seen = new Seen(FIRST_ID);
        final Told told = new Told(FIRST_ID);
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

    @Test
    void add_shouldMakeFewTablesGrow_whenOneMoreComesToACrowd() {
        final int players = 800;
        // Smaller tables grow in microseconds, and have too few places to do it apart.
        final int large = 256;
        final List<WorldObject> crowd =
                Stream.generate(() -> mock(WorldObject.class)).limit(players).toList();
        final List<Seen> seen = IntStream.range(0, players)
                .mapToObj(i -> new Seen(FIRST_ID + i))
                .toList();
        final List<Told> told = IntStream.range(0, players)
                .mapToObj(i -> new Told(FIRST_ID + i))
                .toList();

        int most = 0;
        for (int i = 0; i < players; i++) {
            int grown = 0;
            for (int viewer = 0; viewer < players; viewer++) {
                final int slots = seen.get(viewer).slots() + told.get(viewer).slots();
                seen.get(viewer).add(crowd.get(i));
                told.get(viewer).put(i, i);
                if (seen.get(viewer).slots() + told.get(viewer).slots() > slots) {
                    grown++;
                }
            }
            if (i >= large) {
                most = Math.max(most, grown);
            }
        }

        assertThat(most).isBetween(1, players / 20);
    }
}
