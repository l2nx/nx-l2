/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.skill.Hits;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.context.ApplicationContext;
import org.springframework.util.unit.DataSize;
import sun.reflect.ReflectionFactory;

/** Temporary: a half of a crowd is sent out of a castle by the teleport of the server. */
public final class CrowdLeaves {
    // Not what is measured: they shall see each other soon.
    private static final ViewProperties VIEWS = ViewProperties.builder()
            .fillRate(DataSize.ofGigabytes(100))
            .unsentLimit(DataSize.ofGigabytes(1))
            .build();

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

    private final RecordedFight fight;
    private final CrowdConnections connections;
    private final List<Player> all = new ArrayList<>();
    private final List<Location> places = new ArrayList<>();
    private final CastleZone castle = CastleManager.getInstance().getCastleById(3).getResidenceZone();
    private long now;

    private CrowdLeaves(RecordedFight fight, ApplicationContext server) {
        this.fight = fight;
        connections = new CrowdConnections(server.getBean(P267Adapter.class), 267, 8);
    }

    public static void measure(
            RecordedFight fight, ApplicationContext server, RecordedFight.Characters characters, int crowd, boolean summons, String tag) {
        final CrowdLeaves scene = new CrowdLeaves(fight, server);
        final MassWork of = MassWork.swap(new MassWork(System::nanoTime));
        final ViewFilling filling = new ViewFilling(VIEWS, Duration.ofSeconds(1), System::nanoTime);
        final ViewFilling fillingOf = Replication.swapFilling(filling);
        fight.act(() -> filling.install(Loop.current()));
        try {
            scene.gather(characters, crowd, summons);
            if ("teleport".equals(System.getenv("SCENE"))) {
                System.out.println("TELEPORT " + tag + " summons " + summons + " " + scene.teleports(14));
                return;
            }
            if ("cold".equals(System.getenv("SCENE"))) {
                scene.cold(System.getenv("KIND"), System.getenv("RECORD").equals("jfr"));
                return;
            }
            if ("close".equals(System.getenv("SCENE"))) {
                System.out.println("KICK warm: " + scene.exits(30, 30));
                System.out.println("KICK " + scene.closeAllAtOnce());
                return;
            }
            if ("kick".equals(System.getenv("SCENE"))) {
                System.out.println("KICK first exit of the process: " + scene.exits(1, 1));
                System.out.println("KICK then: " + scene.exits(30, 30));
                System.gc();
                System.out.println("KICK " + tag + " summons " + summons + " " + scene.throwOutInTurns());
                return;
            }
            if ("arrive".equals(System.getenv("SCENE"))) {
                System.out.println("ARRIVE " + tag + " summons " + summons + " " + scene.arrivals(characters, summons, 14));
                return;
            }
            System.out.println("LEAVE " + tag + " summons " + summons + " " + scene.exits(30, 60));
            System.out.println("LOST " + tag + " summons " + summons + " fighting " + scene.loseConnections(2_000, true));
            for (int wave = 1; wave <= 3; wave++) {
                System.out.println("LOST " + tag + " summons " + summons + " at peace, wave " + wave + " " + scene.loseConnections(1_000, false));
            }
            System.out.println("LOST " + tag + " summons " + summons + " thrown out in one pass " + scene.throwOutAll());
        } finally {
            fight.act(() -> scene.all.stream().filter(Player::isOnline).forEach(player -> {
                try {
                    player.leaveWorld();
                } catch (RuntimeException e) {
                    System.out.println("CROWD end " + e);
                }
            }));
            MassWork.swap(of);
            Replication.swapFilling(fillingOf);
            scene.connections.close();
        }
    }

    private void gather(RecordedFight.Characters characters, int crowd, boolean summons) {
        for (int i = 0; i < crowd; i += 50) {
            final int from = i;
            fight.act(() -> {
                for (int n = from; n < Math.min(crowd, from + 50); n++) {
                    arrive(characters, n, summons);
                }
            });
            settle(5);
        }
        settleUntilAllSeeAll();
        final long[] seen = new long[1];
        final long[] standing = new long[1];
        fight.act(() -> all.forEach(player -> {
            seen[0] += player.clientView().objects().size();
            standing[0] += player.hasSummon() && player.getSummon().isSpawned() ? 1 : 0;
        }));
        System.out.println("CROWD in view of each on average " + seen[0] / all.size() + ", summons in the world "
                + standing[0]);
    }

    private void arrive(RecordedFight.Characters characters, int n, boolean summons) {
        long t = System.nanoTime();
        final Player player = characters.load("crowd" + n, PlayerClass.DUELIST, 80);
        final Client client = new Client(connections.connect());
        client.setAccountName("crowd" + n);
        client.setPlayer(player);
        player.setClient(client);
        player.setOnline(true);
        final Location place = closePlace();
        places.add(place);
        t = step("load", t);
        player.spawnMe(place.getX(), place.getY(), place.getZ());
        t = step("player.spawnMe", t);
        if (summons) {
            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(14_111), player);
            servitor.setLifeTime(3_600_000);
            servitor.setLifeTimeRemaining(3_600_000);
            player.setPet(servitor);
            t = step("servitor made", t);
            servitor.spawnMe(place.getX() + 20, place.getY(), place.getZ());
            t = step("servitor.spawnMe", t);
        }
        all.add(player);
        if (n % 9 == 0) {
            player.setParty(new Party(player, PartyDistributionType.FINDERS_KEEPERS));
        } else {
            player.joinParty(all.get(n - n % 9).getParty());
        }
        step("party", t);
    }

    private static long step(String name, long since) {
        final long t = System.nanoTime();
        PlayerLifecycles.STEPS.merge(name, t - since, Long::sum);
        return t;
    }

    /** One by one into the crowd, across the size at which the arrays of its viewers grow for everybody at once. */
    private String arrivals(RecordedFight.Characters characters, boolean summons, int count) {
        final List<long[]> passes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (System.getenv("GC").equals("gc")) {
                System.gc();
            }
            final int n = all.size();
            PlayerLifecycles.STEPS.clear();
            long took = System.nanoTime();
            // To load it is not what is measured, but it is small beside it.
            fight.act(() -> arrive(characters, n, summons));
            passes.add(new long[] {(System.nanoTime() - took) / 1_000, n, 0});
            final StringBuilder steps = new StringBuilder("PASS us " + passes.getLast()[0] + " arrival " + n);
            PlayerLifecycles.STEPS.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .forEach(entry -> steps.append(" | ").append(entry.getKey()).append(' ').append(entry.getValue() / 1_000));
            System.out.println(steps);
            connections.drain();
            final boolean[] waits = {true};
            for (int pass = 1; waits[0] && pass < 400; pass++) {
                now += 10;
                took = System.nanoTime();
                fight.skip(Duration.ofMillis(10));
                passes.add(new long[] {(System.nanoTime() - took) / 1_000, n, pass});
                connections.drain();
                fight.act(() -> waits[0] = all.get(n).clientView().isWaiting());
            }
        }
        passes.sort((one, other) -> Long.compare(other[0], one[0]));
        final StringBuilder longest = new StringBuilder("passes " + passes.size() + " over 20 ms "
                + passes.stream().filter(pass -> pass[0] > 20_000).count());
        for (long[] pass : passes.subList(0, Math.min(16, passes.size()))) {
            longest.append(" | us ").append(pass[0]).append(" at size ").append(pass[1]).append(" pass ").append(pass[2]);
        }
        return longest.toString();
    }

    /** All of them near enough for everybody to see everybody. */
    private Location closePlace() {
        Location place = castle.getZone().getRandomPoint();
        while (!places.isEmpty() && Math.hypot(place.getX() - places.getFirst().getX(), place.getY() - places.getFirst().getY()) > 900) {
            place = castle.getZone().getRandomPoint();
        }
        return place;
    }

    private void settleUntilAllSeeAll() {
        final boolean[] waits = {true};
        for (int i = 0; waits[0] && i < 400; i++) {
            settle(10);
            fight.act(() -> waits[0] = all.stream().anyMatch(player -> player.clientView().isWaiting()));
        }
        if (waits[0]) {
            System.out.println("CROWD some still wait to see somebody");
        }
    }

    private void settle(int steps) {
        for (int i = 0; i < steps; i++) {
            fight.skip(Duration.ofMillis(50));
            now += 50;
            connections.drain();
        }
    }

    /** What one exit costs, and where. */
    private String exits(int warm, int measured) {
        final List<Long> leaves = new ArrayList<>();
        final List<Long> deletes = new ArrayList<>();
        for (int i = 0; i < warm + measured; i++) {
            final Player player = all.removeLast();
            if (i == warm) {
                fight.act(PlayerLifecycles.STEPS::clear);
            }
            final boolean counts = i >= warm;
            fight.act(() -> {
                player.abortAttack();
                final Disconnection exit = Disconnection.of(player);
                long start = System.nanoTime();
                player.leaveWorld();
                if (counts) {
                    leaves.add((System.nanoTime() - start) / 1_000);
                }
                start = System.nanoTime();
                player.deleteMe();
                if (counts) {
                    deletes.add((System.nanoTime() - start) / 1_000);
                }
                exit.hashCode();
            });
            settle(2);
        }
        final StringBuilder steps = new StringBuilder();
        PlayerLifecycles.STEPS.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .forEach(step -> steps.append(" | ").append(step.getKey()).append(' ').append(step.getValue() / 1_000 / measured));
        return "one exit us: leaveWorld " + spread(leaves) + ", deleteMe " + spread(deletes) + ", steps" + steps;
    }

    private static String spread(List<Long> times) {
        times.sort(null);
        return "median " + times.get(times.size() / 2) + " p90 " + times.get(times.size() * 9 / 10) + " max " + times.getLast();
    }

    /** 300 of the crowd lose their connection in one moment; the clock goes on by what each pass takes, as on a server. */
    private String loseConnections(int among, boolean fighting) {
        final List<Player> lost = new ArrayList<>();
        final int apart = Math.min(among, all.size()) / 300;
        for (int i = 0; i < 300; i++) {
            lost.add(all.get(i * apart));
        }
        all.removeAll(lost);
        final List<GameClient> clients = lost.stream().map(Player::getClient).toList();
        fight.act(() -> lost.forEach(player -> {
            if (fighting) {
                AttackStanceTaskManager.getInstance().addAttackStanceTask(player);
            } else {
                AttackStanceTaskManager.getInstance().removeAttackStanceTask(player);
            }
        }));
        if (System.getenv("SENT").equals("sent")) {
            everybodySends(lost);
            everybodySends(all);
        }
        if (System.getenv("GC").equals("gc")) {
            System.gc();
        }
        settle(2);
        final long[] late = new long[2];
        final boolean[] over = new boolean[1];
        fight.act(() -> probe(late, over));
        final List<long[]> passes = new ArrayList<>();
        final List<String> where = new ArrayList<>();
        final List<Long> lateIn = new ArrayList<>();
        final long begin = now;
        long first = 0;
        long last = 0;
        long busy = 0;
        int left = 300;
        int gone = 0;
        long stepMillis = 1;
        boolean closing = true;
        while (left > 0 && now - begin < 90_000) {
            PlayerLifecycles.STEPS.clear();
            final long collections = collections();
            final long start = System.nanoTime();
            if (closing) {
                // The line is cut: all of them in one pass.
                fight.act(() -> clients.forEach(GameClient::onDisconnection));
                closing = false;
            } else {
                now += stepMillis;
                fight.skip(Duration.ofMillis(stepMillis));
            }
            final long took = System.nanoTime() - start;
            stepMillis = Math.max(1, (took + 999_999) / 1_000_000);
            final long drained = System.nanoTime();
            connections.drain();
            final long drain = System.nanoTime() - drained;
            int online = 0;
            for (Player player : lost) {
                online += player.isOnline() ? 1 : 0;
            }
            if (online < left) {
                first = first == 0 ? now : first;
                last = now;
            }
            busy += took > 1_000_000 ? took : 0;
            gone = left - online;
            left = online;
            passes.add(new long[] {took, passes.size()});
            final StringBuilder steps = new StringBuilder("at ms " + (now - begin) + " left the world " + gone + " in all " + (300 - left)
                    + " collector cycles " + (collections() - collections) + " drain us " + drain / 1_000);
            PlayerLifecycles.STEPS.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(5)
                    .forEach(entry -> steps.append(" | ").append(entry.getKey()).append(' ').append(entry.getValue() / 1_000));
            lateIn.add(late[1]);
            late[1] = 0;
            where.add(steps.toString());
        }
        over[0] = true;
        settle(3);
        final int worst = lateIn.indexOf(late[0]);
        final StringBuilder before = new StringBuilder();
        for (int i = Math.max(0, worst - 12); i <= worst; i++) {
            before.append("\nPASS us late ").append(passes.get(i)[0] / 1_000).append(" no ").append(i).append(" timer late ms ").append(lateIn.get(i)).append(' ').append(where.get(i));
        }
        passes.sort((one, other) -> Long.compare(other[0], one[0]));
        final StringBuilder longest = new StringBuilder();
        for (long[] pass : passes.subList(0, Math.min(14, passes.size()))) {
            longest.append("\nPASS us ").append(pass[0] / 1_000).append(" no ").append(pass[1]).append(' ').append(where.get((int) pass[1]));
        }
        return "left " + left + " first after ms " + (first - begin) + " all gone in ms " + (last - first) + " passes over 20 ms "
                + passes.stream().filter(pass -> pass[0] > 20_000_000).count() + " over 50 ms "
                + passes.stream().filter(pass -> pass[0] > 50_000_000).count() + " busy ms " + busy / 1_000_000
                + " other timers late by ms at most " + late[0] + longest + before;
    }

    private static long collections() {
        return java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(java.lang.management.GarbageCollectorMXBean::getCollectionCount)
                .sum();
    }

    /** As in a fight: a batch may still read the array of each group, so whoever takes a viewer out copies it. */
    private void everybodySends(List<Player> players) {
        for (int i = 0; i < players.size(); i += 50) {
            final List<Player> some = players.subList(i, Math.min(players.size(), i + 50));
            fight.act(() -> some.forEach(player -> {
                Replication.emit(player, Teleported.builder().handle(player.getObjectId()).x(player.getX()).y(player.getY()).z(player.getZ()).heading(0).build());
                if (player.hasSummon()) {
                    Replication.emit(player.getSummon(), Teleported.builder().handle(player.getSummon().getObjectId()).x(player.getX()).y(player.getY()).z(player.getZ()).heading(0).build());
                }
            }));
            connections.drain();
        }
    }

    /** Each comes back into the crowd, as its client reports the end of the teleport. */
    private String teleports(int count) {
        final List<Long> longest = new ArrayList<>();
        final List<Long> summonsAfter = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final Player player = all.get(i * 7);
            final Location place = places.get(i * 7);
            fight.act(() -> player.teleToLocation(castle.getBanishSpawnLoc(), false));
            fight.act(player::onTeleported);
            settle(12);
            fight.act(() -> player.teleToLocation(place.getX(), place.getY(), place.getZ()));
            settle(12);
            if (System.getenv("GC").equals("gc")) {
                System.gc();
            }
            settle(1);
            fight.act(PlayerLifecycles.STEPS::clear);
            long most = 0;
            long summonAt = -1;
            final StringBuilder passes = new StringBuilder("PASS us of arrival " + i);
            final long begin = now;
            for (int pass = 0; pass < 25; pass++) {
                final long start = System.nanoTime();
                if (pass == 0) {
                    fight.act(() -> MassWork.run(MassWork.Kind.PLAYER, player::onTeleported));
                } else {
                    fight.skip(Duration.ofMillis(2));
                    now += 2;
                }
                final long took = (System.nanoTime() - start) / 1_000;
                connections.drain();
                most = Math.max(most, took);
                if (took > 2_000) {
                    passes.append(" | no ").append(pass).append(": ").append(took);
                }
                if (summonAt < 0 && player.hasSummon() && Math.hypot(player.getSummon().getX() - player.getX(), player.getSummon().getY() - player.getY()) < 200) {
                    summonAt = now - begin;
                }
            }
            passes.append(" | summon there after ms ").append(summonAt);
            PlayerLifecycles.STEPS.forEach((step, nanos) -> passes.append(" | ").append(step).append(' ').append(nanos / 1_000));
            System.out.println(passes);
            longest.add(most);
            summonsAfter.add(summonAt);
            settle(20);
        }
        return "longest pass of an arrival, us: " + spread(longest) + "; the summon after ms " + summonsAfter;
    }

    /** The command of a game master as it is now: all connections at once, the exits in turns. */
    private String throwOutInTurns() {
        final List<Player> lost = List.copyOf(all);
        final long[] late = new long[2];
        final boolean[] over = new boolean[1];
        fight.act(() -> probe(late, over));
        final long begin = now;
        long start = System.nanoTime();
        final long[] calls = new long[1];
        fight.act(() -> {
            final Player one = lost.getFirst();
            MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(one, LeaveWorld.STATIC_PACKET));
            // The first one leaves at once; what grows with the number of players is the rest.
            final long asked = System.nanoTime();
            for (int i = 1; i < lost.size(); i++) {
                final Player player = lost.get(i);
                if (!player.isGM()) {
                    MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(player, LeaveWorld.STATIC_PACKET));
                }
            }
            calls[0] = System.nanoTime() - asked;
        });
        final long first = System.nanoTime() - start;
        long took = first;
        long longest = first;
        int over20 = first > 20_000_000 ? 1 : 0;
        int over50 = first > 50_000_000 ? 1 : 0;
        int left = lost.size();
        while (left > 0 && now - begin < 120_000) {
            final long step = Math.max(1, (took + 999_999) / 1_000_000);
            connections.drain();
            now += step;
            start = System.nanoTime();
            fight.skip(Duration.ofMillis(step));
            took = System.nanoTime() - start;
            longest = Math.max(longest, took);
            over20 += took > 20_000_000 ? 1 : 0;
            over50 += took > 50_000_000 ? 1 : 0;
            left = 0;
            for (Player player : lost) {
                left += player.isOnline() ? 1 : 0;
            }
        }
        over[0] = true;
        settle(3);
        return lost.size() + " players, left " + left + ", pass of the command us " + first / 1_000 + " (to put the others into the queue " + calls[0] / 1_000 + ")" + ", longest pass us " + longest / 1_000
                + ", over 20 ms " + over20 + ", over 50 ms " + over50 + ", all gone after ms " + (now - begin) + ", other timers late by ms at most " + late[0];
    }

    /** The first exits of a process, or the first hits at a crowd who all see each other: six waves, no collection asked for. */
    private void cold(String kind, boolean recorded) {
        final Monster[] boss = new Monster[1];
        if (kind.equals("hit")) {
            fight.act(() -> {
                all.forEach(player -> player.setMortal(false));
                boss[0] = new Monster(NpcData.getInstance().getTemplate(20_148));
                boss[0].disableCoreAI(true);
                final Location place = places.getFirst();
                boss[0].spawnMe(place.getX(), place.getY(), place.getZ());
            });
        }
        settle(100);
        final ColdPasses passes = recorded ? new ColdPasses() : null;
        for (int wave = 1; wave <= 4; wave++) {
            java.util.Arrays.fill(ClientView.ASKED, 0);
            final List<Player> some = List.copyOf(all.subList(0, 100));
            if (!kind.equals("hit")) {
                all.removeAll(some);
            }
            long longest = 0;
            long longestCpu = 0;
            long busy = 0;
            int at = 0;
            int over20 = 0;
            int over50 = 0;
            long took = 0;
            final java.lang.management.ThreadMXBean threads = java.lang.management.ManagementFactory.getThreadMXBean();
            for (int number = 0; number < 1_500; number++) {
                final long step = Math.max(1, (took + 999_999) / 1_000_000);
                final ColdPasses.Pass event = new ColdPasses.Pass();
                event.wave = wave;
                event.number = number;
                now += step;
                event.begin();
                final long cpu = threads.getCurrentThreadCpuTime();
                final long start = System.nanoTime();
                if (number > 0) {
                    fight.skip(Duration.ofMillis(step));
                } else if (kind.equals("hit")) {
                    fight.act(() -> Hits.hit(boss[0], SkillData.getInstance().getSkill(4_106, 1), new ArrayList<>(all)));
                } else {
                    fight.act(() -> some.forEach(player -> MassWork.run(MassWork.Kind.PLAYER, () -> Disconnection.throwOut(player, LeaveWorld.STATIC_PACKET))));
                }
                took = System.nanoTime() - start;
                event.commit();
                connections.drain();
                busy += took > 500_000 ? took : 0;
                over20 += took > 20_000_000 ? 1 : 0;
                over50 += took > 50_000_000 ? 1 : 0;
                if (took > longest) {
                    longest = took;
                    longestCpu = threads.getCurrentThreadCpuTime() - cpu;
                    at = number;
                }
            }
            final long[] stunned = new long[2];
            fight.act(() -> all.forEach(player -> {
                stunned[0] += player.isStunned() ? 1 : 0;
                stunned[1] += player.getCurrentHp() < 2 ? 1 : 0;
            }));
            System.out.println("COLD " + kind + " wave " + wave + " appearances sent " + ClientView.ASKED[3] + ", relations asked " + ClientView.ASKED[0]
                    + ", first answers " + ClientView.ASKED[1] + ", changed answers " + ClientView.ASKED[2] + ", stunned " + stunned[0] + ", with 1 HP " + stunned[1]);
            if (kind.equals("hit")) {
                // The fight is over for everybody, and the next hit finds the world as the first one did.
                for (int from = 0; from < all.size(); from += 25) {
                    final List<Player> part = all.subList(from, Math.min(all.size(), from + 25));
                    fight.act(() -> part.forEach(player -> {
                        player.stopAllEffects();
                        AttackStanceTaskManager.getInstance().removeAttackStanceTask(player);
                        // As the manager of the stances does when its time is over.
                        Replication.emit(player, AttackStanceChanged.over(player));
                        player.getAI().setAutoAttacking(false);
                        Health.fillHpMp(player);
                    }));
                    settle(6);
                }
                settle(400);
            }
            System.out.println("COLD " + kind + " wave " + wave + " longest pass us " + longest / 1_000 + " (on the CPU " + longestCpu / 1_000 + ") no " + at + ", over 20 ms " + over20 + ", over 50 ms " + over50 + ", busy ms " + busy / 1_000_000);
            settle(40);
        }
        if (recorded) {
            try {
                passes.print(kind);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private String closeAllAtOnce() {
        final List<GameClient> clients = all.stream().map(Player::getClient).toList();
        System.gc();
        final long start = System.nanoTime();
        fight.act(() -> clients.forEach(client -> client.close(LeaveWorld.STATIC_PACKET)));
        return clients.size() + " connections closed in one pass, us " + (System.nanoTime() - start) / 1_000;
    }

    /** As the command of a game master did. */
    private String throwOutAll() {
        final int count = all.size();
        final long start = System.nanoTime();
        fight.act(() -> all.forEach(player -> Disconnection.of(player).storeAndDeleteWith(LeaveWorld.STATIC_PACKET)));
        return count + " players, ms " + (System.nanoTime() - start) / 1_000_000;
    }

    /** A timer of somebody else, every 20 ms. */
    private static void probe(long[] late, boolean[] over) {
        final long due = Loop.current().gameNow() + 20;
        Loop.current().schedule(() -> {
            late[1] = Math.max(late[1], Loop.current().gameNow() - due);
            late[0] = Math.max(late[0], late[1]);
            if (!over[0]) {
                probe(late, over);
            }
        }, 20, TimeUnit.MILLISECONDS);
    }
}
