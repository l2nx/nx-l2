/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallSiegeEngineTest {
    private static final int HALL_ID = 35;

    private final SiegableHall hall = mock(SiegableHall.class);
    private MockedStatic<ScriptManager> scriptManager;
    private MockedStatic<CHSiegeManager> siegeManager;

    @BeforeEach
    void setUp() {
        scriptManager = mockStatic(ScriptManager.class);
        scriptManager.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        final CHSiegeManager halls = mock(CHSiegeManager.class);
        when(halls.getSiegableHall(HALL_ID)).thenReturn(hall);
        siegeManager = mockStatic(CHSiegeManager.class);
        siegeManager.when(CHSiegeManager::getInstance).thenReturn(halls);
        when(hall.getName()).thenReturn("Bandit Stronghold");
    }

    @AfterEach
    void tearDown() {
        siegeManager.close();
        scriptManager.close();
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
            final Engine engine = WorldLoopExtension.callInPass(Engine::new);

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
            final Engine engine = WorldLoopExtension.callInPass(Engine::new);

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
            when(hall.getSiegeLength()).thenReturn(Duration.ofHours(1).toMillis());
            when(hall.getSiegeDate()).thenReturn(Calendar.getInstance());
            doCallRealMethod().when(hall).updateSiegeZone(anyBoolean());
            engine = WorldLoopExtension.callInPass(() -> {
                final Engine loaded = new Engine();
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
            final Engine engine = WorldLoopExtension.callInPass(Engine::new);
            engine.winner = clan;
            engine.missionAccomplished = true;

            WorldLoopExtension.runInPass(engine::endSiege);

            verify(hall, times(gets ? 1 : 0)).setOwner(clan);
        }
    }

    static class Engine extends ClanHallSiegeEngine {
        int prepared;
        Clan winner;

        Engine() {
            super(HALL_ID);
        }

        @Override
        public void prepareOwner() {
            prepared++;
        }

        @Override
        public Clan getWinner() {
            return winner;
        }
    }
}
