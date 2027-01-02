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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.html.DialogLinks;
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
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.net.Socket;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.management.JMException;
import javax.management.MBeanServer;
import javax.management.ObjectName;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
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

    /** Before every other test: whoever comes first pays for what the start of the server left out. */
    @Nested
    @Order(0)
    class FirstEntry {
        private static final Duration HEAVY = Duration.ofMillis(20);

        /** Of an entry and an exit in each protocol. Counted: 102, and 168 without the warm-up of the login. */
        private static final int MOST_LAMBDAS = 130;

        @Autowired
        UnconnectedClients clients;

        /**
         * The JVM makes the class of a lambda when its line first runs, 0.15 ms each on a fast machine, and that is most of what a first
         * entry costs over the next ones. Their number is the same on every machine, unlike the time.
         */
        @Test
        void enter_shouldSpendNoHeavyTimeInClassInitializers_onAClientOfAnyProtocol(
                @TempDir Path directory, TestReporter reporter) throws IOException {
            final List<Player> players = onLoop(() ->
                    clients.ofEachProtocol().stream().map(FirstEntry::playerOf).toList());
            final InitializerWatch entry = new InitializerWatch(directory.resolve("entry.log"));
            // A collection in the middle of an initializer counts as its time. After this one the young generation is
            // empty and the entry does not fill it.
            System.gc();
            final Entry entered;
            final Instant began = Instant.now();
            entry.begin();
            try {
                entered = onLoop(() -> enter(players));
            } finally {
                entry.end();
            }
            final Instant ended = Instant.now();
            // Only now: the time of the entry must not hold that of the proof.
            final InitializerWatch proof = new InitializerWatch(directory.resolve("proof.log"));
            proof.begin();
            try {
                onLoop(() -> {
                    Proof.use();
                    return null;
                });
            } finally {
                proof.end();
            }

            assertThat(entered.ofAll()).isTrue();
            assertThat(proof.spent())
                    .as("the watch has not seen its own heavy class: %s", proof.report())
                    .isGreaterThanOrEqualTo(HEAVY);
            assertThat(proof.ofLoop)
                    .as("the watch has not seen its own heavy class: %s", proof.report())
                    .containsKey(Proof.class.getName());
            assertThat(entry.spent().minus(entered.withoutProcessor()))
                    .as(
                            "the first players waited for class initializers: %s%nThe loop was without a processor for %s.",
                            entry.report(), entered.withoutProcessor())
                    .isLessThan(HEAVY);

            final List<String> lambdas = ClassesInPlay.loadedByTheLoop(directory.resolve("lambdas.jfr")).stream()
                    .filter(event -> !event.getStartTime().isBefore(began)
                            && !event.getStartTime().isAfter(ended))
                    .filter(ClassesInPlay::isLambda)
                    .map(event -> ClassesInPlay.nameOf(event) + ClassesInPlay.stackOf(event))
                    .toList();
            reporter.publishEntry("lambdas made by the first entry", String.valueOf(lambdas.size()));
            assertThat(lambdas)
                    .as("lambdas the first players waited for, which the warm-up of the login does not make")
                    .hasSizeBetween(1, MOST_LAMBDAS);
        }

        /**
         * @param withoutProcessor how long the thread of the loop stood still meanwhile: the timer of the JVM counts that as well when it
         *     falls into an initializer, and a machine with more threads than processors does it to one that only makes an object. Windows
         *     counts the time of a thread in steps of 16 ms, so there a heavy initializer may pass; Linux, where CI runs, counts it exactly
         */
        private record Entry(boolean ofAll, Duration withoutProcessor) {}

        private static Entry enter(List<Player> players) {
            final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
            final long ranBefore = threads.getCurrentThreadCpuTime();
            final long began = System.nanoTime();
            players.forEach(player -> PlayerWorldEntry.enter(player, List.of()));
            final boolean all = players.stream().allMatch(Player::hasEnteredWorld);
            players.forEach(Player::leaveWorld);
            final long took = System.nanoTime() - began;
            final long ran = threads.getCurrentThreadCpuTime() - ranBefore;
            return new Entry(all, Duration.ofNanos(Math.max(0, took - ran)));
        }

        static Player playerOf(GameClient client) {
            final Player player = StatScenario.player("Firstcomer", PlayerClass.DUELIST, 80);
            client.setAccountId(EntityIds.next());
            client.setPlayer(player);
            player.setClient(client);
            player.setOnline(true);
            return player;
        }

        /**
         * Heavy on purpose, and no more than that: the timer never counts an initializer shorter than it was, so a
         * watch that works shows at least {@link #HEAVY} for this one, and one that does not shows nothing.
         */
        private static final class Proof {
            static {
                final long end = System.nanoTime() + HEAVY.toNanos();
                while (System.nanoTime() < end) {
                    Thread.onSpinWait();
                }
            }

            static void use() {}
        }

        /**
         * What HotSpot itself says of the class initializers called between {@link #begin} and {@link #end}: its timer
         * of the time spent in them, and its log {@code class+init} for their names. The thread that initializes
         * writes both, so a loaded machine cannot starve them, as it starved a watch of the loop's stack from another
         * thread. JFR has no event for an initializer, and its method trace ({@code jdk.MethodTrace}) rewrote the
         * classes of the whole JVM, after which the server did not start.
         *
         * <p>The timer is read from {@code sun.management}, which is internal: on a JDK without it the test fails, it
         * does not pass.
         *
         * <p>The timer is of the whole JVM: an initializer of another thread in that time counts too, and
         * {@link #report} names it. Loading and linking a class are counted only where an initializer causes them:
         * {@link ClassesInPlay} is about loading.
         */
        private static final class InitializerWatch {
            private static final MBeanServer JMX = ManagementFactory.getPlatformMBeanServer();
            private static final String LOOP = "l2nx-loop-world";
            private static final Pattern CALLED = Pattern.compile("\\[(?<at>\\d+)ns] \\d+ Initializing '(?<name>[^']+)'"
                    + "(?<bare>\\(no method\\))? .* by thread \"(?<thread>.*)\"");

            /**
             * Each class with an initializer that the loop initialized, with the time until the loop initialized its
             * next class, or until the end.
             */
            final Map<String, Duration> ofLoop = new HashMap<>();

            private final List<String> ofOthers = new ArrayList<>();
            private final Path log;
            private long began;
            private long spentBefore;
            private long spentAfter;

            InitializerWatch(Path log) {
                this.log = log;
                try {
                    final ObjectName internal = new ObjectName("sun.management:type=HotspotInternal");
                    if (!JMX.isRegistered(internal)) {
                        JMX.createMBean("sun.management.HotspotInternal", internal);
                    }
                } catch (JMException e) {
                    throw new IllegalStateException("the beans of HotSpot itself could not be registered", e);
                }
                // Not kept: the first reading initializes the classes of JMX, which are not of the work.
                spentInTheJvm();
            }

            void begin() {
                vmLog("what=class+init=info", "decorators=timenanos");
                began = System.nanoTime();
                spentBefore = spentInTheJvm();
            }

            void end() throws IOException {
                spentAfter = spentInTheJvm();
                final long ended = System.nanoTime();
                vmLog("what=all=off");
                read(ended);
            }

            Duration spent() {
                return Duration.ofMillis(spentAfter - spentBefore);
            }

            /** For the message of a failure: the time, then who can have taken it. */
            String report() {
                final String longest = ofLoop.entrySet().stream()
                        .sorted(Map.Entry.<String, Duration>comparingByValue().reversed())
                        .limit(10)
                        .map(one -> String.format(
                                Locale.ROOT, "\n    %.3f ms %s", one.getValue().toNanos() / 1e6, one.getKey()))
                        .collect(Collectors.joining());
                return """
                        %d ms in class initializers, by the timer of the JVM for all its threads.
                        Classes with an initializer on %s: %d. The ten longest until the next class there or the end:%s
                        On other threads, which the timer counts too: %s""".formatted(
                                spent().toMillis(),
                                LOOP,
                                ofLoop.size(),
                                longest,
                                ofOthers.isEmpty() ? "none" : String.join(", ", ofOthers));
            }

            private void read(long ended) throws IOException {
                // The decorator of the log is the clock of System.nanoTime().
                final List<MatchResult> called = Files.readAllLines(log).stream()
                        .flatMap(line -> CALLED.matcher(line).results())
                        .filter(one -> (at(one) >= began) && (at(one) <= ended))
                        .toList();
                final List<MatchResult> byLoop = called.stream()
                        .filter(one -> one.group("thread").equals(LOOP))
                        .toList();
                for (int i = 0; i < byLoop.size(); i++) {
                    final MatchResult one = byLoop.get(i);
                    if (one.group("bare") == null) {
                        final long next = (i + 1 < byLoop.size()) ? at(byLoop.get(i + 1)) : ended;
                        ofLoop.merge(nameOf(one), Duration.ofNanos(next - at(one)), Duration::plus);
                    }
                }
                called.stream()
                        .filter(one -> (one.group("bare") == null)
                                && !one.group("thread").equals(LOOP))
                        .map(one -> "%s on %s".formatted(nameOf(one), one.group("thread")))
                        .forEach(ofOthers::add);
            }

            private static long at(MatchResult called) {
                return Long.parseLong(called.group("at"));
            }

            private static String nameOf(MatchResult called) {
                return called.group("name").replace('/', '.');
            }

            /** Milliseconds in class initializers, since the JVM has started and on all its threads. */
            private static long spentInTheJvm() {
                try {
                    return (Long) JMX.getAttribute(
                            new ObjectName("sun.management:type=HotspotClassLoading"), "ClassInitializationTime");
                } catch (JMException e) {
                    throw new IllegalStateException(
                            "no timer of class initializers: is java.management/sun.management exported to the tests?",
                            e);
                }
            }

            private void vmLog(String... what) {
                final List<String> command = Stream.concat(Stream.of("output=\"file=" + log + "\""), Stream.of(what))
                        .toList();
                final Object answer;
                try {
                    answer = JMX.invoke(
                            new ObjectName("com.sun.management:type=DiagnosticCommand"),
                            "vmLog",
                            new Object[] {command.toArray(String[]::new)},
                            new String[] {String[].class.getName()});
                } catch (JMException e) {
                    throw new IllegalStateException("HotSpot has not taken the log command " + command, e);
                }
                // HotSpot answers a command it could not follow with the reason and no exception.
                if (!answer.toString().isBlank()) {
                    throw new IllegalStateException(
                            "HotSpot has not followed the log command %s: %s".formatted(command, answer));
                }
            }
        }
    }

    @Nested
    @Order(1)
    class Start {
        private static final int MASTER_YOGI = 32_599;
        static final Pattern SCRIPT_LINK = Pattern.compile(
                "=\"bypass\\s+(?:-h\\s+)?(?:npc_%objectId%_)?(Script [^\"$%]*)\"", Pattern.CASE_INSENSITIVE);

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
            try (Socket socket = connect(openPort)) {
                assertThat(socket.isConnected()).isTrue();
            }
        }

        @Test
        void clientPort_shouldAnswerTheProtocolVersionWithTheKeyPacket() throws Exception {
            try (Socket socket = connect(openPort)) {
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

        /** Of the scripts the server has. Links with a %place% are left to the script's test. */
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
                    final Npc npc = spawns().spawn(MASTER_YOGI, new Location(16_111, 142_850, -2_707));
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
            final List<RecordedEvent> events = loadedByTheLoop(directory.resolve("loaded.jfr"));
            LifecycleOrder.LOADED.close();
            assertThat(events).as("the watch has seen nothing").isNotEmpty();

            final Map<Boolean, Map<String, String>> loaded = events.stream()
                    .filter(event -> !isForTheTests(event))
                    .collect(Collectors.partitioningBy(
                            ClassesInPlay::isLambda,
                            Collectors.toMap(ClassesInPlay::nameOf, ClassesInPlay::stackOf, (first, again) -> first)));
            reporter.publishEntry(
                    "lambdas made by the loop", String.valueOf(loaded.get(true).size()));
            assertThat(loaded.get(false)).isEmpty();
        }

        /** All since the server has started. */
        static List<RecordedEvent> loadedByTheLoop(Path file) throws IOException {
            LifecycleOrder.LOADED.dump(file);
            // The file also holds the events of the other recordings of this JVM.
            return RecordingFile.readAllEvents(file).stream()
                    .filter(event -> event.getEventType().getName().equals("jdk.ClassLoad"))
                    // A thread of the JVM itself has no name in Java.
                    .filter(event -> "l2nx-loop-world"
                            .equals(event.getThread("eventThread").getJavaName()))
                    .toList();
        }

        /** It has an address in its name: the JVM makes it in memory. */
        static boolean isLambda(RecordedEvent event) {
            return nameOf(event).contains(".0x");
        }

        static String nameOf(RecordedEvent event) {
            return event.getClass("loadedClass").getName();
        }

        /** Who has asked for the class: without it another run would be needed to find that out. */
        static String stackOf(RecordedEvent event) {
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
            final Socket socket = connect(openPort);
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
