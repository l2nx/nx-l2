/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.LoadApplication;
import app.l2nx.load.app.LoadProperties;
import app.l2nx.load.app.integration.client.HastyClient;
import app.l2nx.load.app.integration.client.TutorialClient;
import app.l2nx.load.app.integration.database.LoadPostgres;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.app.scenario.CrowdPvpLoadScenario;
import app.l2nx.load.app.scenario.LoginStormLoadScenario;
import app.l2nx.load.app.scenario.PveLoadScenario;
import app.l2nx.load.app.scenario.RoamLoadScenario;
import app.l2nx.load.app.scenario.SiegeLoadScenario;
import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.protocol.c621.C621Settings;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.load.protocol.p557.P557Protocol;
import app.l2nx.load.report.ReportWriter;
import app.l2nx.load.report.model.RunSummary;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.boot.SpringApplication;
import org.testcontainers.Testcontainers;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * The real servers, each in its own process: all ship an {@code application.yaml} on the classpath root and resolve
 * {@code ./config} and {@code ./data} against the working directory, so one JVM cannot hold them. The distributions
 * have no geodata, so movement runs on straight lines.
 */
@Execution(ExecutionMode.SAME_THREAD)
@EnabledIfSystemProperty(named = "l2nx.load.test.game-distribution", matches = ".+")
@ResourceLock("spring-boot-logging")
class ScenarioRunTest {
    private static final String PROMETHEUS_IMAGE = "prom/prometheus:v3.13.5";
    private static final Duration SCRAPE_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration TUTORIAL_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration LEAVE_TIMEOUT = Duration.ofSeconds(30);
    private static final int BOTS = 20;

    private static final double MAX_TIMEOUT_SHARE = 0.05;

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final LoadProperties.Database database = LoadPostgres.uniqueDatabase();
    private GenericContainer<?> prometheus;
    private LocalServers servers;

    private Path root;

    @BeforeEach
    void prepareDirectory() throws IOException {
        root = Files.createTempDirectory(Files.createDirectories(Path.of("build", "scenario-run")), "run");
        servers = new LocalServers(PostgresDatabase.container(), database.name(), root);
    }

    @AfterEach
    void stop() throws InterruptedException {
        stopServers();
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.MINUTES)
    void run_shouldPlayEveryScenario_onASeededDatabase() throws Exception {
        assertThat(harness("db-create")).isZero();

        startServers("seed", "load,load-seed");
        final int seedExit = harness(
                "seed",
                "--l2nx.load.ramp=5s",
                "--l2nx.load.warm-up=0s",
                "--l2nx.load.steady=90s",
                "--l2nx.load.ramp-down=0s",
                "--l2nx.load.siege.castle=giran");
        assertThat(seedExit).isZero();
        // The servers are killed here, and the last thing the seed does is still on its way to the database.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(this::assertSeededSiege);
        stopServers();

        assertSeededCharacters();
        assertThat(harness("db-snapshot")).isZero();

        final Path roam = play(RoamLoadScenario.ID);
        final RunSummary actual = summary(roam);
        assertThat(actual.reachedFinalState()).as("all in the game").isEqualTo(BOTS);
        assertThat(actual.stoppedShare()).as("stopped").isZero();
        assertThat(actual.timeoutShare())
                .as("timed out; a monster may hold a load bot, and the server refuses its walks")
                .isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.rejectedShare()).as("rejected").isZero();
        assertThat(actual.loggedOut())
                .as("logged out; the server keeps whoever a monster has just hit")
                .isPositive();
        assertThat(actual.intents().get(IntentKind.MOVE_TO).acknowledged()).isPositive();
        assertThat(actual.intents().get(IntentKind.SAY).acknowledged()).isPositive();
        assertThat(actual.inboundFrames()).isNotNull();
        assertThat(actual.inboundFrames().frames()).isPositive();
        assertThat(actual.server()).as("server meters").isNotNull();
        assertThat(actual.server().loops()).containsKey("world");
        assertThat(roam.resolve(ReportWriter.metricsFile("game", "start"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("game", "end"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("login", "start"))).isNotEmptyFile();
        assertThat(roam.resolve(ReportWriter.metricsFile("login", "end"))).isNotEmptyFile();
        final Path gameEnd = roam.resolve(ReportWriter.metricsFile("game", "end"));
        assertThat(bucketBounds(gameEnd, "l2nx_session_input_seconds_bucket"))
                .as("the input time buckets of the profile load")
                .anySatisfy(bound -> assertThat(bound).isCloseTo(25e-6, within(1e-12)))
                .anySatisfy(bound -> assertThat(bound).isCloseTo(1.25e-3, within(1e-12)));
        assertThat(bucketBounds(gameEnd, "l2nx_engine_pass_seconds_bucket"))
                .as("the pass buckets of the profile load")
                .anySatisfy(bound -> assertThat(bound).isCloseTo(0.25e-3, within(1e-12)))
                .anySatisfy(bound -> assertThat(bound).isCloseTo(4.75e-3, within(1e-12)));
        assertThat(Files.readString(gameEnd)).contains("l2nx_engine_pass_phase_seconds_count{");
        assertThat(bucketBounds(gameEnd, "l2nx_engine_pass_phase_seconds_bucket"))
                .as("the phases take no pass bounds")
                .isEmpty();

        assertFought(summary(play(PveLoadScenario.ID)));
        final RunSummary crowd = summary(play(CrowdPvpLoadScenario.ID));
        assertFought(crowd);
        // Monsters of the hunting spot die before a cast is due, characters of the same level do not.
        assertThat(crowd.intents().get(IntentKind.USE_SKILL).acknowledged())
                .as("casts")
                .isPositive();
        // The attackers walk up from their camp first, strike the gate, and go inside once it is open.
        assertFought(summary(play(
                SiegeLoadScenario.ID,
                "--l2nx.load.siege.castle=giran",
                "--l2nx.load.siege.gates-stand=60s",
                "--l2nx.load.siege.measured-inside-within=5m")));

        final RunSummary p557 = summary(playOn(
                P557Protocol.ID,
                LoginStormLoadScenario.ID,
                "--l2nx.load.login-storm.final-state=" + LoadBotState.ENTERING));
        assertThat(p557.reachedFinalState()).as("selected a character").isEqualTo(BOTS);
        assertThat(p557.stoppedShare()).as("stopped").isZero();
        assertThat(p557.rejectedShare()).as("rejected").isZero();

        assertTutorialAnswersClicks();
    }

    private void assertTutorialAnswersClicks() throws Exception {
        // The profile of the seed creates the account of a player who comes for the first time.
        servers.startLogin("tutorial", "load,load-seed");
        servers.startGame("tutorial", "load");
        final P557Protocol protocol = new P557Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory());
                TutorialClient client = new TutorialClient(group.next(), "newcomer")) {
            client.enter(protocol);
            assertThat(client.answer(TUTORIAL_TIMEOUT)).as("the first page").contains("link tutorial_close_2");

            client.click("tutorial_close_2");
            assertThat(client.answer(TUTORIAL_TIMEOUT)).as("the second page").contains("Exit the Tutorial");

            // Again and again: the server drops a click that comes too soon after the last one.
            String answer = null;
            for (int clicks = 0; (answer == null) && (clicks < 10); clicks++) {
                client.click("close");
                answer = client.answer(Duration.ofSeconds(1));
            }
            assertThat(answer).as("the answer to the close button").isEqualTo(TutorialClient.CLOSED);
        }
        assertEveryRequestToLeaveIsAnswered();
        stopServers();
    }

    /** Asked in the moment of the entry: until the character is in the world the server refuses, then it lets it go. */
    private void assertEveryRequestToLeaveIsAnswered() throws Exception {
        final P267Protocol protocol = new P267Protocol(C621Settings.builder()
                .login(new InetSocketAddress("127.0.0.1", servers.loginPort()))
                .serverId(servers.serverId())
                .connectTimeout(Duration.ofSeconds(5))
                .build());
        try (EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, protocol.ioHandlerFactory())) {
            final HastyClient back =
                    new HastyClient(group.next(), "hastyone", HastyClient.BACK_TO_THE_CHARACTERS, true);
            back.enter(protocol).get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            assertThat(back.answers())
                    .as("back to the characters before the entry")
                    .startsWith(HastyClient.Answer.REFUSED)
                    .contains(HastyClient.Answer.IN_THE_WORLD);

            final HastyClient out = new HastyClient(group.next(), "hastytwo", HastyClient.OUT_OF_THE_GAME, true);
            out.enter(protocol).get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            assertThat(out.answers())
                    .as("out of the game before the entry")
                    .startsWith(HastyClient.Answer.CANCELLED)
                    .contains(HastyClient.Answer.IN_THE_WORLD);

            final HastyClient backAtOnce =
                    new HastyClient(group.next(), "hastythree", HastyClient.BACK_TO_THE_CHARACTERS, false);
            backAtOnce.enter(protocol);
            await("back to the characters right behind the entry")
                    .atMost(LEAVE_TIMEOUT)
                    .until(() -> backAtOnce.answers().contains(HastyClient.Answer.ACCEPTED));

            final HastyClient outAtOnce =
                    new HastyClient(group.next(), "hastyfour", HastyClient.OUT_OF_THE_GAME, false);
            outAtOnce.enter(protocol);
            outAtOnce.stopped().get(LEAVE_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        }
    }

    private static void assertFought(RunSummary actual) {
        assertThat(actual.reachedFinalState()).as("all in the game").isEqualTo(BOTS);
        assertThat(actual.stoppedShare()).as("stopped").isZero();
        assertThat(actual.timeoutShare()).as("timeouts").isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.intents().get(IntentKind.ATTACK).acknowledged())
                .as("hits")
                .isPositive();
    }

    private Path play(String scenario, String... options) throws IOException, InterruptedException {
        return playOn(P267Protocol.ID, scenario, options);
    }

    private Path playOn(String protocol, String scenario, String... options) throws IOException, InterruptedException {
        assertThat(harness("db-reset")).isZero();
        startServers(scenario, "load");
        final List<String> arguments = new ArrayList<>(List.of(
                "--l2nx.load.scenario=" + scenario,
                "--l2nx.load.ramp=5s",
                "--l2nx.load.warm-up=2s",
                "--l2nx.load.steady=30s",
                "--l2nx.load.ramp-down=3s",
                "--l2nx.load.seed=42",
                // A Windows timer tick alone can exceed the default, and this test is about the servers.
                "--l2nx.load.max-generator-lag-p99=1s",
                "--l2nx.load.prometheus.max-clock-skew=5s"));
        for (String option : options) {
            final String key = option.substring(0, option.indexOf('=') + 1);
            arguments.removeIf(argument -> argument.startsWith(key));
            arguments.add(option);
        }
        final int exit = harness(protocol, "run", arguments);
        stopServers();
        assertThat(exit).isZero();
        return reportOf(scenario);
    }

    /** One per start of the servers: their management ports are new each time. */
    private void startPrometheus() throws IOException, InterruptedException {
        Testcontainers.exposeHostPorts(servers.gameManagementPort(), servers.loginManagementPort());
        prometheus = new GenericContainer<>(DockerImageName.parse(PROMETHEUS_IMAGE))
                .withCopyToContainer(Transferable.of(prometheusConfig()), "/etc/prometheus/prometheus.yml")
                .withExposedPorts(9090)
                .waitingFor(Wait.forHttp("/-/ready").forStatusCode(200));
        prometheus.start();
        awaitScrapes();
    }

    private String prometheusConfig() {
        return """
            global:
              scrape_interval: 1s
              scrape_timeout: 1s
            scrape_configs:
              - job_name: game
                metrics_path: /actuator/prometheus
                static_configs:
                  - targets: ["host.testcontainers.internal:%d"]
              - job_name: login
                metrics_path: /actuator/prometheus
                static_configs:
                  - targets: ["host.testcontainers.internal:%d"]
            """.formatted(servers.gameManagementPort(), servers.loginManagementPort());
    }

    private String prometheusUrl() {
        return "http://" + prometheus.getHost() + ":" + prometheus.getMappedPort(9090);
    }

    private void startServers(String phase, String profiles) throws IOException, InterruptedException {
        System.out.println("PHASE startServers " + java.time.Instant.now());
        servers.startLogin(phase, profiles);
        servers.startGame(phase, profiles);
        startPrometheus();
    }

    private void awaitScrapes() throws IOException, InterruptedException {
        final Instant deadline = Instant.now().plus(SCRAPE_TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            if (up("game") && up("login")) {
                return;
            }
            TimeUnit.MILLISECONDS.sleep(250);
        }
        throw new IllegalStateException("Prometheus did not scrape both servers in " + SCRAPE_TIMEOUT);
    }

    private boolean up(String job) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(
                        URI.create(prometheusUrl() + "/api/v1/query?query=up%7Bjob%3D%22" + job + "%22%7D"))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString()).body().contains("\"1\"]");
    }

    private void stopServers() throws InterruptedException {
        System.out.println("PHASE stopServers " + java.time.Instant.now());
        if (prometheus != null) {
            prometheus.stop();
            prometheus = null;
        }
        servers.close();
    }

    private int harness(String command, String... options) {
        System.out.println("PHASE harness " + java.time.Instant.now());
        return harness(P267Protocol.ID, command, List.of(options));
    }

    private int harness(String protocol, String command, List<String> options) {
        final List<String> arguments = new ArrayList<>(List.of(
                command,
                "--l2nx.load.protocol=" + protocol,
                "--l2nx.load.bots=" + BOTS,
                "--l2nx.load.event-loop-threads=2",
                "--l2nx.load.output-dir=" + root.resolve("reports"),
                "--l2nx.load.database.admin-url=" + database.adminUrl(),
                "--l2nx.load.database.user=" + database.user(),
                "--l2nx.load.database.password=" + database.password(),
                "--l2nx.load.database.name=" + database.name(),
                "--l2nx.load.database.template=" + database.template()));
        // The database commands run with the servers down, before their ports exist; they keep the defaults.
        if (prometheus != null) {
            arguments.add("--l2nx.load.c621.login-host=127.0.0.1");
            arguments.add("--l2nx.load.c621.login-port=" + servers.loginPort());
            arguments.add("--l2nx.load.c621.server-id=" + servers.serverId());
            arguments.add("--l2nx.load.prometheus.url=" + prometheusUrl());
            arguments.add("--l2nx.load.prometheus.targets[0].job=game");
            arguments.add("--l2nx.load.prometheus.targets[0].metrics-url=http://127.0.0.1:"
                    + servers.gameManagementPort() + "/actuator/prometheus");
            arguments.add("--l2nx.load.prometheus.targets[1].job=login");
            arguments.add("--l2nx.load.prometheus.targets[1].metrics-url=http://127.0.0.1:"
                    + servers.loginManagementPort() + "/actuator/prometheus");
        }
        arguments.addAll(options);
        return SpringApplication.exit(SpringApplication.run(LoadApplication.class, arguments.toArray(String[]::new)));
    }

    /** A marshal and five clans of four, the last of three: an alliance that defends, its first clan the owner, and one that attacks. */
    private void assertSeededSiege() throws SQLException {
        try (Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT leader.name, clan.clan_level, count(member.id), ally.name,
                        CASE WHEN castle.castle_id IS NULL THEN siege.side ELSE 'OWNER' END
                    FROM game.clans clan
                    JOIN game.characters leader ON leader.id = clan.leader_character_id
                    JOIN game.characters member ON member.clan_id = clan.id
                    LEFT JOIN game.clans ally ON ally.id = clan.ally_clan_id
                    LEFT JOIN game.castle_siege_clans siege ON siege.clan_id = clan.id
                    LEFT JOIN game.castle_states castle ON castle.owner_clan_id = clan.id
                    GROUP BY clan.name, leader.name, clan.clan_level, ally.name, siege.side, castle.castle_id
                    ORDER BY clan.name
                    """)) {
            final List<String> clans = new ArrayList<>();
            while (row.next()) {
                clans.add(String.join(
                        " ", row.getString(1), row.getString(2), row.getString(3), row.getString(4), row.getString(5)));
            }
            assertThat(clans)
                    .containsExactlyInAnyOrder(
                            "loads1 5 4 LoadClan0 OWNER",
                            "loads5 5 4 LoadClan0 DEFENDER",
                            "loads9 5 4 LoadClan0 DEFENDER",
                            "loads13 5 4 LoadClan3 ATTACKER",
                            "loads17 5 3 LoadClan3 ATTACKER");
        }
    }

    private Connection connect() throws SQLException {
        final PGSimpleDataSource source = new PGSimpleDataSource();
        source.setUrl(database.adminUrl());
        source.setDatabaseName(database.name());
        source.setUser(database.user());
        source.setPassword(database.password());
        return source.getConnection();
    }

    private void assertSeededCharacters() throws SQLException {
        try (Connection connection = connect();
                PreparedStatement statement = connection.prepareStatement("""
                    SELECT class_id, character_level, access_level, x, y
                    FROM game.characters
                    WHERE name = ?
                    """)) {
            for (CharacterPlan plan : CharacterPlan.values()) {
                for (int index = 0; index < BOTS; index++) {
                    statement.setString(1, plan.characterName("load", index));
                    try (ResultSet row = statement.executeQuery()) {
                        final Position expected = plan.position(index, BOTS);
                        assertThat(row.next()).as("%s %d", plan, index).isTrue();
                        assertThat(row.getInt("class_id"))
                                .isEqualTo(CharacterKit.of(index).classId());
                        assertThat(row.getInt("character_level")).isEqualTo(CharacterKit.LEVEL);
                        assertThat(row.getInt("access_level"))
                                .as("no admin rights outlive load-seed")
                                .isZero();
                        assertThat(row.getInt("x")).isEqualTo(expected.x());
                        assertThat(row.getInt("y")).isEqualTo(expected.y());
                    }
                }
            }
        }
    }

    private Path reportOf(String scenario) throws IOException {
        try (Stream<Path> reports = Files.list(root.resolve("reports"))) {
            return reports.filter(report -> report.getFileName().toString().startsWith(scenario + "-"))
                    .findFirst()
                    .orElseThrow();
        }
    }

    private static List<Double> bucketBounds(Path snapshot, String bucket) throws IOException {
        final Pattern bound =
                Pattern.compile("^" + Pattern.quote(bucket) + "\\{.*le=\"([^\"]+)\".*$", Pattern.MULTILINE);
        return bound.matcher(Files.readString(snapshot))
                .results()
                .map(match -> match.group(1))
                .filter(le -> !le.equals("+Inf"))
                .map(Double::valueOf)
                .toList();
    }

    private static RunSummary summary(Path report) {
        return new ReportWriter().readSummary(report.resolve(ReportWriter.SUMMARY_FILE));
    }
}
