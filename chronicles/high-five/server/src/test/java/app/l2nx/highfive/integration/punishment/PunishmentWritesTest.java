/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.punishment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.world.PunishmentRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PunishmentWritesTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String PUNISHED_BY = "Admin";

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe(new SimpleMeterRegistry());
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final JdbcClient jdbc = JdbcClient.create(dataSource);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final CharacterRepository characterRows = new CharacterRepository(jdbc, registry, data.template());
    private final CharInfoTable characterInfo = new CharInfoTable(characterRows);
    private PunishmentManager punishments;

    @BeforeEach
    void setUp() {
        final ItemRepository itemRows =
                new ItemRepository(jdbc, registry, data.template(), new PetRepository(jdbc, registry));
        final PlayerPersistenceManager persistence = new PlayerPersistenceManager(
                characterRows,
                data.repository(CharacterSkillSaveRepository.class),
                data.repository(CharacterInstanceTimeRepository.class),
                itemRows,
                mock(WorldMail.class),
                new IdManager(registry),
                registry,
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)),
                queries,
                characterInfo,
                List.of());
        punishments = new PunishmentManager(
                new PunishmentRepository(jdbc, registry),
                characterRows,
                new CharacterAccessTable(characterRows, characterInfo, persistence),
                queries);
    }

    @Nested
    class StartPunishment {
        @Test
        void startPunishment_shouldPunishInMemoryAtOnceAndStoreTheRowOffTheLoop() {
            final UUID accountId = EntityIds.next();

            final boolean punishedBeforeTheWrite = WorldLoopExtension.callInPass(() -> {
                punishments.startPunishment(chatBan(accountId));
                return punishments.hasPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN);
            });
            WorldLoopExtension.settle(executor);

            assertThat(punishedBeforeTheWrite).isTrue();
            assertThat(expirations(accountId)).containsExactly(Optional.empty());
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void startPunishment_shouldWriteTheAccessLevelOffTheLoop_whenAnAbsentCharacterIsBanned() {
            final UUID characterId = insertCharacter();
            final int handle = registry.handleOf(characterId);
            WorldLoopExtension.runInPass(() -> characterInfo.add(CharacterAccess.builder()
                    .objectId(handle)
                    .name("Banned")
                    .accessLevel(0)
                    .build()));

            WorldLoopExtension.runInPass(() -> punishments.startPunishment(
                    new PunishmentTask(handle, PunishmentAffect.CHARACTER, PunishmentType.BAN, 0, null, PUNISHED_BY)));
            WorldLoopExtension.settle(executor);

            assertThat(JDBC.sql("SELECT access_level FROM characters WHERE id = ?")
                            .param(characterId)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(-1);
            assertThat(JDBC.sql("SELECT count(*) FROM punishments WHERE character_id = ?")
                            .param(characterId)
                            .query(Integer.class)
                            .single())
                    .isOne();
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    @Nested
    class StopPunishment {
        @Test
        void stopPunishment_shouldWriteTheEndOffTheLoop_whenTheRowIsStored() {
            final UUID accountId = EntityIds.next();
            WorldLoopExtension.runInPass(() -> punishments.startPunishment(chatBan(accountId)));
            WorldLoopExtension.settle(executor);

            final Instant expected = WorldLoopExtension.callInPass(() -> {
                punishments.stopPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN);
                return Instant.ofEpochMilli(ClockBridge.wallMillis());
            });
            WorldLoopExtension.settle(executor);

            assertThat(expirations(accountId)).containsExactly(Optional.of(expected));
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void stopPunishment_shouldWriteTheEndOnceTheRowIsStored_whenItEndsBeforeTheInsertCommitted() {
            final UUID accountId = EntityIds.next();

            final Instant expected = WorldLoopExtension.callInPass(() -> {
                punishments.startPunishment(chatBan(accountId));
                punishments.stopPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN);
                return Instant.ofEpochMilli(ClockBridge.wallMillis());
            });
            WorldLoopExtension.settle(executor);

            assertThat(expirations(accountId)).containsExactly(Optional.of(expected));
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    @Nested
    class FindAccountId {
        @Test
        void findAccountId_shouldAnswerOnTheLoopWithTheAccountReadOffTheLoop() {
            final UUID characterId = insertCharacter();
            final UUID expected = JDBC.sql("SELECT account_id FROM characters WHERE id = ?")
                    .param(characterId)
                    .query(UUID.class)
                    .single();
            final List<Optional<UUID>> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> punishments.findAccountId(registry.handleOf(characterId), actual::add));
            assertThat(actual).as("answers before the read ran").isEmpty();
            WorldLoopExtension.settle(executor);

            assertThat(actual).containsExactly(Optional.of(expected));
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    private static PunishmentTask chatBan(UUID accountId) {
        return new PunishmentTask(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN, 0, "spam", PUNISHED_BY);
    }

    private static List<Optional<Instant>> expirations(UUID accountId) {
        return JDBC.sql("SELECT expires_at FROM punishments WHERE account_id = ?")
                .param(accountId)
                .query((rs, rowNum) -> Optional.ofNullable(JdbcTimes.instant(rs, "expires_at")))
                .list();
    }
}
