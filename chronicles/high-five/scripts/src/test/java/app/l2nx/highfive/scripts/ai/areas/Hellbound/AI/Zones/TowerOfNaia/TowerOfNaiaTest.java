/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfNaia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TowerOfNaiaTest {
    private static final int ELPY = 25604;
    private static final int SPORE_OF_FIRE = 25605;
    private static final int EPIDOS_OF_FIRE = 25610;
    /** Each is worth 2 of the 120 points that call Epidos. */
    private static final int DEATHS_OF_FIRE = 60;

    private static final Duration LONGEST_WAIT = Duration.ofHours(60);
    private static final int MACHINE = 18494;
    private static final Duration FIGHT = Duration.ofMinutes(5);

    // Per test, so that the end of a fight begun in one test does not fire in another.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final TowerOfNaia script = mock(TowerOfNaia.class, CALLS_REAL_METHODS);
    private final List<Integer> spawned = new ArrayList<>();
    private final List<Npc> npcs = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ZoneType zone = mock(ZoneType.class);
    private final List<Player> sentAway = new ArrayList<>();
    private Consumer<Player> piece;
    private int monstersAtTheParting;

    @BeforeEach
    void stubTheWorld() {
        ReflectionTestUtils.setField(script, "sporeSpawn", new LinkedHashSet<>());
        ReflectionTestUtils.setField(script, "indexCount", new int[2]);
        ReflectionTestUtils.setField(script, "activeRooms", new HashMap<>(Map.of(MACHINE, false)));
        ReflectionTestUtils.setField(script, "spawns", new HashMap<>());
        doNothing().when(script).startQuestTimer(any(), anyLong(), any(), any());
        doNothing().when(script).cancelQuestTimers(any());
        ServerValuesFixture.startEmpty();
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt())).thenReturn(zone);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final MockedStatic<DoorData> doorData = mockStatic(DoorData.class);
        doorData.when(DoorData::getInstance).thenReturn(mock(DoorData.class));
        statics.add(doorData);
        statics.add(mockStatic(Doors.class));
        final MockedStatic<Parting> partings = mockStatic(Parting.class);
        partings.when(() -> Parting.sendAway(any(), any(), any())).thenAnswer(call -> {
            sentAway.clear();
            call.<Iterable<Player>>getArgument(0).forEach(sentAway::add);
            piece = call.getArgument(2);
            monstersAtTheParting = spawned.size();
            return null;
        });
        statics.add(partings);
        statics.add(mockStatic(Quest.class, call -> {
            if (call.getMethod().getName().equals("addSpawn")) {
                spawned.add(call.getArgument(0));
                final Npc npc = mock(Npc.class, RETURNS_DEEP_STUBS);
                npcs.add(npc);
                return npc;
            }
            if (call.getMethod().getName().equals("getRandom") && (call.getArguments().length == 2)) {
                return call.getArgument(1);
            }
            return RETURNS_DEFAULTS.answer(call);
        }));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void epidos_shouldComeAloneAlsoWhenASporeWasBornInTheSamePass() {
        WorldLoopExtension.runInPass(() -> {
            script.onKill(npc(ELPY), mock(Player.class), false);
            for (int i = 0; i < DEATHS_OF_FIRE; i++) {
                script.onKill(npc(SPORE_OF_FIRE), mock(Player.class), false);
            }
        });
        final List<Npc> spores = List.copyOf(npcs);

        // They walk to one place, and those who are there go.
        WorldLoopExtension.runInPass(() -> {
            script.onEvent("despawn_total", null, null);
            script.onEvent("despawn_total", null, null);
        });

        assertThat(spawned).last().isEqualTo(EPIDOS_OF_FIRE);
        assertThat(spores)
                .hasSize(10 + DEATHS_OF_FIRE - 1)
                .allSatisfy(spore -> verify(spore, atLeastOnce()).deleteMe());
    }

    private static Npc npc(int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        return npc;
    }

    @Test
    void onKill_shouldBringTheElpyBackWithoutARestart() {
        final Npc elpy = mock(Npc.class);
        when(elpy.getId()).thenReturn(ELPY);

        WorldLoopExtension.runInPass(() -> script.onKill(elpy, mock(Player.class), false));
        assertThat(spawned).doesNotContain(ELPY);
        WorldLoopExtension.passAfter(LONGEST_WAIT);

        assertThat(spawned).containsOnlyOnce(ELPY);
    }

    @Test
    void machine_shouldSendStrangersAway_beforeTheFirstMonsterComes() {
        final Party party = mock(Party.class);
        final Player leader = memberOf(party);
        final Player alone = mock(Player.class);
        final Player stranger = memberOf(mock(Party.class));
        final List<Player> inside = List.of(leader, memberOf(party), alone, stranger);
        when(zone.getPlayersInside()).thenReturn(inside);

        WorldLoopExtension.runInPass(() -> script.onEvent("go", npc(MACHINE), leader));

        assertThat(sentAway).containsExactly(alone, stranger);
        assertThat(monstersAtTheParting).isZero();
        assertThat(spawned).isNotEmpty();
        verify(alone, never()).teleToLocation(anyInt(), anyInt(), anyInt());
        piece.accept(alone);
        verify(alone).teleToLocation(16110, 243841, 11616);
    }

    @Test
    void endOfTheFight_shouldSendEverybodyAway() {
        final Party party = mock(Party.class);
        final Player leader = memberOf(party);
        final List<Player> inside = List.of(leader, memberOf(party));
        when(zone.getPlayersInside()).thenReturn(inside);
        WorldLoopExtension.runInPass(() -> script.onEvent("go", npc(MACHINE), leader));
        assertThat(sentAway).isEmpty();

        WorldLoopExtension.passAfter(FIGHT);

        assertThat(sentAway).isEqualTo(inside);
        inside.forEach(player -> verify(player, never()).teleToLocation(anyInt(), anyInt(), anyInt()));
    }

    private static Player memberOf(Party party) {
        final Player player = mock(Player.class);
        when(player.getParty()).thenReturn(party);
        return player;
    }
}
