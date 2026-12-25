/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ZoneManagerTest {
    private static OlympiadStadiumZone stadium(int id, String name) {
        final OlympiadStadiumZone zone = new OlympiadStadiumZone(id);
        zone.setName(name);
        return zone;
    }

    private static SiegeZone siege(int id, String name) {
        final SiegeZone zone = new SiegeZone(id);
        zone.setName(name);
        return zone;
    }

    @Nested
    class IndexResidences {
        @Test
        void indexResidences_shouldKeyEachZoneByItsResidenceUnderItsOwnType_andSkipOtherZones() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final CastleZone castle = new CastleZone(11_020);
                castle.setParameter("castleId", "3");
                final SiegeZone siege = siege(11_021, "Giran Castle");
                siege.setParameter("castleId", "3");
                final Int2ObjectMap<ZoneType> registry = new Int2ObjectLinkedOpenHashMap<>();
                registry.put(castle.getId(), castle);
                registry.put(siege.getId(), siege);
                registry.put(300_001, stadium(300_001, "Orbis Arena"));
                final Map<Class<? extends ZoneType>, Int2ObjectMap<List<ZoneType>>> index = new HashMap<>();

                ZoneManager.indexResidences(List.of(registry), index);

                return List.of(
                        index.keySet(),
                        index.get(CastleZone.class).get(3).equals(List.of(castle)),
                        index.get(SiegeZone.class).get(3).equals(List.of(siege)));
            });

            assertThat(actual).containsExactly(Set.of(CastleZone.class, SiegeZone.class), true, true);
        }

        @Test
        void indexResidences_shouldKeepEveryPolygonOfAClanHall() {
            final boolean actual;
            // The zone checks its hall against the table.
            try (MockedStatic<ClanHallTable> tables = mockStatic(ClanHallTable.class)) {
                final ClanHallTable table = mock(ClanHallTable.class);
                when(table.getClanHallById(26)).thenReturn(mock(ClanHall.class));
                tables.when(ClanHallTable::getInstance).thenReturn(table);
                actual = WorldLoopExtension.callInPass(() -> {
                    final ClanHallZone first = new ClanHallZone(12_026);
                    first.setParameter("clanHallId", "26");
                    final ClanHallZone second = new ClanHallZone(12_027);
                    second.setParameter("clanHallId", "26");
                    final Int2ObjectMap<ZoneType> registry = new Int2ObjectLinkedOpenHashMap<>();
                    registry.put(first.getId(), first);
                    registry.put(second.getId(), second);
                    final Map<Class<? extends ZoneType>, Int2ObjectMap<List<ZoneType>>> index = new HashMap<>();

                    ZoneManager.indexResidences(List.of(registry), index);

                    return index.get(ClanHallZone.class).get(26).equals(List.of(first, second));
                });
            }

            assertThat(actual).isTrue();
        }
    }
}
