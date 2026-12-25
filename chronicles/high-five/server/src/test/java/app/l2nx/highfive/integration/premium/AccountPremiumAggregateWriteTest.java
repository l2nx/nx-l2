/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.premium;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PremiumSettings;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.AccountPremiumAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PREMIUM")
class AccountPremiumAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final List<Runnable> executor = new ArrayList<>();
    private final PremiumManager manager = new PremiumManager(
            DATA.repository(AccountPremiumRepository.class),
            DATA.repository(CharacterPremiumRepository.class),
            new CharacterRepository(JDBC, registry, DATA.template()),
            DATA.template(),
            new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
            mock(PlayerPersistenceManager.class));
    private final ChangedSetting<PremiumSettings> premium =
            ChangedSetting.of(GameSettings.PREMIUM, "account-wide=true");
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private int premiumHolder;
    private UUID premiumAccount;

    @BeforeEach
    void storePremium() {
        new IdManager(registry);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        final UUID characterId = insertCharacter();
        premiumHolder = registry.handleOf(characterId);
        premiumAccount = accountOf(characterId);
        JDBC.sql("INSERT INTO account_premiums (account_id, ends_at) VALUES (?, ?)")
                .param(premiumAccount)
                .param(JdbcTimes.utc(NOW))
                .update();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void restore() {
        premium.close();
        WorldLoopExtension.runInPass(
                () -> Containers.Players().removeListenerIf(listener -> listener.getOwner() == manager));
    }

    private static UUID accountOf(UUID characterId) {
        return JDBC.sql("SELECT account_id FROM characters WHERE id = ?")
                .param(characterId)
                .query(UUID.class)
                .single();
    }

    private static Optional<Instant> storedEnd(UUID accountId) {
        return JDBC.sql("SELECT ends_at FROM account_premiums WHERE account_id = ?")
                .param(accountId)
                .query((rs, rowNum) -> JdbcTimes.instant(rs, "ends_at"))
                .optional();
    }

    private void save(UUID accountId) {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .save(AccountPremiumAggregate.forAccount(accountId), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheExtendedEnd_whenTheAccountHasPremium() {
            final AtomicLong reported = new AtomicLong();

            WorldLoopExtension.runInPass(() -> manager.addPremiumTime(premiumHolder, 1, TimeUnit.DAYS, reported::set));
            WorldLoopExtension.drain(executor);
            save(premiumAccount);

            final Instant expected = NOW.plus(Duration.ofDays(1));
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(Instant.ofEpochMilli(reported.get())).isEqualTo(expected);
            assertThat(storedEnd(premiumAccount)).contains(expected);
        }

        @Test
        void save_shouldInsertTheRow_whenTheAccountHadNoPremium() {
            final UUID characterId = insertCharacter();
            final UUID accountId = accountOf(characterId);
            final AtomicLong reported = new AtomicLong();

            WorldLoopExtension.runInPass(
                    () -> manager.addPremiumTime(registry.handleOf(characterId), 2, TimeUnit.DAYS, reported::set));
            WorldLoopExtension.drain(executor);
            save(accountId);

            final long expected = WorldLoopExtension.callInPass(ClockBridge::wallMillis)
                    + Duration.ofDays(2).toMillis();
            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(reported.get()).isEqualTo(expected);
            assertThat(storedEnd(accountId)).contains(Instant.ofEpochMilli(expected));
        }

        @Test
        void save_shouldDeleteTheRow_whenThePremiumIsRemoved() {
            WorldLoopExtension.runInPass(() -> manager.removePremiumStatus(premiumHolder));
            WorldLoopExtension.drain(executor);
            save(premiumAccount);

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(storedEnd(premiumAccount)).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(() ->
                    WorldPartition.writeBehind().hasUnsavedChanges(AccountPremiumAggregate.forAccount(premiumAccount)));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class FindPremiumExpiration {
        @Test
        void findPremiumExpiration_shouldLookTheAccountUpOffTheLoop_whenTheCharacterIsOffline() {
            final AtomicLong actual = new AtomicLong();

            WorldLoopExtension.runInPass(() -> manager.findPremiumExpiration(premiumHolder, actual::set));
            final long beforeTheLookup = actual.get();
            WorldLoopExtension.drain(executor);

            assertThat(beforeTheLookup).isZero();
            assertThat(actual.get()).isEqualTo(NOW.toEpochMilli());
        }
    }
}
