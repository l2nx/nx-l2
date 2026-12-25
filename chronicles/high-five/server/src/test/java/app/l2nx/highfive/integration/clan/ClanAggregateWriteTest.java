/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clan.ClanSubunit;
import app.l2nx.highfive.clan.CrestPictures;
import app.l2nx.highfive.clan.CrestTable;
import app.l2nx.highfive.clan.repository.CrestRepository;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.enums.CrestType;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import app.l2nx.highfive.repository.clan.model.ClanWar;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

/** Every table of a clan's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int ACADEMY = Clan.SUBUNIT_ACADEMY;
    private static final Instant TRUCE_END = ClockBridgeExtension.WALL_START.plus(Duration.ofDays(5));

    private final ClanRepository clanRows = DATA.repository(ClanRepository.class);
    private final ClanNoticeRepository noticeRows = DATA.repository(ClanNoticeRepository.class);
    private final ClanRankPrivilegeRepository privilegeRows = DATA.repository(ClanRankPrivilegeRepository.class);
    private final ClanSubPledgeRepository subPledgeRows = DATA.repository(ClanSubPledgeRepository.class);
    private final ClanSkillRepository skillRows = new ClanSkillRepository(JDBC);
    private final ClanWarRepository warRows = DATA.repository(ClanWarRepository.class);
    private final OwnClans own = new OwnClans(DATA, JDBC);
    private final ClanTable table = own.table(
            new CharacterRepository(JDBC, registry, DATA.template()), registry, mock(PlayerPersistenceManager.class));
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private UUID clanId;
    private UUID enemyId;
    private UUID otherId;

    @BeforeEach
    void storeClan() {
        new IdManager(registry);
        bind(ItemManager.class, ItemManager::getInstance, mock(ItemManager.class));
        bind(CharSummonTable.class, CharSummonTable::getInstance, mock(CharSummonTable.class));
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenAnswer(call -> skill(call.getArgument(0), call.getArgument(1)));
        bind(SkillData.class, SkillData::getInstance, skills);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        clanId = own.add(insertClan());
        enemyId = own.add(insertClan());
        otherId = own.add(insertClan());
        JDBC.sql("UPDATE clans SET clan_level = 5, reputation_score = 1000 WHERE id = ?")
                .param(clanId)
                .update();
        JDBC.sql("INSERT INTO clan_notices (clan_id, enabled, notice) VALUES (?, true, 'Old notice')")
                .param(clanId)
                .update();
        JDBC.sql("INSERT INTO clan_rank_privileges (clan_id, power_grade, privilege_mask) VALUES (?, 1, 7), (?, 2, 3)")
                .params(clanId, clanId)
                .update();
        JDBC.sql("INSERT INTO clan_subpledges (clan_id, pledge_type, name) VALUES (?, -1, 'Academy')")
                .param(clanId)
                .update();
        JDBC.sql("INSERT INTO clan_skills (clan_id, skill_id, skill_level) VALUES (?, 370, 1)")
                .param(clanId)
                .update();
        JDBC.sql("INSERT INTO clan_wars (clan_id, enemy_clan_id) VALUES (?, ?)")
                .params(clanId, enemyId)
                .update();
        WorldLoopExtension.runInPass(table::load);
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

    private static Skill skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }

    private Clan clan(UUID id) {
        return table.getClan(registry.handleOf(id));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(clanId, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    // A crash before the clans are stored must not find them without a crest.
    @Test
    void replacedCrest_shouldGoOnceEveryClanOfTheAllianceIsStoredWithTheNewOne() {
        final CrestRepository crests = new CrestRepository(JDBC);
        final int old =
                crests.create(CrestPictures.of(CrestType.ALLY), CrestType.ALLY).getId();
        JDBC.sql("UPDATE clans SET ally_clan_id = ?, ally_name = 'Union', ally_crest_id = ? WHERE id IN (?, ?)")
                .params(clanId, old, clanId, otherId)
                .update();
        final List<Runnable> deletes = new ArrayList<>();
        final CrestTable table = new CrestTable(crests, new BackgroundQueries(deletes::add, mock(TaskScheduler.class)));
        final int next =
                crests.create(CrestPictures.of(CrestType.ALLY), CrestType.ALLY).getId();
        WorldLoopExtension.runInPass(() -> {
            for (UUID id : List.of(clanId, enemyId, otherId)) {
                WorldPartition.writeBehind().unregister(id);
            }
            this.table.load();
            table.load();
        });
        deletes.clear();

        WorldLoopExtension.runInPass(() -> clan(clanId).changeAllyCrest(next, false));
        for (int pass = 0; pass < 5; pass++) {
            WorldLoopExtension.passAfter(Duration.ZERO);
        }

        assertThat(deletes).as("the delete of the old crest").hasSize(1);
        assertThat(JDBC.sql("SELECT count(*) FROM clans WHERE ally_crest_id = ?")
                        .param(next)
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
    }

    @Test
    void load_shouldKeepATruce_andForgetOneThatIsOver() {
        JDBC.sql("UPDATE clan_wars SET truce_ends_at = ? WHERE clan_id = ?")
                .params(JdbcTimes.utc(TRUCE_END), clanId)
                .update();
        JDBC.sql("INSERT INTO clan_wars (clan_id, enemy_clan_id, truce_ends_at) VALUES (?, ?, ?)")
                .params(clanId, otherId, JdbcTimes.utc(ClockBridgeExtension.WALL_START))
                .update();
        WorldLoopExtension.runInPass(() -> {
            for (UUID id : List.of(clanId, enemyId, otherId)) {
                WorldPartition.writeBehind().unregister(id);
            }
            table.load();
        });

        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> List.of(
                clan(clanId).isAtWar(),
                clan(clanId).hasTruceWith(clan(enemyId)),
                clan(clanId).hasTruceWith(clan(otherId))));
        save();

        assertThat(actual).containsExactly(false, true, false);
        assertThat(warRows.findAllByClanId(clanId))
                .containsExactly(new ClanWar(new ClanWar.Key(clanId, enemyId), TRUCE_END));
    }

    /** A change of one table in memory and what the database holds for that table after the save. */
    private interface TableChange {
        void change(ClanAggregateWriteTest test, Clan clan);

        void verify(ClanAggregateWriteTest test);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheTableAsMemoryHoldsIt(TableChange table) {
            WorldLoopExtension.runInPass(() -> table.change(ClanAggregateWriteTest.this, clan(clanId)));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            table.verify(ClanAggregateWriteTest.this);
        }

        static Stream<Named<TableChange>> changes() {
            return Stream.of(
                    change(
                            "clans: update",
                            (t, clan) -> clan.takeReputationScore(100),
                            t -> assertThat(t.storedReputation()).isEqualTo(900)),
                    change(
                            "clan_notices: update",
                            (t, clan) -> clan.setNotice("Siege at eight"),
                            t -> assertThat(t.noticeRows.findById(t.clanId))
                                    .contains(ClanNotice.builder()
                                            .clanId(t.clanId)
                                            .enabled(true)
                                            .notice("Siege at eight")
                                            .build())),
                    change(
                            "clan_notices: delete",
                            (t, clan) -> {
                                clan.setNoticeEnabled(false);
                                clan.setNotice(null);
                            },
                            t -> assertThat(t.noticeRows.findById(t.clanId)).isEmpty()),
                    change(
                            "clan_rank_privileges: insert, update, delete",
                            (t, clan) -> {
                                clan.getRanks().setRights(5, 9);
                                clan.getRanks().setRights(2, 15);
                                clan.getRanks().setRights(1, 0);
                            },
                            t -> assertThat(t.privilegeRows.findAllByClanId(t.clanId))
                                    .containsExactlyInAnyOrder(t.privilege(2, 15), t.privilege(5, 9))),
                    change(
                            "clan_subpledges: update",
                            (t, clan) -> clan.getSubunits().get(ACADEMY).setName("Learners"),
                            t -> assertThat(t.subPledgeRows.findAllByClanId(t.clanId))
                                    .containsExactly(SubPledgeRow.builder()
                                            .id(new SubPledgeRow.Key(t.clanId, ACADEMY))
                                            .name("Learners")
                                            .build())),
                    change(
                            "clans, clan_subpledges: an order of knights reinforced",
                            (t, clan) -> {
                                final ClanSubunit order = new ClanSubunit(Clan.SUBUNIT_KNIGHT1, "Knights", 0);
                                order.reinforce();
                                clan.getSubunits().add(order);
                                clan.takeReputationScore(1_000);
                            },
                            t -> {
                                assertThat(t.storedReputation()).isZero();
                                assertThat(t.subPledgeRows.findAllByClanId(t.clanId))
                                        .filteredOn(SubPledgeRow::reinforced)
                                        .extracting(row -> row.id().pledgeType())
                                        .containsExactly(Clan.SUBUNIT_KNIGHT1);
                            }),
                    change(
                            "clan_skills: insert, update",
                            (t, clan) -> {
                                ClanSkillGrants.learn(clan, skill(370, 2));
                                ClanSkillGrants.learn(clan, skill(371, 1));
                            },
                            t -> assertThat(t.skillRows.findAllByClanId(t.clanId))
                                    .containsExactlyInAnyOrder(t.clanWideSkill(370, 2), t.clanWideSkill(371, 1))),
                    change(
                            "clan_wars: insert, delete",
                            (t, clan) -> {
                                clan.setEnemyClan(t.clan(t.otherId));
                                clan.deleteEnemyClan(t.clan(t.enemyId).getId());
                            },
                            t -> assertThat(t.warRows.findAllByClanId(t.clanId)).containsExactly(t.war(t.otherId))),
                    change(
                            "clan_wars: update",
                            (t, clan) -> clan.endWarWith(t.clan(t.enemyId), TRUCE_END.toEpochMilli()),
                            t -> assertThat(t.warRows.findAllByClanId(t.clanId))
                                    .containsExactly(new ClanWar(new ClanWar.Key(t.clanId, t.enemyId), TRUCE_END))));
        }

        private static Named<TableChange> change(
                String name, BiConsumer<ClanAggregateWriteTest, Clan> change, Consumer<ClanAggregateWriteTest> verify) {
            return Named.of(name, new TableChange() {
                @Override
                public void change(ClanAggregateWriteTest test, Clan clan) {
                    change.accept(test, clan);
                }

                @Override
                public void verify(ClanAggregateWriteTest test) {
                    verify.accept(test);
                }
            });
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(clanId));

            assertThat(actual).isFalse();
        }
    }

    private int storedReputation() {
        return clanRows.findById(clanId).orElseThrow().reputationScore();
    }

    private RankPrivilege privilege(int grade, int mask) {
        return RankPrivilege.builder()
                .id(new RankPrivilege.Key(clanId, grade))
                .privilegeMask(mask)
                .build();
    }

    private ClanSkill clanWideSkill(int skillId, int level) {
        return ClanSkill.builder()
                .id(new ClanSkill.Key(clanId, skillId, ClanSkillRepository.CLAN_WIDE))
                .skillLevel(level)
                .build();
    }

    private ClanWar war(UUID enemy) {
        return new ClanWar(new ClanWar.Key(clanId, enemy), null);
    }
}
