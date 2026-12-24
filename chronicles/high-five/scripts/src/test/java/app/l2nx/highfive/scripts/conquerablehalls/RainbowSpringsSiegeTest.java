/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau.RainbowSpringsChateau;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RainbowSpringsSiegeTest {
    private static final int HALL = 62;
    private static final int CARETAKER = 35_603;
    private static final int CHEST = 35_593;
    private static final int FIRST_GOURD = 35_588;
    private static final int FIRST_YETI = 35_596;
    private static final int DRAGON_WATER = 2242;
    private static final Duration LENGTH = Duration.ofHours(1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final SiegableHall hall = mock(SiegableHall.class);
    private final CHSiegeManager sieges = mock(CHSiegeManager.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Map<Integer, Clan> known = new HashMap<>();
    /** What stands in the arenas. */
    private final List<Npc> field = new ArrayList<>();

    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private int owner;
    private SiegeStatus status = SiegeStatus.WAITING_BATTLE;
    private RainbowSpringsChateau siege;

    @BeforeEach
    void setUp() {
        bind(ScriptManager.class, ScriptManager::getInstance, mock(ScriptManager.class));
        bind(NpcData.class, NpcData::getInstance, mock(NpcData.class, RETURNS_DEEP_STUBS));
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        bind(SkillData.class, SkillData::getInstance, skills);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(sieges.getSiegableHall(HALL)).thenReturn(hall);
        when(sieges.registrationRows(HALL))
                .thenReturn(RegistrationRows.builder().build());
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, sieges);
        bridges.add(mockStatic(World.class));
        final MockedStatic<Quest> spawning = mockStatic(Quest.class, CALLS_REAL_METHODS);
        spawning.when(() -> Quest.addSpawn(anyInt(), any(IPositionable.class)))
                .thenAnswer(call -> spawned(call.getArgument(0)));
        spawning.when(() -> Quest.addSpawn(
                        anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong(), anyBoolean()))
                .thenAnswer(call -> spawned(call.getArgument(0)));
        bridges.add(spawning);

        when(clans.getClan(anyInt())).thenAnswer(call -> known.get(call.<Integer>getArgument(0)));
        when(hall.getId()).thenReturn(HALL);
        when(hall.getName()).thenReturn("Rainbow Springs");
        when(hall.getOwnerId()).thenAnswer(_ -> owner);
        when(hall.getSiegeZone()).thenReturn(mock(SiegeZone.class));
        when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
        when(hall.getNextSiegeTime())
                .thenAnswer(_ -> ClockBridge.wallMillis() + Duration.ofDays(14).toMillis());
        when(hall.getSiegeTimeLeft()).thenReturn(LENGTH);
        when(hall.isInSiege()).thenAnswer(_ -> status == SiegeStatus.RUNNING);
        when(hall.isWaitingBattle()).thenAnswer(_ -> status == SiegeStatus.WAITING_BATTLE);
        doAnswer(call -> status = call.getArgument(0)).when(hall).updateSiegeStatus(any());
        siege = WorldLoopExtension.callInPass(RainbowSpringsChateau::new);
    }

    @AfterEach
    void releaseBridges() {
        ((List<?>) ReflectionTestUtils.getField(RainbowSpringsChateau.class, "acceptedClans")).clear();
        ((Map<?, ?>) ReflectionTestUtils.getField(RainbowSpringsChateau.class, "warDecreesCount")).clear();
        ((List<?>) ReflectionTestUtils.getField(RainbowSpringsChateau.class, "chests")).clear();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Npc spawned(int npcId) {
        final Npc npc = mock(Npc.class);
        final int[] value = new int[1];
        when(npc.getId()).thenReturn(npcId);
        when(npc.getScriptValue()).thenAnswer(_ -> value[0]);
        doAnswer(call -> value[0] = call.getArgument(0)).when(npc).setScriptValue(anyInt());
        when(npc.isInsideRadius2D(any(), anyInt())).thenReturn(true);
        doAnswer(_ -> field.remove(npc)).when(npc).deleteMe();
        field.add(npc);
        return npc;
    }

    private Clan clan(int id) {
        return known.computeIfAbsent(id, clanId -> {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(clanId);
            when(clan.getName()).thenReturn("clan" + clanId);
            when(clan.getLevel()).thenReturn(5);
            when(clan.getOnlineMembers(anyInt())).thenReturn(List.of());
            return clan;
        });
    }

    private Player leaderOf(int clanId) {
        final Player leader = mock(Player.class);
        when(leader.getClan()).thenAnswer(_ -> clan(clanId));
        when(leader.isClanLeader()).thenReturn(true);
        return leader;
    }

    /** The clans take the arenas in this order. */
    @SuppressWarnings("unchecked")
    private void begin(int... clanIds) {
        final List<Clan> finalists = (List<Clan>) ReflectionTestUtils.getField(siege, "acceptedClans");
        WorldLoopExtension.runInPass(() -> {
            finalists.clear();
            IntStream.of(clanIds).forEach(id -> finalists.add(clan(id)));
            siege.startSiege();
        });
        LOOP.passAfter(Duration.ofSeconds(6));
    }

    private long count(int npcId) {
        return field.stream().filter(npc -> npc.getId() == npcId).count();
    }

    private Npc first(int npcId) {
        return field.stream().filter(npc -> npc.getId() == npcId).findFirst().orElseThrow();
    }

    @Test
    void siege_shouldEndWithoutAWinner_whenItsTimeIsUp() {
        begin(1, 2);
        assertThat(status).isEqualTo(SiegeStatus.RUNNING);

        LOOP.passAfter(LENGTH);

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(hall).updateNextSiege();
        verify(hall, never()).setOwner(any());
        assertThat(field).isEmpty();
    }

    @ParameterizedTest(name = "{0} left: goes on {1}")
    @CsvSource({"PT16M, true", "PT15M, false"})
    void siege_shouldGoOnAfterARestart_orLeaveTheHallToItsOwner(Duration left, boolean goesOn) {
        owner = 1;
        clan(1);
        clan(2);
        when(sieges.findRainbowSpringsAttackers()).thenReturn(Map.of(2, 50L));
        when(hall.getSiegeBeganAt()).thenReturn(Instant.EPOCH);
        when(hall.getSiegeTimeLeft()).thenReturn(left);

        try (MockedStatic<DomainEvents> _ = mockStatic(DomainEvents.class)) {
            WorldLoopExtension.runInPass(siege::onActivate);
            LOOP.passAfter(Duration.ofMinutes(4));
            assertThat(status).isEqualTo(goesOn ? SiegeStatus.WAITING_BATTLE : SiegeStatus.REGISTERING);
            LOOP.passAfter(Duration.ofMinutes(2));
        }

        assertThat(status).isEqualTo(goesOn ? SiegeStatus.RUNNING : SiegeStatus.REGISTERING);
        assertThat(List.of(count(FIRST_YETI), count(FIRST_YETI + 1))).containsOnly(goesOn ? 1L : 0L);
        verify(hall, never()).free();
    }

    @Test
    void startSiege_shouldOpenTheRegistrationAgain_whenOneClanIsAlone() {
        begin(1);

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(hall).updateNextSiege();
        assertThat(field).isEmpty();
    }

    /** There are four arenas; the hall has no owner that would take one. */
    @Test
    void loadAttackers_shouldLetOnlyTheFourWithTheMostWarDecreesPlay() {
        IntStream.rangeClosed(1, 5).forEach(this::clan);
        when(sieges.findRainbowSpringsAttackers()).thenReturn(Map.of(1, 10L, 2, 50L, 3, 40L, 4, 30L, 5, 20L));

        WorldLoopExtension.runInPass(siege::loadAttackers);

        assertThat(ReflectionTestUtils.getField(siege, "acceptedClans"))
                .isEqualTo(List.of(clan(2), clan(3), clan(4), clan(5)));
        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isEqualTo(5);
    }

    @Test
    void siege_shouldHaveItsYetisAndChests_afterAnEarlierOneWasWon() {
        begin(1, 2);
        WorldLoopExtension.runInPass(() -> siege.onKill(first(FIRST_GOURD), leaderOf(1), false));
        verify(hall).setOwner(clan(1));

        begin(1, 2);

        assertThat(List.of(count(FIRST_YETI), count(FIRST_YETI + 1), count(CHEST)))
                .containsExactly(1L, 1L, 8L);
    }

    @Test
    void chest_shouldComeBackInItsOwnArenaOnly() {
        begin(1, 2);
        final Npc opened = first(CHEST);

        WorldLoopExtension.runInPass(() -> {
            field.remove(opened);
            siege.onKill(opened, leaderOf(1), false);
        });
        LOOP.passAfter(Duration.ofSeconds(6));

        assertThat(count(CHEST)).isEqualTo(8);
    }

    @Test
    void dragonWater_shouldBringTheGourdOfTheOthers_whichThenIsTheOneToKill() {
        begin(1, 2);
        final Npc mine = first(FIRST_GOURD);
        final Npc theirs = first(FIRST_GOURD + 1);
        final Npc yeti = first(FIRST_YETI);
        final Skill water = mock(Skill.class);
        when(water.getId()).thenReturn(DRAGON_WATER);
        final Player leader = leaderOf(1);

        WorldLoopExtension.runInPass(() -> {
            siege.onSkillSee(yeti, leader, water, List.of(yeti), false);
            siege.onKill(mine, leader, false);
        });
        verify(hall, never()).setOwner(any());
        WorldLoopExtension.runInPass(() -> siege.onKill(theirs, leader, false));

        verify(hall).setOwner(clan(1));
    }

    @Test
    void arena_shouldLetInTheOwnerOfThisHall_butNoStrangers() {
        final Npc caretaker = mock(Npc.class);
        when(caretaker.getId()).thenReturn(CARETAKER);
        final Player leader = leaderOf(1);
        final Player stranger = leaderOf(2);
        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(5);
        when(leader.getParty()).thenReturn(party);
        when(clan(1).getHideoutId()).thenReturn(HALL);
        final List<Player> members = new ArrayList<>(List.of(leader, stranger));
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
        @SuppressWarnings("unchecked")
        final List<Clan> finalists = (List<Clan>) ReflectionTestUtils.getField(siege, "acceptedClans");

        final String refused = WorldLoopExtension.callInPass(() -> {
            finalists.add(clan(1));
            return siege.onEvent("GoToArena", caretaker, leader);
        });
        members.remove(stranger);
        final String entered = WorldLoopExtension.callInPass(() -> siege.onEvent("GoToArena", caretaker, leader));

        assertThat(refused).isEqualTo("35603-05.htm");
        assertThat(entered).isNull();
        verify(leader).teleToLocation(anyInt(), anyInt(), anyInt(), anyBoolean());
        verify(stranger, never()).teleToLocation(anyInt(), anyInt(), anyInt(), anyBoolean());
    }
}
