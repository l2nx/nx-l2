/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.zone.AbstractZoneSettings;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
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

    private static Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced(ZoneType... zones) {
        final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = new HashMap<>();
        for (ZoneType zone : zones) {
            ZoneManager.rememberReplaced(zone, replaced);
        }

        return replaced;
    }

    @Nested
    class RestoreSettings {
        @Test
        void restoreSettings_shouldGiveEachZoneItsOwnSettings_whenNamesRepeat() {
            final List<AbstractZoneSettings> actual = WorldLoopExtension.callInPass(() -> {
                final OlympiadStadiumZone firstBefore = stadium(300_001, "Orbis Arena");
                final OlympiadStadiumZone secondBefore = stadium(300_002, "Orbis Arena");
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced =
                        replaced(firstBefore, secondBefore);
                final OlympiadStadiumZone first = stadium(300_001, "Orbis Arena");
                final OlympiadStadiumZone second = stadium(300_002, "Orbis Arena");

                ZoneManager.restoreSettings(first, replaced);
                ZoneManager.restoreSettings(second, replaced);

                return List.of(
                        firstBefore.getSettings(),
                        secondBefore.getSettings(),
                        first.getSettings(),
                        second.getSettings());
            });

            assertThat(actual.get(2)).isSameAs(actual.get(0));
            assertThat(actual.get(3)).isSameAs(actual.get(1)).isNotSameAs(actual.get(0));
        }

        @Test
        void restoreSettings_shouldGiveEachTypeItsOwnSettings_whenTwoTypesShareAnId() {
            final List<AbstractZoneSettings> actual = WorldLoopExtension.callInPass(() -> {
                final OlympiadStadiumZone stadiumBefore = stadium(300_001, "Arena");
                final SiegeZone siegeBefore = siege(300_001, "Arena");
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced =
                        replaced(stadiumBefore, siegeBefore);
                final OlympiadStadiumZone stadium = stadium(300_001, "Arena");
                final SiegeZone siege = siege(300_001, "Arena");

                ZoneManager.restoreSettings(stadium, replaced);
                ZoneManager.restoreSettings(siege, replaced);

                return List.of(
                        stadiumBefore.getSettings(),
                        siegeBefore.getSettings(),
                        stadium.getSettings(),
                        siege.getSettings());
            });

            assertThat(actual.get(2)).isSameAs(actual.get(0));
            assertThat(actual.get(3)).isSameAs(actual.get(1));
        }

        @Test
        void restoreSettings_shouldKeepFreshSettings_whenTheIdNowHoldsAnotherZone() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced =
                        replaced(stadium(300_001, "Orbis Arena"), stadium(300_002, "Orbis Arena"));
                final OlympiadStadiumZone renamed = stadium(300_001, "Grassy Arena");
                final SiegeZone otherType = siege(300_002, "Orbis Arena");
                final AbstractZoneSettings renamedFresh = renamed.getSettings();
                final AbstractZoneSettings otherTypeFresh = otherType.getSettings();

                ZoneManager.restoreSettings(renamed, replaced);
                ZoneManager.restoreSettings(otherType, replaced);

                return List.of(renamed.getSettings() == renamedFresh, otherType.getSettings() == otherTypeFresh);
            });

            assertThat(actual).containsExactly(true, true);
        }

        @Test
        void restoreSettings_shouldKeepTheFreshSiegeObjectId_whenTheDatapackChangedTheId() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final SiegeZone before = siege(300_001, "Giran Castle");
                before.setParameter("castleId", "3");
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final SiegeZone reloaded = siege(300_001, "Giran Castle");
                reloaded.setParameter("castleId", "5");

                ZoneManager.restoreSettings(reloaded, replaced);

                return reloaded.getSiegeObjectId();
            });

            assertThat(actual).isEqualTo(5);
        }

        @Test
        void restoreSettings_shouldKeepFreshSettings_whenTheDatapackGaveTheZoneToAnotherResidence() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final SiegeZone before = siege(300_001, "Giran Castle");
                before.setParameter("castleId", "3");
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final SiegeZone reloaded = siege(300_001, "Giran Castle");
                reloaded.setParameter("castleId", "5");

                ZoneManager.restoreSettings(reloaded, replaced);

                return reloaded.getSettings() == before.getSettings();
            });

            assertThat(actual).isFalse();
        }

        @Test
        void restoreSettings_shouldCarryTheSettingsOver_whenTheResidenceStays() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final SiegeZone before = siege(300_001, "Giran Castle");
                before.setParameter("castleId", "3");
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final SiegeZone reloaded = siege(300_001, "Giran Castle");
                reloaded.setParameter("castleId", "3");

                ZoneManager.restoreSettings(reloaded, replaced);

                return reloaded.getSettings() == before.getSettings();
            });

            assertThat(actual).isTrue();
        }

        @Test
        void restoreSettings_shouldKeepFreshSettings_whenNoZoneWasReplaced() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final OlympiadStadiumZone zone = stadium(300_001, "Orbis Arena");
                final AbstractZoneSettings fresh = zone.getSettings();

                ZoneManager.restoreSettings(zone, Map.of());

                return zone.getSettings() == fresh;
            });

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class TakeOverRuntimeState {
        @Test
        void takeOverRuntimeState_shouldMoveListenersToTheReloadedZone_whenItKeepsTypeAndId() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final OlympiadStadiumZone before = stadium(300_001, "Orbis Arena");
                before.addListener(new ConsumerEventListener(
                        before, EventType.ON_CREATURE_ZONE_ENTER, _ -> {}, ZoneManagerTest.class));
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final OlympiadStadiumZone reloaded = stadium(300_001, "Orbis Arena renamed");

                ZoneManager.takeOverRuntimeState(reloaded, replaced);

                return List.of(
                        reloaded.hasListener(EventType.ON_CREATURE_ZONE_ENTER),
                        before.hasListener(EventType.ON_CREATURE_ZONE_ENTER));
            });

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void takeOverRuntimeState_shouldKeepTheInstanceIdTheHolderSet() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                final OlympiadStadiumZone before = stadium(300_001, "Orbis Arena");
                before.setInstanceId(7);
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final OlympiadStadiumZone reloaded = stadium(300_001, "Orbis Arena");

                ZoneManager.takeOverRuntimeState(reloaded, replaced);

                return reloaded.getInstanceId();
            });

            assertThat(actual).isEqualTo(7);
        }
    }

    @Nested
    class DynamicZoneIds {
        @Test
        void next_shouldGiveEveryZoneItsIdAgain_whenAZoneIsAddedBeforeIt() {
            final ZoneManager.DynamicZoneIds ids = new ZoneManager.DynamicZoneIds();
            ids.startLoad();
            final List<Integer> expected = List.of(
                    ids.next("OlympiadStadiumZone", "Orbis Arena"),
                    ids.next("OlympiadStadiumZone", "Orbis Arena"),
                    ids.next("PeaceZone", "colosseum_peace1"));

            ids.startLoad();
            final int added = ids.next("ConditionZone", "no_bookmark_new");
            final List<Integer> actual = List.of(
                    ids.next("OlympiadStadiumZone", "Orbis Arena"),
                    ids.next("OlympiadStadiumZone", "Orbis Arena"),
                    ids.next("PeaceZone", "colosseum_peace1"));

            assertThat(actual).containsExactlyElementsOf(expected).doesNotHaveDuplicates();
            assertThat(added).isNotIn(expected);
        }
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
                tables.when(ClanHallTable::getInstance).thenReturn(mock(ClanHallTable.class));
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

    @Nested
    class SettleCharactersInside {
        private static final ZoneCuboid AROUND = new ZoneCuboid(0, 100, 0, 100, -100, 100);
        private static final ZoneCuboid ELSEWHERE = new ZoneCuboid(500, 600, 500, 600, -100, 100);

        private static ScriptZone zone(ZoneCuboid shape) {
            final ScriptZone zone = new ScriptZone(80_001);
            zone.setZone(shape);
            return zone;
        }

        private static Creature creatureAt(int x) {
            final Creature creature = mock(Creature.class);
            when(creature.getObjectId()).thenReturn(1);
            when(creature.getX()).thenReturn(x);
            when(creature.getY()).thenReturn(50);
            when(creature.getZ()).thenReturn(0);
            return creature;
        }

        @Test
        void settleCharactersInside_shouldKeepACreatureInWithoutExitOrEnter_whenTheReloadedZoneStillHoldsIt() {
            final Creature creature = creatureAt(50);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final ScriptZone before = zone(AROUND);
                before.revalidateInZone(creature);
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final ScriptZone reloaded = zone(AROUND);

                ZoneManager.takeOverRuntimeState(reloaded, replaced);
                ZoneManager.settleCharactersInside(replaced.values(), List.of(registry(reloaded)));

                return reloaded.isCharacterInZone(creature);
            });

            assertThat(actual).isTrue();
            verify(creature, times(1)).setInsideZone(ZoneId.SCRIPT, true);
            verify(creature, never()).setInsideZone(ZoneId.SCRIPT, false);
        }

        @Test
        void settleCharactersInside_shouldLetACreatureLeave_whenTheReloadedZoneNoLongerHoldsIt() {
            final Creature creature = creatureAt(50);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final ScriptZone before = zone(AROUND);
                before.revalidateInZone(creature);
                final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced = replaced(before);
                final ScriptZone reloaded = zone(ELSEWHERE);

                ZoneManager.takeOverRuntimeState(reloaded, replaced);
                ZoneManager.settleCharactersInside(replaced.values(), List.of(registry(reloaded)));

                return reloaded.isCharacterInZone(creature);
            });

            assertThat(actual).isFalse();
            verify(creature, times(1)).setInsideZone(ZoneId.SCRIPT, false);
        }

        @Test
        void settleCharactersInside_shouldLetACreatureLeave_whenNoZoneTookTheReplacedOneOver() {
            final Creature creature = creatureAt(50);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final ScriptZone gone = zone(AROUND);
                gone.revalidateInZone(creature);

                ZoneManager.settleCharactersInside(replaced(gone).values(), List.of());

                return gone.isCharacterInZone(creature);
            });

            assertThat(actual).isFalse();
            verify(creature, times(1)).setInsideZone(ZoneId.SCRIPT, false);
        }

        private static Int2ObjectMap<ZoneType> registry(ZoneType zone) {
            final Int2ObjectMap<ZoneType> registry = new Int2ObjectLinkedOpenHashMap<>();
            registry.put(zone.getId(), zone);
            return registry;
        }
    }
}
