/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.SiegableHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegableHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.PlainRegistrations;
import app.l2nx.highfive.mechanics.siege.clanhalls.RegistrationRows;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeRegistrations;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.repository.residence.SiegableClanHallStateRepository;
import app.l2nx.highfive.repository.siege.ClanHallSiegeAttackerRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerMemberRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerRepository;
import app.l2nx.highfive.repository.siege.RainbowSpringsAttackerRepository;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import app.l2nx.highfive.repository.siege.model.RainbowSpringsAttacker;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * Every table of a siegable hall's aggregate, Rainbow Springs Chateau's for the one table only it has: what memory
 * holds after a change is what the database holds after a save.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallSiegeAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int HALL = ClanHallSiege.RAINBOW_SPRINGS;
    private static final int OTHER_HALL = ClanHallSiege.DEVASTATED_CASTLE;
    private static final int FLAG = 35_422;
    private static final int ALLY = 35_428;
    private static final long RATE = 86_400_000L;

    private final SiegableClanHallStateRepository stateRows = DATA.repository(SiegableClanHallStateRepository.class);
    private final ClanHallFunctionRepository functionRows = DATA.repository(ClanHallFunctionRepository.class);
    private final ClanHallSiegeAttackerRepository attackerRows = DATA.repository(ClanHallSiegeAttackerRepository.class);
    private final FlagWarAttackerRepository flagWarRows = DATA.repository(FlagWarAttackerRepository.class);
    private final FlagWarAttackerMemberRepository memberRows = DATA.repository(FlagWarAttackerMemberRepository.class);
    private final RainbowSpringsAttackerRepository rainbowRows =
            DATA.repository(RainbowSpringsAttackerRepository.class);
    private final CHSiegeManager manager = new CHSiegeManager(
            stateRows, functionRows, attackerRows, flagWarRows, memberRows, rainbowRows, DATA.template());
    private final ClanTable clans = mock(ClanTable.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final SiegableHallData halls = mock(SiegableHallData.class);
    private final Clan owner = mock(Clan.class);

    private UUID attackerId;
    private UUID memberId;
    private SiegableHall hall;
    private final TestRegistrations siege = new TestRegistrations();

    /** Registrations that hold every table those of a hall may hold, as the flag war and Rainbow Springs do. */
    private static final class TestRegistrations implements SiegeRegistrations {
        final PlainRegistrations clans = new PlainRegistrations(HALL);
        final List<FlagWarAttacker> flagWar = new ArrayList<>();
        final List<FlagWarAttackerMember> members = new ArrayList<>();
        final List<RainbowSpringsAttacker> rainbow = new ArrayList<>();

        @Override
        public Collection<SiegeClan> attackers() {
            return clans.attackers();
        }

        @Override
        public SiegeClan attacker(int clanId) {
            return clans.attacker(clanId);
        }

        @Override
        public void add(SiegeClan clan) {
            clans.add(clan);
        }

        @Override
        public void remove(int clanId) {
            clans.remove(clanId);
        }

        @Override
        public void clear() {
            clans.clear();
        }

        @Override
        public RegistrationRows rows() {
            return clans.rows().toBuilder()
                    .flagWarAttackers(flagWar)
                    .flagWarMembers(members)
                    .rainbowSpringsAttackers(rainbow)
                    .build();
        }

        @Override
        public void load(RegistrationRows rows) {
            clans.load(rows);
            flagWar.addAll(rows.flagWarAttackers());
            members.addAll(rows.flagWarMembers());
            rainbow.addAll(rows.rainbowSpringsAttackers());
        }
    }

    @BeforeEach
    void storeHall() {
        new IdManager(registry);
        new ClanHallTable(
                mock(ClanHallStateRepository.class),
                mock(ClanHallFunctionRepository.class),
                mock(JdbcAggregateOperations.class));
        final UUID ownerId = insertClan();
        attackerId = insertClan();
        memberId = insertCharacter();
        when(owner.getId()).thenReturn(registry.handleOf(ownerId));
        when(owner.getPersistentId()).thenReturn(ownerId);
        doCallRealMethod().when(owner).saveWithResidence(any());
        when(clans.getClan(registry.handleOf(ownerId))).thenReturn(owner);
        when(clans.findPersistentId(anyInt())).thenAnswer(call -> registry.findId(call.getArgument(0)));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(halls.getHalls()).thenReturn(List.of(template(HALL)));
        bind(SiegableHallData.class, SiegableHallData::getInstance, halls);
        when(zones.getZoneByResidenceId(HALL, SiegeZone.class)).thenReturn(mock(SiegeZone.class));
        bind(ZoneManager.class, ZoneManager::getInstance, zones);
        bind(ScriptManager.class, ScriptManager::getInstance, mock(ScriptManager.class));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM siegable_clan_hall_states WHERE clan_hall_id = ?")
                .param(HALL)
                .update();
        JDBC.sql("DELETE FROM clan_hall_functions WHERE clan_hall_id = ?")
                .param(HALL)
                .update();
        JDBC.sql("DELETE FROM clan_hall_siege_attackers WHERE clan_hall_id = ?")
                .param(HALL)
                .update();
        JDBC.sql("DELETE FROM siegable_hall_flag_war_attackers WHERE clan_hall_id = ?")
                .param(HALL)
                .update();
        JDBC.sql("DELETE FROM rainbow_springs_attackers").update();
        // The siege and the paid periods are after the test clock: nothing falls due while the test runs.
        JDBC.sql("INSERT INTO siegable_clan_hall_states (clan_hall_id, owner_clan_id, next_siege_at) VALUES (?, ?, ?)")
                .params(HALL, ownerId, JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("""
            INSERT INTO clan_hall_functions (clan_hall_id, function_type, function_level, lease, rate_ms, ends_at)
            VALUES (?, 1, 1, 100, ?, ?), (?, 3, 1, 100, ?, ?)\
            """)
                .params(HALL, RATE, JdbcTimes.utc(NOW), HALL, RATE, JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("INSERT INTO clan_hall_siege_attackers (clan_hall_id, clan_id) VALUES (?, ?)")
                .params(HALL, attackerId)
                .update();
        JDBC.sql("""
            INSERT INTO siegable_hall_flag_war_attackers (clan_hall_id, clan_id, flag_npc_id) VALUES (?, ?, ?)\
            """).params(HALL, attackerId, FLAG).update();
        JDBC.sql("""
            INSERT INTO siegable_hall_flag_war_attacker_members (clan_hall_id, clan_id, character_id)
            VALUES (?, ?, ?)\
            """).params(HALL, attackerId, memberId).update();
        JDBC.sql("INSERT INTO rainbow_springs_attackers (clan_id, war_decree_count) VALUES (?, 5)")
                .param(attackerId)
                .update();
        WorldLoopExtension.runInPass(manager::loadClanHalls);
        hall = WorldLoopExtension.callInPass(() -> manager.getSiegableHall(HALL));
        WorldLoopExtension.runInPass(() -> new HallSieges(manager)
                .of(HALL, HallSiegeKind.STORM, siege, () -> new HallBattle() {})
                .load());
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private static SiegableHallTemplate template(int id) {
        return SiegableHallTemplate.builder()
                .id(id)
                .name("Rainbow Springs Chateau")
                .description("Siegable hall")
                .location("Goddard")
                .siegeLength(Duration.ofHours(1))
                .scheduleDays(14)
                .siegeHour(20)
                .siegeGuards(List.of())
                .build();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private static FlagWarAttackerMember member(UUID clanId, UUID characterId) {
        return new FlagWarAttackerMember(new FlagWarAttackerMember.Key(HALL, clanId, characterId));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(hall.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(stateRows.findById(HALL).stream().toList()).isEqualTo(hall.stateRows());
            assertThat(functionRows.findAllByClanHallId(HALL)).containsExactlyInAnyOrderElementsOf(hall.functionRows());
            assertThat(attackerRows.findAllByClanHallId(HALL))
                    .containsExactlyInAnyOrderElementsOf(siege.rows().attackers());
            assertThat(flagWarRows.findAllByClanHallId(HALL)).containsExactlyInAnyOrderElementsOf(siege.flagWar);
            assertThat(memberRows.findAllByClanHallId(HALL)).containsExactlyInAnyOrderElementsOf(siege.members);
            assertThat(rainbowRows.findAll()).containsExactlyInAnyOrderElementsOf(siege.rainbow);
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            final UUID newcomerId = insertClan();
            final UUID newMemberId = insertCharacter();
            WorldLoopExtension.runInPass(() -> {
                hall.updateNextSiege();
                hall.updateSiegeStatus(SiegeStatus.RUNNING);
                hall.getFunction(ClanHall.FUNC_TELEPORT).change(2, 200);
                hall.removeFunction(ClanHall.FUNC_RESTORE_HP);
                hall.updateFunctions(mock(Player.class), ClanHall.FUNC_RESTORE_MP, 1, 0, RATE, true);
                siege.remove(registry.handleOf(attackerId));
                siege.add(new SiegeClan(registry.handleOf(newcomerId), SiegeClanType.ATTACKER));
                siege.flagWar.replaceAll(row -> row.toBuilder().allyNpcId(ALLY).build());
                siege.flagWar.add(FlagWarAttacker.builder()
                        .id(new FlagWarAttacker.Key(HALL, newcomerId))
                        .flagNpcId(FLAG + 1)
                        .build());
                siege.members.clear();
                siege.members.add(member(attackerId, newMemberId));
                siege.members.add(member(newcomerId, memberId));
                siege.rainbow.replaceAll(
                        row -> row.toBuilder().warDecreeCount(7).build());
                siege.rainbow.add(new RainbowSpringsAttacker(newcomerId, 3));
            });

            save();

            assertStoredAsMemoryHolds();
        }

        /** The clan that had the flag has left since the last save. */
        @Test
        void save_shouldGiveTheFlagOfOneClanToAnother() {
            final UUID newcomerId = insertClan();
            WorldLoopExtension.runInPass(() -> {
                siege.members.clear();
                siege.flagWar.clear();
                siege.flagWar.add(FlagWarAttacker.builder()
                        .id(new FlagWarAttacker.Key(HALL, newcomerId))
                        .flagNpcId(FLAG)
                        .build());
            });

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheRowsMemoryDropped() {
            WorldLoopExtension.runInPass(() -> {
                hall.free();
                siege.clear();
                siege.flagWar.clear();
                siege.members.clear();
                siege.rainbow.clear();
            });

            save();

            assertStoredAsMemoryHolds();
            assertThat(attackerRows.findAllByClanHallId(HALL)).isEmpty();
            assertThat(flagWarRows.findAllByClanHallId(HALL)).isEmpty();
            assertThat(rainbowRows.findAll()).isEmpty();
        }

        @Test
        void save_shouldInsertTheState_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM siegable_clan_hall_states WHERE clan_hall_id = ?")
                    .param(HALL)
                    .update();
            final CHSiegeManager firstStart = new CHSiegeManager(
                    stateRows, functionRows, attackerRows, flagWarRows, memberRows, rainbowRows, DATA.template());
            WorldLoopExtension.runInPass(firstStart::loadClanHalls);
            hall = WorldLoopExtension.callInPass(() -> firstStart.getSiegableHall(HALL));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findById(HALL).stream().toList())
                    .isEqualTo(WorldLoopExtension.callInPass(hall::stateRows));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(hall.getPersistentId()));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SetOwner {
        /** The owner column is unique: the hall that was lost has to be stored by then. */
        @Test
        void setOwner_shouldSaveTheHallThatIsTaken_whenTheClanLostAnotherBefore() {
            final SiegableHall other = otherHall();

            WorldLoopExtension.runInPass(hall::free);
            WorldLoopExtension.runInPass(() -> {
                other.setOwner(owner);
                WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThatTheClanOwnsTheOther();
        }

        @Test
        void setOwner_shouldSaveBothHalls_whenTheOneThatIsTakenIsWrittenFirst() {
            final SiegableHall other = otherHall();

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    // They are written in the order they join.
                    WorldPartition.writeBehind().join(other.getPersistentId());
                    hall.free();
                    other.setOwner(owner);
                });
                WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThatTheClanOwnsTheOther();
        }

        private void assertThatTheClanOwnsTheOther() {
            assertStoredAsMemoryHolds();
            assertThat(stateRows.findById(OTHER_HALL).orElseThrow().ownerClanId())
                    .isEqualTo(owner.getPersistentId());
        }

        private SiegableHall otherHall() {
            JDBC.sql("DELETE FROM siegable_clan_hall_states WHERE clan_hall_id = ?")
                    .param(OTHER_HALL)
                    .update();
            when(halls.getHalls()).thenReturn(List.of(template(OTHER_HALL)));
            final CHSiegeManager others = new CHSiegeManager(
                    stateRows, functionRows, attackerRows, flagWarRows, memberRows, rainbowRows, DATA.template());
            WorldLoopExtension.runInPass(others::loadClanHalls);
            return WorldLoopExtension.callInPass(() -> others.getSiegableHall(OTHER_HALL));
        }
    }
}
