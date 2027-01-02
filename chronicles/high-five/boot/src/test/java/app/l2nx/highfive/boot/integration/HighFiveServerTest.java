/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.ServerExit;
import app.l2nx.boot.integration.BootSmokeTest;
import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.engine.core.session.command.CommandDispatcher;
import app.l2nx.highfive.GameServer;
import app.l2nx.highfive.OpenGamePort;
import app.l2nx.highfive.WorldLoader;
import app.l2nx.highfive.WorldShutdown;
import app.l2nx.highfive.boot.integration.recording.RecordedFight;
import app.l2nx.highfive.config.GeoSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.SeedOfDestruction;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.hellbound.HellboundIsland;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginPort;
import app.l2nx.highfive.login.command.AuthenticationResult;
import app.l2nx.highfive.network.LoginWarmUp;
import app.l2nx.highfive.network.protocol.text.TextFiles;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.raidboss.RaidBossPointsManager;
import app.l2nx.highfive.script.ScriptLoader;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.script.ServerValues;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.highfive.world.spawn.Spawns;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.MeterRegistry;
import io.netty.util.ResourceLeakDetector;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.management.JMException;
import javax.management.ObjectName;
import jdk.jfr.Recording;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.AvailabilityState;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.Lifecycle;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

/** The engine keeps static state, so the nested classes share one context and run in a fixed order, the engine stop last. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
            "l2nx.gslink.secret=high-five-application-test-secret",
            // Port 1 refuses at once, so the GS-link only retries in the background; 9014 may be another session's.
            "spring.grpc.client.channel.login.target=static://127.0.0.1:1",
            // The system picks it: 7777 may be taken by another server on this machine.
            "l2nx.game.client.port=0"
        })
// Imported explicitly: the nested test classes would not detect a configuration nested in the outer one.
@Import(HighFiveServerTest.LifecycleOrder.class)
abstract class HighFiveServerTest extends BootSmokeTest {
    static {
        storeWorldState();
    }

    @MockitoBean
    ServerExit serverExit;

    @Autowired
    GameServer gameServer;

    @Autowired
    ConfigurableApplicationContext context;

    static <T> T onLoop(Supplier<T> work) {
        final CompletableFuture<T> done = new CompletableFuture<>();
        WorldPartition.offer(() -> {
            try {
                done.complete(work.get());
            } catch (RuntimeException | Error e) {
                done.completeExceptionally(e);
            }
        });
        return done.orTimeout(2, TimeUnit.MINUTES).join();
    }

    static volatile int openPort;

    /** As its script does when the time has come. */
    void callTheBoss(String name) {
        ReflectionTestUtils.invokeMethod(newScript(name), "comeBack");
    }

    /** What its script does when the server has started. */
    void restartTheBoss(String name) {
        ReflectionTestUtils.invokeMethod(newScript(name), "restore");
    }

    Object newScript(String name) {
        return registration(name).script();
    }

    ScriptRegistration registration(String name) {
        @SuppressWarnings("unchecked")
        final Map<String, ScriptRegistration> scripts = (Map<String, ScriptRegistration>)
                ReflectionTestUtils.getField(context.getBean(Scripts.class), "registrations");
        return scripts.get(name);
    }

    /** A link of a page of the script, as the player follows it at the NPC. */
    void click(String script, String link, Npc npc, Player player) {
        context.getBean(Scripts.class).click(script, link, player, npc);
    }

    void talk(String script, Npc npc, Player player) {
        context.getBean(Scripts.class).talk(script, player, npc);
    }

    Quests quests() {
        return context.getBean(Quests.class);
    }

    Spawns spawns() {
        return context.getBean(Spawns.class);
    }

    static Player hero(RecordedFight fight) {
        return fight.creature("hero");
    }

    /** The database knows no character of a scene, and could not store what it has earned. */
    static void forget(Player player) {
        player.removeFromBossZone();
        RaidBossPointsManager.getInstance().forgetCharacter(player.getObjectId(), player.getCharacterId());
    }

    static UUID insertCharacter(JdbcClient jdbc) {
        final UUID id = EntityIds.next();
        jdbc.sql("""
                INSERT INTO characters (
                    id, account_id, name, race, sex, face, hair_style, hair_color, class_id, base_class_id,
                    character_level, max_hp, current_hp, current_cp, max_mp, current_mp,
                    x, y, z, created_at, last_access_at)
                VALUES (?, ?, ?, 'HUMAN', 'MALE', 0, 0, 0, 0, 0, 1, 100, 100, 50, 30, 30, 0, 0, 0, now(), now())
                """)
                .params(
                        id,
                        EntityIds.next(),
                        "r" + id.toString().replace("-", "").substring(17))
                .update();
        return id;
    }

    /** The passes of a scene of {@link RecordedFight#stageForMeasuring}: how long the longest of each stage took. */
    static final class PassWatch {
        static final Duration STEP = Duration.ofMillis(100);
        /** From one pass to the next: a crowd has its share of each such interval, as on a server. */
        private static final Duration INTERVAL = Duration.ofMillis(10);

        private static final Duration LIMIT = Duration.ofMillis(50);

        private static final List<GarbageCollectorMXBean> COLLECTORS = ManagementFactory.getGarbageCollectorMXBeans();

        private final Map<String, Duration> longest = new LinkedHashMap<>();

        private PassWatch() {}

        /** Plays the scene twice: another program may take the time of one run, hardly of the same stage in both. */
        static void requireShortPasses(Consumer<PassWatch> scene) {
            final PassWatch first = new PassWatch();
            final PassWatch second = new PassWatch();
            // Of a test, never of a server: it notes a stack trace for every write into a frame.
            final ResourceLeakDetector.Level leaks = ResourceLeakDetector.getLevel();
            ResourceLeakDetector.setLevel(ResourceLeakDetector.Level.DISABLED);
            try {
                scene.accept(first);
                scene.accept(second);
            } finally {
                ResourceLeakDetector.setLevel(leaks);
            }
            second.longest.forEach((stage, pass) -> first.longest.merge(stage, pass, ObjectUtils::min));

            assertThat(first.longest)
                    .isNotEmpty()
                    .allSatisfy((stage, pass) ->
                            assertThat(pass).as("the longest pass: " + stage).isLessThan(LIMIT));
        }

        /**
         * @param piece the stage begins with it
         * @param afterEachStep does what the clients do and looks at the world; nobody asks how long that takes
         */
        void play(RecordedFight fight, String stage, Duration time, Runnable piece, Runnable afterEachStep) {
            watch(stage, () -> fight.act(piece));
            for (long step = 0; step < time.dividedBy(STEP); step++) {
                for (long pass = 0; pass < STEP.dividedBy(INTERVAL); pass++) {
                    watch(stage, () -> fight.play(INTERVAL, INTERVAL));
                }
                fight.act(afterEachStep);
            }
        }

        /** The same, and whoever of them has been sent somewhere arrives with the next step. */
        void play(RecordedFight fight, List<String> players, String stage, Duration time, Runnable piece) {
            play(
                    fight,
                    stage,
                    time,
                    piece,
                    () -> players.stream()
                            .map(fight::<Player>creature)
                            .filter(player -> (player != null) && player.isTeleporting())
                            .forEach(Player::onTeleported));
        }

        private void watch(String stage, Runnable pass) {
            final long begin = System.nanoTime();
            final long pausedBefore = pausedMillis();
            pass.run();
            final long paused = pausedMillis() - pausedBefore;
            final Duration took = Duration.ofNanos(System.nanoTime() - begin).minusMillis(paused);
            longest.merge(stage, took, ObjectUtils::max);
        }

        /**
         * All pauses of the collector so far. They belong to the JVM of the tests, not to the pass they fall into: G1 may stop it for more
         * than the limit, and about once in each play, so at the same stage of both. The server runs on ZGC, which stops it for less than a
         * millisecond; its beans would count here how long it works beside the program.
         */
        private static long pausedMillis() {
            return COLLECTORS.stream()
                    .mapToLong(GarbageCollectorMXBean::getCollectionTime)
                    .sum();
        }
    }

    /** The recorded lines of a scene. */
    static List<String> recorded(String resource) throws IOException {
        try (InputStream file = HighFiveApplicationTest.class.getResourceAsStream(resource)) {
            assertThat(file).as("a record of the scene").isNotNull();
            return new String(file.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList();
        }
    }

    /** Where a run leaves what it has got, to replace a record that has changed on purpose. */
    static Path ofTheRun(String folder) {
        return Path.of(System.getProperty("java.io.tmpdir"), folder);
    }

    static void write(Path folder, String file, List<String> lines) throws IOException {
        Files.createDirectories(folder);
        Files.write(folder.resolve(file), lines);
    }

    static void storeWorldState() {
        try (HikariDataSource dataSource = PostgresDatabase.migratedSuperuserSchema("game", "db/game-changelog.yaml")) {
            final JdbcClient jdbc = JdbcClient.create(dataSource);
            jdbc.sql("""
                INSERT INTO castle_states (castle_id, tax_percent, treasury, siege_at, registration_ends_at)
                VALUES (1, 10, 1000, now() + interval '7 days', now() + interval '6 days')\
                """).update();
            jdbc.sql("INSERT INTO fort_states (fort_id, siege_at) VALUES (101, now() + interval '1 day')")
                    .update();
            jdbc.sql("INSERT INTO clan_hall_states (clan_hall_id, paid_until, paid) VALUES (22, now() + interval '7"
                            + " days', true)")
                    .update();
            jdbc.sql("""
                INSERT INTO siegable_clan_hall_states (clan_hall_id, next_siege_at)
                VALUES (21, now() + interval '7 days')\
                """).update();
            jdbc.sql("""
                INSERT INTO grand_boss_states (npc_id, status, respawn_at, current_hp, current_mp)
                VALUES (29001, 3, now() + interval '1 day', 1, 1)\
                """).update();
            jdbc.sql("""
                INSERT INTO raid_boss_states (npc_id, respawn_at, current_hp, current_mp)
                VALUES (25001, now() + interval '1 day', 1, 1)\
                """).update();
            jdbc.sql("INSERT INTO territory_states (territory_id, owned_ward_territory_ids) VALUES (81, '{81}')")
                    .update();
        }
    }

    /**
     * Probes look the beans up when they run: a bean they depended on would start before them.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class LifecycleOrder {
        static final List<String> EVENTS = new CopyOnWriteArrayList<>();
        /** Of classes with an object when the server has just started. */
        static final Set<String> CLASSES_IN_USE = ConcurrentHashMap.newKeySet();

        @EventListener
        void rememberTheClassesInUse(ApplicationStartedEvent started) throws JMException {
            final String histogram = (String) ManagementFactory.getPlatformMBeanServer()
                    .invoke(
                            new ObjectName("com.sun.management:type=DiagnosticCommand"),
                            "gcClassHistogram",
                            new Object[] {null},
                            new String[] {String[].class.getName()});
            // Rank, objects, bytes, class and its module.
            histogram
                    .lines()
                    .map(line -> line.trim().split("\\s+"))
                    .filter(columns -> columns.length > 3)
                    .forEach(columns -> CLASSES_IN_USE.add(columns[3]));
        }

        /** Every class the JVM loads once the server has started. */
        static final Recording LOADED = new Recording();

        @EventListener
        void watchTheClasses(ApplicationStartedEvent started) {
            LOADED.enable("jdk.ClassLoad").withoutThreshold().withStackTrace();
            LOADED.start();
        }

        @EventListener
        void rememberTheOpenPort(ApplicationStartedEvent started) {
            openPort = OpenGamePort.of(started.getApplicationContext().getBean(GameServer.class));
        }

        @Bean
        @Primary
        WorldLoader recordingWorldLoader(
                ServerExit serverExit,
                MeterRegistry meterRegistry,
                ScriptLoader scripts,
                ServerValues serverValues,
                ServerPeriods serverPeriods,
                GraciaSeeds graciaSeeds,
                SeedOfDestruction seedOfDestruction,
                SeedOfInfinity seedOfInfinity,
                HellboundIsland hellboundIsland,
                TextFiles texts,
                LoginWarmUp loginWarmUp,
                GeoSettings geoSettings) {
            return new WorldLoader(
                    serverExit,
                    meterRegistry,
                    scripts,
                    serverValues,
                    serverPeriods,
                    graciaSeeds,
                    seedOfDestruction,
                    seedOfInfinity,
                    hellboundIsland,
                    texts,
                    loginWarmUp,
                    geoSettings) {
                @Override
                public void load() {
                    super.load();
                    EVENTS.add("load on " + Thread.currentThread().getName());
                }
            };
        }

        @Bean
        @Primary
        WorldShutdown recordingWorldShutdown() {
            return new WorldShutdown() {
                @Override
                public void run() {
                    EVENTS.add("world shutdown on " + Thread.currentThread().getName());
                    super.run();
                }
            };
        }

        @Bean
        SmartLifecycle betweenWorldAndPort(ApplicationContext context) {
            return new Probe(
                    SmartLifecycle.DEFAULT_PHASE - 1,
                    () -> state(world(context), "world loaded", "world not loaded") + ", "
                            + (OpenGamePort.isOpen(context.getBean(GameServer.class)) ? "port open" : "port closed"),
                    () -> (listening() ? "port open" : "port stopped") + ", "
                            + state(world(context), "world running", "world stopped"));
        }

        @Bean
        SmartLifecycle betweenRuntimeAndWorld(ApplicationContext context) {
            return new Probe(
                    PartitionRuntime.PHASE + 1,
                    () -> null,
                    () -> state(world(context), "world running", "world stopped") + ", "
                            + state(context.getBean(PartitionRuntime.class), "runtime running", "runtime stopped"));
        }

        @Bean
        SmartLifecycle betweenNetworkAndRuntime(ApplicationContext context) {
            return new Probe(
                    PartitionRuntime.PHASE - 1,
                    () -> null,
                    () -> state(context.getBean(PartitionRuntime.class), "runtime running", "runtime stopped") + ", "
                            + state(context.getBean(GameServer.class), "network running", "network stopped"));
        }

        @Bean
        @Primary
        LoginPort acceptingLoginPort(ObjectProvider<CommandDispatcher> commands) {
            return new LoginPort() {
                @Override
                public boolean authenticate(UUID requestId, String login, SessionKey key) {
                    commands.getObject()
                            .submit(AuthenticationResult.builder()
                                    .requestId(requestId)
                                    .accountId(UUID.nameUUIDFromBytes(login.getBytes(StandardCharsets.UTF_8)))
                                    .accepted(true)
                                    .build());
                    return true;
                }

                @Override
                public void accountsEntered(List<UUID> accountIds) {}

                @Override
                public void accountLeft(UUID accountId) {}

                @Override
                public void reportRoute(UUID accountId, List<String> route) {}

                @Override
                public void sendCommand(LoginCommand command) {}

                @Override
                public void commandApplied(UUID commandId) {}

                @Override
                public void reportCharacters(UUID accountId, int count, List<Instant> deleteTimes) {}

                @Override
                public void publishListing(Map<ListingAttribute, Integer> attributes) {}
            };
        }

        @Bean
        ApplicationListener<ApplicationReadyEvent> readyRecorder() {
            return event -> EVENTS.add("ready, " + (listening() ? "port open" : "port closed"));
        }

        @Bean
        ApplicationListener<AvailabilityChangeEvent<?>> availabilityRecorder() {
            return event -> {
                final AvailabilityState state = event.getState();
                EVENTS.add(state.getClass().getSimpleName() + " " + state);
            };
        }

        private static Lifecycle world(ApplicationContext context) {
            return context.getBean("app.l2nx.highfive.partition.WorldLifecycle", Lifecycle.class);
        }

        private static String state(Lifecycle lifecycle, String running, String stopped) {
            return lifecycle.isRunning() ? running : stopped;
        }

        private static boolean listening() {
            try (Socket socket = connect(openPort)) {
                return socket.isConnected();
            } catch (IOException e) {
                return false;
            }
        }
    }

    static final class Probe implements SmartLifecycle {
        private final int phase;
        private final Supplier<String> onStart;
        private final Supplier<String> onStop;
        private volatile boolean running;

        Probe(int phase, Supplier<String> onStart, Supplier<String> onStop) {
            this.phase = phase;
            this.onStart = onStart;
            this.onStop = onStop;
        }

        @Override
        public void start() {
            record(onStart.get());
            running = true;
        }

        @Override
        public void stop() {
            record(onStop.get());
            running = false;
        }

        @Override
        public boolean isRunning() {
            return running;
        }

        @Override
        public int getPhase() {
            return phase;
        }

        private static void record(String event) {
            if (event != null) {
                LifecycleOrder.EVENTS.add(event);
            }
        }
    }
}
