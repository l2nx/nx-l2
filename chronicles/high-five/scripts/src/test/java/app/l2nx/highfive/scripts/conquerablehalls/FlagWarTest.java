/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold.BanditStronghold;
import app.l2nx.highfive.scripts.conquerablehalls.WildBeastReserve.WildBeastReserve;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagWarTest {
    private static final int OWNER = 268_439_200;
    private static final int FIRST = 268_439_201;
    private static final int SECOND = 268_439_202;
    private static final int THIRD = 268_439_203;
    private static final Duration UNTIL_THE_SIEGE = Duration.ofHours(1);
    private static final Duration GATHERING = Duration.ofMinutes(5);
    private static final Duration LENGTH = Duration.ofHours(2);

    private final SiegableHall hall = mock(SiegableHall.class);
    private final SiegableHallZone inside = mock(SiegableHallZone.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Map<Integer, Clan> known = new LinkedHashMap<>();
    /** What stands on the field, by the kind of NPC and in the order of its spawn. */
    private final List<Npc> field = new ArrayList<>();

    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private int owner;
    private SiegeStatus status = SiegeStatus.REGISTERING;

    @BeforeEach
    void bindBridges() {
        bind(ScriptManager.class, ScriptManager::getInstance, mock(ScriptManager.class));
        bind(NpcData.class, NpcData::getInstance, mock(NpcData.class, RETURNS_DEEP_STUBS));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        final CHSiegeManager sieges = mock(CHSiegeManager.class);
        when(sieges.getSiegableHall(anyInt())).thenReturn(hall);
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, sieges);
        bridges.add(mockStatic(World.class));
        final MockedStatic<Quest> spawning = mockStatic(Quest.class, CALLS_REAL_METHODS);
        spawning.when(() -> Quest.addSpawn(anyInt(), any(IPositionable.class))).thenAnswer(call -> spawned());
        bridges.add(spawning);

        when(clans.getClan(anyInt())).thenAnswer(call -> known.get(call.<Integer>getArgument(0)));
        when(clans.findPersistentId(anyInt()))
                .thenAnswer(call -> Optional.of(new UUID(0, call.<Integer>getArgument(0))));
        when(hall.getName()).thenReturn("hall");
        when(hall.getOwnerId()).thenAnswer(_ -> owner);
        when(hall.getZone()).thenReturn(inside);
        when(inside.getSpawns()).thenReturn(List.of(new Location(0, 0, 0)));
        when(hall.getSiegeZone()).thenReturn(mock(SiegeZone.class));
        when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
        when(hall.getNextSiegeTime()).thenReturn(Long.MAX_VALUE / 2);
        when(hall.getSiegeTimeLeft()).thenReturn(LENGTH);
        when(hall.isInSiege()).thenAnswer(_ -> status == SiegeStatus.RUNNING);
        doAnswer(call -> status = call.getArgument(0)).when(hall).updateSiegeStatus(any());
        doAnswer(_ -> owner = 0).when(hall).free();
        doAnswer(call -> owner = call.<Clan>getArgument(0).getId()).when(hall).setOwner(any());
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Npc spawned() {
        final Defender npc = mock(Defender.class);
        doAnswer(_ -> field.remove(npc)).when(npc).deleteMe();
        field.add(npc);
        return npc;
    }

    private enum War {
        BANDITS(BanditStronghold::new),
        BEASTS(WildBeastReserve::new);

        private final Supplier<FlagWar> made;

        War(Supplier<FlagWar> made) {
            this.made = made;
        }
    }

    private FlagWar warOf(War war, int... clanIds) {
        return WorldLoopExtension.callInPass(() -> {
            final FlagWar siege = war.made.get();
            ReflectionTestUtils.setField(siege.siege(), "guards", List.of());
            for (int clanId : clanIds) {
                exists(clanId);
                siege.addAttacker(new SiegeClan(clanId, SiegeClanType.ATTACKER));
            }
            return siege;
        });
    }

    private void exists(int clanId) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(clanId);
        when(clan.getName()).thenReturn("clan" + clanId);
        when(clan.getOnlineMembers(anyInt())).thenReturn(List.of());
        known.put(clanId, clan);
    }

    /** The clans take the field in the order they have registered, each with its flag first. */
    private Npc warriorOf(int clan) {
        return field.get((clan * 2) + 1);
    }

    private void dies(FlagWar siege, Npc warrior) {
        WorldLoopExtension.runInPass(() -> siege.onKill(warrior, null, false));
    }

    private void untilTheWarBegins(FlagWar siege) {
        WorldLoopExtension.runInPass(siege::prepareOwner);
        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE.plusSeconds(1));
        assertThat(field).as("before the gates are closed").isEmpty();
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"BANDITS", "BEASTS"})
    void war_shouldGiveAHallWithoutAnOwner_toTheLastClanLeft(War war) {
        final FlagWar siege = warOf(war, FIRST, SECOND, THIRD);

        untilTheWarBegins(siege);
        assertThat(field).hasSize(6);
        dies(siege, warriorOf(1));
        dies(siege, warriorOf(0));

        verify(hall).setOwner(known.get(THIRD));
        assertThat(field).isEmpty();
        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(inside).banishNonParticipants(siege.siege());
    }

    @ParameterizedTest(name = "{0}: the owner stands at the end: {1}")
    @CsvSource({"BANDITS, true", "BANDITS, false", "BEASTS, true"})
    void war_shouldLetTheLastChallengerMeetTheOwner(War war, boolean ownerStands) {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(war, FIRST, SECOND);

        untilTheWarBegins(siege);
        assertThat(field).as("the owner waits").hasSize(4);
        dies(siege, warriorOf(0));
        assertThat(field).as("between the phases").isEmpty();
        verify(hall, never()).setOwner(any());
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        assertThat(field).hasSize(4);
        dies(siege, warriorOf(ownerStands ? 0 : 1));

        verify(hall).setOwner(known.get(ownerStands ? OWNER : SECOND));
    }

    @Test
    void war_shouldBeginWithTheOwner_whenThereIsOneChallenger() {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(War.BANDITS, FIRST);

        untilTheWarBegins(siege);
        dies(siege, warriorOf(1));

        verify(hall).setOwner(known.get(FIRST));
    }

    @Test
    void war_shouldEndInADraw_whenItsTimeIsOver() {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);

        untilTheWarBegins(siege);
        WorldLoopExtension.passAfter(LENGTH.plusSeconds(1));

        verify(hall, never()).setOwner(any());
        assertThat(field).isEmpty();
        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
    }

    /** The owner is not stored as a clan of the war: it takes part again by itself. */
    @ParameterizedTest(name = "{0} left: goes on {1}")
    @CsvSource({"PT21M, true", "PT20M, false", "PT-1H, false"})
    void war_shouldGoOnAfterARestart_orLeaveTheHallToItsOwner(Duration left, boolean goesOn) {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        when(hall.getSiegeBeganAt()).thenReturn(Instant.EPOCH);
        when(hall.getSiegeTimeLeft()).thenReturn(left);

        try (MockedStatic<DomainEvents> _ = mockStatic(DomainEvents.class)) {
            WorldLoopExtension.runInPass(siege::onActivate);
            WorldLoopExtension.passAfter(GATHERING.plusSeconds(2));
        }

        assertThat(status).isEqualTo(goesOn ? SiegeStatus.RUNNING : SiegeStatus.REGISTERING);
        assertThat(field).hasSize(goesOn ? 4 : 0);
        assertThat(owner).isEqualTo(OWNER);
        if (goesOn) {
            dies(siege, warriorOf(0));
            WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
            dies(siege, warriorOf(0));
            verify(hall).setOwner(known.get(OWNER));
        }
    }

    /** By hand, before the hour in which the war was to begin by itself: that hour brings no second siege. */
    @Test
    void startSiege_shouldPlanOnlyTheNextSiege_whenAGameMasterWasEarly() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        WorldLoopExtension.runInPass(() -> {
            siege.prepareOwner();
            siege.startSiege();
        });
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(siege, warriorOf(0));

        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE);

        verify(hall).setOwner(known.get(SECOND));
        verify(hall).updateNextSiege();
    }

    /** A date set by a game master comes while the war still runs: it goes on, and its own end stays planned. */
    @Test
    void startSiege_shouldLeaveARunningWarAlone() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        untilTheWarBegins(siege);

        WorldLoopExtension.runInPass(siege::startSiege);
        WorldLoopExtension.passAfter(LENGTH.plusSeconds(1));

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
    }

    @Test
    void war_shouldKeepThePlaceOfTheOwner_whenAGameMasterHasTakenTheHallFromIt() {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        WorldLoopExtension.runInPass(siege::prepareOwner);
        owner = 0;

        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE.plusSeconds(1));
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(siege, warriorOf(0));
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(siege, warriorOf(0));

        verify(hall).setOwner(known.get(OWNER));
    }

    @Test
    void addAttacker_shouldKeepASixthChallengerOut() {
        final FlagWar siege = warOf(War.BANDITS, 1, 2, 3, 4, 5, 6);

        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isEqualTo(5);
        assertThat(WorldLoopExtension.callInPass(siege::flagWarAttackerRows)).hasSize(5);
    }

    @ParameterizedTest(name = "clan {0} returns to {1}")
    @CsvSource({"268439200, 0", "268439201, 1", "268439202, 2"})
    void getInnerSpawnLoc_shouldBeTheCampOfTheClan(int clanId, int expected) {
        exists(OWNER);
        owner = OWNER;
        final FlagWar siege = warOf(War.BANDITS, OWNER, FIRST, SECOND);
        when(inside.getChallengerSpawns()).thenReturn(List.of(new Location(1, 0, 0), new Location(2, 0, 0)));
        final Player dead = mock(Player.class);
        when(dead.getClanId()).thenReturn(clanId);

        final Location actual = WorldLoopExtension.callInPass(() -> siege.getInnerSpawnLoc(dead));

        assertThat(actual.getX()).isEqualTo(expected);
    }

    /** Those of its clan who are still here may die after it is out. */
    @Test
    void getInnerSpawnLoc_shouldKnowNoCamp_ofAClanThatIsOut() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND, THIRD);
        untilTheWarBegins(siege);
        dies(siege, warriorOf(0));
        final Player dead = mock(Player.class);
        when(dead.getClanId()).thenReturn(FIRST);

        final Location actual = WorldLoopExtension.callInPass(() -> siege.getInnerSpawnLoc(dead));

        assertThat(actual).isNull();
    }

    @Test
    void onEvent_shouldTurnAwayAClanWithAnotherHall_beforeItPays() {
        final FlagWar siege = warOf(War.BANDITS, FIRST);
        exists(SECOND);
        when(known.get(SECOND).getHideoutId()).thenReturn(22);
        when(hall.isRegistering()).thenReturn(true);
        final Player leader = mock(Player.class);
        when(leader.getClan()).thenReturn(known.get(SECOND));
        when(leader.isClanLeader()).thenReturn(true);

        final String actual = WorldLoopExtension.callInPass(() -> siege.onEvent("Register wFee", null, leader));

        assertThat(actual).isEqualTo("35437-25.htm");
    }

    @Test
    void onEvent_shouldRegisterAClan_andNameItsFlag() {
        final FlagWar siege = warOf(War.BANDITS, FIRST);
        exists(SECOND);
        when(hall.isRegistering()).thenReturn(true);
        final UUID hallId = new UUID(0, 1);
        when(hall.getPersistentId()).thenReturn(hallId);
        final List<Boolean> savedTogether = new ArrayList<>();
        final List<String> actual;
        try (HeldItems items = new HeldItems()) {
            final Player leader = items.player(80, 20, 1_000);
            when(leader.getClan()).thenReturn(known.get(SECOND));
            when(leader.isClanLeader()).thenReturn(true);

            actual = WorldLoopExtension.callInPass(() -> {
                final String poor = siege.onEvent("Register wFee", null, leader);
                items.hold(leader.getInventory(), items.adena(), 200_000);
                final String registered = siege.onEvent("Register wFee", null, leader);
                savedTogether.add(WorldPartition.writeBehind()
                        .isLinked(items.registry().findId(leader.getObjectId()).orElseThrow()));
                savedTogether.add(WorldPartition.writeBehind().isLinked(hallId));
                return List.of(poor, registered, siege.onEvent("Register wFee", null, leader));
            });
        }

        assertThat(actual).containsExactly("35437-08.htm", "35437-17.htm", "35437-05.htm");
        // A stop of the server between the two would leave a clan that has paid and is not registered.
        assertThat(savedTogether).containsExactly(true, true);
        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isEqualTo(2);
    }

    /** Of two clans one is dissolved in the middle of the war: nobody is left for the other to beat. */
    @Test
    void removeAttacker_shouldEndTheWar_whenOneClanIsLeft() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        untilTheWarBegins(siege);

        WorldLoopExtension.runInPass(() -> siege.removeAttacker(FIRST));

        verify(hall).setOwner(known.get(SECOND));
    }

    @Test
    void startSiege_shouldBeCancelled_whenOneOfTwoClansIsDissolvedWhileTheGatesAreOpen() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);
        WorldLoopExtension.runInPass(siege::startSiege);
        WorldLoopExtension.runInPass(() -> siege.removeAttacker(FIRST));

        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        assertThat(field).isEmpty();
        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isZero();
    }

    /** Two rows with one flag are refused by the database, and the hall would no longer be saved. */
    @Test
    void removeAttacker_shouldFreeTheFlag_forTheNextClan() {
        final FlagWar siege = warOf(War.BANDITS, FIRST, SECOND);

        final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
            siege.removeAttacker(FIRST);
            siege.addAttacker(new SiegeClan(THIRD, SiegeClanType.ATTACKER));
            return siege.flagWarAttackerRows().stream()
                    .map(FlagWarAttacker::flagNpcId)
                    .toList();
        });

        assertThat(actual).hasSize(2).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "{0}, warrior chosen: {1}")
    @CsvSource({"BANDITS, false, 35437-11.htm", "BANDITS, true, 35437-13.htm", "BEASTS, true, 35627-13.htm"})
    void onEvent_shouldRegisterAMember(War war, boolean chosen, String expected) {
        final FlagWar siege = warOf(war, FIRST);
        when(hall.isRegistering()).thenReturn(true);
        final Player member = mock(Player.class);
        when(member.getClan()).thenReturn(known.get(FIRST));
        when(member.isClanLeader()).thenReturn(true);

        final String actual = WorldLoopExtension.callInPass(() -> {
            if (chosen) {
                siege.onEvent("Select_NPC " + (war == War.BANDITS ? 35_429 : 35_619), null, member);
            }
            return siege.onEvent("RegisterMember", null, member);
        });

        assertThat(actual).isEqualTo(expected);
    }
}
