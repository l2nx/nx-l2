/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.LoadApplication;
import app.l2nx.load.app.LoadProperties;
import app.l2nx.load.app.integration.database.LoadPostgres;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.load.report.ReportWriter;
import app.l2nx.load.report.model.RunSummary;
import java.io.IOException;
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
 * have no geodata, so movement runs on straight lines. The scenarios are played in more than one class, each with a seeded
 * database of its own: CI plays the classes on different machines.
 */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("spring-boot-logging")
abstract class SeededScenarios {
    private static final String PROMETHEUS_IMAGE = "prom/prometheus:v3.13.5";
    private static final Duration SCRAPE_TIMEOUT = Duration.ofSeconds(30);
    static final int BOTS = 20;

    static final double MAX_TIMEOUT_SHARE = 0.05;

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final LoadProperties.Database database = LoadPostgres.uniqueDatabase();
    private GenericContainer<?> prometheus;
    LocalServers servers;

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

    /** What each scenario begins with: characters, a castle under siege and a snapshot of all that. */
    void seed() throws Exception {
        assertThat(harness("db-create")).isZero();

        startServers("seed", "load,load-seed");
        final int seedExit = harness(
                "seed",
                "--l2nx.load.ramp=5s",
                "--l2nx.load.warm-up=0s",
                "--l2nx.load.steady=90s",
                "--l2nx.load.ramp-down=0s",
                "--l2nx.load.siege.castle=giran",
                "--l2nx.load.siege.buffed=true");
        assertThat(seedExit).isZero();
        // The servers are killed here, and the last thing the seed does is still on its way to the database.
        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertSeededSiege();
            assertBuffs();
        });
        stopServers();

        assertSeededCharacters();
        assertThat(harness("db-snapshot")).isZero();
    }

    static void assertFought(RunSummary actual) {
        assertThat(actual.reachedFinalState()).as("all in the game").isEqualTo(BOTS);
        assertThat(actual.stoppedShare()).as("stopped").isZero();
        assertThat(actual.timeoutShare()).as("timeouts").isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.rejectedShare()).as("rejected").isLessThan(MAX_TIMEOUT_SHARE);
        assertThat(actual.intents().get(IntentKind.ATTACK).acknowledged())
                .as("hits")
                .isPositive();
    }

    Path play(String scenario, String... options) throws IOException, InterruptedException {
        return playOn(P267Protocol.ID, scenario, options);
    }

    Path playOn(String protocol, String scenario, String... options) throws IOException, InterruptedException {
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

    /** Slower than the stand that measures: these scenarios run beside other tests, and one late scrape leaves a report without meters. */
    private String prometheusConfig() {
        return """
            global:
              scrape_interval: 5s
              scrape_timeout: 5s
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

    void stopServers() throws InterruptedException {
        if (prometheus != null) {
            prometheus.stop();
            prometheus = null;
        }
        servers.close();
    }

    private int harness(String command, String... options) {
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
                            "loads1 8 4 LoadClan0 OWNER",
                            "loads5 8 4 LoadClan0 DEFENDER",
                            "loads9 8 4 LoadClan0 DEFENDER",
                            "loads13 8 4 LoadClan3 ATTACKER",
                            "loads17 8 3 LoadClan3 ATTACKER");
        }
    }

    /**
     * Without the songs and dances, which a logout ends on servers with the settings of the game. Only a noble can bless
     * itself again after a death.
     */
    private void assertBuffs() throws SQLException {
        try (Connection connection = connect();
                Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT count(*) FILTER (WHERE buffs = 21 AND noble), count(*)
                    FROM (SELECT soldier.noble, count(save.skill_id) AS buffs
                        FROM game.characters soldier
                        LEFT JOIN game.character_skill_saves save
                            ON save.character_id = soldier.id AND save.restore_type = 'EFFECT'
                        WHERE soldier.clan_id IS NOT NULL
                        GROUP BY soldier.id) soldiers
                    """)) {
            row.next();
            assertThat(row.getInt(1))
                    .as("nobles with all buffs")
                    .isEqualTo(row.getInt(2))
                    .isEqualTo(BOTS - 1);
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

    static List<Double> bucketBounds(Path snapshot, String bucket) throws IOException {
        final Pattern bound =
                Pattern.compile("^" + Pattern.quote(bucket) + "\\{.*le=\"([^\"]+)\".*$", Pattern.MULTILINE);
        return bound.matcher(Files.readString(snapshot))
                .results()
                .map(match -> match.group(1))
                .filter(le -> !le.equals("+Inf"))
                .map(Double::valueOf)
                .toList();
    }

    static RunSummary summary(Path report) {
        return new ReportWriter().readSummary(report.resolve(ReportWriter.SUMMARY_FILE));
    }
}
