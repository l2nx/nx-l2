/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.punishment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.login.FakeLoginPort;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.login.repository.LoginCommandRepository;
import app.l2nx.highfive.login.system.OnlineAccounts;
import app.l2nx.highfive.login.system.ServerListing;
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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
// LoginService binds a static bridge.
@ResourceLock("LoginService")
class PunishmentWritesTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String PUNISHED_BY = "Admin";
    private static final long HOUR_MILLIS = 3_600_000;

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe();
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final JdbcClient jdbc = JdbcClient.create(dataSource);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, scheduler);
    private final CharacterRepository characterRows = new CharacterRepository(jdbc, registry, data.template());
    private final CharInfoTable characterInfo = new CharInfoTable(characterRows);
    private final TransactionTemplate transactions =
            new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    private final FakeLoginPort loginPort = new FakeLoginPort();
    private CharacterAccessTable characterAccess;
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
                transactions,
                queries,
                characterInfo,
                List.of());
        characterAccess = new CharacterAccessTable(characterRows, characterInfo, persistence);
        punishments = punishments(data.repository(LoginCommandRepository.class));
    }

    private PunishmentManager punishments(LoginCommandRepository loginCommands) {
        return new PunishmentManager(
                new PunishmentRepository(jdbc, registry),
                characterRows,
                characterAccess,
                queries,
                transactions,
                new LoginService(loginPort, new OnlineAccounts(), new ServerListing(), loginCommands, queries));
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
        void stopPunishment_shouldTouchNoDatabase_whenThePunishmentIsKeptInMemoryOnly() {
            final UUID accountId = EntityIds.next();

            final boolean punished = WorldLoopExtension.callInPass(() -> {
                punishments.startPunishment(PunishmentTask.inMemory(
                        accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN, "block", PUNISHED_BY));
                final boolean active =
                        punishments.hasPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN);
                punishments.stopPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.CHAT_BAN);
                return active;
            });

            assertThat(punished).isTrue();
            assertThat(executor).isEmpty();
            assertThat(expirations(accountId)).isEmpty();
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
    class AccountBan {
        @ParameterizedTest(name = "lasting {0} ms, 0 for ever")
        @ValueSource(longs = {0, HOUR_MILLIS})
        void startPunishment_shouldCommitTheBanWithItsLoginCommand_andSendTheCommandOnlyAfterTheCommit(long length) {
            final UUID accountId = EntityIds.next();

            final long expiration = WorldLoopExtension.callInPass(() -> {
                final long expires = length == 0 ? 0 : ClockBridge.wallMillis() + length;
                punishments.startPunishment(accountBan(accountId, expires));
                return expires;
            });
            assertThat(loginPort.getCalls())
                    .as("nothing reaches the login server before the commit")
                    .isEmpty();
            WorldLoopExtension.settle(executor);

            final LoginCommand expected = length == 0
                    ? command(accountId, LoginCommand.Kind.ACCESS_LEVEL, -1, null)
                    : command(accountId, LoginCommand.Kind.BANNED_UNTIL, null, Instant.ofEpochMilli(expiration));
            final List<LoginCommand> stored = loginCommands(accountId);
            assertThat(stored).extracting(AccountBan::withoutIdentity).containsExactly(expected);
            assertThat(sentCommands()).isEqualTo(stored);
            assertThat(expirations(accountId)).hasSize(1);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void startPunishment_shouldStoreTheBanAgainAfterAPause_andSendItsCommandOnlyOnceStored_whenTheStoreFails() {
            final LoginCommandRepository stored = data.repository(LoginCommandRepository.class);
            final LoginCommandRepository failingOnce = mock(LoginCommandRepository.class);
            when(failingOnce.save(any()))
                    .thenThrow(new QueryTimeoutException("statement timeout"))
                    .thenAnswer(invocation -> stored.save(invocation.getArgument(0)));
            final PunishmentManager retrying = punishments(failingOnce);
            final UUID accountId = EntityIds.next();
            when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

            WorldLoopExtension.runInPass(() -> retrying.startPunishment(accountBan(accountId, 0)));
            WorldLoopExtension.settle(executor);
            assertThat(expirations(accountId))
                    .as("the failed store rolled back")
                    .isEmpty();
            assertThat(loginPort.getCalls())
                    .as("nothing goes out before it is stored")
                    .isEmpty();
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.captor();
            verify(scheduler).schedule(retry.capture(), eq(Instant.EPOCH.plusSeconds(1)));
            retry.getValue().run();
            WorldLoopExtension.settle(executor);

            final List<LoginCommand> commands = loginCommands(accountId);
            assertThat(commands)
                    .extracting(AccountBan::withoutIdentity)
                    .containsExactly(command(accountId, LoginCommand.Kind.ACCESS_LEVEL, -1, null));
            assertThat(sentCommands()).isEqualTo(commands);
            assertThat(expirations(accountId)).hasSize(1);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void expirePunishment_shouldEndTheBanWithoutALoginCommand_whenTheBanIsTimed() {
            final UUID accountId = EntityIds.next();
            WorldLoopExtension.runInPass(
                    () -> punishments.startPunishment(accountBan(accountId, ClockBridge.wallMillis() + HOUR_MILLIS)));
            WorldLoopExtension.settle(executor);

            WorldLoopExtension.passAfter(Duration.ofMillis(HOUR_MILLIS + 1));
            WorldLoopExtension.settle(executor);

            assertThat(WorldLoopExtension.callInPass(
                            () -> punishments.hasPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.BAN)))
                    .isFalse();
            assertThat(expirations(accountId))
                    .singleElement()
                    .satisfies(end -> assertThat(end).isPresent());
            final List<LoginCommand> commands = loginCommands(accountId);
            assertThat(commands)
                    .singleElement()
                    .extracting(LoginCommand::kind)
                    .isEqualTo(LoginCommand.Kind.BANNED_UNTIL);
            assertThat(sentCommands()).isEqualTo(commands);
        }

        @ParameterizedTest(name = "lasting {0} ms, 0 for ever")
        @ValueSource(longs = {0, HOUR_MILLIS})
        void stopPunishment_shouldCommitTheEndWithTheLoginCommandThatLiftsTheBan(long length) {
            final UUID accountId = EntityIds.next();
            WorldLoopExtension.runInPass(() -> punishments.startPunishment(
                    accountBan(accountId, length == 0 ? 0 : ClockBridge.wallMillis() + length)));
            WorldLoopExtension.settle(executor);

            WorldLoopExtension.runInPass(
                    () -> punishments.stopPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.BAN));
            WorldLoopExtension.settle(executor);

            final LoginCommand expected = length == 0
                    ? command(accountId, LoginCommand.Kind.ACCESS_LEVEL, 0, null)
                    : command(accountId, LoginCommand.Kind.BANNED_UNTIL, null, null);
            final List<LoginCommand> stored = loginCommands(accountId);
            assertThat(stored)
                    .hasSize(2)
                    .last()
                    .extracting(AccountBan::withoutIdentity)
                    .isEqualTo(expected);
            assertThat(sentCommands()).isEqualTo(stored);
            assertThat(expirations(accountId))
                    .singleElement()
                    .satisfies(end -> assertThat(end).isPresent());
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @ParameterizedTest(name = "the first row is stored before the second ban: {0}")
        @ValueSource(booleans = {true, false})
        void startPunishment_shouldEndTheRowAndLiftTheDate_whenABanForEverTakesOverATimedOne(boolean firstStored) {
            final UUID accountId = EntityIds.next();
            final long firstEnd = WorldLoopExtension.callInPass(() -> ClockBridge.wallMillis() + HOUR_MILLIS);
            WorldLoopExtension.runInPass(() -> punishments.startPunishment(accountBan(accountId, firstEnd)));
            if (firstStored) {
                WorldLoopExtension.settle(executor);
            }

            WorldLoopExtension.runInPass(() -> punishments.startPunishment(accountBan(accountId, 0)));
            WorldLoopExtension.settle(executor);
            WorldLoopExtension.runInPass(
                    () -> punishments.stopPunishment(accountId, PunishmentAffect.ACCOUNT, PunishmentType.BAN));
            WorldLoopExtension.settle(executor);

            assertThat(loginCommands(accountId))
                    .extracting(AccountBan::withoutIdentity)
                    .contains(
                            command(accountId, LoginCommand.Kind.BANNED_UNTIL, null, null),
                            command(accountId, LoginCommand.Kind.ACCESS_LEVEL, 0, null));
            assertThat(expirations(accountId))
                    .hasSize(2)
                    .allSatisfy(end -> assertThat(end.orElseThrow()).isBefore(Instant.ofEpochMilli(firstEnd)));
        }

        private static PunishmentTask accountBan(UUID accountId, long expiration) {
            return new PunishmentTask(
                    accountId, PunishmentAffect.ACCOUNT, PunishmentType.BAN, expiration, "botting", PUNISHED_BY);
        }

        private static LoginCommand command(
                UUID accountId, LoginCommand.Kind kind, Integer level, Instant bannedUntil) {
            return LoginCommand.builder()
                    .accountId(accountId)
                    .kind(kind)
                    .level(level)
                    .bannedUntil(bannedUntil)
                    .build();
        }

        private List<LoginCommand> sentCommands() {
            return loginPort.getCalls().stream()
                    .filter(call -> call.method().equals("sendCommand"))
                    .map(call -> (LoginCommand) call.arguments().getFirst())
                    .toList();
        }

        private static List<LoginCommand> loginCommands(UUID accountId) {
            return JDBC.sql("""
                    SELECT seq, command_id, account_id, kind, level, banned_until, ip, issued_at FROM login_commands
                    WHERE account_id = ?
                    ORDER BY seq\
                    """)
                    .param(accountId)
                    .query((rs, rowNum) -> LoginCommand.builder()
                            .seq(rs.getLong("seq"))
                            .commandId(rs.getObject("command_id", UUID.class))
                            .accountId(rs.getObject("account_id", UUID.class))
                            .kind(LoginCommand.Kind.valueOf(rs.getString("kind")))
                            .level(rs.getObject("level", Integer.class))
                            .bannedUntil(JdbcTimes.instant(rs, "banned_until"))
                            .ip(rs.getString("ip"))
                            .issuedAt(JdbcTimes.instant(rs, "issued_at"))
                            .build())
                    .list();
        }

        private static LoginCommand withoutIdentity(LoginCommand command) {
            return command.toBuilder().seq(null).commandId(null).issuedAt(null).build();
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
