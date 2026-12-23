/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoredRowsTest {
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID STRANGER = new UUID(0, 3);

    private final List<Set<UUID>> reads = new ArrayList<>();
    private final List<Thing> rows = List.of(
            new Thing("sword", FIRST),
            new Thing("shield", SECOND),
            new Thing("ring", STRANGER),
            new Thing("bow", null));

    private record Thing(String name, UUID owner) {}

    private final class Things implements StoredTable<String, Thing> {
        @Override
        public Collection<Thing> read(Set<UUID> holders, Set<String> held) {
            reads.add(Set.copyOf(holders));
            return rows.stream()
                    .filter(row -> holders.contains(row.owner()) || held.contains(row.name()))
                    .toList();
        }

        @Override
        public UUID holderOf(Thing row) {
            return row.owner();
        }

        @Override
        public String keyOf(Thing row) {
            return row.name();
        }
    }

    @Test
    void read_shouldAskOnceForAllMembers_andGiveEachItsOwnRowsAndThoseItHolds() {
        final AggregatePart<String, Thing> first = part(FIRST, "ring");
        final AggregatePart<String, Thing> second = part(SECOND, "sword", "bow");
        final AggregatePart.Frozen<String, Thing> ofFirst = first.freeze();
        final AggregatePart.Frozen<String, Thing> ofSecond = second.freeze();

        final StoredRows stored =
                StoredRows.read(List.of(member(FIRST, first, ofFirst), member(SECOND, second, ofSecond)));

        assertThat(reads).containsExactly(Set.of(FIRST, SECOND));
        assertThat(stored.of(first, ofFirst)).containsOnlyKeys("sword", "ring");
        assertThat(stored.of(second, ofSecond)).containsOnlyKeys("shield", "sword", "bow");
    }

    private AggregatePart<String, Thing> part(UUID holder, String... held) {
        final Map<String, Thing> bag = new HashMap<>();
        for (String name : held) {
            bag.put(name, new Thing(name, holder));
        }
        @SuppressWarnings("unchecked")
        final MovableRows<String, Thing> movable = mock(MovableRows.class);
        when(movable.destroyed()).thenReturn(new HashSet<>());
        return new AggregatePart<>(
                "things",
                Map.of(),
                () -> Snapshot.of(bag),
                null,
                new HolderReader<>(holder, new Things()),
                movable,
                () -> null);
    }

    private static AggregateWriter.Member member(UUID id, AggregatePart<?, ?> part, AggregatePart.Frozen<?, ?> frozen) {
        return AggregateWriter.Member.builder()
                .id(id)
                .type("holder")
                .parts(List.of(part))
                .frozen(List.of(frozen))
                .build();
    }
}
