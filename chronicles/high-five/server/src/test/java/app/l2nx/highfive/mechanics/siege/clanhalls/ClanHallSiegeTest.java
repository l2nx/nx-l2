/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.pvp.PvpFlagWatch;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import app.l2nx.highfive.siege.SiegeNews;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("PvpConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallSiegeTest {
    private static final int HALL_ID = 35;

    private final SiegableHall hall = mock(SiegableHall.class);
    private final CHSiegeManager halls = mock(CHSiegeManager.class);
    private MockedStatic<CHSiegeManager> siegeManager;
    private int flagTime;

    @BeforeEach
    void setUp() {
        siegeManager = mockStatic(CHSiegeManager.class);
        siegeManager.when(CHSiegeManager::getInstance).thenReturn(halls);
        when(hall.getName()).thenReturn("Bandit Stronghold");
        flagTime = PvpConfig.PVP_NORMAL_TIME;
        PvpConfig.PVP_NORMAL_TIME = 120_000;
    }

    @AfterEach
    void tearDown() {
        PvpConfig.PVP_NORMAL_TIME = flagTime;
        siegeManager.close();
    }

    @Nested
    class NextSiege {
        private static final Duration UNTIL_THE_SIEGE = Duration.ofDays(2);
        private static final Duration OWNER_PREPARED_BEFORE = Duration.ofHours(1);

        @ParameterizedTest(name = "{0}")
        @MethodSource("reschedules")
        void reschedule_shouldPrepareTheOwnerAnHourBeforeTheNextSiege(Consumer<Engine> reschedule) {
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            final long siegeAt = now + UNTIL_THE_SIEGE.toMillis();
            when(hall.getNextSiegeTime()).thenReturn(siegeAt);
            final Calendar siegeDate = Calendar.getInstance();
            siegeDate.setTimeInMillis(siegeAt);
            when(hall.getSiegeDate()).thenReturn(siegeDate);
            final Engine engine = WorldLoopExtension.callInPass(() -> new Engine(hall));

            WorldLoopExtension.runInPass(() -> reschedule.accept(engine));
            WorldLoopExtension.passAfter(
                    UNTIL_THE_SIEGE.minus(OWNER_PREPARED_BEFORE).minusSeconds(1));
            final int beforeTheHour = engine.prepared;
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(List.of(beforeTheHour, engine.prepared)).containsExactly(0, 1);
        }

        @Test
        void startSiege_shouldOpenTheRegistration_whenNobodyAttacks() {
            when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
            final Engine engine = WorldLoopExtension.callInPass(() -> new Engine(hall));

            WorldLoopExtension.runInPass(engine::startSiege);

            verify(hall).updateSiegeStatus(SiegeStatus.REGISTERING);
        }

        static Stream<Named<Consumer<Engine>>> reschedules() {
            return Stream.of(
                    Named.of("a siege cancelled for lack of attackers", Engine::startSiege),
                    Named.of("an admin update of the siege date", Engine::updateSiege));
        }
    }

    @Nested
    class Restart {
        private final IdentityRegistry registry =
                new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        private final UUID attackerId = EntityIds.next();
        private final int attacker = registry.handleOf(attackerId);
        private final List<SiegeNews> news = new ArrayList<>();
        private MockedStatic<DomainEvents> events;
        private MockedStatic<ClanTable> clanTable;
        private Engine engine;

        @BeforeEach
        void hallInASiege() {
            clanTable = mockStatic(ClanTable.class);
            clanTable.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
            events = mockStatic(DomainEvents.class);
            events.when(() -> DomainEvents.publish(any(SiegeNews.class)))
                    .thenAnswer(call -> news.add(call.getArgument(0)));
            when(hall.getId()).thenReturn(HALL_ID);
            when(hall.getOwnerId()).thenReturn(0);
            when(hall.getSiegeZone()).thenReturn(mock(SiegeZone.class));
            when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
            when(hall.getNextSiegeTime()).thenReturn(Long.MAX_VALUE / 2);
            when(hall.getSiegeBeganAt()).thenReturn(ClockBridgeExtension.WALL_START);
            new IdManager(registry);
            when(halls.registrationRows(HALL_ID))
                    .thenReturn(RegistrationRows.builder()
                            .attackers(List.of(
                                    new ClanHallSiegeAttacker(new ClanHallSiegeAttacker.Key(HALL_ID, attackerId))))
                            .build());
            engine = WorldLoopExtension.callInPass(() -> {
                final Engine loaded = new Engine(hall);
                ReflectionTestUtils.setField(loaded, "guards", List.of());
                return loaded;
            });
        }

        @AfterEach
        void release() {
            WorldLoopExtension.runInPass(() -> SiegeSides.ended(HALL_ID));
            events.close();
            clanTable.close();
        }

        private void start(Duration left) {
            when(hall.getSiegeTimeLeft()).thenReturn(left);
            WorldLoopExtension.runInPass(engine::load);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }

        @Test
        void siege_shouldGoOnUntilItsUsualEnd() {
            start(Duration.ofMinutes(10));

            verify(hall).updateSiegeStatus(SiegeStatus.RUNNING);
            assertThat(news).singleElement().satisfies(told -> {
                assertThat(told.clanIds()).containsExactly(attacker);
                assertThat(told.messages())
                        .containsExactly(ServerTextShown.builder(ServerText.CLAN_HALL_SIEGE_BEGINS_ANEW)
                                .text("Bandit Stronghold")
                                .build());
            });
            WorldLoopExtension.passAfter(Duration.ofMinutes(9));
            verify(hall, never()).updateNextSiege();

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            verify(hall).updateNextSiege();
            verify(hall).updateSiegeStatus(SiegeStatus.REGISTERING);
        }

        @Test
        void siege_shouldEndOnce_whenItsTimePassedMeanwhile() {
            start(Duration.ofMinutes(-10));

            verify(hall, never()).updateSiegeStatus(SiegeStatus.RUNNING);
            verify(hall).updateSiegeStatus(SiegeStatus.REGISTERING);
            verify(hall).updateNextSiege();
            verify(hall, never()).setOwner(any());
            assertThat(news)
                    .singleElement()
                    .satisfies(told -> assertThat(told.messages()).hasSize(2));
        }

        @ParameterizedTest(name = "{0} before the siege: it begins after {1}")
        @CsvSource({"PT30M, PT30M", "PT2M, PT5M", "PT-20M, PT5M"})
        void siege_shouldTakePlace_whenItIsLessThanAnHourAhead(Duration untilTheSiege, Duration begins) {
            when(hall.getSiegeBeganAt()).thenReturn(null);
            when(hall.getSiegeTimeLeft()).thenReturn(Duration.ofHours(1));
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            when(hall.getNextSiegeTime()).thenReturn(now + untilTheSiege.toMillis());
            engine.preparesTheOwner = true;

            WorldLoopExtension.runInPass(engine::load);
            // The registration is over at once.
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(begins.minusSeconds(5));
            verify(hall, never()).updateSiegeStatus(SiegeStatus.RUNNING);
            WorldLoopExtension.passAfter(Duration.ofSeconds(10));

            verify(hall).updateSiegeStatus(SiegeStatus.RUNNING);
        }
    }

    @Nested
    class WhoIsInside {
        private static final int ATTACKER = 268_435_457;

        private final Player player = mock(Player.class);
        private final SiegeZone zone = mock(SiegeZone.class);
        private final Clan clan = mock(Clan.class);
        private MockedStatic<ClanTable> clanTable;
        private Engine engine;

        @BeforeEach
        void register() {
            when(player.changedState(ReplicationLane.RELATIONS)).thenReturn(new ChangedState());
            when(player.getClan()).thenReturn(clan);
            when(clan.getId()).thenReturn(ATTACKER);
            final ClanTable clans = mock(ClanTable.class);
            when(clans.getClan(ATTACKER)).thenReturn(clan);
            when(clan.getOnlineMembers(0)).thenReturn(List.of(player));
            clanTable = mockStatic(ClanTable.class);
            clanTable.when(ClanTable::getInstance).thenReturn(clans);
            when(hall.getId()).thenReturn(HALL_ID);
            when(hall.getSiegeZone()).thenReturn(zone);
            when(hall.getSiegeTimeLeft()).thenReturn(Duration.ofHours(1));
            when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
            doCallRealMethod().when(hall).updateSiegeZone(anyBoolean());
            engine = WorldLoopExtension.callInPass(() -> {
                final Engine loaded = new Engine(hall);
                ReflectionTestUtils.setField(loaded, "guards", List.of());
                loaded.addAttacker(new SiegeClan(ATTACKER, SiegeClanType.ATTACKER));
                return loaded;
            });
        }

        @AfterEach
        void releaseClans() {
            WorldLoopExtension.runInPass(() -> SiegeSides.ended(HALL_ID));
            clanTable.close();
        }

        @Test
        void startSiege_shouldTellTheZone_afterTheAttackersHaveTheirSide() {
            final List<SiegeSide> sides = new ArrayList<>();
            doAnswer(_ -> sides.add(SiegeSides.of(player, HALL_ID))).when(zone).updateZoneStatusForCharactersInside();

            WorldLoopExtension.runInPass(engine::startSiege);

            assertThat(sides).containsExactly(SiegeSide.ATTACKER);
            final InOrder order = inOrder(zone);
            order.verify(zone).setActive(true);
            order.verify(zone).updateZoneStatusForCharactersInside();
        }

        @Test
        void battle_shouldBeThere_onlyWhileTheSiegeGoesOn() {
            final List<Object> battles = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> engine.battle().ifPresent(battles::add));
            assertThat(battles).as("before the siege").isEmpty();

            for (int siege = 0; siege < 2; siege++) {
                WorldLoopExtension.runInPass(engine::startSiege);
                WorldLoopExtension.runInPass(() -> engine.battle().ifPresent(battles::add));
                WorldLoopExtension.runInPass(engine::endInADraw);
                WorldLoopExtension.runInPass(() -> engine.battle().ifPresent(battles::add));
                WorldLoopExtension.runInPass(() -> engine.addAttacker(new SiegeClan(ATTACKER, SiegeClanType.ATTACKER)));
            }

            assertThat(battles).as("one for each siege").hasSize(2).doesNotHaveDuplicates();
        }

        /** Hundreds may stand there: they are flagged one by one, and each before the zone lets it go. */
        @Test
        void endSiege_shouldFlagWhoStandsThere_inTurns() {
            WorldLoopExtension.runInPass(engine::startSiege);
            when(zone.getPlayersInside()).thenReturn(List.of(player));
            clearInvocations(player);

            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(engine::endSiege);
                assertThat(WorldLoopExtension.<Byte>callInPass(() -> PvpFlag.of(player)))
                        .isZero();
                work.end();
            }

            assertThat(WorldLoopExtension.<Byte>callInPass(() -> PvpFlag.of(player)))
                    .isOne();
            // The next look at the flags does not take it off whoever stands still.
            WorldLoopExtension.runInPass(() -> PvpFlagWatch.getInstance().run());
            assertThat(WorldLoopExtension.<Byte>callInPass(() -> PvpFlag.of(player)))
                    .isOne();
        }

        /** The last clan of a battle may be told that the others are gone while the siege ends without a winner. */
        @Test
        void endInADraw_shouldNotBecomeAVictory_byWhatHasWaitedForItsTurn() {
            doAnswer(_ -> {
                        Parting.sendAway(List.of(), _ -> true, _ -> {});
                        return null;
                    })
                    .when(hall)
                    .banishForeigners();
            WorldLoopExtension.runInPass(engine::startSiege);

            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.loop()
                            .schedule(engine::endInADraw, BusyMassWork.UNTIL_THE_END.toMillis(), TimeUnit.MILLISECONDS);
                    MassWork.run(Kind.CROWD, () -> engine.battle().ifPresent(_ -> engine.wonBy(clan)));
                });
                work.end();
            }

            verify(hall, never()).setOwner(any());
            verify(hall).updateNextSiege();
        }

        @Test
        void endSiege_shouldLeaveNobodyInTheSiege() {
            WorldLoopExtension.runInPass(engine::startSiege);
            clearInvocations(player, zone);

            WorldLoopExtension.runInPass(engine::endSiege);

            final InOrder order = inOrder(zone);
            order.verify(zone).setActive(false);
            order.verify(zone).updateZoneStatusForCharactersInside();
            assertThat(WorldLoopExtension.callInPass(() -> SiegeSides.shown(player)))
                    .isNull();
        }
    }

    @Nested
    class JoinFor {
        /** A stop of the server between the two would leave a clan that has paid and is not registered. */
        @ParameterizedTest(name = "paid: {0}")
        @ValueSource(booleans = {true, false})
        void joinFor_shouldSaveThePaymentWithTheClan(boolean paid) {
            final UUID hallId = EntityIds.next();
            final UUID payerId = EntityIds.next();
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(7);
            when(hall.getPersistentId()).thenReturn(hallId);
            final Engine engine = WorldLoopExtension.callInPass(() -> new Engine(hall));

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> List.of(
                    engine.joinFor(clan, () -> {
                        WorldPartition.writeBehind().join(payerId);
                        return paid;
                    }),
                    engine.checkIsAttacker(clan),
                    WorldPartition.writeBehind().isLinked(payerId)
                            && WorldPartition.writeBehind().isLinked(hallId)));

            assertThat(actual).containsExactly(paid, paid, paid);
        }
    }

    /** A stop of the server between the two would leave a clan that has its money back and still takes part. */
    @Test
    void withdraw_shouldSaveTheRefundWithTheWithdrawal() {
        final UUID hallId = EntityIds.next();
        final UUID payerId = EntityIds.next();
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(7);
        when(hall.getPersistentId()).thenReturn(hallId);
        final Engine engine = WorldLoopExtension.callInPass(() -> new Engine(hall));

        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
            engine.addAttacker(new SiegeClan(7, SiegeClanType.ATTACKER));
            engine.withdraw(clan, () -> WorldPartition.writeBehind().join(payerId));
            return List.of(
                    engine.checkIsAttacker(clan),
                    WorldPartition.writeBehind().isLinked(payerId),
                    WorldPartition.writeBehind().isLinked(hallId));
        });

        assertThat(actual).containsExactly(false, true, true);
    }

    @Nested
    class Winner {
        @ParameterizedTest(name = "a clan that owns hall {0}: {1}")
        @CsvSource({"0, true", "35, true", "22, false"})
        void endSiege_shouldGiveTheHall_onlyToAClanWithoutAnother(int owned, boolean gets) {
            final Clan clan = mock(Clan.class);
            when(clan.getName()).thenReturn("Winners");
            when(clan.getHideoutId()).thenReturn(owned);
            when(hall.getId()).thenReturn(HALL_ID);
            when(hall.getSiegeZone()).thenReturn(mock(SiegeZone.class));
            when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
            final Engine engine = WorldLoopExtension.callInPass(() -> new Engine(hall));

            WorldLoopExtension.runInPass(() -> engine.wonBy(clan));

            verify(hall, times(gets ? 1 : 0)).setOwner(clan);
        }
    }

    static class Fight implements HallBattle {}

    static class Engine extends ClanHallSiege<Fight> {
        int prepared;
        boolean preparesTheOwner;

        Engine(SiegableHall hall) {
            super(hall, HallSiegeKind.STORM, new PlainRegistrations(HALL_ID), Fight::new);
        }

        @Override
        public void prepareOwner() {
            prepared++;
            if (preparesTheOwner) {
                super.prepareOwner();
            }
        }
    }
}
