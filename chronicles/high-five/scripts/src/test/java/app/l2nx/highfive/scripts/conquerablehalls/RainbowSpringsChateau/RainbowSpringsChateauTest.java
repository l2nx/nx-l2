/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.conquerablehalls.RainbowSpringsChateau;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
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
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** The way from the messenger to the hall is played on the booted server. */
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CLAN_HALL_SIEGE")
class RainbowSpringsChateauTest {
    private static final int COORDINATOR = 35_603;
    private static final int CHEST = 35_593;
    private static final int FIRST_GOURD = 35_588;
    private static final int FIRST_YETI = 35_596;
    private static final int NECTAR = 2240;
    private static final int DRAGON_WATER = 2242;
    private static final int ENRAGED_YETI = 35_592;
    private static final Duration LENGTH = Duration.ofHours(1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final SiegableHall hall = mock(SiegableHall.class);
    private final CHSiegeManager sieges = mock(CHSiegeManager.class);
    private final SiegeZone zone = mock(SiegeZone.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Map<Integer, Clan> known = new LinkedHashMap<>();
    /** What stands in the arenas. */
    private final List<Npc> field = new ArrayList<>();

    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private int owner;
    private SiegeStatus status = SiegeStatus.REGISTERING;
    private ClanHallSiege<?> siege;
    private ScriptPlay play;
    private final Items items = mock(Items.class);

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, sieges);
        bridges.add(mockStatic(World.class));
        when(sieges.getSiegableHall(ClanHallSiege.RAINBOW_SPRINGS)).thenReturn(hall);
        when(sieges.registrationRows(ClanHallSiege.RAINBOW_SPRINGS))
                .thenReturn(RegistrationRows.builder().build());
        when(spawns.spawn(anyInt(), any(Location.class))).thenAnswer(call -> spawned(call.getArgument(0)));
        doAnswer(call -> field.remove(call.<Npc>getArgument(0))).when(spawns).despawn(any());

        when(clans.getClan(anyInt())).thenAnswer(call -> known.get(call.<Integer>getArgument(0)));
        when(hall.getId()).thenReturn(ClanHallSiege.RAINBOW_SPRINGS);
        when(hall.getName()).thenReturn("Rainbow Springs");
        doAnswer(call -> siege = call.getArgument(0)).when(hall).setSiege(any());
        when(hall.getOwnerId()).thenAnswer(_ -> owner);
        when(hall.getSiegeZone()).thenReturn(zone);
        when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
        when(hall.getNextSiegeTime())
                .thenAnswer(_ -> ClockBridge.wallMillis() + Duration.ofDays(14).toMillis());
        when(hall.getSiegeTimeLeft()).thenReturn(LENGTH);
        when(hall.isRegistering()).thenAnswer(_ -> status == SiegeStatus.REGISTERING);
        when(hall.isInSiege()).thenAnswer(_ -> status == SiegeStatus.RUNNING);
        when(hall.isWaitingBattle()).thenAnswer(_ -> status == SiegeStatus.WAITING_BATTLE);
        doAnswer(call -> status = call.getArgument(0)).when(hall).updateSiegeStatus(any());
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

    private void load() {
        play = new ScriptPlay(new RainbowSpringsChateau(
                new HallSieges(sieges), spawns, mock(Speech.class), ScriptPlay.timers(), items));
        play.start();
    }

    private Npc spawned(int npcId) {
        final Npc npc = play.npc(npcId);
        when(npc.isInsideRadius2D(any(), anyInt())).thenReturn(true);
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
        final Player leader = play.player();
        when(leader.getClan()).thenAnswer(_ -> clan(clanId));
        when(leader.isClanLeader()).thenReturn(true);
        when(leader.isOnline()).thenReturn(true);
        return leader;
    }

    /** The clans have the arenas in this order, and four chests each. */
    private void begin(int... clanIds) {
        WorldLoopExtension.runInPass(() -> {
            for (int clanId : clanIds) {
                clan(clanId);
                siege.addAttacker(new SiegeClan(clanId, SiegeClanType.ATTACKER));
            }
            siege.startSiege();
        });
        LOOP.passAfter(Duration.ofSeconds(6));
    }

    private long count(int npcId) {
        return field.stream().filter(npc -> npc.getId() == npcId).count();
    }

    private Attackable first(int npcId) {
        return field.stream()
                .filter(npc -> npc.getId() == npcId)
                .map(Attackable.class::cast)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void siege_shouldEndWithoutAWinner_whenItsTimeIsUp() {
        load();
        begin(1, 2);
        assertThat(status).isEqualTo(SiegeStatus.RUNNING);

        LOOP.passAfter(LENGTH);

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(hall).updateNextSiege();
        verify(hall, never()).setOwner(any());
        assertThat(field).isEmpty();
    }

    /** Neither enemies nor guards: those in the data of the hall are the yetis and the gourds, which come with the games. */
    @Test
    void siege_shouldBeAContest_notAWar() {
        load();
        begin(1, 2);

        verify(hall, never()).updateSiegeZone(true);
        verify(hall, never()).spawnDoor();
        assertThat(List.of(count(FIRST_YETI), count(FIRST_GOURD))).containsOnly(1L);
    }

    @ParameterizedTest(name = "{0} left: goes on {1}")
    @CsvSource({"PT16M, true", "PT15M, false"})
    void siege_shouldGoOnAfterARestart_orLeaveTheHallToItsOwner(Duration left, boolean goesOn) {
        owner = 1;
        clan(1);
        stored(Map.of(2, 50L));
        when(hall.getSiegeBeganAt()).thenReturn(Instant.EPOCH);
        when(hall.getSiegeTimeLeft()).thenReturn(left);

        try (MockedStatic<DomainEvents> _ = mockStatic(DomainEvents.class)) {
            load();
            LOOP.passAfter(Duration.ofMinutes(4));
            assertThat(status).isEqualTo(goesOn ? SiegeStatus.WAITING_BATTLE : SiegeStatus.REGISTERING);
            LOOP.passAfter(Duration.ofMinutes(2));
        }

        assertThat(status).isEqualTo(goesOn ? SiegeStatus.RUNNING : SiegeStatus.REGISTERING);
        assertThat(List.of(count(FIRST_YETI), count(FIRST_YETI + 1))).containsOnly(goesOn ? 1L : 0L);
        verify(hall, never()).free();
    }

    /** By War Decrees. The stored clans get other handles, the key is only the order of their rows. */
    private void stored(Map<Integer, Long> decrees) {
        final List<RainbowSpringsAttacker> rows = new ArrayList<>();
        decrees.forEach((number, count) -> {
            final UUID id = new UUID(0, number);
            clan(WorldLoopExtension.callInPass(() -> registry.handleOf(id)));
            rows.add(new RainbowSpringsAttacker(id, count));
        });
        when(sieges.registrationRows(ClanHallSiege.RAINBOW_SPRINGS))
                .thenReturn(
                        RegistrationRows.builder().rainbowSpringsAttackers(rows).build());
    }

    /** Who waits in an arena already goes home, although no games have begun, also one whose client is still loading. */
    @ParameterizedTest(name = "still loading: {0}, still there: {1}")
    @CsvSource({"false, true", "true, true", "false, false", "true, false"})
    void startSiege_shouldOpenTheRegistrationAgain_whenOneClanIsAlone(boolean loading, boolean there) {
        load();
        final Player leader = leaderOf(1);
        when(leader.isTeleporting()).thenReturn(loading);
        when(zone.isInsideZone(leader)).thenReturn(there);
        partyOf(leader, List.of(leader));
        when(World.getPlayer(leader.getObjectId())).thenReturn(leader);
        WorldLoopExtension.runInPass(() -> {
            clan(1);
            siege.addAttacker(new SiegeClan(1, SiegeClanType.ATTACKER));
            siege.prepareOwner();
        });
        play.click(leader, COORDINATOR, "GoToArena");

        WorldLoopExtension.runInPass(siege::startSiege);

        assertThat(status).isEqualTo(SiegeStatus.REGISTERING);
        verify(hall).updateNextSiege();
        assertThat(field).isEmpty();
        LOOP.passAfter(Duration.ofMinutes(2));
        verify(leader, there ? times(1) : never()).teleToLocation(TeleportWhereType.TOWN);
    }

    /** The other one has paid its War Decrees and may win. */
    @Test
    void siege_shouldBegin_whenOneOfTwoClansIsDissolvedInTheLastHour() {
        load();
        WorldLoopExtension.runInPass(() -> {
            for (int clanId : new int[] {1, 2}) {
                clan(clanId);
                siege.addAttacker(new SiegeClan(clanId, SiegeClanType.ATTACKER));
            }
            siege.prepareOwner();
            siege.removeAttacker(2);
            known.remove(2);
            siege.startSiege();
        });

        assertThat(status).isEqualTo(SiegeStatus.RUNNING);
        play.kill(leaderOf(1), first(FIRST_GOURD));
        verify(hall).setOwner(clan(1));
    }

    /** There are four arenas; the hall has no owner that would take one. */
    @Test
    void siege_shouldLetOnlyTheFourWithTheMostWarDecreesPlay() {
        final Map<Integer, Long> decrees = new LinkedHashMap<>();
        IntStream.rangeClosed(1, 5).forEach(number -> decrees.put(number, number * 10L));
        stored(decrees);
        load();
        final List<Integer> byDecrees = List.copyOf(known.keySet()).reversed();
        assertThat(WorldLoopExtension.callInPass(siege::getAttackerCount)).isEqualTo(5);

        begin();

        assertThat(IntStream.range(0, 4).map(arena -> (int) count(FIRST_YETI + arena)))
                .containsOnly(1);
        final Player richest = leaderOf(byDecrees.getFirst());
        final Player poorest = leaderOf(byDecrees.getLast());
        play.firstTalk(richest, play.npc(FIRST_YETI));
        play.firstTalk(poorest, play.npc(FIRST_YETI));
        assertThat(play.pagesOf(richest)).containsExactly("35596-01.htm");
        assertThat(play.pagesOf(poorest)).containsExactly("35596-06.htm");
    }

    @Test
    void siege_shouldHaveItsYetisAndChests_afterAnEarlierOneWasWon() {
        load();
        begin(1, 2);
        play.kill(leaderOf(1), first(FIRST_GOURD));
        verify(hall).setOwner(clan(1));

        begin(1, 2);

        assertThat(List.of(count(FIRST_YETI), count(FIRST_YETI + 1), count(CHEST)))
                .containsExactly(1L, 1L, 8L);
    }

    @Test
    void chest_shouldComeBackInItsOwnArenaOnly() {
        load();
        begin(1, 2);
        final Attackable opened = first(CHEST);

        field.remove(opened);
        play.kill(leaderOf(1), opened);
        verify(opened).dropItem(any(), anyInt(), anyLong());
        LOOP.passAfter(Duration.ofSeconds(6));

        assertThat(count(CHEST)).isEqualTo(8);
    }

    @Test
    void dragonWater_shouldBringTheGourdOfTheOthers_whichThenIsTheOneToKill() {
        load();
        begin(1, 2);
        final Attackable mine = first(FIRST_GOURD);
        final Attackable theirs = first(FIRST_GOURD + 1);
        final Skill water = mock(Skill.class);
        when(water.getId()).thenReturn(DRAGON_WATER);
        final Player leader = leaderOf(1);

        play.cast(leader, first(FIRST_YETI), water);
        play.kill(leader, mine);
        verify(hall, never()).setOwner(any());
        play.kill(leader, theirs);

        verify(hall).setOwner(clan(1));
    }

    /** One of ten drinks calls one. */
    @Test
    void word_shouldBeOneMessageForAllAtAnArena() {
        final List<ClientPort> ports = List.of(mock(ClientPort.class), mock(ClientPort.class));
        bridges.getLast()
                .when(() -> World.forEachVisibleObjectInRange(any(), eq(Player.class), eq(750), any()))
                .thenAnswer(call -> {
                    for (ClientPort port : ports) {
                        final Player player = mock(Player.class);
                        when(player.getPort()).thenReturn(port);
                        call.<Consumer<Player>>getArgument(3).accept(player);
                    }
                    return null;
                });
        load();
        begin(1, 2);

        LOOP.passAfter(Duration.ofSeconds(10));

        // One for each of the two arenas.
        for (ClientPort port : ports) {
            verify(port, times(2)).emitShared(any());
            verifyNoMoreInteractions(port);
        }
    }

    @Test
    void siege_shouldTakeTheEnragedYetisAlong() {
        load();
        begin(1, 2);
        final Skill nectar = mock(Skill.class);
        when(nectar.getId()).thenReturn(NECTAR);
        final Player leader = leaderOf(1);
        for (int drink = 0; drink < 100; drink++) {
            play.cast(leader, first(FIRST_YETI), nectar);
        }
        assertThat(count(ENRAGED_YETI)).isPositive();

        LOOP.passAfter(LENGTH);

        assertThat(field).isEmpty();
    }

    private static void partyOf(Player leader, List<Player> members) {
        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(5);
        when(leader.getParty()).thenReturn(party);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                .when(party)
                .collectMembers(any());
    }

    @Test
    void arena_shouldLetInTheOwnerOfThisHall_butNoStrangers() {
        load();
        owner = 1;
        when(clan(1).getHideoutId()).thenReturn(ClanHallSiege.RAINBOW_SPRINGS);
        final Player leader = leaderOf(1);
        final Player stranger = leaderOf(2);
        final List<Player> members = new ArrayList<>(List.of(leader, stranger));
        partyOf(leader, members);
        WorldLoopExtension.runInPass(siege::prepareOwner);

        play.click(leader, COORDINATOR, "GoToArena");
        members.remove(stranger);
        play.click(leader, COORDINATOR, "GoToArena");

        assertThat(play.pagesOf(leader)).containsExactly("35603-05.htm");
        verify(leader).teleToLocation(any(Location.class), anyBoolean());
        verify(stranger, never()).teleToLocation(any(Location.class), anyBoolean());
    }

    /** The level that lets a clan into the arena later, so that nobody pays for a game it cannot play. */
    @Test
    void register_shouldRefuseAClanBelowTheLevelOfTheSetting_beforeItPays() {
        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.CLAN_HALL_SIEGE, "min-clan-level=6")) {
            load();
            when(clan(1).getMembersCount()).thenReturn(5);
            final Player leader = leaderOf(1);

            play.click(leader, 35_604, "Register");

            assertThat(play.pagesOf(leader)).containsExactly("35604-08.htm");
            verifyNoInteractions(items);
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> siege.checkIsAttacker(clan(1))))
                    .isFalse();
        }
    }
}
