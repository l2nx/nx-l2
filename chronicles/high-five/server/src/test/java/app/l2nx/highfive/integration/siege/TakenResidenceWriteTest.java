/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.FortData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.StaticObjectData;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.StoredFort;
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
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.repository.residence.model.FortState;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** What two clans win and lose when a castle or a fort passes from one to the other is stored for both or for none. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("FeatureConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TakenResidenceWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int FORT_ID = 101;
    private static final String FORT_NAME = "Shanty";
    private static final int REPUTATION = 10_000;

    private final ClanRepository ownClans = ofOwnClans(ClanRepository.class, ClanRow::id);
    private final ClanTable clans = new ClanTable(
            ownClans,
            ofOwnClans(ClanNoticeRepository.class, ClanNotice::clanId),
            ofOwnClans(ClanRankPrivilegeRepository.class, row -> row.id().clanId()),
            skillsOfOwnClans(),
            ofOwnClans(ClanSubPledgeRepository.class, row -> row.id().clanId()),
            ofOwnClans(ClanWarRepository.class, row -> row.id().clanId()),
            mock(CastleStateRepository.class),
            new CharacterRepository(JDBC, registry, DATA.template()),
            DATA.template(),
            registry,
            mock(PlayerPersistenceManager.class));
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final List<TransactionStatus> refused = new ArrayList<>();
    private final List<Integer> configured = List.of(
            FeatureConfig.TAKE_CASTLE_POINTS,
            FeatureConfig.LOOSE_CASTLE_POINTS,
            FeatureConfig.TAKE_FORT_POINTS,
            FeatureConfig.LOOSE_FORT_POINTS,
            FeatureConfig.FS_UPDATE_FRQ);

    private UUID formerId;
    private UUID winnerId;
    private UUID foreignId;
    private UUID foreignEnemyId;

    @BeforeEach
    void storeClans() {
        new IdManager(registry);
        FeatureConfig.TAKE_CASTLE_POINTS = 1_500;
        FeatureConfig.LOOSE_CASTLE_POINTS = 3_000;
        FeatureConfig.TAKE_FORT_POINTS = 200;
        FeatureConfig.LOOSE_FORT_POINTS = 400;
        FeatureConfig.FS_UPDATE_FRQ = 360;
        bind(ItemManager.class, ItemManager::getInstance, mock(ItemManager.class));
        bind(CharSummonTable.class, CharSummonTable::getInstance, mock(CharSummonTable.class));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE) {
                    @Override
                    protected void doRollback(DefaultTransactionStatus status) {
                        refused.add(status);
                        super.doRollback(status);
                    }
                },
                Runnable::run,
                new SimpleMeterRegistry()));

        formerId = insertClan();
        winnerId = insertClan();
        JDBC.sql("UPDATE clans SET clan_level = 5, reputation_score = ? WHERE id IN (?, ?)")
                .params(REPUTATION, formerId, winnerId)
                .update();
        // What other tests keep in the shared database: neither a clan with a skill nor a war of others can load here.
        foreignId = insertClan();
        JDBC.sql("INSERT INTO clan_skills (clan_id, pledge_type, skill_id, skill_level) VALUES (?, 0, 370, 1)")
                .param(foreignId)
                .update();
        foreignEnemyId = insertClan();
        JDBC.sql("INSERT INTO clan_wars (clan_id, enemy_clan_id) VALUES (?, ?)")
                .params(foreignId, foreignEnemyId)
                .update();
        // It would change the clans of other tests.
        doReturn(0).when(ownClans).clearAllianceLeftovers();
        WorldLoopExtension.runInPass(clans::load);
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        JDBC.sql("DELETE FROM clans WHERE id IN (?, ?)")
                .params(foreignId, foreignEnemyId)
                .update();
        FeatureConfig.TAKE_CASTLE_POINTS = configured.get(0);
        FeatureConfig.LOOSE_CASTLE_POINTS = configured.get(1);
        FeatureConfig.TAKE_FORT_POINTS = configured.get(2);
        FeatureConfig.LOOSE_FORT_POINTS = configured.get(3);
        FeatureConfig.FS_UPDATE_FRQ = configured.get(4);
    }

    @Test
    void updateClansReputation_shouldStoreBothClansTogether_whenACastleIsTaken() {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(registry.handleOf(winnerId));
        doCallRealMethod().when(castle).updateClansReputation(anyInt());

        WorldLoopExtension.runInPass(() -> castle.updateClansReputation(registry.handleOf(formerId)));

        assertStoredTogether(-3_000, 1_500);
    }

    @Test
    void setOwner_shouldStoreBothClansTogether_whenAFortIsTaken() {
        bindFort();
        final Fort fort = WorldLoopExtension.callInPass(() -> new Fort(
                FORT_ID,
                StoredFort.builder()
                        .state(FortState.builder()
                                .fortId(FORT_ID)
                                .ownerClanId(formerId)
                                .ownedSince(ClockBridgeExtension.WALL_START.minusSeconds(3_600))
                                .build())
                        .functions(List.of())
                        .doorUpgrades(List.of())
                        .build()));

        WorldLoopExtension.runInPass(() -> fort.setOwner(clans.getClan(registry.handleOf(winnerId)), true));

        assertStoredTogether(-400, 200);
    }

    /** The table reads whole tables, and other tests write to them at the same time. */
    private <R, T extends ListCrudRepository<R, ?>> T ofOwnClans(Class<T> type, Function<R, UUID> clanId) {
        final T stored = DATA.repository(type);
        final T own = mock(type, delegatesTo(stored));
        doAnswer(_ -> rowsOfOwnClans(stored.findAll(), clanId)).when(own).findAll();
        return own;
    }

    private ClanSkillRepository skillsOfOwnClans() {
        final ClanSkillRepository stored = new ClanSkillRepository(JDBC);
        final ClanSkillRepository own = mock(ClanSkillRepository.class, delegatesTo(stored));
        doAnswer(_ -> rowsOfOwnClans(stored.findAll(), row -> row.id().clanId()))
                .when(own)
                .findAll();
        return own;
    }

    private <R> List<R> rowsOfOwnClans(List<R> rows, Function<R, UUID> clanId) {
        return rows.stream()
                .filter(row -> Set.of(formerId, winnerId).contains(clanId.apply(row)))
                .toList();
    }

    private void bindFort() {
        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        bind(SkillTreeData.class, SkillTreeData::getInstance, skillTree);
        final FortData forts = mock(FortData.class);
        when(forts.getFort(FORT_ID)).thenReturn(new FortTemplate(FORT_ID, FORT_NAME, 0, List.of(), List.of()));
        bind(FortData.class, FortData::getInstance, forts);
        final StaticObject flagPole = mock(StaticObject.class);
        when(flagPole.getType()).thenReturn(3);
        when(flagPole.getName()).thenReturn(FORT_NAME + " Flagpole");
        final StaticObjectData staticObjects = mock(StaticObjectData.class);
        when(staticObjects.getStaticObjects()).thenReturn(List.of(flagPole));
        bind(StaticObjectData.class, StaticObjectData::getInstance, staticObjects);
        bind(ZoneManager.class, ZoneManager::getInstance, mock(ZoneManager.class));
        bind(FortManager.class, FortManager::getInstance, mock(FortManager.class));
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, mock(FortSiegeManager.class));
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void assertStoredTogether(int formerChange, int winnerChange) {
        // Whoever no link has saved with the other one is saved now, on its own.
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().saveAll(() -> {}));
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(refused).as("saves that failed").isEmpty();
        assertThat(List.of(stored(formerId), stored(winnerId)))
                .extracting(StoredReputation::score)
                .containsExactly(REPUTATION + formerChange, REPUTATION + winnerChange);
        assertThat(stored(winnerId).transaction()).isEqualTo(stored(formerId).transaction());
    }

    private static StoredReputation stored(UUID clanId) {
        return JDBC.sql("SELECT reputation_score, xmin::text FROM clans WHERE id = ?")
                .param(clanId)
                .query((row, number) -> new StoredReputation(row.getInt(1), row.getString(2)))
                .single();
    }

    /** @param transaction that wrote the row last */
    private record StoredReputation(int score, String transaction) {}
}
