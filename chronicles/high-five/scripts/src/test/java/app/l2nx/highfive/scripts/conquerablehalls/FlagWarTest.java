/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold.BanditStronghold;
import app.l2nx.highfive.scripts.conquerablehalls.WildBeastReserve.WildBeastReserve;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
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
@ResourceLock("GameSettings.CLAN_HALL_SIEGE")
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
    private final SiegeZone zone = mock(SiegeZone.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Map<Integer, Clan> known = new LinkedHashMap<>();
    /** What stands on the field, by the kind of NPC and in the order of its spawn. */
    private final List<Npc> field = new ArrayList<>();

    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final CHSiegeManager sieges = mock(CHSiegeManager.class);
    private final Spawns spawns = mock(Spawns.class);
    private int owner;
    private SiegeStatus status = SiegeStatus.REGISTERING;
    private ClanHallSiege<?> loaded;
    private ScriptPlay play;

    @BeforeEach
    void bindBridges() {
        bind(ClanTable.class, ClanTable::getInstance, clans);
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        when(sieges.getSiegableHall(anyInt())).thenReturn(hall);
        when(sieges.registrationRows(anyInt()))
                .thenReturn(RegistrationRows.builder().build());
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, sieges);
        bridges.add(mockStatic(World.class));
        when(spawns.spawn(anyInt(), any(Location.class))).thenAnswer(call -> spawned(call.getArgument(0)));
        doAnswer(call -> field.remove(call.<Npc>getArgument(0))).when(spawns).despawn(any());

        when(clans.getClan(anyInt())).thenAnswer(call -> known.get(call.<Integer>getArgument(0)));
        when(clans.findPersistentId(anyInt()))
                .thenAnswer(call -> Optional.of(new UUID(0, call.<Integer>getArgument(0))));
        when(hall.getName()).thenReturn("hall");
        doAnswer(call -> loaded = call.getArgument(0)).when(hall).setSiege(any());
        when(hall.getOwnerId()).thenAnswer(_ -> owner);
        when(hall.getZone()).thenReturn(inside);
        when(inside.getSpawns()).thenReturn(List.of(new Location(0, 0, 0)));
        when(hall.getSiegeZone()).thenReturn(zone);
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
        if (play != null) {
            play.close();
        }
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Npc spawned(int npcId) {
        final Npc known = play.npc(npcId);
        final Defender npc = mock(Defender.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.getTemplate()).thenAnswer(_ -> known.getTemplate());
        field.add(npc);
        return npc;
    }

    private enum War {
        BANDITS(BanditStronghold::new, 35_437, 35_428),
        BEASTS(WildBeastReserve::new, 35_627, 35_618);

        private final Function<FlagWar, Script> made;
        private final int messenger;
        private final int firstWarrior;

        War(Function<FlagWar, Script> made, int messenger, int firstWarrior) {
            this.made = made;
            this.messenger = messenger;
            this.firstWarrior = firstWarrior;
        }
    }

    private ClanHallSiege<?> warOf(War war, int... clanIds) {
        final FlagWar wars = new FlagWar(new HallSieges(sieges), spawns, mock(Movements.class), ScriptPlay.timers());
        play = new ScriptPlay(war.made.apply(wars));
        play.start();
        return WorldLoopExtension.callInPass(() -> {
            ReflectionTestUtils.setField(loaded, "guards", List.of());
            for (int clanId : clanIds) {
                exists(clanId);
                loaded.addAttacker(new SiegeClan(clanId, SiegeClanType.ATTACKER));
            }
            return loaded;
        });
    }

    private Player leaderOf(int clanId) {
        final Player leader = play.player();
        when(leader.getClan()).thenReturn(known.get(clanId));
        when(leader.isClanLeader()).thenReturn(true);
        return leader;
    }

    private void exists(int clanId) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(clanId);
        when(clan.getName()).thenReturn("clan" + clanId);
        when(clan.getLevel()).thenReturn(4);
        when(clan.getOnlineMembers(anyInt())).thenReturn(List.of());
        known.put(clanId, clan);
    }

    /** The clans take the field in the order they have registered, each with its flag first. */
    private Npc warriorOf(int clan) {
        return field.get((clan * 2) + 1);
    }

    private void dies(Npc warrior) {
        play.kill(play.player(), (Defender) warrior);
    }

    private void untilTheWarBegins(ClanHallSiege<?> siege) {
        WorldLoopExtension.runInPass(siege::prepareOwner);
        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE.plusSeconds(1));
        assertThat(field).as("before the gates are closed").isEmpty();
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"BANDITS", "BEASTS"})
    void war_shouldGiveAHallWithoutAnOwner_toTheLastClanLeft(War war) {
        final ClanHallSiege<?> siege = warOf(war, FIRST, SECOND, THIRD);

        untilTheWarBegins(siege);
        assertThat(field).hasSize(6);
        dies(warriorOf(1));
        dies(warriorOf(0));

        verify(hall).setOwner(known.get(THIRD));
        assertThat(field).isEmpty();
        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(inside).banishNonParticipants(siege);
    }

    @ParameterizedTest(name = "{0}: the owner stands at the end: {1}")
    @CsvSource({"BANDITS, true", "BANDITS, false", "BEASTS, true"})
    void war_shouldLetTheLastChallengerMeetTheOwner(War war, boolean ownerStands) {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(war, FIRST, SECOND);

        untilTheWarBegins(siege);
        assertThat(field).as("the owner waits").hasSize(4);
        dies(warriorOf(0));
        assertThat(field).as("between the phases").isEmpty();
        verify(hall, never()).setOwner(any());
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        assertThat(field).hasSize(4);
        dies(warriorOf(ownerStands ? 0 : 1));

        verify(hall).setOwner(known.get(ownerStands ? OWNER : SECOND));
    }

    @Test
    void war_shouldBeginWithTheOwner_whenThereIsOneChallenger() {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST);

        untilTheWarBegins(siege);
        dies(warriorOf(1));

        verify(hall).setOwner(known.get(FIRST));
    }

    @Test
    void beaten_shouldBeSentToATown_alsoWhileItsClientIsLoading() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND, THIRD);
        final int handle = 268_439_300;
        final Player warrior = play.player();
        when(warrior.isOnline()).thenReturn(true);
        when(warrior.isTeleporting()).thenReturn(true);
        when(World.getPlayer(handle)).thenReturn(warrior);
        when(known.get(FIRST).getLeaderId()).thenReturn(handle);
        when(zone.isInsideZone(warrior)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            siege.removeAttacker(FIRST);
            siege.addAttacker(new SiegeClan(FIRST, SiegeClanType.ATTACKER));
        });

        untilTheWarBegins(siege);
        dies(warriorOf(2));

        verify(warrior).teleToLocation(TeleportWhereType.TOWN);
    }

    /** A clan may have two hundred members online. */
    @ParameterizedTest(name = "still loading: {0}, still a member: {1}")
    @CsvSource({"false, true", "true, true", "false, false"})
    void owner_shouldBeBroughtIn_memberByMember(boolean loading, boolean stays) {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        final Player member = leaderOf(OWNER);
        when(member.isOnline()).thenReturn(true);
        when(member.isTeleporting()).thenReturn(loading);
        when(known.get(OWNER).getOnlineMembers(anyInt())).thenReturn(List.of(member));
        final Location inTheHall = inside.getSpawns().getFirst();

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(siege::startSiege);
            verify(member, never()).teleToLocation(inTheHall, false);
            if (!stays) {
                when(member.getClan()).thenReturn(null);
            }
            work.end();
        }

        verify(member, stays ? times(1) : never()).teleToLocation(inTheHall, false);
    }

    @Test
    void war_shouldEndInADraw_whenItsTimeIsOver() {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);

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
        warOf(War.BANDITS, FIRST, SECOND);
        when(hall.getSiegeBeganAt()).thenReturn(Instant.EPOCH);
        when(hall.getSiegeTimeLeft()).thenReturn(left);

        try (MockedStatic<DomainEvents> _ = mockStatic(DomainEvents.class)) {
            WorldLoopExtension.runInPass(loaded::load);
            WorldLoopExtension.passAfter(GATHERING.plusSeconds(2));
        }

        assertThat(status).isEqualTo(goesOn ? SiegeStatus.RUNNING : SiegeStatus.REGISTERING);
        assertThat(field).hasSize(goesOn ? 4 : 0);
        assertThat(owner).isEqualTo(OWNER);
        if (goesOn) {
            dies(warriorOf(0));
            WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
            dies(warriorOf(0));
            verify(hall).setOwner(known.get(OWNER));
        }
    }

    /** By hand, before the hour in which the war was to begin by itself: that hour brings no second siege. */
    @Test
    void startSiege_shouldPlanOnlyTheNextSiege_whenAGameMasterWasEarly() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        WorldLoopExtension.runInPass(() -> {
            siege.prepareOwner();
            siege.startSiege();
        });
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(warriorOf(0));

        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE);

        verify(hall).setOwner(known.get(SECOND));
        verify(hall).updateNextSiege();
    }

    /** A date set by a game master comes while the war still runs: it goes on, and its own end stays planned. */
    @Test
    void startSiege_shouldLeaveARunningWarAlone() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        untilTheWarBegins(siege);

        WorldLoopExtension.runInPass(siege::startSiege);
        WorldLoopExtension.passAfter(LENGTH.plusSeconds(1));

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
    }

    @Test
    void war_shouldKeepThePlaceOfTheOwner_whenAGameMasterHasTakenTheHallFromIt() {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        WorldLoopExtension.runInPass(siege::prepareOwner);
        owner = 0;

        WorldLoopExtension.passAfter(UNTIL_THE_SIEGE.plusSeconds(1));
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(warriorOf(0));
        WorldLoopExtension.passAfter(GATHERING.plusSeconds(1));
        dies(warriorOf(0));

        verify(hall).setOwner(known.get(OWNER));
    }

    @Test
    void addAttacker_shouldKeepASixthChallengerOut() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, 1, 2, 3, 4, 5, 6);

        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isEqualTo(5);
        assertThat(WorldLoopExtension.callInPass(
                        () -> siege.registrations().rows().flagWarAttackers()))
                .hasSize(5);
    }

    @ParameterizedTest(name = "clan {0} returns to {1}")
    @CsvSource({"268439200, 0", "268439201, 1", "268439202, 2"})
    void getInnerSpawnLoc_shouldBeTheCampOfTheClan(int clanId, int expected) {
        exists(OWNER);
        owner = OWNER;
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        untilTheWarBegins(siege);
        when(inside.getChallengerSpawns()).thenReturn(List.of(new Location(1, 0, 0), new Location(2, 0, 0)));
        final Player dead = mock(Player.class);
        when(dead.getClanId()).thenReturn(clanId);

        final Location actual = WorldLoopExtension.callInPass(() -> siege.getInnerSpawnLoc(dead));

        assertThat(actual.getX()).isEqualTo(expected);
    }

    /** Those of its clan who are still here may die after it is out. */
    @Test
    void getInnerSpawnLoc_shouldKnowNoCamp_ofAClanThatIsOut() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND, THIRD);
        untilTheWarBegins(siege);
        dies(warriorOf(0));
        final Player dead = mock(Player.class);
        when(dead.getClanId()).thenReturn(FIRST);

        final Location actual = WorldLoopExtension.callInPass(() -> siege.getInnerSpawnLoc(dead));

        assertThat(actual).isNull();
    }

    @Test
    void register_shouldTurnAwayAClanWithAnotherHall_beforeItPays() {
        warOf(War.BANDITS, FIRST);
        exists(SECOND);
        when(known.get(SECOND).getHideoutId()).thenReturn(22);
        when(hall.isRegistering()).thenReturn(true);
        final Player leader = leaderOf(SECOND);

        play.click(leader, War.BANDITS.messenger, "Register wFee");

        assertThat(play.pagesOf(leader)).containsExactly("35437-25.htm");
    }

    @ParameterizedTest(name = "{0}, {1}")
    @CsvSource({
        "BANDITS, Register wFee, 35437-23.htm",
        "BANDITS, Register wQuest, 35437-23.htm",
        "BEASTS, Register wFee, 35627-23.htm",
        "BEASTS, Register wQuest, 35627-23.htm"
    })
    void register_shouldTurnAwayAClanBelowLevel4_beforeItPays(War war, String link, String expected) {
        final ClanHallSiege<?> siege = warOf(war);
        exists(FIRST);
        when(known.get(FIRST).getLevel()).thenReturn(3);
        when(hall.isRegistering()).thenReturn(true);
        final Player leader = leaderOf(FIRST);

        try (MockedStatic<Items> items = mockStatic(Items.class)) {
            items.when(() -> Items.charge(any(), any(Player.class), anyInt(), anyLong(), any()))
                    .thenReturn(true);

            play.click(leader, war.messenger, link);

            items.verifyNoInteractions();
        }

        assertThat(play.pagesOf(leader)).containsExactly(expected);
        assertThat(WorldLoopExtension.<Integer>callInPass(siege::getAttackerCount))
                .isZero();
    }

    /** A restart does not bring it back, but until the end its members are no strangers in the hall. */
    @Test
    void clan_shouldLeaveWhatIsStored_andStayAnAttacker_whenItsWarriorDies() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND, THIRD);
        untilTheWarBegins(siege);

        dies(warriorOf(0));

        final List<UUID> stored =
                WorldLoopExtension.callInPass(() -> siege.registrations().rows().flagWarAttackers().stream()
                        .map(row -> row.id().clanId())
                        .toList());
        assertThat(stored).containsExactly(new UUID(0, SECOND), new UUID(0, THIRD));
        assertThat(WorldLoopExtension.callInPass(() -> siege.checkIsAttacker(known.get(FIRST))))
                .isTrue();
    }

    /** Of two clans one is dissolved in the middle of the war: nobody is left for the other to beat. */
    @Test
    void removeAttacker_shouldEndTheWar_whenOneClanIsLeft() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
        untilTheWarBegins(siege);

        WorldLoopExtension.runInPass(() -> siege.removeAttacker(FIRST));

        verify(hall).setOwner(known.get(SECOND));
    }

    @Test
    void startSiege_shouldBeCancelled_whenOneOfTwoClansIsDissolvedWhileTheGatesAreOpen() {
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);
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
        final ClanHallSiege<?> siege = warOf(War.BANDITS, FIRST, SECOND);

        final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
            siege.removeAttacker(FIRST);
            siege.addAttacker(new SiegeClan(THIRD, SiegeClanType.ATTACKER));
            return siege.registrations().rows().flagWarAttackers().stream()
                    .map(FlagWarAttacker::flagNpcId)
                    .toList();
        });

        assertThat(actual).hasSize(2).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "{0}, warrior chosen: {1}")
    @CsvSource({"BANDITS, false, 35437-11.htm", "BANDITS, true, 35437-13.htm", "BEASTS, true, 35627-13.htm"})
    void registerMember_shouldTellWhetherTheWarriorIsChosen(War war, boolean chosen, String expected) {
        warOf(war, FIRST);
        when(hall.isRegistering()).thenReturn(true);
        final Player member = leaderOf(FIRST);
        if (chosen) {
            play.click(member, war.messenger, "Select_NPC " + (war.firstWarrior + 1));
        }

        play.click(member, war.messenger, "RegisterMember");

        assertThat(play.pagesOf(member)).endsWith(expected);
    }

    @ParameterizedTest(name = "{0}, level {1}")
    @CsvSource({"BANDITS, 5, 35437-23.htm", "BANDITS, 6, 35437-22.htm", "BEASTS, 5, 35627-23.htm"})
    void examine_shouldAskForTheLevelOfTheSetting(War war, int level, String expected) {
        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.CLAN_HALL_SIEGE, "min-clan-level=6")) {
            warOf(war);
            exists(FIRST);
            when(known.get(FIRST).getLevel()).thenReturn(level);
            when(hall.isWaitingBattle()).thenReturn(true);
            final Player leader = leaderOf(FIRST);

            play.click(leader, war.messenger, "CheckQuest");

            assertThat(play.pagesOf(leader)).containsExactly(expected);
        }
    }
}
