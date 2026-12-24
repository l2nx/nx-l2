/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.boot.ServerExitCode;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.SessionFactory;
import app.l2nx.highfive.Shutdown;
import app.l2nx.highfive.boot.architecture.time.FileReadRules;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogLinks;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.UnconnectedClients;
import app.l2nx.highfive.network.gslink.LoginServerLink;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.GameProtocolRegistry;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.protocol.codec.crypt.GameXorCipher;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The server starts once and its scenes share one world: this class comes first and last, between them the groups, each in a file of its own. */
class HighFiveApplicationTest extends HighFiveServerTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final byte CHARACTER_SELECTION_INFO = 0x09;

    private static final byte[] XOR_KEY_TAIL = {
        (byte) 0xC8, (byte) 0x27, (byte) 0x93, (byte) 0x01, (byte) 0xA1, (byte) 0x6C, (byte) 0x31, (byte) 0x97
    };

    static {
        FirstEntry.watchClasses();
    }

    /** Before every other test: whoever comes first pays for what the start of the server left out. */
    @Nested
    @Order(0)
    class FirstEntry {
        private static final Duration HEAVY = Duration.ofMillis(20);

        private static final Recording CLASSES = new Recording();

        @Autowired
        UnconnectedClients clients;

        // Before the server starts: one class that failed to initialize, and the JVM refuses to watch any of those
        // there are.
        static void watchClasses() {
            try {
                Class.forName(Proof.class.getName(), false, FirstEntry.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
            CLASSES.enable("jdk.MethodTrace")
                    .with("filter", "::<clinit>")
                    .withThreshold(HEAVY)
                    .withoutStackTrace();
            CLASSES.start();
        }

        @Test
        void enter_shouldInitializeNoHeavyClass_onAClientOfAnyProtocol(@TempDir Path directory) throws Exception {
            final Path file = directory.resolve("classes.jfr");
            final List<Player> players = onLoop(() ->
                    clients.ofEachProtocol().stream().map(FirstEntry::playerOf).toList());
            try (CLASSES) {
                final boolean entered = onLoop(() -> {
                    new Opened().commit();
                    players.forEach(player -> PlayerWorldEntry.enter(player, List.of()));
                    final boolean all = players.stream().allMatch(Player::hasEnteredWorld);
                    players.forEach(Player::leaveWorld);
                    Proof.use();
                    return all;
                });
                assertThat(entered).isTrue();
                CLASSES.dump(file);
            }

            final List<RecordedEvent> events = RecordingFile.readAllEvents(file);
            // By the clock of the recording: the whole entry takes less than 0.1 s, so another clock must not judge it.
            final Optional<Instant> opened = events.stream()
                    .filter(event -> event.getEventType().getName().equals(Opened.NAME))
                    .map(RecordedEvent::getStartTime)
                    .findFirst();
            final List<String> initialized = opened.stream()
                    .flatMap(since -> events.stream()
                            .filter(event -> event.getEventType().getName().equals("jdk.MethodTrace"))
                            .filter(event -> event.getStartTime().isAfter(since)))
                    .filter(event -> event.getThread().getJavaName().equals("l2nx-loop-world"))
                    .map(event ->
                            event.<RecordedMethod>getValue("method").getType().getName())
                    .toList();
            assertThat(initialized)
                    .as(
                            "the watch has seen nothing, not even its own heavy class: %d events, the mark of the entry %s",
                            events.size(), opened)
                    .contains(Proof.class.getName());
            assertThat(initialized)
                    .as("heavy classes the first players had to wait for")
                    .containsExactly(Proof.class.getName());
        }

        static Player playerOf(GameClient client) {
            final Player player = StatScenario.player("Firstcomer", PlayerClass.DUELIST, 80);
            client.setAccountId(EntityIds.next());
            client.setPlayer(player);
            player.setClient(client);
            player.setOnline(true);
            return player;
        }

        /** The begin of the entry in the recording itself. */
        @Name(Opened.NAME)
        private static final class Opened extends Event {
            static final String NAME = "l2nx.test.Opened";
        }

        /** Heavy on purpose: without it in the recording the test would see nothing. */
        private static final class Proof {
            static {
                final long end = System.nanoTime() + HEAVY.multipliedBy(2).toNanos();
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            }

            static void use() {}
        }
    }

    @Nested
    @Order(1)
    class Start {
        private static final int MASTER_YOGI = 32_599;
        static final Pattern SCRIPT_LINK = Pattern.compile(
                "=\"bypass\\s+(?:-h\\s+)?(?:npc_%objectId%_)?(Script [^\"$]*)\"", Pattern.CASE_INSENSITIVE);

        @Autowired
        GameProtocolRegistry protocolRegistry;

        @Autowired
        Scripts scripts;

        @Test
        void readiness_shouldBeUp_whenStarted() throws Exception {
            final HttpResponse<String> actual = get("/actuator/health/readiness");

            assertThat(actual.statusCode()).isEqualTo(200);
            final JsonNode body = JSON.readTree(actual.body());
            assertThat(body.path("status").asString()).isEqualTo("UP");
            assertThat(body.path("components").path("db").path("status").asString())
                    .isEqualTo("UP");
        }

        /** A thread takes over the priority of the one that makes it. */
        @Test
        void worldLoop_shouldBeTheOnlyThreadThatGoesBeforeTheOthers() {
            assertThat(Thread.getAllStackTraces().keySet())
                    .filteredOn(thread -> thread.getPriority() == Thread.MAX_PRIORITY)
                    .filteredOn(thread -> (thread.getThreadGroup() != null)
                            && !thread.getThreadGroup().getName().equals("system"))
                    .extracting(Thread::getName)
                    // Of the JDK, for a minute after any child process, as those of the containers of a test.
                    .filteredOn(name -> !name.equals("process reaper"))
                    .containsOnly("l2nx-loop-world");
        }

        @Test
        void clientPort_shouldAcceptTcp_whenStarted() throws Exception {
            try (Socket socket = connect(ServerConfig.PORT_GAME)) {
                assertThat(socket.isConnected()).isTrue();
            }
        }

        @Test
        void clientPort_shouldAnswerTheProtocolVersionWithTheKeyPacket() throws Exception {
            try (Socket socket = connect(ServerConfig.PORT_GAME)) {
                socket.getOutputStream().write(new byte[] {7, 0, 0x0E, 0x11, 0x01, 0, 0});
                final DataInputStream in = new DataInputStream(socket.getInputStream());
                final int length = in.readUnsignedByte() | (in.readUnsignedByte() << 8);
                final byte[] key = new byte[length - 2];
                in.readFully(key);

                assertThat(key[0]).isEqualTo((byte) 0x2E);
                assertThat(key[1]).as("protocol accepted").isEqualTo((byte) 1);
            }
        }

        /** One made later would read its file while the world runs and waits. */
        @Test
        void start_shouldMakeEverySingletonThatReadsAFile() {
            final JavaClasses game = new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages("app.l2nx.highfive");

            assertThat(FileReadRules.singletonsReadingAFile(game))
                    .hasSizeGreaterThan(20)
                    .filteredOn(type -> !LifecycleOrder.CLASSES_IN_USE.contains(type))
                    .isEmpty();
        }

        @Test
        void start_shouldLoadTheWorldOnItsLoop_beforeThePortOpens() {
            final List<String> actual = LifecycleOrder.EVENTS.stream()
                    .takeWhile(event -> !event.startsWith("ready"))
                    .toList();

            assertThat(actual)
                    .containsExactly("load on l2nx-loop-world", "world loaded, port closed", "LivenessState CORRECT");
        }

        @Test
        void readiness_shouldAcceptTraffic_afterTheApplicationIsReady() {
            final List<String> actual = LifecycleOrder.EVENTS.stream()
                    .dropWhile(event -> !event.startsWith("ready"))
                    .limit(2)
                    .toList();

            assertThat(actual).containsExactly("ready, port open", "ReadinessState ACCEPTING_TRAFFIC");
        }

        /** Scripts of the new API only: what the old ones answer is known nowhere. */
        @Test
        void everyLinkOfAScript_shouldHaveAHandler() throws Exception {
            final List<FollowScriptLink> links = new ArrayList<>();
            try (Stream<Path> pages = Files.walk(Path.of("data"))) {
                for (Path page : pages.filter(file -> file.toString().matches(".*\\.html?"))
                        .toList()) {
                    SCRIPT_LINK
                            .matcher(Files.readString(page))
                            .results()
                            .map(link -> DialogLinks.parse(link.group(1).trim()))
                            .filter(FollowScriptLink.class::isInstance)
                            .map(FollowScriptLink.class::cast)
                            .forEach(links::add);
                }
            }

            final CompletableFuture<List<FollowScriptLink>> dead = new CompletableFuture<>();
            WorldPartition.loop()
                    .execute(() -> dead.complete(links.stream()
                            .filter(link -> scripts.owns(link.script())
                                    && !scripts.eventsOf(link.script()).contains(link.event()))
                            .toList()));
            assertThat(dead.get(1, TimeUnit.MINUTES)).isEmpty();
        }

        @Test
        void decay_shouldEndWhatScriptsKeepForTheNpc() throws Exception {
            final ScriptState<AtomicInteger> hits = ScriptState.of(AtomicInteger.class, AtomicInteger::new);
            final CompletableFuture<List<Integer>> counted = new CompletableFuture<>();
            WorldPartition.loop().execute(() -> {
                try {
                    final Npc npc = Quest.addSpawn(MASTER_YOGI, 16_111, 142_850, -2_707, 0);
                    final int alive = hits.of(npc).incrementAndGet();
                    npc.onDecay();
                    // As the respawn does with the same object.
                    npc.setDecayed(false);
                    counted.complete(List.of(alive, hits.of(npc).get()));
                    npc.deleteMe();
                } catch (RuntimeException e) {
                    counted.completeExceptionally(e);
                }
            });

            assertThat(counted.get(1, TimeUnit.MINUTES)).containsExactly(1, 0);
        }

        @Test
        void worldLoop_shouldRunOnItsOwnThread_whenStarted() {
            final boolean actual = Thread.getAllStackTraces().keySet().stream()
                    .anyMatch(thread -> thread.isAlive() && thread.getName().equals("l2nx-loop-world"));

            assertThat(actual).isTrue();
        }

        @Test
        void protocolRegistry_shouldServeBothClients_untilP557ReplacesP267() {
            assertThat(protocolRegistry.adapters())
                    .extracting(GameProtocolAdapter::id)
                    .containsExactlyInAnyOrder(P267Adapter.ID, P557Adapter.ID);
        }
    }

    @Nested
    @Order(2)
    class Management {
        @Test
        void health_shouldBeDown_whenNoLoginServerAnswersTheGsLink() throws Exception {
            final HttpResponse<String> actual = get("/actuator/health");

            assertThat(actual.statusCode()).isEqualTo(503);
            final JsonNode components = JSON.readTree(actual.body()).path("components");
            assertThat(components.path("gsLink").path("status").asString()).isEqualTo("DOWN");
            assertThat(components.path("db").path("status").asString()).isEqualTo("UP");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"build", "git", "java", "os", "process"})
        void info_shouldExposeSection(String section) throws Exception {
            final HttpResponse<String> actual = get("/actuator/info");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(JSON.readTree(actual.body()).path(section).isObject())
                    .as("info section %s", section)
                    .isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"taskScheduler", "applicationTaskExecutor"})
        void prometheus_shouldExposeExecutorMetrics(String executor) throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body())
                    .as("executor %s", executor)
                    .containsPattern("executor_pool_size_threads\\{[^}]*name=\"" + executor + "\"");
        }

        @Test
        void prometheus_shouldExposeTheSessionDrainExecutor() throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).containsPattern("executor_pool_max_threads\\{[^}]*name=\"l2nx-game-packets\"");
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"hikaricp_connections_active", "hikaricp_connections_acquire_seconds_bucket"})
        void prometheus_shouldExposeThePoolOfTheDatabase(String meter) throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).containsPattern("(?m)^" + meter + "\\{[^}]*pool=\"");
        }

        @Test
        void prometheus_shouldExposePlayersOnline() throws Exception {
            final HttpResponse<String> actual = get("/actuator/prometheus");

            assertThat(actual.statusCode()).isEqualTo(200);
            assertThat(actual.body()).contains("l2nx_players_online");
        }

        @Test
        void prometheus_shouldExposeEmptyWorldInbox() {
            // Legacy timers keep posting to the inbox, so a single scrape can catch it mid-drain.
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
                final HttpResponse<String> actual = get("/actuator/prometheus");

                assertThat(actual.statusCode()).isEqualTo(200);
                assertThat(actual.body())
                        .containsPattern("l2nx_engine_inbox_depth\\{[^}]*loop=\"world\"[^}]*\\} 0\\.0");
            });
        }

        @Test
        void prometheus_shouldCountWorldPasses_whenLegacyTimersRun() {
            await().atMost(Duration.ofSeconds(30))
                    .untilAsserted(() -> assertThat(get("/actuator/prometheus").body())
                            .containsPattern(
                                    "(?m)^l2nx_engine_pass_seconds_count\\{[^}]*loop=\"world\"[^}]*\\} [1-9]"));
        }
    }

    /** What scripts, their stored values and the files of the server do on a started one. */
    @Nested
    @Order(3)
    class ScriptGroup extends ScriptScenes {}

    /** Bosses and what their deaths leave. */
    @Nested
    @Order(3)
    class RaidGroup extends RaidScenes {}

    /** The seeds of Gracia and the halls that lead to them. */
    @Nested
    @Order(3)
    class GraciaGroup extends GraciaScenes {}

    /** Runs through an instance of its own. */
    @Nested
    @Order(3)
    class ReflectionGroup extends ReflectionScenes {}

    /** Castles, fortresses and clan halls that change hands. */
    @Nested
    @Order(3)
    class SiegeGroup extends SiegeScenes {}

    /** Blows, casts, buffs and what they are reckoned from. */
    @Nested
    @Order(3)
    class CombatGroup extends CombatScenes {}

    /** What happens to one player: an entry, a death, a ride. */
    @Nested
    @Order(3)
    class PlayerGroup extends PlayerScenes {}

    /** Zones, regions, doors and who is in them. */
    @Nested
    @Order(3)
    class WorldGroup extends WorldScenes {}

    /** After every scene: what the loop loads in play it reads from the disk while the world stands still. */
    @Nested
    @Order(Integer.MAX_VALUE - 2)
    class ClassesInPlay {
        private static final List<String> OF_THE_TESTS =
                List.of("org.assertj.", "org.junit.", "org.mockito.", "net.bytebuddy.");

        @Test
        void loop_shouldLoadNoClass_onceTheServerHasStarted(@TempDir Path directory, TestReporter reporter)
                throws IOException {
            final Path file = directory.resolve("loaded.jfr");
            try (Recording watch = LifecycleOrder.LOADED) {
                watch.dump(file);
            }

            // The file also holds the events of the other recordings of this JVM.
            final List<RecordedEvent> events = RecordingFile.readAllEvents(file).stream()
                    .filter(event -> event.getEventType().getName().equals("jdk.ClassLoad"))
                    .toList();
            assertThat(events).as("the watch has seen nothing").isNotEmpty();

            final Map<Boolean, Map<String, String>> loaded = events.stream()
                    // A thread of the JVM itself has no name in Java.
                    .filter(event -> "l2nx-loop-world"
                            .equals(event.getThread("eventThread").getJavaName()))
                    .filter(event -> !isForTheTests(event))
                    .collect(Collectors.partitioningBy(
                            // A lambda has an address in its name: the JVM makes it in memory.
                            event -> nameOf(event).contains(".0x"),
                            Collectors.toMap(ClassesInPlay::nameOf, ClassesInPlay::stackOf, (first, again) -> first)));
            reporter.publishEntry(
                    "lambdas made by the loop", String.valueOf(loaded.get(true).size()));
            assertThat(loaded.get(false)).isEmpty();
        }

        private static String nameOf(RecordedEvent event) {
            return event.getClass("loadedClass").getName();
        }

        /** Who has asked for the class: without it another run would be needed to find that out. */
        private static String stackOf(RecordedEvent event) {
            return Stream.ofNullable(event.getStackTrace())
                    .flatMap(trace -> trace.getFrames().stream())
                    .map(frame -> "%n    at %s.%s:%d"
                            .formatted(
                                    frame.getMethod().getType().getName(),
                                    frame.getMethod().getName(),
                                    frame.getLineNumber()))
                    .collect(Collectors.joining());
        }

        /** The scenes run on the loop too: a class of the libraries they use, or one that such a library asks for. */
        private static boolean isForTheTests(RecordedEvent event) {
            return Stream.concat(
                            Stream.of(event.getClass("loadedClass")),
                            Stream.ofNullable(event.getStackTrace())
                                    .flatMap(trace -> trace.getFrames().stream())
                                    .map(frame -> frame.getMethod().getType()))
                    .map(RecordedClass::getName)
                    .anyMatch(name -> OF_THE_TESTS.stream().anyMatch(name::startsWith));
        }
    }

    @Nested
    @Order(Integer.MAX_VALUE - 1)
    class Countdown {
        @Test
        void startShutdown_shouldExitWithShutdownCode_whenCountdownEnds() {
            Shutdown.getInstance().startShutdown(null, 0, false);

            verify(serverExit, timeout(10_000)).exit(ServerExitCode.SHUTDOWN);
        }
    }

    // It ends the world of all the others: a class without an order comes before it too.
    @Nested
    @Order(Integer.MAX_VALUE)
    // A separate thread: the stop waits on the shutdown save without taking an interrupt, so only this fails it.
    @Timeout(value = 2, unit = TimeUnit.MINUTES, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    class Stop {
        @Autowired
        NetworkProperties networkProperties;

        @Autowired
        SessionFactory sessionFactory;

        @Autowired
        LoginServerLink loginServerLink;

        // The accepting login port replaces the link only for new requests. Each failed attempt of the link to reach
        // its
        // login server still ends every login that waits for an answer, this one's too.
        @BeforeEach
        void endTheLinkThatOnlyRetries() {
            loginServerLink.shutdown(networkProperties.shutdownTimeout());
        }

        @Test
        void stop_shouldStopPortWorldRuntimeAndNetworkInOrder_withinTheShutdownTimeout_whenASessionIsAuthenticated()
                throws Exception {
            try (Socket client = authenticatedClient("stoptest")) {
                final int eventsBeforeStop = LifecycleOrder.EVENTS.size();
                final long start = System.nanoTime();

                context.stop();

                assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(networkProperties.shutdownTimeout());
                assertThat(sessionFactory.openSessions()).isZero();
                assertStoppedInOrder(eventsBeforeStop);
            }
        }

        private void assertStoppedInOrder(int eventsBeforeStop) {
            assertThat(LifecycleOrder.EVENTS.subList(eventsBeforeStop, LifecycleOrder.EVENTS.size()))
                    .containsExactly(
                            "port stopped, world running",
                            "world shutdown on l2nx-loop-world",
                            "world stopped, runtime running",
                            "runtime stopped, network running");
            assertThat(gameServer.isRunning()).isFalse();
            verifyNoInteractions(serverExit);
        }

        private Socket authenticatedClient(String login) throws IOException {
            final Socket socket = connect(ServerConfig.PORT_GAME);
            try {
                socket.setSoTimeout(10_000);
                final OutputStream out = socket.getOutputStream();
                final DataInputStream in = new DataInputStream(socket.getInputStream());
                out.write(new byte[] {7, 0, 0x0E, 0x11, 0x01, 0, 0});
                final byte[] keyPacket = readFrame(in);
                assertThat(keyPacket[0]).isEqualTo((byte) 0x2E);
                final byte[] key = new byte[16];
                System.arraycopy(keyPacket, 2, key, 0, 8);
                System.arraycopy(XOR_KEY_TAIL, 0, key, 8, 8);
                final GameXorCipher outbound = new GameXorCipher();
                outbound.setKey(key);
                final GameXorCipher inbound = new GameXorCipher();
                inbound.setKey(key);

                out.write(encryptedFrame(outbound, authLogin(login)));

                byte[] frame;
                do {
                    frame = readFrame(in);
                    inbound.decrypt(Unpooled.wrappedBuffer(frame), 0, frame.length);
                } while (frame[0] != CHARACTER_SELECTION_INFO);
                return socket;
            } catch (IOException | RuntimeException | Error e) {
                socket.close();
                throw e;
            }
        }

        private static byte[] authLogin(String login) {
            final ByteBuf body = Unpooled.buffer();
            body.writeByte(0x2B);
            for (char c : login.toCharArray()) {
                body.writeShortLE(c);
            }
            body.writeShortLE(0);
            body.writeIntLE(2).writeIntLE(1).writeIntLE(3).writeIntLE(4);
            return ByteBufUtil.getBytes(body);
        }

        private static byte[] encryptedFrame(GameXorCipher cipher, byte[] body) {
            final ByteBuf frame = Unpooled.buffer(body.length + 2);
            frame.writeShortLE(body.length + 2);
            frame.writeBytes(body);
            cipher.encrypt(frame, 2, body.length);
            return ByteBufUtil.getBytes(frame);
        }

        private static byte[] readFrame(DataInputStream in) throws IOException {
            final int length = in.readUnsignedByte() | (in.readUnsignedByte() << 8);
            final byte[] body = new byte[length - 2];
            in.readFully(body);
            return body;
        }
    }
}
