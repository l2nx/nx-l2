/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.client.BagClient;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p557.P557Protocol;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The database keeps its connections and answers nothing, as behind a broken line. The game goes on without it. */
@Slf4j
@Tag("servers")
@Tag("servers-siege")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
@ResourceLock("spring-boot-logging")
class SilentDatabaseTest {
    private static final Duration PATIENCE = Duration.ofSeconds(60);
    /** Longer than one read waits for the database, 60 s, so the server has seen its connections fail. */
    private static final Duration SILENCE = Duration.ofSeconds(90);
    /** For an entry the server cannot serve: with a margin over its own limit. */
    private static final Duration LONGEST_ENTRY = Duration.ofSeconds(20);

    private static final Duration LONGEST_PASS = Duration.ofSeconds(1);
    private static final int PLAYERS = 20;
    private static final int POTION = 1_060;

    private final PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE);
    private LocalServers servers;

    @BeforeEach
    void start() throws Exception {
        database.start();
        try (Connection connection = database.createConnection("");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA login");
            statement.execute("CREATE SCHEMA game");
        }
        final Path logs =
                Files.createTempDirectory(Files.createDirectories(Path.of("build", "silent-database")), "run");
        servers = new LocalServers(database, database.getDatabaseName(), logs);
        servers.startLogin("login", "load,load-seed");
        servers.startGame("game", "load,load-seed", "--l2nx.persistence.write-behind-interval=5s");
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    @Test
    @Timeout(value = 12, unit = TimeUnit.MINUTES)
    void game_shouldGoOn_andRefuseWhoComes_whileTheDatabaseIsSilent() throws Exception {
        final P557Protocol protocol = new P557Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (MultiThreadIoEventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory())) {
            final List<BagClient> players = new ArrayList<>();
            for (int i = 0; i < PLAYERS; i++) {
                final BagClient player = new BagClient(group.next(), "silent" + i, true);
                player.enter(protocol);
                players.add(player);
            }
            await("in the game").atMost(PATIENCE).until(() -> players.stream().allMatch(BagClient::isInGame));
            final BagClient before = new BagClient(group.next(), "comesback", true);
            before.enter(protocol);
            await("a character for later").atMost(PATIENCE).until(before::isInGame);
            before.leave();
            await("its exit").atMost(PATIENCE).until(before::hasLeft);
            final BagClient returning = new BagClient(group.next(), "comesback", false);
            final BagClient creating = new BagClient(group.next(), "isnew", true);
            returning.enterTheLobby(protocol);
            creating.enterTheLobby(protocol);
            await("two in the lobby").atMost(PATIENCE).until(() -> returning.isInTheLobby() && creating.isInTheLobby());

            final long silentAt = System.nanoTime();
            setSilent(true);
            Duration returningWaited = null;
            Duration creatingWaited = null;
            int given = 0;
            double longestPass = 0;
            try {
                returning.goOn();
                creating.goOn();
                while (since(silentAt).compareTo(SILENCE) < 0) {
                    // Everybody has something to save all the time, and gets it at once although nothing is saved.
                    given++;
                    final int pieces = given;
                    players.forEach(player -> player.command("create_item " + POTION + " 1"));
                    await("potion " + given)
                            .atMost(Duration.ofSeconds(5))
                            .until(() -> players.stream().allMatch(player -> potions(player) >= pieces));
                    returningWaited = waited(returning, returningWaited, silentAt);
                    creatingWaited = waited(creating, creatingWaited, silentAt);
                    longestPass = Math.max(longestPass, servers.gameGauge("l2nx_engine_pass_seconds_max"));
                    log.info(
                            "Silent for {} s: unsaved for {} s, longest pass {} ms, waiting for a thread {}, entry {}, creation {}",
                            since(silentAt).toSeconds(),
                            servers.gameGauge("l2nx_persistence_unsaved_age_seconds"),
                            Math.round(longestPass * 1_000),
                            servers.gameGauge("executor_queued_tasks", "name=\"applicationTaskExecutor\""),
                            returningWaited,
                            creatingWaited);
                    TimeUnit.SECONDS.sleep(4);
                }
            } finally {
                setSilent(false);
            }
            final long backAt = System.nanoTime();
            final int all = given;
            await("everything is saved").atMost(PATIENCE).until(() -> storedPotions() == (long) all * PLAYERS);
            log.info(
                    "Caught up {} ms after the database was back", since(backAt).toMillis());
            await("the end of both entries").atMost(PATIENCE).until(() -> isOver(returning) && isOver(creating));
            returningWaited = waited(returning, returningWaited, silentAt);
            creatingWaited = waited(creating, creatingWaited, silentAt);
            log.info(
                    "The entry took {} and ended {}, the creation {} and {}",
                    returningWaited,
                    returning.hasLeft() ? "refused" : "in the game",
                    creatingWaited,
                    creating.hasLeft() ? "refused" : "in the game");

            players.forEach(BagClient::assertPlaying);
            assertThat(Duration.ofMillis(Math.round(longestPass * 1_000)))
                    .as("the longest pass without a database")
                    .isLessThan(LONGEST_PASS);
            assertThat(returningWaited).as("the wait of who enters").isLessThan(LONGEST_ENTRY);
            assertThat(creatingWaited).as("the wait of who creates a character").isLessThan(LONGEST_ENTRY);
        }
    }

    private static boolean isOver(BagClient client) {
        return client.hasLeft() || client.isInGame();
    }

    private static Duration waited(BagClient client, Duration known, long since) {
        return known != null || !isOver(client) ? known : since(since);
    }

    private static Duration since(long nanos) {
        return Duration.ofNanos(System.nanoTime() - nanos);
    }

    private static long potions(BagClient player) {
        return player.bag().values().stream()
                .filter(item -> item.templateId() == POTION)
                .mapToLong(HeldItem::count)
                .sum();
    }

    private long storedPotions() throws SQLException {
        try (Connection connection = database.createConnection("");
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(
                        "SELECT coalesce(sum(count), 0) FROM game.items WHERE item_template_id = " + POTION)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private void setSilent(boolean silent) {
        final var docker = DockerClientFactory.instance().client();
        if (silent) {
            docker.pauseContainerCmd(database.getContainerId()).exec();
        } else {
            docker.unpauseContainerCmd(database.getContainerId()).exec();
        }
    }
}
