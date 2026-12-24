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
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.system.ViewProperties;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        final ViewFilling filling = new ViewFilling(VIEWS, Duration.ofSeconds(1), System::nanoTime);
        final ViewFilling fillingOf = Replication.swapFilling(filling);
        fight.act(() -> filling.install(Loop.current()));
        try {
            scene.gather(characters, crowd, summons);
            // Whatever is left of the gathering goes first.
            scene.untilQuiet();
            // A player becomes a crowd within one time between two choices.
            scene.settle(60);
            final long[] crowds = new long[1];
            fight.act(() -> crowds[0] = scene.all.stream().filter(player -> player.crowd() != null).count());
            System.out.println("ACCEPT " + tag + " crowds " + crowds[0] + " of " + scene.all.size());
            for (int round = 1; round <= 4; round++) {
                // As in the two seconds after an arrival: all see all, and nobody is a crowd yet.
                System.out.println("ACCEPT " + tag + " a siege begins before anybody is a crowd, round " + round + ": " + scene.time(
                        ReplicationLane.RELATIONS, () -> {
                            scene.all.stream().filter(player -> player.crowd() != null).forEach(Player::endCrowd);
                            RelationUpdates.changed(scene.all);
                        }));
                fight.act(() -> crowds[0] = scene.all.stream().filter(player -> player.crowd() != null).count());
                System.out.println("ACCEPT " + tag + " crowds again " + crowds[0]);
                System.out.println("ACCEPT " + tag + " a siege begins among crowds, round " + round + ": " + scene.time(
                        ReplicationLane.RELATIONS, () -> RelationUpdates.changed(scene.all)));
            }
        } finally {
            fight.act(() -> scene.all.stream().filter(Player::isOnline).forEach(Player::leaveWorld));
            Replication.swapFilling(fillingOf);
            scene.connections.close();
        }
    }

    /** Somebody always has something to be sent: each is awaited until its queue was empty once. */
    private void dropServed(Set<Player> waiting, ReplicationLane lane) {
        fight.act(() -> waiting.removeIf(player -> player.changedState(lane).isEmpty()));
    }

    private void untilQuiet() {
        for (ReplicationLane lane : List.of(ReplicationLane.VIEWERS, ReplicationLane.RELATIONS)) {
            final Set<Player> waiting = new HashSet<>(all);
            for (int i = 0; !waiting.isEmpty() && i < 200; i++) {
                settle(20);
                dropServed(waiting, lane);
            }
            System.out.println("ACCEPT left of the gathering in " + lane + ": " + waiting.size());
        }
    }

    /** The clock goes on by what each pass takes, as on a server. */
    private String time(ReplicationLane lane, Runnable event) {
        final Set<Player> waiting = new HashSet<>(all);
        final long deadline = System.nanoTime() + 60_000_000_000L;
        ClientView.ASKED[0] = 0;
        ClientView.ASKED[1] = 0;
        long took = 0;
        long longest = 0;
        long busy = 0;
        int over50 = 0;
        final long begin = now;
        long last = 0;
        for (int pass = 0; System.nanoTime() < deadline; pass++) {
            final long step = pass == 0 ? 0 : Math.max(1, (took + 999_999) / 1_000_000);
            now += step;
            final long start = System.nanoTime();
            if (pass == 0) {
                fight.act(event);
            } else {
                fight.skip(Duration.ofMillis(step));
            }
            took = System.nanoTime() - start;
            connections.drain();
            longest = Math.max(longest, took);
            over50 += took > 50_000_000 ? 1 : 0;
            if (took > 300_000) {
                busy += took;
            }
            if (pass % 20 == 19) {
                dropServed(waiting, lane);
                if (waiting.isEmpty()) {
                    break;
                }
                last = now - begin;
            }
        }
        settle(20);
        return "not served " + waiting.size() + ", work ms " + busy / 1_000_000 + ", longest pass us " + longest / 1_000 + ", over 50 ms " + over50 + ", still waiting at ms " + last
                + ", questions " + ClientView.ASKED[0] + ", changed answers " + ClientView.ASKED[1];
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
        if (n % 9 == 0) {
            player.setParty(new Party(player, PartyDistributionType.FINDERS_KEEPERS));
        } else {
            player.joinParty(all.get(n - n % 9).getParty());
        }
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
}
