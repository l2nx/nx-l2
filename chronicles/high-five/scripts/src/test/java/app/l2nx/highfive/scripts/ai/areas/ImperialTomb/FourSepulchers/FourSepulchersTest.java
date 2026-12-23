/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FourSepulchersTest {
    private static final int MANAGER = 31921;
    private static final int ZONE = 200221;
    private static final int GATEKEEPER = 31925;
    private static final int CHEST = 31468;
    private static final int[] FIRST_CHEST = {182074, -85579};
    private static final int[] SECOND_CHEST = {183868, -85577};

    private final FourSepulchers script = mock(FourSepulchers.class, CALLS_REAL_METHODS);
    private final Npc manager = npc(MANAGER);
    private final Npc gatekeeper = npc(GATEKEEPER);
    private final ZoneType sepulcher = mock(ZoneType.class);
    private final Queue<Timer> timers = new ArrayDeque<>();
    private final List<int[]> chests = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        doAnswer(start -> timers.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any(), anyBoolean());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());

        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt())).thenReturn(mock(ZoneType.class));
        when(zones.getZoneById(ZONE)).thenReturn(sepulcher);
        when(sepulcher.getCharactersInside()).thenReturn(List.of(gatekeeper));
        when(sepulcher.isCharacterInZone(gatekeeper)).thenReturn(true);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final MockedStatic<LocationUtil> distances = mockStatic(LocationUtil.class);
        distances
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        statics.add(distances);
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getNpc(MANAGER)).thenReturn(manager);
        statics.add(world);
        final MockedStatic<DoorData> doorData = mockStatic(DoorData.class);
        doorData.when(DoorData::getInstance).thenReturn(mock(DoorData.class));
        statics.add(doorData);
        statics.add(mockStatic(Doors.class));
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        statics.add(pages);
        statics.add(mockStatic(Quest.class, call -> switch (call.getMethod().getName()) {
            case "addSpawn" -> {
                if (call.<Integer>getArgument(0) == CHEST) {
                    chests.add(new int[] {call.getArgument(1), call.getArgument(2)});
                }
                yield mock(Npc.class);
            }
            case "hasQuestItems" -> true;
            default -> RETURNS_DEFAULTS.answer(call);
        }));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void enter_shouldLetEachPartyPlayTheSepulcherFromItsBeginning() {
        for (int run = 0; run < 2; run++) {
            chests.clear();
            enter();
            playTheTimersWithoutThePlayers("SPAWN_MYSTERIOUS_CHEST");
            openTheFirstGate();

            assertThat(chests).as("run " + run).containsExactly(FIRST_CHEST, SECOND_CHEST);
        }
    }

    private void enter() {
        final QuestState goblets = mock(QuestState.class);
        when(goblets.isStarted()).thenReturn(true);
        final Player leader = mock(Player.class);
        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMemberCount()).thenReturn(9);
        doAnswer(collect -> collect.<List<Player>>getArgument(0).add(leader))
                .when(party)
                .collectMembers(any());
        when(leader.getParty()).thenReturn(party);
        when(leader.isInParty()).thenReturn(true);
        when(leader.getQuestState(anyString())).thenReturn(goblets);
        // The entry is open in the last minutes of an hour.
        WorldLoopExtension.passAfter(Duration.ofMinutes(58));
        WorldLoopExtension.runInPass(() -> script.onEvent("ENTER", manager, leader));
        WorldLoopExtension.passAfter(Duration.ofMinutes(2));
    }

    private void openTheFirstGate() {
        final QuestState goblets = mock(QuestState.class);
        when(goblets.isStarted()).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.getQuestState(anyString())).thenReturn(goblets);
        when(sepulcher.isCharacterInZone(player)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> script.onEvent("OPEN_GATE", gatekeeper, player));
    }

    /** As in the world: a timer of a player ends when the player leaves. */
    private void playTheTimersWithoutThePlayers(String name) {
        final List<Timer> due = timers.stream()
                .filter(timer -> timer.name().equals(name) && (timer.player() == null))
                .toList();
        timers.clear();
        WorldLoopExtension.runInPass(() -> due.forEach(timer -> script.onEvent(name, timer.npc(), null)));
    }

    private static Npc npc(int npcId) {
        final Npc npc = mock(Npc.class);
        final int[] scriptValue = new int[1];
        when(npc.getId()).thenReturn(npcId);
        when(npc.isNpc()).thenReturn(true);
        when(npc.asNpc()).thenReturn(npc);
        when(npc.isScriptValue(anyInt())).thenAnswer(asked -> scriptValue[0] == asked.<Integer>getArgument(0));
        doAnswer(set -> scriptValue[0] = set.getArgument(0)).when(npc).setScriptValue(anyInt());
        return npc;
    }

    private record Timer(String name, Npc npc, Player player) {}
}
