/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.client.PartyClient;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p557.P557Protocol;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Players of protocol 557 find each other in a matching room, form a party and join another one in a command channel. */
@Tag("servers")
@Tag("servers-siege")
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
@ResourceLock("spring-boot-logging")
class P557PartyTest {
    private static final Duration PATIENCE = Duration.ofSeconds(30);
    private static final int STRATEGY_GUIDE = 8_871;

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
        final Path logs = Files.createTempDirectory(Files.createDirectories(Path.of("build", "p557-party")), "run");
        servers = new LocalServers(database, database.getDatabaseName(), logs);
        servers.enableGameAssertions();
        // The seed profile creates accounts and lets everybody use the commands of a game master.
        servers.startLogin("login", "load,load-seed");
        servers.startGame("game", "load,load-seed");
    }

    @AfterEach
    void stop() throws Exception {
        servers.close();
        database.stop();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void players_shouldMeetInARoom_andJoinTheirPartiesInAChannel() throws Exception {
        final P557Protocol protocol = new P557Protocol(settings());
        try (MultiThreadIoEventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory());
                PartyClient alice = new PartyClient(group.next(), "alice");
                PartyClient bobby = new PartyClient(group.next(), "bobby");
                PartyClient carol = new PartyClient(group.next(), "carol");
                PartyClient david = new PartyClient(group.next(), "david")) {
            final List<PartyClient> players = List.of(alice, bobby, carol, david);
            players.forEach(player -> player.enter(protocol));
            players.forEach(player -> until(player, "in the game", player::isInGame));

            meetInARoom(alice, bobby);
            formAParty(alice, "alice", bobby, "bobby");
            until(
                    alice,
                    "the room knows the party",
                    () -> alice.roomMembers()
                            .equals(Map.of("alice", PartyClient.OWNER, "bobby", PartyClient.IN_PARTY_OF_OWNER)));
            formAParty(carol, "carol", david, "david");

            // A new character has no other right to form a channel.
            alice.command("create_item " + STRATEGY_GUIDE + " 1");
            await("the invitation into the channel")
                    .atMost(PATIENCE)
                    .pollInterval(Duration.ofSeconds(1))
                    .until(() -> {
                        alice.assertPlaying();
                        alice.inviteToChannel("david");
                        return carol.invitations().contains("alice");
                    });
            assertThat(david.invitations()).containsExactly("carol");
            carol.acceptChannel();
            players.forEach(player -> until(player, "in the channel", player::isInChannel));

            carol.leaveChannel();
            players.forEach(player -> until(player, "the channel gone", () -> !player.isInChannel()));
        }
    }

    private static void meetInARoom(PartyClient owner, PartyClient guest) {
        owner.openRoom("Hunters");
        until(owner, "its room", () -> owner.roomMembers().equals(Map.of("alice", PartyClient.OWNER)));

        guest.listRooms();
        until(guest, "the room in the list", () -> guest.rooms().equals(Map.of("alice", owner.room())));
        guest.enterRoom(guest.rooms().get("alice"));

        final Map<String, Integer> both = Map.of("alice", PartyClient.OWNER, "bobby", PartyClient.GUEST);
        until(guest, "the room from inside", () -> guest.roomMembers().equals(both));
        until(owner, "the guest", () -> owner.roomMembers().equals(both));
    }

    private static void formAParty(PartyClient leader, String leaderName, PartyClient member, String memberName) {
        leader.inviteToParty(memberName);
        until(member, "the invitation", () -> member.invitations().contains(leaderName));
        member.acceptParty();
        until(member, "the party", member::isPartyShown);
    }

    private static void until(PartyClient player, String what, BooleanSupplier reached) {
        await(what).atMost(PATIENCE).until(() -> {
            player.assertPlaying();
            return reached.getAsBoolean();
        });
    }

    private C621Settings settings() {
        return C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }
}
