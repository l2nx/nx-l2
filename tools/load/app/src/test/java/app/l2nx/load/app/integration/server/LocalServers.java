/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.server;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.testcontainers.postgresql.PostgreSQLContainer;

public final class LocalServers implements AutoCloseable {
    private static final String GSLINK_SECRET = "load-harness-integration-test-secret";
    private static final Pattern LOGIN_READY = Pattern.compile("Started LoginApplication");
    private static final Pattern GAME_REGISTERED = Pattern.compile("Registered on login as Server (\\d+)");
    // Bind port 0 and read it from the log: a port probed free can be taken by an outgoing connection before the bind.
    private static final Pattern MANAGEMENT_PORT = Pattern.compile("Tomcat started on port (\\d+)");
    private static final Pattern LOGIN_CLIENT_PORT = Pattern.compile("login-c621 listening on \\S+:(\\d+)");
    private static final Pattern GSLINK_PORT =
            Pattern.compile("gRPC Server started, listening on address: .*, port: (\\d+)");
    private static final Duration START_TIMEOUT = Duration.ofMinutes(4);

    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private final Path loginDistribution = Path.of(System.getProperty("l2nx.load.test.login-distribution"));
    private final Path gameDistribution = Path.of(System.getProperty("l2nx.load.test.game-distribution"));
    private final PostgreSQLContainer container;
    private final String database;
    private final Path logs;
    private ServerProcess login;
    private ServerProcess game;
    private int loginPort;
    private int loginManagementPort;
    private int gsLinkPort;
    private int gameManagementPort;
    private int serverId;
    private Duration longestStart = Duration.ZERO;
    private final List<String> gameJvmOptions = new ArrayList<>();
    private final Map<String, Object> gameSettings = new LinkedHashMap<>();
    private Path gameClasses;
    /** What the test adds to the game server, each with the line by which that says it is in force. */
    private final Map<Class<?>, Pattern> additions = new LinkedHashMap<>();

    /** @param database one that no login server has registered a game server in */
    public LocalServers(PostgreSQLContainer container, String database, Path logs) throws IOException {
        this.container = container;
        this.database = database;
        this.logs = logs;
        Files.deleteIfExists(gameDistribution.resolve("config").resolve("hexid.txt"));
    }

    /** Of the pets in this file of the datapack, which lie for a day. Takes effect at the next start. */
    public void shortenPetCorpses(String npcFile, Duration corpseTime) throws IOException {
        final Path file = gameDistribution
                .resolve("data")
                .resolve("stats")
                .resolve("npcs")
                .resolve(npcFile);
        Files.writeString(
                file,
                Files.readString(file)
                        .replaceAll(
                                "<corpseTime>\\d+</corpseTime>",
                                "<corpseTime>" + corpseTime.toSeconds() + "</corpseTime>"));
    }

    /** Takes effect at the next start. */
    public void addNpcs(String npcFile, String npcs) throws IOException {
        Files.writeString(
                gameDistribution
                        .resolve("data")
                        .resolve("stats")
                        .resolve("npcs")
                        .resolve("custom")
                        .resolve(npcFile),
                npcs);
    }

    /** Every change of an item with its reason. Takes effect at the next start. */
    public void enableItemLog() throws IOException {
        Files.deleteIfExists(itemLog());
        setGame("l2nx.audit.items", "all");
    }

    public Path itemLog() {
        return gameDistribution.resolve("log").resolve("item.log");
    }

    /** Who came into the world, who left it and why: the server writes it anyway. */
    public Path accountingLog() {
        return gameDistribution.resolve("log").resolve("accounting.log");
    }

    /** The checks of its own code, such as who may touch the state of a loop. Takes effect at the next start. */
    public void enableGameAssertions() {
        gameJvmOptions.add("-ea:app.l2nx...");
    }

    /** Some of the work off the world loop begins late, see {@link LateTasks}. Takes effect at the next start. */
    public void delayTasks(long seed) throws IOException {
        addToTheGame(LateTasks.class, LateTasks.IN_FORCE);
        gameJvmOptions.add("-D" + LateTasks.SEED + "=" + seed);
    }

    /** The server is as busy with a handful of characters as with thousands, see {@link OnePieceAtATime}. Takes effect at the next start. */
    public void slowDownMassWork() throws IOException {
        addToTheGame(OnePieceAtATime.class, OnePieceAtATime.IN_FORCE);
    }

    /** This class alone, so that nothing else of the test gets into the server. */
    private void addToTheGame(Class<?> configuration, Pattern inForce) throws IOException {
        additions.put(configuration, inForce);
        gameClasses = logs.resolve("additions");
        final Path file = gameClasses.resolve(configuration.getName().replace('.', '/') + ".class");
        Files.createDirectories(file.getParent());
        try (InputStream compiled = configuration.getResourceAsStream(configuration.getSimpleName() + ".class")) {
            Files.write(file, compiled.readAllBytes());
        }
        final Path imports = gameClasses.resolve("META-INF/spring/" + AutoConfiguration.class.getName() + ".imports");
        Files.createDirectories(imports.getParent());
        Files.write(imports, additions.keySet().stream().map(Class::getName).toList());
    }

    /** A command of a game master that asks whether it is meant would wait for an answer of the bot. */
    public void askNothingBefore(String command) throws IOException {
        final Path file = gameDistribution.resolve("config").resolve("AdminCommands.xml");
        final String text = Files.readString(file);
        final String asked = text.replaceAll("(<admin command=\"" + command + "\" [^>]*) confirmDlg=\"true\"", "$1");
        if (asked.equals(text)) {
            throw new IllegalArgumentException(command + " asks nothing");
        }
        Files.writeString(file, asked);
    }

    /** Every level asks for one member only. Takes effect at the next start. */
    public void letAClanOfOneGrow() throws IOException {
        final Path file = gameDistribution.resolve("data").resolve("ClanLevels.xml");
        final String text = Files.readString(file);
        final String grown = text.replaceAll("members=\"\\d+\"", "members=\"1\"");
        if (grown.equals(text)) {
            throw new IllegalArgumentException("No level of a clan asks for members");
        }
        Files.writeString(file, grown);
    }

    /** Of {@code application.yaml}. Takes effect at the next start, in place of what was set before. */
    public void setGame(String name, Object value) {
        gameSettings.put(name, value);
    }

    /** Takes effect at the next start. */
    public void configureGame(String fileName, Map<String, String> values) throws IOException {
        final Path file = gameDistribution.resolve("config").resolve(fileName);
        String text = Files.readString(file, StandardCharsets.ISO_8859_1);
        for (Map.Entry<String, String> value : values.entrySet()) {
            final Pattern line = Pattern.compile("(?m)^" + value.getKey() + " = .*$");
            if (!line.matcher(text).find()) {
                throw new IllegalArgumentException(fileName + " has no " + value.getKey());
            }
            text = line.matcher(text).replaceAll(value.getKey() + " = " + value.getValue());
        }
        Files.writeString(file, text, StandardCharsets.ISO_8859_1);
    }

    public void startLogin(String phase, String profiles) throws IOException, InterruptedException {
        login = ServerProcess.start(
                "login server",
                loginDistribution,
                List.of(),
                null,
                "app.l2nx.login.boot.LoginApplication",
                logs.resolve("login-" + phase + ".log"),
                arguments(
                        "login",
                        profiles,
                        "--l2nx.login.client.host=127.0.0.1",
                        "--l2nx.login.client.ports[0].port=0",
                        "--l2nx.login.client.ports[0].variant=c621",
                        "--spring.grpc.server.port=0"));
        login.awaitLog(LOGIN_READY, START_TIMEOUT);
        loginPort = Integer.parseInt(login.awaitLog(LOGIN_CLIENT_PORT, START_TIMEOUT));
        loginManagementPort = Integer.parseInt(login.awaitLog(MANAGEMENT_PORT, START_TIMEOUT));
        gsLinkPort = Integer.parseInt(login.awaitLog(GSLINK_PORT, START_TIMEOUT));
    }

    /** The login server must be running. */
    public void startGame(String phase, String profiles, String... options) throws IOException, InterruptedException {
        final List<String> arguments = arguments(
                "game",
                profiles,
                "--l2nx.game.client.host=127.0.0.1",
                "--l2nx.game.client.port=0",
                "--spring.grpc.client.channel.login.target=static://127.0.0.1:" + gsLinkPort);
        gameSettings.forEach((name, value) -> arguments.add("--" + name + "=" + value));
        arguments.addAll(List.of(options));
        final long startedAt = System.nanoTime();
        game = ServerProcess.start(
                "game server",
                gameDistribution,
                gameJvmOptions,
                gameClasses,
                "app.l2nx.highfive.boot.HighFiveApplication",
                logs.resolve("game-" + phase + ".log"),
                arguments);
        for (Pattern inForce : additions.values()) {
            game.awaitLog(inForce, START_TIMEOUT);
        }
        serverId = Integer.parseInt(game.awaitLog(GAME_REGISTERED, START_TIMEOUT));
        gameManagementPort = Integer.parseInt(game.awaitLog(MANAGEMENT_PORT, START_TIMEOUT));
        awaitReadiness();
        final Duration start = Duration.ofNanos(System.nanoTime() - startedAt);
        longestStart = start.compareTo(longestStart) > 0 ? start : longestStart;
    }

    /** Of the game servers so far: what this machine needs for one. */
    public Duration longestStart() {
        return longestStart;
    }

    /** @return the exit code */
    public int terminateGame(Duration timeout) throws IOException, InterruptedException {
        return game.terminate(timeout);
    }

    public void killGame() throws InterruptedException {
        if (game != null) {
            game.close();
            game = null;
        }
    }

    @Override
    public void close() throws InterruptedException {
        killGame();
        if (login != null) {
            login.close();
            login = null;
        }
    }

    /** Of the game server that runs now. */
    public void awaitGameLog(Pattern line, Duration timeout) throws IOException, InterruptedException {
        game.awaitLog(line, timeout);
    }

    public int loginPort() {
        return loginPort;
    }

    public int loginManagementPort() {
        return loginManagementPort;
    }

    public int gameManagementPort() {
        return gameManagementPort;
    }

    /** @param meter as Prometheus writes it; its only series has the common tags of the server */
    public double gameGauge(String meter) throws IOException, InterruptedException {
        return gameGauge(meter, "");
    }

    /** @param tag as Prometheus writes it, of the series that is meant */
    public double gameGauge(String meter, String tag) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + gameManagementPort + "/actuator/prometheus"))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofLines())
                .body()
                .filter(line -> line.startsWith(meter + "{") && line.contains(tag))
                .mapToDouble(line -> Double.parseDouble(line.substring(line.lastIndexOf(' ') + 1)))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("The game server has no meter " + meter + " " + tag));
    }

    public int serverId() {
        return serverId;
    }

    /** @param name what the database calls the connections of the server */
    private List<String> arguments(String name, String profiles, String... extra) {
        final String url = "jdbc:postgresql://" + container.getHost() + ":" + container.getFirstMappedPort() + "/"
                + database + "?ApplicationName=" + name;
        final List<String> arguments = new ArrayList<>(List.of(
                "--spring.profiles.active=" + profiles,
                "--spring.datasource.url=" + url,
                // The server roles of the test database cannot log in; the superuser stands in for them.
                "--spring.datasource.username=" + container.getUsername(),
                "--spring.datasource.password=" + container.getPassword(),
                "--server.port=0",
                "--l2nx.gslink.secret=" + GSLINK_SECRET));
        arguments.addAll(List.of(extra));
        return arguments;
    }

    private void awaitReadiness() throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + gameManagementPort + "/actuator/health/readiness"))
                .build();
        final Instant deadline = Instant.now().plus(START_TIMEOUT);
        while (Instant.now().isBefore(deadline)) {
            try {
                if (HTTP.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                    return;
                }
            } catch (IOException e) {
            }
            TimeUnit.MILLISECONDS.sleep(250);
        }
        throw new IllegalStateException("The game server was not ready in " + START_TIMEOUT);
    }
}
