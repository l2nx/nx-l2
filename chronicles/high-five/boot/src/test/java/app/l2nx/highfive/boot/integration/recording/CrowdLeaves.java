/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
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
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
            for (int round = 0; round < 4; round++) {
                System.out.println("CROWD " + tag + " summons " + summons + " round " + round + " " + scene.sendAHalfAway());
                scene.comeBack();
            }
            System.out.println("LEAVE " + tag + " summons " + summons + " " + scene.leaveOneByOne());
        } finally {
            fight.act(() -> scene.all.forEach(player -> {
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
                    final Player player = characters.load("crowd" + n, PlayerClass.DUELIST, 80);
                    final Client client = new Client(connections.connect());
                    client.setAccountName("crowd" + n);
                    client.setPlayer(player);
                    player.setClient(client);
                    player.setOnline(true);
                    final Location place = closePlace();
                    places.add(place);
                    player.spawnMe(place.getX(), place.getY(), place.getZ());
                    if (summons) {
                        final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(14_111), player);
                        servitor.setLifeTime(3_600_000);
                        servitor.setLifeTimeRemaining(3_600_000);
                        player.setPet(servitor);
                        servitor.spawnMe(place.getX() + 20, place.getY(), place.getZ());
                    }
                    all.add(player);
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

    /** The clock goes on by what each pass takes, as on a server: a portion waits for its interval. */
    private String sendAHalfAway() {
        final List<Player> sent = new ArrayList<>();
        for (int i = 0; i < all.size(); i += 2) {
            sent.add(all.get(i));
        }
        System.gc();
        final List<Long> passes = new ArrayList<>();
        final long[] gone = new long[1];
        final int[] left = {sent.size()};
        final long begin = now;
        long took = System.nanoTime();
        fight.act(() -> Parting.sendAway(sent, castle::isCharacterInZone, player -> {
            player.teleToLocation(castle.getBanishSpawnLoc(), true);
            left[0]--;
            gone[0] = now;
        }));
        took = System.nanoTime() - took;
        passes.add(took);
        connections.drain();
        while (left[0] > 0 && now - begin < 60_000) {
            final long step = Math.max(1, passes.getLast() / 1_000_000);
            now += step;
            took = System.nanoTime();
            fight.skip(Duration.ofMillis(step));
            passes.add(System.nanoTime() - took);
            connections.drain();
        }
        final long longest = passes.stream().mapToLong(Long::longValue).max().orElse(0);
        final long busy = passes.stream().mapToLong(Long::longValue).sum();
        return "left " + left[0] + " last waited ms " + (gone[0] - begin) + " longest us " + longest / 1_000 + " at "
                + passes.indexOf(longest) + " of " + passes.size() + " over 10 ms "
                + passes.stream().filter(pass -> pass > 10_000_000).count() + " busy ms " + busy / 1_000_000;
    }

    private void comeBack() {
        for (int i = 0; i < all.size(); i += 2) {
            final int at = i;
            fight.act(() -> {
                final Player player = all.get(at);
                player.onTeleported();
                final Location place = places.get(at);
                player.teleToLocation(place.getX(), place.getY(), place.getZ());
                player.onTeleported();
            });
            if (i % 50 == 0) {
                settle(3);
            }
        }
        settleUntilAllSeeAll();
    }

    /** Each leaves the world and comes back: the common way of a logout and a teleport. */
    private String leaveOneByOne() {
        final List<Long> times = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            final Player player = all.get(i);
            final Location place = places.get(i);
            final long[] took = new long[1];
            fight.act(() -> {
                final long start = System.nanoTime();
                player.decayMe();
                took[0] = System.nanoTime() - start;
                player.spawnMe(place.getX(), place.getY(), place.getZ());
            });
            if (i >= 40) {
                times.add(took[0] / 1_000);
            }
            settleUntilAllSeeAll();
        }
        times.sort(null);
        return "one of the crowd leaves, us: median " + times.get(times.size() / 2) + " p10 " + times.get(times.size() / 10)
                + " p90 " + times.get(times.size() * 9 / 10);
    }
}
