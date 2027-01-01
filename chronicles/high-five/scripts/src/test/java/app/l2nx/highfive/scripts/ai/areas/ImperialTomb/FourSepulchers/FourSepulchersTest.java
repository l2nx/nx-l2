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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.LocationUtil;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
    private static final int TOO_HEAVY = 3;
    private static final int[] FIRST_CHEST = {182074, -85579};
    private static final int[] SECOND_CHEST = {183868, -85577};

    private final FourSepulchers script = mock(FourSepulchers.class, CALLS_REAL_METHODS);
    private final Npc manager = npc(MANAGER);
    private final Npc gatekeeper = npc(GATEKEEPER);
    private final ZoneType sepulcher = mock(ZoneType.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final Queue<Timer> timers = new ArrayDeque<>();
    private final List<int[]> chests = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Quest> quest;

    @BeforeEach
    void stubTheWorld() {
        doAnswer(start -> timers.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any(), anyBoolean());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());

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
        quest = mockStatic(Quest.class, call -> switch (call.getMethod().getName()) {
            case "addSpawn" -> {
                if (call.<Integer>getArgument(0) == CHEST) {
                    chests.add(new int[] {call.getArgument(1), call.getArgument(2)});
                }
                yield mock(Npc.class);
            }
            case "hasQuestItems" -> true;
            default -> RETURNS_DEFAULTS.answer(call);
        });
        statics.add(quest);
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

    @Test
    void enter_shouldTellTheMember_whenItsBagIsTooHeavy() {
        final Player leader = questTaker();
        final Player member = questTaker();
        when(member.getWeightPenalty()).thenReturn(TOO_HEAVY);

        enter(leader, leader, member);

        assertOnlyOneIsTold(member, leader);
    }

    @Test
    void enter_shouldTellTheLeaderAlone_whenItsBagIsTooHeavy() {
        final Player leader = questTaker();
        final Player member = questTaker();
        when(leader.getWeightPenalty()).thenReturn(TOO_HEAVY);

        enter(leader, member, leader);

        assertOnlyOneIsTold(leader, member);
    }

    @ParameterizedTest(name = "charm {0} ends the effect of skill {1}")
    @CsvSource({
        "18196, 4145, THE_P_ATK_REDUCTION_DEVICE_HAS_NOW_BEEN_DESTROYED",
        "18197, 4146, THE_DEFENSE_REDUCTION_DEVICE_HAS_BEEN_DESTROYED",
        "18198, 4148, THE_POISON_DEVICE_HAS_NOW_BEEN_DESTROYED"
    })
    void onKill_shouldEndTheEffectThatTheCharmNames(int charmId, int skillId, NpcStringId line) {
        final Player killer = mock(Player.class);
        final Npc charm = npc(charmId);
        final Map<Integer, EffectZone> effects =
                Stream.of(4145, 4146, 4148, 4624).collect(Collectors.toMap(skill -> skill, FourSepulchersTest::effect));
        when(zones.getZones(killer)).thenReturn(List.copyOf(effects.values()));

        WorldLoopExtension.runInPass(() -> script.onKill(charm, killer, false));

        effects.forEach((skill, zone) -> verify(
                        zone, times(skill == skillId ? 1 : 0).description("skill " + skill))
                .setEnabled(false));
        verify(charm).say(ChatType.NPC_GENERAL, line);
    }

    private static EffectZone effect(int skillId) {
        final EffectZone zone = mock(EffectZone.class);
        when(zone.getSkillLevel(skillId)).thenReturn(3);
        return zone;
    }

    private void assertOnlyOneIsTold(Player told, Player other) {
        verify(told).tell(MessageKey.INVENTORY_NEARLY_FULL);
        verify(other, never()).tell(any(MessageKey.class));
        for (Player player : List.of(told, other)) {
            verify(player, never()).teleToLocation(any(ILocational.class), anyInt());
        }
        quest.verify(() -> Quest.takeItems(any(), anyInt(), anyLong()), never());
    }

    private void enter() {
        final Player leader = questTaker();
        enter(leader, leader);
    }

    private void enter(Player leader, Player... members) {
        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMemberCount()).thenReturn(9);
        doAnswer(collect -> collect.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        when(leader.getParty()).thenReturn(party);
        when(leader.isInParty()).thenReturn(true);
        // The entry is open in the last minutes of an hour.
        WorldLoopExtension.passAfter(Duration.ofMinutes(58));
        WorldLoopExtension.runInPass(() -> script.onEvent("ENTER", manager, leader));
        WorldLoopExtension.passAfter(Duration.ofMinutes(2));
    }

    private static Player questTaker() {
        final QuestState goblets = mock(QuestState.class);
        when(goblets.isStarted()).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.getQuestState(anyString())).thenReturn(goblets);
        return player;
    }

    private void openTheFirstGate() {
        final Player player = questTaker();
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
