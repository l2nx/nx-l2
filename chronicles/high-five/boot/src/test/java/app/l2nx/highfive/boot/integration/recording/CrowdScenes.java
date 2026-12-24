/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeGuardManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.taskmanagers.RespawnTaskManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.ReflectionUtils;
import org.springframework.util.unit.DataSize;
import sun.reflect.ReflectionFactory;

/** Temporary: what a crowd of 2,500 costs the world loop, scene by scene, with the replication of the server. */
public final class CrowdScenes {
    // For the gathering only, which is not measured: they shall see each other soon.
    private static final ViewProperties SOON = ViewProperties.builder()
            .fillRate(DataSize.ofGigabytes(100))
            .unsentLimit(DataSize.ofGigabytes(1))
            .build();
    /** Little damage: nobody may die, who has no HP is no target any more. */
    private static final int POWER_STRIKE = 3;
    /** A debuff of Antharas for everybody within 850, without a limit. */
    private static final int CURSE_AROUND = 4_109;

    private static final class Client extends GameClient {
        private final Session session = bareSession();
        private final ClientPort port;

        Client(GameConnection connection) {
            super(connection);
            port = new GameClientAdapter(connection);
            connection.bind(session, this);
        }

        @Override
        public Session session() {
            return session;
        }

        @Override
        public ClientPort port() {
            return port;
        }

        @Override
        public SessionState getConnectionState() {
            return SessionState.AUTHED;
        }
    }

    /** Real, without its constructor: a mock would cost more than what is measured. */
    private static Session bareSession() {
        try {
            final Session session = (Session) ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(Session.class, Object.class.getDeclaredConstructor())
                    .newInstance();
            final Field signalled = Session.class.getDeclaredField("signalled");
            signalled.setAccessible(true);
            signalled.set(session, new AtomicBoolean(true));
            return session;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Pass(int number, long micros, long cpu, long waited, String ended) {
        /** Neither at work nor ready to: that is not the scene, see #529. */
        boolean isAsleep() {
            return micros > 20_000 && cpu + waited < micros / 2;
        }
    }

    private final RecordedFight fight;
    private final CrowdConnections connections;
    private final RecordedFight.Characters characters;
    private final boolean summons;
    private final ApplicationContext server;
    private final List<Player> all = new ArrayList<>();
    private final List<Location> places = new ArrayList<>();
    private final CastleZone castle = CastleManager.getInstance().getCastleById(3).getResidenceZone();
    private final Supplier<Location> somewhere = switch (System.getenv("SCENE")) {
        case "fort" -> () -> FortManager.getInstance().getFortById(112).getZone().getZone().getRandomPoint();
        case "hall" -> () -> hall().getSiegeZone().getZone().getRandomPoint();
        case "hellbound" -> () -> new Location(-27220 + ThreadLocalRandom.current().nextInt(-150, 151), 256594 + ThreadLocalRandom.current().nextInt(-150, 151), -1927);
        default -> () -> castle.getZone().getRandomPoint();
    };
    private int loaded;

    private CrowdScenes(RecordedFight fight, ApplicationContext server, RecordedFight.Characters characters, boolean summons) {
        this.fight = fight;
        this.characters = characters;
        this.summons = summons;
        this.server = server;
        connections = new CrowdConnections(server.getBean(P267Adapter.class), 267, 8);
    }

    public static void measure(RecordedFight fight, ApplicationContext server, RecordedFight.Characters characters, int crowd) {
        final String name = System.getenv("SCENE");
        final CrowdScenes scene = new CrowdScenes(fight, server, characters, name.endsWith("summons"));
        try {
            final ViewFilling filling = new ViewFilling(SOON, Duration.ofSeconds(1), System::nanoTime);
            final ViewFilling ofTheServer = Replication.swapFilling(filling);
            fight.act(() -> filling.install(Loop.current()));
            // Or the Warpgate sends everybody without its quest to the mainland.
            GeneralConfig.HELLBOUND_WITHOUT_QUEST = true;
            scene.gather(crowd);
            Replication.swapFilling(ofTheServer);
            switch (name.split("-")[0]) {
                case "newcomer" -> scene.newcomers();
                case "blow" -> scene.blow();
                case "curse" -> scene.curse();
                case "kick" -> scene.kick();
                case "exit" -> scene.exits();
                case "corpses" -> scene.corpses();
                case "fort" -> {
                    final FortSiegeGuardManager guards = FortManager.getInstance().getFortById(112).getSiege().getSiegeGuardManager();
                    scene.siegeGuards(guards, "siegeGuardSpawn", guards::spawnSiegeGuard, guards::unspawnSiegeGuard);
                }
                case "hall" -> {
                    final ClanHallSiegeEngine siege = hall().getSiege();
                    fight.act(siege::loadGuards);
                    scene.siegeGuards(siege, "guards", () -> ReflectionTestUtils.invokeMethod(siege, "spawnSiegeGuards"), () -> ReflectionTestUtils.invokeMethod(siege, "unSpawnSiegeGuards"));
                }
                case "banish" -> scene.banish();
                case "hellbound" -> scene.hellbound();
                case "ends" -> scene.ends();
                case "storm" -> new Storm(fight, scene.connections, server, scene.all, scene.places, scene.boss()).play();
                case "land" -> scene.land();
                default -> throw new IllegalArgumentException(name);
            }
            System.out.println("SCENE " + name + " END");
        } finally {
            fight.act(() -> scene.all.stream().filter(Player::isOnline).forEach(Player::leaveWorld));
            scene.connections.close();
        }
    }

    private static SiegableHall hall() {
        return CHSiegeManager.getInstance().getSiegableHall(34);
    }

    /** Of the server itself: the largest fort and the largest clan hall. The spawns of a fort are the same in every siege. */
    private void siegeGuards(Object holder, String field, Runnable begins, Runnable ends) {
        final Set<Npc> before = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int siege = 1; siege <= 3; siege++) {
            @SuppressWarnings("unchecked")
            final List<Spawn> guards = List.copyOf((Collection<Spawn>) ReflectionTestUtils.getField(holder, field));
            final BooleanSupplier stand = () -> guards.stream().map(Spawn::getLastSpawn).allMatch(guard -> guard != null && guard.isSpawned() && !guard.isDead() && !before.contains(guard));
            final String begun = play(begins, null, stand, 20_000);
            say("siege " + siege + " begins, " + guards.size() + " guards", begun + ", new ones stand " + stand.getAsBoolean() + count(guards));
            // One in four falls in the fight, the last ones just before the end.
            for (int i = 0; i < guards.size(); i += 4) {
                final Npc guard = guards.get(i).getLastSpawn();
                fight.act(() -> guard.doDie(guard));
                live(i < guards.size() / 2 ? 1 : 0);
            }
            guards.forEach(guard -> before.addAll(npcsOf(guard)));
            say("siege " + siege + " ends", play(ends, null, () -> false, 3_000));
            // The corpses go, and who fell in the fight would come back after ten minutes.
            live(650);
            say("after siege " + siege, "still there" + count(guards));
        }
    }

    /** From level 4 to 5 and back: the largest change, 180 spawns, by the script of the server itself. */
    private void hellbound() {
        final Quest engine = ScriptManager.getInstance().getScript("HellboundEngine");
        final Object data = ReflectionTestUtils.invokeMethod(ClassUtils.resolveClassName(engine.getClass().getPackageName() + ".HellboundSpawns", engine.getClass().getClassLoader()), "getInstance");
        @SuppressWarnings("unchecked")
        final List<Spawn> spawns = List.copyOf((Collection<Spawn>) ReflectionTestUtils.invokeMethod(data, "getSpawns"));
        fight.act(() -> change(engine, 4));
        live(30);
        for (int round = 1; round <= 3; round++) {
            for (int level : new int[] {5, 4}) {
                final BooleanSupplier over = () -> spawns.stream().allMatch(spawn -> isOf(data, spawn, level) == stands(spawn));
                final long gone = spawns.stream().filter(spawn -> !isOf(data, spawn, level) && stands(spawn)).count();
                final long due = spawns.stream().filter(spawn -> isOf(data, spawn, level) && !stands(spawn)).count();
                final String took = play(() -> change(engine, level), null, over, 5_000);
                say("round " + round + ", level " + level + ", " + due + " come, " + gone + " go", took + ", as it should be " + over.getAsBoolean());
                live(10);
            }
        }
    }

    private static void change(Quest engine, int level) {
        ReflectionTestUtils.invokeMethod(engine, "setLevel", level);
        ReflectionTestUtils.invokeMethod(engine, "onLevelChange", level);
    }

    private static boolean isOf(Object data, Spawn spawn, int level) {
        final int least = ReflectionTestUtils.invokeMethod(data, "getSpawnMinLevel", spawn);
        final int most = ReflectionTestUtils.invokeMethod(data, "getSpawnMaxLevel", spawn);
        return least <= level && level <= most;
    }

    private static boolean stands(Spawn spawn) {
        return spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned();
    }

    @SuppressWarnings("unchecked")
    private static List<Npc> npcsOf(Spawn spawn) {
        return List.copyOf((Collection<Npc>) ReflectionTestUtils.getField(spawn, "spawnedNpcs"));
    }

    private static String count(List<Spawn> guards) {
        return ", alive " + guards.stream().flatMap(guard -> npcsOf(guard).stream()).filter(guard -> guard.isSpawned() && !guard.isDead()).count()
                + ", dead " + guards.stream().flatMap(guard -> npcsOf(guard).stream()).filter(guard -> guard.isSpawned() && guard.isDead()).count()
                + ", spawns with more than one " + guards.stream().filter(guard -> npcsOf(guard).stream().filter(Npc::isSpawned).count() > 1).count();
    }

    /** With what the server looks for once a second. */
    private void live(int seconds) {
        for (int i = 0; i < seconds; i++) {
            fight.act(() -> {
                DecayTaskManager.getInstance().run();
                RespawnTaskManager.getInstance().run();
            });
            settle(20);
        }
    }

    /** 200 monsters die together: their corpses are due in one second, and so are their respawns. */
    private void corpses() {
        final List<Spawn> spawns = new ArrayList<>();
        fight.act(() -> {
            for (int i = 0; i < 200; i++) {
                try {
                    final Spawn spawn = new Spawn(20_148);
                    final Location place = places.get(i * 12);
                    spawn.setXYZ(place.getX() + 10, place.getY(), place.getZ());
                    spawn.setAmount(1);
                    spawn.setRespawnDelay(20);
                    spawns.add(spawn);
                    MassWork.run(MassWork.Kind.CROWD, spawn::init);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        });
        settleUntil("all stand", () -> spawns.stream().allMatch(spawn -> spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned()));
        for (int round = 1; round <= 3; round++) {
            final List<Npc> monsters = spawns.stream().map(Spawn::getLastSpawn).toList();
            fight.act(() -> monsters.forEach(monster -> MassWork.run(MassWork.Kind.CROWD, () -> monster.doDie(monster))));
            settleUntil("all are dead", () -> monsters.stream().allMatch(Npc::isDead));
            long corpse = 0;
            for (Npc monster : monsters) {
                corpse = Math.max(corpse, DecayTaskManager.getInstance().getRemainingTime(monster));
            }
            // Until all are due; nobody has looked meanwhile.
            settle((int) (corpse / 50) + 20);
            say("the corpses of " + monsters.stream().filter(Npc::isDead).count() + " are due, round " + round,
                    play(() -> DecayTaskManager.getInstance().run(), null, () -> monsters.stream().noneMatch(Npc::isSpawned), 20_000)
                            + ", left " + monsters.stream().filter(Npc::isSpawned).count());
            settle(25 * 20);
            say("they come back, round " + round,
                    play(() -> RespawnTaskManager.getInstance().run(), null, () -> spawns.stream().allMatch(spawn -> spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned()), 20_000)
                            + ", standing " + spawns.stream().filter(spawn -> spawn.getLastSpawn() != null && spawn.getLastSpawn().isSpawned()).count());
            settle(60);
        }
    }

    private void settleUntil(String what, BooleanSupplier happened) {
        for (int i = 0; i < 2_000 && !happened.getAsBoolean(); i++) {
            settle(1);
        }
        if (!happened.getAsBoolean()) {
            throw new IllegalStateException("Not so: " + what);
        }
    }

    private static void say(String what, String result) {
        System.out.println("SCENE " + System.getenv("SCENE") + " | " + what + " | " + result);
    }

    private void gather(int crowd) {
        while (all.size() < crowd) {
            final List<Player> some = new ArrayList<>();
            final int count = Math.min(50, crowd - all.size());
            fight.act(() -> {
                for (int i = 0; i < count; i++) {
                    some.add(load());
                }
                some.forEach(this::enter);
            });
            settle(5);
        }
        untilAllSeeAll();
        for (ReplicationLane lane : List.of(ReplicationLane.VIEWERS, ReplicationLane.RELATIONS)) {
            untilServed(lane);
        }
        // A player becomes a crowd within the time between two choices.
        settle(60);
        final long[] count = new long[3];
        fight.act(() -> all.forEach(player -> {
            count[0] += player.crowd() == null ? 0 : 1;
            count[1] += player.clientView().objects().size();
            count[2] += player.hasSummon() && player.getSummon().isSpawned() ? 1 : 0;
        }));
        if (count[1] < (long) all.size() * (all.size() - 1)) {
            throw new IllegalStateException("The crowd does not see itself: " + count[1]);
        }
        say("gathered", all.size() + " players, crowds " + count[0] + ", in view of each " + count[1] / all.size() + ", summons " + count[2]);
        fight.act(() -> all.forEach(player -> player.setMortal(false)));
    }

    private Player load() {
        final int n = loaded++;
        final Player player = characters.load("crowd" + n, PlayerClass.DUELIST, 80);
        final Client client = new Client(connections.connect());
        client.setAccountName("crowd" + n);
        client.setPlayer(player);
        player.setClient(client);
        player.setOnline(true);
        places.add(closePlace());
        all.add(player);
        return player;
    }

    private void enter(Player player) {
        final int n = all.indexOf(player);
        final Location place = places.get(n);
        player.spawnMe(place.getX(), place.getY(), place.getZ());
        if (summons) {
            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(14_111), player);
            servitor.setLifeTime(3_600_000);
            servitor.setLifeTimeRemaining(3_600_000);
            player.setPet(servitor);
            servitor.spawnMe(place.getX() + 20, place.getY(), place.getZ());
        }
        if (n % 9 == 0) {
            player.setParty(new Party(player, PartyDistributionType.FINDERS_KEEPERS));
        } else {
            player.joinParty(all.get(n - n % 9).getParty());
        }
    }

    /** All of them near enough for everybody to see everybody, and for one skill to reach them. */
    private Location closePlace() {
        Location place = somewhere.get();
        while (!places.isEmpty() && Math.hypot(place.getX() - places.getFirst().getX(), place.getY() - places.getFirst().getY()) > 450) {
            place = somewhere.get();
        }
        return place;
    }

    private void untilAllSeeAll() {
        final boolean[] waits = {true};
        for (int i = 0; waits[0] && i < 400; i++) {
            settle(10);
            fight.act(() -> waits[0] = all.stream().anyMatch(player -> player.clientView().isWaiting()));
        }
    }

    /** Somebody always has something to be sent: each is awaited until its queue was empty once. */
    private void untilServed(ReplicationLane lane) {
        final Set<Player> waiting = new HashSet<>(all);
        for (int i = 0; !waiting.isEmpty() && i < 200; i++) {
            settle(20);
            fight.act(() -> waiting.removeIf(player -> player.changedState(lane).isEmpty()));
        }
        say("left of the gathering in " + lane, String.valueOf(waiting.size()));
    }

    private void settle(int steps) {
        for (int i = 0; i < steps; i++) {
            fight.skip(Duration.ofMillis(50));
            connections.drain();
        }
    }

    /** What the kernel says of this thread: ns ready without a processor. */
    private static long waitedNanos() {
        try {
            return Long.parseLong(Files.readString(Path.of("/proc/thread-self/schedstat")).trim().split(" ")[1]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Of this thread since its start: without and with a read from the disk. */
    private static long[] faults() {
        try {
            final String stat = Files.readString(Path.of("/proc/thread-self/stat"));
            // The name of the thread may hold spaces, and ends with the last bracket.
            final String[] fields = stat.substring(stat.lastIndexOf(')') + 2).split(" ");
            return new long[] {Long.parseLong(fields[7]), Long.parseLong(fields[9])};
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The clock goes on by what each pass takes, as on a server.
     *
     * @param between runs in each pass after the first; what the clients would do meanwhile
     */
    private String play(Runnable event, Runnable between, BooleanSupplier over, int mostMillis) {
        final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        final List<Pass> passes = new ArrayList<>();
        long took = 0;
        long at = 0;
        while (at < mostMillis && (passes.isEmpty() || !over.getAsBoolean())) {
            final boolean first = passes.isEmpty();
            final long step = first ? 0 : Math.max(1, (took + 999_999) / 1_000_000);
            at += step;
            final long[] faults = faults();
            final long waited = waitedNanos();
            final long cpu = threads.getCurrentThreadCpuTime();
            final long start = System.nanoTime();
            if (first) {
                fight.act(event);
            } else if (between != null) {
                between.run();
                fight.skip(Duration.ofMillis(step));
            } else {
                fight.skip(Duration.ofMillis(step));
            }
            took = System.nanoTime() - start;
            final long onCpu = (threads.getCurrentThreadCpuTime() - cpu) / 1_000;
            final long[] since = faults();
            passes.add(new Pass(passes.size(), took / 1_000, onCpu, (waitedNanos() - waited) / 1_000,
                    took < 20_000_000 ? "" : "ended " + Instant.now() + ", faults " + (since[0] - faults[0]) + " and with the disk " + (since[1] - faults[1])));
            connections.drain();
        }
        final List<Pass> awake = passes.stream().filter(pass -> !pass.isAsleep()).sorted(Comparator.comparingLong(Pass::micros).reversed()).toList();
        final StringBuilder text = new StringBuilder("work ms " + passes.stream().filter(pass -> pass.micros > 300).mapToLong(Pass::cpu).sum() / 1_000
                + ", passes " + passes.size() + ", over after ms " + at + ", over 20 ms " + awake.stream().filter(pass -> pass.micros > 20_000).count()
                + ", over 50 ms " + awake.stream().filter(pass -> pass.micros > 50_000).count() + ", longest");
        awake.stream().limit(3).forEach(pass -> text.append(" us ").append(pass.micros).append(" (cpu ").append(pass.cpu).append(", waited ").append(pass.waited).append(", no ").append(pass.number).append(")"));
        passes.stream().filter(Pass::isAsleep).forEach(pass -> text.append(" ASLEEP us ").append(pass.micros).append(" (cpu ").append(pass.cpu).append(", waited ").append(pass.waited).append(", no ").append(pass.number).append(", ").append(pass.ended).append(")"));
        return text.toString();
    }

    private boolean isSeenByAll(List<Player> some) {
        return some.stream().allMatch(player -> player.viewerCount() >= all.size() - some.size());
    }

    private void newcomers() {
        for (int round = 1; round <= 10; round++) {
            newcomers(round, 1);
        }
        for (int round = 1; round <= 3; round++) {
            newcomers(round, 50);
        }
        for (int count : new int[] {1, 1, 10, 10, 50, 50}) {
            guards(count);
        }
    }

    private void newcomers(int round, int count) {
        final List<Player> some = new ArrayList<>();
        fight.act(() -> {
            for (int i = 0; i < count; i++) {
                some.add(load());
            }
        });
        settle(4);
        // Asked between the passes, which would do some of the work otherwise.
        final BooleanSupplier seen = () -> isSeenByAll(some)
                && some.stream().noneMatch(player -> player.clientView().isWaiting()
                        || !player.changedState(ReplicationLane.VIEWERS).isEmpty());
        final String result = play(
                // Each a task of its own, as the commands of their clients.
                () -> some.forEach(player -> WorldPartition.loop().execute(() -> enter(player))), null, seen, 10_000);
        say(count + " come at once, round " + round, result + ", seen by all " + seen.getAsBoolean());
        settle(40);
    }

    /** The guards of a castle come in one task when a siege begins. */
    private void guards(int count) {
        final List<Monster> guards = new ArrayList<>();
        say(count + " guards come in one task", play(() -> {
            for (int i = 0; i < count; i++) {
                final Monster guard = new Monster(NpcData.getInstance().getTemplate(20_148));
                guard.disableCoreAI(true);
                final Location place = places.get(i * 40);
                guard.spawnMe(place.getX() + 10, place.getY(), place.getZ());
                guards.add(guard);
            }
        }, null, () -> false, 1_000));
        fight.act(() -> guards.forEach(Monster::deleteMe));
        settle(20);
    }

    private Monster boss() {
        final Monster[] boss = new Monster[1];
        fight.act(() -> {
            boss[0] = new Monster(NpcData.getInstance().getTemplate(20_148));
            boss[0].disableCoreAI(true);
            boss[0].setInvul(true);
            final Location place = places.getFirst();
            boss[0].spawnMe(place.getX(), place.getY(), place.getZ());
        });
        settle(100);
        return boss[0];
    }

    private void blow() {
        final Monster boss = boss();
        final Skill skill = SkillData.getInstance().getSkill(POWER_STRIKE, 1);
        for (int wave = 1; wave <= 5; wave++) {
            strike("a blow lands on all, wave " + wave, skill, () -> Hits.hit(boss, skill, new ArrayList<>(all)), 6_000);
        }
    }

    private void curse() {
        final Monster boss = boss();
        final Skill skill = SkillData.getInstance().getSkill(CURSE_AROUND, 1);
        for (int wave = 1; wave <= 5; wave++) {
            // What the end of a cast does, in one task: a weak template has not the MP for the cast itself.
            strike("a curse at all around, chosen and landed, wave " + wave, skill, () -> Hits.hit(boss, skill, skill.getTargetList(boss, false)), 6_000);
            // The whole cast, with all the MP it asks for.
            strike("a boss casts the curse, wave " + wave, skill, () -> {
                boss.vitals().setMp(100_000, 100_000);
                boss.setTarget(all.getFirst());
                boss.doCast(skill);
            }, 10_000);
            final long[] targets = new long[2];
            fight.act(() -> {
                final long start = System.nanoTime();
                targets[0] = skill.getTargetList(boss, false).size();
                targets[1] = (System.nanoTime() - start) / 1_000;
            });
            say("its targets alone, " + wave, targets[0] + " chosen in us " + targets[1]);
        }
    }

    /** Which part of the pass is the landing itself, the rest is the first portion of the hits and what the viewers are told. */
    private void land() {
        final Monster boss = boss();
        final Skill skill = SkillData.getInstance().getSkill(CURSE_AROUND, 1);
        for (int wave = 1; wave <= 6; wave++) {
            final long[] parts = new long[2];
            strike("a curse lands, wave " + wave, skill, () -> {
                final long start = System.nanoTime();
                final List<WorldObject> targets = skill.getTargetList(boss, false);
                parts[0] = (System.nanoTime() - start) / 1_000;
                Hits.hit(boss, skill, targets);
                parts[1] = (System.nanoTime() - start) / 1_000 - parts[0];
            }, 6_000);
            say("parts of wave " + wave, "us of the choice " + parts[0] + ", of the landing with the portion that runs at once " + parts[1]);
        }
    }

    /** What has begun for all at one moment ends for all at one moment. */
    private void ends() {
        final Monster boss = boss();
        final Skill skill = SkillData.getInstance().getSkill(CURSE_AROUND, 1);
        for (int round = 1; round <= 4; round++) {
            fight.act(() -> all.forEach(player -> {
                AttackStanceTaskManager.getInstance().addAttackStanceTask(player);
                player.getAI().setAutoAttacking(true);
            }));
            settle(310);
            final BooleanSupplier over = () -> all.stream().noneMatch(AttackStanceTaskManager.getInstance()::hasAttackStanceTask);
            final long stances = all.stream().filter(AttackStanceTaskManager.getInstance()::hasAttackStanceTask).count();
            say("round " + round + ", a fight of all ends, stances " + stances, play(() -> AttackStanceTaskManager.getInstance().run(), null, over, 5_000) + ", over " + over.getAsBoolean());
            fight.act(() -> all.forEach(player -> skill.applyEffects(boss, player, false, 40)));
            settle(780);
            final long under = all.stream().filter(player -> player.isAffectedBySkill(skill.getId())).count();
            final String faded = play(() -> {}, null, () -> false, 3_000);
            say("round " + round + ", a debuff ends on all, under it " + under, faded + ", still under it " + all.stream().filter(player -> player.isAffectedBySkill(skill.getId())).count());
            peace();
        }
    }

    private void strike(String what, Skill skill, Runnable event, int millis) {
        final double[] hp = new double[2];
        fight.act(() -> hp[0] = all.stream().mapToDouble(Player::getCurrentHp).sum());
        final String result = play(event, null, () -> false, millis);
        final long[] affected = new long[1];
        fight.act(() -> {
            hp[1] = all.stream().mapToDouble(Player::getCurrentHp).sum();
            affected[0] = all.stream().filter(player -> player.isAffectedBySkill(skill.getId())).count();
        });
        say(what, result + ", under the effect " + affected[0] + ", dead " + all.stream().filter(Player::isDead).count() + ", HP lost by all " + Math.round(hp[0] - hp[1]));
        peace();
    }

    /** The fight is over for everybody, and the next hit finds the world as the first one did. */
    private void peace() {
        for (int from = 0; from < all.size(); from += 25) {
            final List<Player> part = all.subList(from, Math.min(all.size(), from + 25));
            fight.act(() -> part.forEach(player -> {
                player.stopAllEffects();
                AttackStanceTaskManager.getInstance().removeAttackStanceTask(player);
                Replication.emit(player, AttackStanceChanged.over(player));
                player.getAI().setAutoAttacking(false);
                Health.fillHpMp(player);
            }));
            settle(6);
        }
        settle(400);
    }

    /** One after another, and what each of them is spent on. */
    private void exits() {
        final long[] micros = new long[2];
        final int most = 80;
        ColdPasses profile = null;
        for (int i = 0; i < most; i++) {
            if (i == 20) {
                profile = new ColdPasses();
            }
            final Player one = all.removeLast();
            places.removeLast();
            final ColdPasses.Pass pass = new ColdPasses.Pass();
            pass.wave = 1;
            pass.number = i;
            pass.begin();
            final long start = System.nanoTime();
            fight.act(() -> MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(one)));
            final long took = (System.nanoTime() - start) / 1_000;
            pass.commit();
            connections.drain();
            if (i >= 20) {
                micros[0] += took;
                micros[1] = Math.max(micros[1], took);
            }
            settle(4);
        }
        say("one exit, average of " + (most - 20), "us " + micros[0] / (most - 20) + ", longest " + micros[1]);
        try {
            profile.print(System.getenv("SCENE"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Still in lists of viewers. The older code had left them all in the pass of the exit. */
    private static boolean isLeaving(Player player) {
        final Field field = ReflectionUtils.findField(ClientView.class, "toLeave");
        return field != null && ReflectionTestUtils.getField(player.clientView(), "toLeave") != null;
    }

    /** The command of a game master: every connection, the exits in turns. */
    private void kick() {
        for (int round = 1; round <= 40; round++) {
            final Player one = all.removeLast();
            places.removeLast();
            say("one is thrown out, round " + round, play(() -> MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(one)), null, () -> !one.isOnline() && !isLeaving(one), 5_000));
            settle(10);
        }
        final List<Player> lost = List.copyOf(all);
        settle(40);
        System.gc();
        say("all are thrown out after a collection", play(
                () -> lost.forEach(player -> MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(player))),
                null,
                () -> lost.stream().noneMatch(player -> player.isOnline() || isLeaving(player)),
                120_000) + ", left " + lost.stream().filter(Player::isOnline).count());
    }

    /** A siege ends: whoever stands in the castle goes to its gates, and each client reports its arrival. */
    private void banish() {
        System.gc();
        final Set<Player> away = new HashSet<>();
        final Set<Player> arrived = new HashSet<>();
        say("all are sent out of the castle after a collection", play(
                () -> castle.banishForeigners(0),
                () -> {
                    for (Player player : all) {
                        if (player.isTeleporting() && away.add(player)) {
                            WorldPartition.loop().execute(() -> MassWork.run(MassWork.Kind.PLAYER, () -> {
                                player.onTeleported();
                                arrived.add(player);
                            }));
                        }
                    }
                },
                () -> arrived.size() == all.size(),
                120_000) + ", away " + away.size() + ", arrived " + arrived.size());
    }
}
