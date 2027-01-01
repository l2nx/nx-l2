/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegeScheduleData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeTest {
    private static final int CASTLE_ID = 3;
    private static final int OWNER = 268_435_456;
    private static final int ATTACKER = 268_435_457;
    private static final int DEFENDER = 268_435_458;
    private static final int PENDING = 268_435_459;
    private static final int UNREGISTERED = 268_435_460;

    private final Castle castle = mock(Castle.class);
    private final SiegeManager sieges = mock(SiegeManager.class);
    private final Map<Integer, SiegeClanType> registered = new LinkedHashMap<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private Siege siege;

    @BeforeEach
    void loadSiege() {
        bind(SiegeScheduleData.class, SiegeScheduleData::getInstance, mock(SiegeScheduleData.class));
        bind(SiegeManager.class, SiegeManager::getInstance, sieges);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        when(castle.getOwnerId()).thenReturn(OWNER);
        registered.put(ATTACKER, SiegeClanType.ATTACKER);
        registered.put(DEFENDER, SiegeClanType.DEFENDER);
        registered.put(PENDING, SiegeClanType.DEFENDER_PENDING);
        when(sieges.getSiegeClans(CASTLE_ID)).thenReturn(registered);
        siege = WorldLoopExtension.callInPass(() -> {
            final Siege loaded = new Siege(castle);
            loaded.removeSiegeClan(UNREGISTERED);
            return loaded;
        });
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

    private List<Integer> sideClanIds() {
        return WorldLoopExtension.callInPass(
                () -> Stream.of(siege.getAttackerClans(), siege.getDefenderClans(), siege.getDefenderWaitingClans())
                        .flatMap(Collection::stream)
                        .map(SiegeClan::getClanId)
                        .toList());
    }

    @Test
    void isUnderWay_shouldCountTheSiegeTheServerWentDownIn_beforeItGoesOn() {
        assertThat(WorldLoopExtension.callInPass(siege::isUnderWay)).isFalse();

        when(sieges.getInterrupted(CASTLE_ID)).thenReturn(mock(InterruptedSiege.class));

        assertThat(WorldLoopExtension.callInPass(siege::isUnderWay)).isTrue();
        assertThat(WorldLoopExtension.callInPass(siege::isInProgress)).isFalse();
    }

    @Nested
    class RemoveDissolvedClan {
        @ParameterizedTest(name = "clan {0}")
        @ValueSource(ints = {OWNER, ATTACKER, DEFENDER, PENDING})
        void removeDissolvedClan_shouldDropClanFromItsSideOnly(int clanId) {
            final List<Integer> expected = new ArrayList<>(List.of(OWNER, ATTACKER, DEFENDER, PENDING));
            expected.remove(Integer.valueOf(clanId));
            assertThat(sideClanIds()).containsExactlyInAnyOrder(OWNER, ATTACKER, DEFENDER, PENDING);

            WorldLoopExtension.runInPass(() -> siege.removeDissolvedClan(clanId));

            assertThat(sideClanIds()).containsExactlyInAnyOrderElementsOf(expected);
        }

        @Test
        void removeDissolvedClan_shouldDropTheClansRegistration() {
            WorldLoopExtension.runInPass(() -> siege.removeDissolvedClan(ATTACKER));

            verify(sieges).deleteSiegeClan(CASTLE_ID, ATTACKER);
        }
    }

    /** By a game master, whose word needs no other. */
    @Nested
    class RegisterDefender {
        private final Player leader = mock(Player.class);
        private final Clan clan = mock(Clan.class);

        @BeforeEach
        void theLeaderOfAClan() {
            when(leader.getClan()).thenReturn(clan);
            when(sieges.getDefenderMaxClans()).thenReturn(500);
        }

        @Test
        void registerDefender_shouldPutANewClanOnTheSide() {
            when(clan.getId()).thenReturn(UNREGISTERED);
            when(sieges.saveSiegeClan(CASTLE_ID, UNREGISTERED, SiegeClanType.DEFENDER))
                    .thenReturn(true);

            WorldLoopExtension.runInPass(() -> siege.registerDefender(leader, true));

            assertThat(sides())
                    .containsExactly(
                            "attack [" + ATTACKER + "]",
                            "defend " + List.of(OWNER, DEFENDER, UNREGISTERED),
                            "wait [" + PENDING + "]");
        }

        @Test
        void registerDefender_shouldTakeAClanThatWaitsForTheOwner_andLeaveItNowhereElse() {
            final ClanTable clans = mock(ClanTable.class);
            bind(ClanTable.class, ClanTable::getInstance, clans);
            when(clans.getClan(PENDING)).thenReturn(clan);
            when(clan.getId()).thenReturn(PENDING);
            when(sieges.checkIsRegistered(clan, CASTLE_ID)).thenReturn(true);
            when(sieges.updateSiegeClanSide(CASTLE_ID, PENDING, SiegeClanType.DEFENDER))
                    .thenAnswer(_ -> {
                        registered.put(PENDING, SiegeClanType.DEFENDER);
                        return true;
                    });

            WorldLoopExtension.runInPass(() -> siege.registerDefender(leader, true));

            assertThat(sides())
                    .containsExactly(
                            "attack [" + ATTACKER + "]", "defend " + List.of(OWNER, DEFENDER, PENDING), "wait []");
        }

        @ParameterizedTest(name = "clan {0}")
        @ValueSource(ints = {ATTACKER, DEFENDER})
        void registerDefender_shouldLeaveAClanThatHasASideWhereItIs(int clanId) {
            final List<String> before = sides();
            when(clan.getId()).thenReturn(clanId);
            when(sieges.checkIsRegistered(clan, CASTLE_ID)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> siege.registerDefender(leader, true));

            assertThat(sides()).isEqualTo(before);
            verify(leader).tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_A_CASTLE_SIEGE);
        }

        private List<String> sides() {
            return WorldLoopExtension.callInPass(() -> List.of(
                    "attack " + ids(siege.getAttackerClans()),
                    "defend " + ids(siege.getDefenderClans()),
                    "wait " + ids(siege.getDefenderWaitingClans())));
        }

        private static List<Integer> ids(Collection<SiegeClan> clans) {
            return clans.stream().map(SiegeClan::getClanId).toList();
        }
    }

    @Nested
    class RemoveSiegeClan {
        private final Player officer = mock(Player.class);

        @BeforeEach
        void anOfficerOfAnAttacker() {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(ATTACKER);
            when(officer.getClan()).thenReturn(clan);
            when(sieges.checkIsRegistered(clan, CASTLE_ID)).thenReturn(true);
        }

        @ParameterizedTest(name = "registration over {0}, siege in progress {1}")
        @CsvSource({"false, false, 1", "true, false, 0", "false, true, 0"})
        void removeSiegeClan_shouldCancel_onlyWhileClansRegister(boolean over, boolean inProgress, int cancelled) {
            siege.registrationOver = over;
            siege.inProgress = inProgress;

            WorldLoopExtension.runInPass(() -> siege.removeSiegeClan(officer));

            verify(sieges, times(cancelled)).deleteSiegeClan(CASTLE_ID, ATTACKER);
        }
    }

    @Nested
    class GetAttackerClans {
        @Test
        void getAttackerClans_shouldKeepTheLoadOrder() {
            final List<Integer> clanIds = List.of(268_435_470, 268_435_461, 268_435_490, 268_435_465, 268_435_480);
            final Map<Integer, SiegeClanType> registered = new LinkedHashMap<>();
            clanIds.forEach(clanId -> registered.put(clanId, SiegeClanType.ATTACKER));
            when(sieges.getSiegeClans(CASTLE_ID)).thenReturn(registered);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final Siege loaded = new Siege(castle);
                loaded.removeSiegeClan(UNREGISTERED);
                return loaded.getAttackerClans().stream()
                        .map(SiegeClan::getClanId)
                        .toList();
            });

            assertThat(actual).isEqualTo(clanIds);
        }

        @Test
        void getAttackerClans_shouldReturnACopy_whenTheClanIsRemovedAfterwards() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final Collection<SiegeClan> attackers = siege.getAttackerClans();
                siege.removeDissolvedClan(ATTACKER);
                return attackers.stream().map(SiegeClan::getClanId).toList();
            });

            assertThat(actual).containsExactly(ATTACKER);
        }

        @Test
        void getAttackerClans_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> siege.getAttackerClans().clear()))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class ScheduleEndSiegeTask {
        private final Clan clan = mock(Clan.class);

        @BeforeEach
        void aSiegeThatHasJustBegun() {
            final ClanTable clans = mock(ClanTable.class);
            when(clans.getClan(ATTACKER)).thenReturn(clan);
            when(clans.getClan(OWNER)).thenReturn(mock(Clan.class));
            when(clans.getClan(DEFENDER)).thenReturn(mock(Clan.class));
            bind(ClanTable.class, ClanTable::getInstance, clans);
            bind(MercTicketManager.class, MercTicketManager::getInstance, mock(MercTicketManager.class));
            bind(EventDispatcher.class, EventDispatcher::getInstance, mock(EventDispatcher.class));
            final SiegeZone zone = mock(SiegeZone.class);
            when(zone.getPlayersInside()).thenReturn(ObjectLists.emptyList());
            when(castle.getZone()).thenReturn(zone);
            when(castle.getSiegeDate()).thenReturn(Calendar.getInstance());
            when(sieges.getSiegeLength()).thenReturn(Duration.ZERO);
        }

        @AfterEach
        void forgetTheSiege() {
            // Its timer stays on the loop, which is that of all tests here.
            siege.inProgress = false;
            WorldLoopExtension.runInPass(() -> SiegeSides.ended(CASTLE_ID));
        }

        @ParameterizedTest(name = "{0} ms left: {1} {2}")
        @CsvSource({
            "7199000, S1_HOUR_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 2",
            "10799000, S1_HOUR_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 3",
            "5399000, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 90",
            "4979000, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 83",
            "3600001, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 60",
            "3599960, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 60",
            "600001, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 10",
            "599960, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 10",
            "300001, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 5",
            "299960, S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION, 5",
            "10001, THIS_CASTLE_SIEGE_WILL_END_IN_S1_SECOND_S, 10",
            "9960, THIS_CASTLE_SIEGE_WILL_END_IN_S1_SECOND_S, 10"
        })
        void run_shouldTellTheTimeThatIsLeft(long left, MessageKey message, int number) {
            WorldLoopExtension.runInPass(() -> {
                siege.startSiege();
                clearInvocations(clan);
                when(sieges.getSiegeLength()).thenReturn(Duration.ofMillis(left));

                siege.new ScheduleEndSiegeTask(castle).run();
            });

            verify(clan)
                    .broadcastToOnlineMembers(
                            MessageShown.builder(message).number(number).build());
            verifyNoMoreInteractions(clan);
        }

        @Test
        void run_shouldTellEachStepOnce_whenASiegeThatEndedEarlyIsFollowedByAnother() {
            when(castle.getPersistentId()).thenReturn(EntityIds.next());
            when(castle.getName()).thenReturn("castle");
            when(castle.getSiege()).thenReturn(siege);
            when(castle.isTimeRegistrationOver()).thenReturn(true);
            when(sieges.getSiegeLength()).thenReturn(Duration.ofMinutes(5));
            final List<MessageShown> told = new ArrayList<>();
            doAnswer(call -> told.add(call.getArgument(0))).when(clan).broadcastToOnlineMembers(any());

            WorldLoopExtension.runInPass(siege::startSiege);
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            WorldLoopExtension.runInPass(siege::endSiege);
            told.clear();

            WorldLoopExtension.runInPass(() -> {
                siege.startAutoTask();
                siege.startSiege();
            });
            for (int seconds = 0; seconds < 300; seconds++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }

            assertThat(siege.inProgress).isFalse();
            assertThat(told)
                    .filteredOn(message -> List.of(
                                    MessageKey.S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION,
                                    MessageKey.THIS_CASTLE_SIEGE_WILL_END_IN_S1_SECOND_S)
                            .contains(message.key()))
                    .containsExactly(
                            MessageShown.builder(MessageKey.S1_MINUTE_S_UNTIL_CASTLE_SIEGE_CONCLUSION)
                                    .number(5)
                                    .build(),
                            MessageShown.builder(MessageKey.THIS_CASTLE_SIEGE_WILL_END_IN_S1_SECOND_S)
                                    .number(10)
                                    .build());
        }
    }
}
