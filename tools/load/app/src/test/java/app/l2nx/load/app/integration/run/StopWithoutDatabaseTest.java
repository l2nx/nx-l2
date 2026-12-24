/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.client.BagClient;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p557.P557Protocol;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The code of the process and the end of its log: only a real process has them. */
@Tag("servers")
@Tag("servers-siege")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
@EnabledOnOs(value = OS.LINUX, disabledReason = "Elsewhere a process is killed instead of asked to stop")
@ResourceLock("spring-boot-logging")
class StopWithoutDatabaseTest {
    private static final Duration PATIENCE = Duration.ofSeconds(30);
    private static final int UNSAVED = 4;
    private static final int POTION = 1_060;

    private final PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE);
    private LocalServers servers;
    private Path logs;

    @BeforeEach
    void start() throws Exception {
        database.start();
        try (Connection connection = database.createConnection("");
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA login");
            statement.execute("CREATE SCHEMA game");
        }
        logs = Files.createTempDirectory(Files.createDirectories(Path.of("build", "stop-without-database")), "run");
        servers = new LocalServers(database, database.getDatabaseName(), logs);
        servers.startLogin("login", "load,load-seed");
        servers.startGame(
                "game",
                "load,load-seed",
                // Shorter than the wait for a connection, a stop would have no failure to show.
                "--spring.datasource.hikari.connection-timeout=2000",
                "--l2nx.persistence.last-saves-stall-timeout=12s",
                "--l2nx.persistence.last-saves-timeout=40s");
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void stop_shouldNameWhatIsNotSaved_andEndWithACodeOfItsOwn() throws Exception {
        final P557Protocol protocol = new P557Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (MultiThreadIoEventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory());
                BagClient player = new BagClient(group.next(), "newcomer", true)) {
            player.enter(protocol);
            await("in the game").atMost(PATIENCE).until(player::isInGame);
            database.stop();
            player.command("create_item " + POTION + " 10");
            await("the potions")
                    .atMost(PATIENCE)
                    .until(() -> player.bag().values().stream().anyMatch(item -> item.templateId() == POTION));

            final int code = servers.terminateGame(Duration.ofMinutes(2));

            assertThat(code).isEqualTo(UNSAVED);
            assertThat(logs.resolve("game-game.log"))
                    .content(StandardCharsets.ISO_8859_1)
                    .containsPattern("The stop waits for \\d+ saves, at most \\d+ s more; the last failure: ")
                    .containsPattern("Not saved: character [0-9a-f-]{36}, .*items \\[.+]")
                    .contains("The stop gives up on the database after")
                    .containsPattern("The world has stopped, \\d+ holders of rows are not known to be saved");
        }
    }
}
