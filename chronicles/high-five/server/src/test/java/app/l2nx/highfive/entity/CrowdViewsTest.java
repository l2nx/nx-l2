/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.stats.Stats;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.network.protocol.StubAdapter;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.GroundItemShown;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.logging.RecordedLogs;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;
import sun.reflect.ReflectionFactory;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdViewsTest {
    private static final int X = -71_000;
    private static final int CROWD = 150;

    private record Look(Player viewer, Player shown) {}

    private final List<Player> players = new ArrayList<>();
    private final List<GroundItem> laid = new ArrayList<>();
    private final Map<Player, Long> unsent = new IdentityHashMap<>();
    private final Map<Look, Integer> looks = new HashMap<>();
    private final Map<Look, Integer> despawns = new HashMap<>();
    // What each client was shown of players and things, by handle, in its order.
    private final Map<Player, List<Integer>> order = new IdentityHashMap<>();
    private final Session session = mock(Session.class);
    private final AccessLevel user = mock(AccessLevel.class, withSettings().stubOnly());
    private final CreatureAI ai = mock(CreatureAI.class, withSettings().stubOnly());
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    // Of the server itself, for tests about who is reached; the others look at the events.
    private CrowdConnections connections;

    @BeforeEach
    void setUp() {
        final InstanceManager manager =
                mock(InstanceManager.class, withSettings().stubOnly());
        final Instance instance = mock(Instance.class);
        when(manager.getInstance(anyInt())).thenReturn(instance);
        final MockedStatic<InstanceManager> instances =
                mockStatic(InstanceManager.class, withSettings().stubOnly());
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        final MockedStatic<PlayerShown> shown =
                mockStatic(PlayerShown.class, withSettings().stubOnly());
        shown.when(() -> PlayerShown.of(any(Player.class))).thenAnswer(call -> {
            final PlayerShown look = mock(PlayerShown.class);
            when(look.handle()).thenReturn(call.<Player>getArgument(0).getObjectId());
            return look;
        });
        statics.addAll(List.of(
                instances,
                shown,
                mockStatic(RelationUpdates.class, withSettings().stubOnly())));
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> {
            players.forEach(this::leave);
            laid.stream().filter(GroundItem::isSpawned).forEach(thing -> {
                thing.setSpawned(false);
                World.removeVisibleObject(thing, thing.getWorldRegion());
                World.removeObject(thing);
                LiveItems.remove(thing.item());
            });
        });
        statics.forEach(MockedStatic::close);
        if (connections != null) {
            connections.close();
        }
    }

    /**
     * Each stands ten units further than the one before. A real player without its constructor: a view needs both its sides, and
     * mocks are too slow for a crowd.
     */
    private Player player() {
        final int number = players.size();
        final Player player;
        try {
            player = (Player) ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(Player.class, Object.class.getDeclaredConstructor())
                    .newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        ReflectionTestUtils.setField(player, "objectId", number);
        ReflectionTestUtils.setField(player, "online", true);
        ReflectionTestUtils.setField(player, "location", new Location(X + 10 * number, 0, 0));
        ReflectionTestUtils.setField(player, "stats", new Stats());
        ReflectionTestUtils.setField(player, "ai", ai);
        ReflectionTestUtils.setField(player, "accessLevel", user);
        WorldTestObjects.giveView(player, number);
        final ClientPort port = new ClientPort() {
            @Override
            public void emit(ViewEvent event) {
                final Integer handle = switch (event) {
                    case PlayerShown shown -> shown.handle();
                    case GroundItemShown shown -> shown.handle();
                    default -> null;
                };
                if (handle != null) {
                    order.computeIfAbsent(player, _ -> new ArrayList<>()).add(handle);
                }
                if (event instanceof PlayerShown shown) {
                    looks.merge(new Look(player, players.get(shown.handle())), 1, Integer::sum);
                } else if (event instanceof Despawned gone && gone.handle() < players.size()) {
                    despawns.merge(new Look(player, players.get(gone.handle())), 1, Integer::sum);
                }
            }

            @Override
            public void emitAndClose(ViewEvent event) {}

            @Override
            public long unsentBytes() {
                return unsent.getOrDefault(player, 0L);
            }
        };
        final GameClient client = mock(GameClient.class, withSettings().stubOnly());
        when(client.port()).thenReturn(connections == null ? port : new GameClientAdapter(connections.connect()));
        when(client.session()).thenReturn(session);
        ReflectionTestUtils.setField(player, "client", client);
        players.add(player);
        return player;
    }

    private void enter(Player player) {
        final WorldRegion region = World.regionAt(player);
        player.setSpawned(true);
        ReflectionTestUtils.setField(player, "worldRegion", region);
        region.addVisibleObject(player);
        World.addVisibleObject(player, region);
    }

    private void leave(Player player) {
        if (player.isSpawned()) {
            player.setSpawned(false);
            World.removeVisibleObject(player, player.getWorldRegion());
            ReflectionTestUtils.setField(player, "worldRegion", null);
        }
    }

    private List<Player> crowd(int size) {
        final List<Player> crowd =
                IntStream.range(0, size).mapToObj(_ -> player()).toList();
        for (int from = 0; from < size; from += ClientView.MOST_AT_ONCE) {
            final List<Player> some = crowd.subList(from, Math.min(size, from + ClientView.MOST_AT_ONCE));
            WorldLoopExtension.runInPass(() -> some.forEach(this::enter));
            passIntervals(CROWD);
        }
        looks.clear();
        return crowd;
    }

    private static void passIntervals(int count) {
        for (int i = 0; i < count; i++) {
            WorldLoopExtension.passAfter(ClientView.INTERVAL);
        }
    }

    private List<Player> seenBy(Player viewer) {
        return players.stream()
                .filter(shown -> looks.containsKey(new Look(viewer, shown)))
                .toList();
    }

    @Test
    void newcomer_shouldSeeEverybodyAtOnce_whenTheyAreFew() {
        final List<Player> crowd = crowd(ClientView.MOST_AT_ONCE);
        final Player newcomer = player();

        WorldLoopExtension.runInPass(() -> {
            enter(newcomer);
            assertThat(seenBy(newcomer)).containsExactlyElementsOf(crowd);
        });

        assertThat(looks.values()).containsOnly(1);
    }

    @Test
    void newcomer_shouldSeeTheNearestFirst_andEverybodyInTheEnd() {
        final List<Player> crowd = crowd(CROWD);
        final Player newcomer = player();

        WorldLoopExtension.runInPass(() -> enter(newcomer));

        assertThat(seenBy(newcomer)).containsExactlyElementsOf(crowd.subList(CROWD - ClientView.MOST_AT_ONCE, CROWD));
        assertThat(crowd).allSatisfy(viewer -> assertThat(seenBy(viewer)).containsExactly(newcomer));

        passIntervals(2);

        assertThat(seenBy(newcomer)).containsExactlyElementsOf(crowd);
        assertThat(looks.values()).containsOnly(1);
    }

    /** One more search would walk over the whole crowd to find nobody, for every client of it at the same moment. */
    @Test
    void whoSeesManyArrive_shouldNoLongerWait_whenItsSearchHasFoundTheLastOnes() {
        final Player viewer = player();
        WorldLoopExtension.runInPass(() -> enter(viewer));
        final List<Player> arriving = IntStream.range(0, ClientView.MOST_AT_ONCE + 20)
                .mapToObj(_ -> player())
                .toList();

        WorldLoopExtension.runInPass(() -> arriving.forEach(this::enter));
        while (seenBy(viewer).size() < arriving.size()) {
            passIntervals(1);
        }

        assertThat(WorldLoopExtension.callInPass(() -> viewer.clientView().isWaiting()))
                .isFalse();
    }

    @Test
    void showTo_shouldReachOnlyThoseItIsFor_whenOthersSeeThePlayerAlready() {
        final List<Player> crowd = crowd(5);
        final Player shown = crowd.getFirst();
        final List<Player> some = crowd.subList(1, 3);
        final List<Player> all = crowd.subList(1, 5);

        WorldLoopExtension.runInPass(() -> shown.showTo(some));

        assertThat(looks)
                .containsOnlyKeys(
                        some.stream().map(viewer -> new Look(viewer, shown)).toList());

        WorldLoopExtension.runInPass(() -> shown.showTo(all));

        assertThat(looks)
                .containsOnlyKeys(
                        all.stream().map(viewer -> new Look(viewer, shown)).toList());
        assertThat(looks)
                .containsEntry(new Look(crowd.get(1), shown), 2)
                .containsEntry(new Look(crowd.get(4), shown), 1);
    }

    /** The things of a full market would else be more than a slow client may have waiting for it. */
    @Test
    void newcomer_shouldBeShownThingsInTurns_afterTheCharacters_andTheNearestFirst() {
        final List<Player> others = crowd(3);
        final Player newcomer = player();
        final List<GroundItem> things = WorldLoopExtension.callInPass(() -> things(250));

        WorldLoopExtension.runInPass(() -> enter(newcomer));
        assertThat(order.getOrDefault(newcomer, List.of())).hasSizeLessThanOrEqualTo(ClientView.MOST_AT_ONCE);
        passIntervals(20);

        final List<Integer> shown = order.get(newcomer);
        WorldLoopExtension.runInPass(() -> {
            assertThat(shown.subList(0, 3))
                    .containsExactlyInAnyOrderElementsOf(
                            others.stream().map(Player::getObjectId).toList());
            assertThat(shown.subList(3, shown.size()))
                    .containsExactlyElementsOf(things.stream()
                            .sorted(Comparator.comparingDouble(newcomer::calculateDistance3D))
                            .map(GroundItem::getObjectId)
                            .toList());
            assertThat(newcomer.clientView().isWaiting()).isFalse();
        });
    }

    @Test
    void thing_shouldNeverBeShown_whenItIsTakenBeforeItsTurn() {
        final Player newcomer = player();
        final List<GroundItem> things = WorldLoopExtension.callInPass(() -> things(250));
        final GroundItem farthest = things.getLast();
        final int handle = WorldLoopExtension.callInPass(farthest::getObjectId);
        final MercTicketManager tickets = mock(MercTicketManager.class);
        try (MockedStatic<MercTicketManager> manager = mockStatic(MercTicketManager.class)) {
            manager.when(MercTicketManager::getInstance).thenReturn(tickets);
            WorldLoopExtension.runInPass(() -> {
                enter(newcomer);
                farthest.pickUp(mock(Creature.class));
            });
            passIntervals(20);
        }

        assertThat(order.get(newcomer)).hasSize(249).doesNotContain(handle);
    }

    /** What falls beside it is no part of the pile that waits. */
    @Test
    void thing_shouldBeShownAtOnce_whenItFallsWhileOthersWait() {
        final Player newcomer = player();
        WorldLoopExtension.runInPass(() -> {
            things(250);
            enter(newcomer);
        });

        final int handle = WorldLoopExtension.callInPass(() -> {
            assertThat(newcomer.clientView().isWaiting()).isTrue();
            return thing(1_000, 0).getObjectId();
        });

        assertThat(order.get(newcomer)).contains(handle);
    }

    /** The client asks for it with all it has on the screen: nothing vanishes there meanwhile, and the nearest come at once. */
    @Test
    void resend_shouldShowEverythingOnceMore_inTurns_andKeepItInView() {
        final List<Player> crowd = crowd(150);
        final Player viewer = crowd.getFirst();
        WorldLoopExtension.runInPass(() -> things(50));
        passIntervals(20);
        order.clear();

        WorldLoopExtension.runInPass(() -> {
            final int before = viewer.clientView().objects().size();
            viewer.clientView().resend();
            assertThat(viewer.clientView().objects()).hasSize(before);
        });
        final List<Integer> atOnce = List.copyOf(order.get(viewer));
        passIntervals(20);

        assertThat(atOnce)
                .hasSize(ClientView.MOST_AT_ONCE)
                .isEqualTo(WorldLoopExtension.callInPass(() -> crowd.stream()
                        .skip(1)
                        .limit(ClientView.MOST_AT_ONCE)
                        .map(Player::getObjectId)
                        .toList()));
        assertThat(order.get(viewer)).hasSize(149 + 50).doesNotHaveDuplicates();
        assertThat(despawns).isEmpty();
        assertThat(WorldLoopExtension.callInPass(() -> viewer.clientView().isWaiting()))
                .isFalse();
    }

    /** The first one lies nearest to the players. */
    private List<GroundItem> things(int count) {
        return IntStream.range(0, count)
                .mapToObj(number -> thing(number, 100 + 3 * number))
                .toList();
    }

    private GroundItem thing(int number, int distance) {
        final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", 20_000_092, "name", "x")));
        laid.add(GroundItem.lay(new Item(268_600_000 + number, template), null, X, distance, 0));
        return laid.getLast();
    }

    @Test
    void newcomer_shouldSeeItsPartyAtOnce_whereverItStands() {
        final List<Player> crowd = crowd(CROWD);
        final Player newcomer = player();
        final Party party = mock(Party.class);
        ReflectionTestUtils.setField(newcomer, "party", party);
        ReflectionTestUtils.setField(crowd.getFirst(), "party", party);

        WorldLoopExtension.runInPass(() -> {
            enter(newcomer);
            assertThat(seenBy(newcomer)).containsExactly(crowd.getFirst());
        });
    }

    @Test
    void newcomer_shouldSeeWhoAttacksItAtOnce() {
        final List<Player> crowd = crowd(CROWD);
        final Player newcomer = player();
        WorldLoopExtension.runInPass(() -> enter(newcomer));

        WorldLoopExtension.runInPass(() -> {
            Replication.attacked(crowd.getFirst(), newcomer);
            assertThat(seenBy(newcomer)).contains(crowd.getFirst()).doesNotContain(crowd.get(1));
        });
        passIntervals(3);

        assertThat(looks.values()).containsOnly(1);
    }

    @Test
    void everybody_shouldSeeEverybodyOnce_andFewAtATime_whenAllArriveInOnePass() {
        final List<Player> crowd =
                IntStream.range(0, CROWD).mapToObj(_ -> player()).toList();
        WorldLoopExtension.runInPass(() -> crowd.forEach(this::enter));
        int before = 0;
        for (int i = 0; i < CROWD && looks.size() < CROWD * (CROWD - 1); i++) {
            assertThat(seenBy(crowd.getFirst()).size() - before).isLessThanOrEqualTo(2 * ClientView.MOST_AT_ONCE);
            before = seenBy(crowd.getFirst()).size();
            passIntervals(1);
        }

        assertThat(looks).hasSize(CROWD * (CROWD - 1));
        assertThat(looks.values()).containsOnly(1);
    }

    @Test
    void newcomer_shouldBeShownInTurns_whenManyOthersWaitToArrive() {
        final List<Player> crowd = crowd(ClientView.MOST_AT_ONCE);
        final Player newcomer = player();

        WorldLoopExtension.runInPass(() -> {
            MassWork.run(Kind.PLAYER, () -> {
                IntStream.range(0, 100).forEach(_ -> MassWork.run(Kind.PLAYER, () -> {}));
                enter(newcomer);
            });
            assertThat(seenBy(crowd.getFirst())).isEmpty();
        });

        assertThat(crowd).allSatisfy(viewer -> assertThat(seenBy(viewer)).containsExactly(newcomer));
    }

    /** It stands there without a client: its connection is lost in a fight, or it sells offline. */
    @Test
    void newcomer_shouldNoLongerWait_whenItLosesItsClient() {
        crowd(CROWD);
        final Player newcomer = player();
        WorldLoopExtension.runInPass(() -> enter(newcomer));

        WorldLoopExtension.runInPass(() -> {
            ReflectionTestUtils.setField(newcomer, "client", null);
        });
        final int before = looks.size();
        passIntervals(3);

        assertThat(looks).hasSize(before);
        WorldLoopExtension.runInPass(
                () -> assertThat(newcomer.clientView().isWaiting()).isFalse());
    }

    @Test
    void slowClient_shouldBePassedOver_untilItHasTakenWhatItWasSent() {
        crowd(CROWD);
        final Player newcomer = player();
        unsent.put(newcomer, 1_000_000L);

        WorldLoopExtension.runInPass(() -> enter(newcomer));
        passIntervals(3);
        assertThat(seenBy(newcomer)).isEmpty();

        unsent.clear();
        passIntervals(3);
        assertThat(seenBy(newcomer)).hasSize(CROWD);
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(ints = {1, 2, 3, 4})
    void everyView_shouldBeAsTheWorldIs_whoeverCameAndWentMeanwhile(int seed) {
        final Random random = new Random(seed);
        final List<Player> crowd =
                IntStream.range(0, 130).mapToObj(_ -> player()).toList();
        for (int step = 0; step < 30; step++) {
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < 40; i++) {
                    final Player player = crowd.get(random.nextInt(crowd.size()));
                    switch (random.nextInt(5)) {
                        case 0 -> leave(player);
                        case 1 -> {
                            ReflectionTestUtils.setField(player, "invisible", random.nextBoolean());
                            World.updateVisibility(player);
                        }
                        default -> {
                            if (!player.isSpawned()) {
                                enter(player);
                            }
                        }
                    }
                }
            });
            passIntervals(random.nextInt(3));
        }
        passIntervals(100);

        WorldLoopExtension.runInPass(() -> {
            for (Player viewer : crowd) {
                final List<Player> expected = crowd.stream()
                        .filter(shown -> shown != viewer
                                && viewer.isSpawned()
                                && shown.isSpawned()
                                && shown.isVisibleFor(viewer))
                        .toList();
                assertThat(viewer.clientView().objects())
                        .as("viewer %d", viewer.getObjectId())
                        .containsExactlyInAnyOrderElementsOf(expected);
            }
        });
    }

    /** A number goes to somebody else as soon as its view is empty: a list that still had it would take a stranger for a viewer. */
    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    void numbersOfAnObject_shouldBeThoseOfItsViewers_whoeverGetsANumberAgain(long seed) {
        final Random random = new Random(seed);
        connections = new CrowdConnections(new StubAdapter("stub", 267), 267, 3);
        final List<Player> here = new ArrayList<>(crowd(32));
        final Map<Integer, Player> owners = new HashMap<>();
        final Set<Player> gone = Collections.newSetFromMap(new IdentityHashMap<>());
        int givenAgain = 0;
        try (BusyMassWork work = new BusyMassWork()) {
            for (int step = 0; step < 60; step++) {
                Collections.shuffle(here, random);
                final List<Player> some = new ArrayList<>(here.subList(0, Math.min(here.size(), random.nextInt(8))));
                switch (random.nextInt(5)) {
                    case 0 -> {
                        here.removeAll(some);
                        WorldLoopExtension.runInPass(() -> Parting.sendAway(some, _ -> true, this::leave));
                    }
                    case 1 -> {
                        here.removeAll(some);
                        WorldLoopExtension.runInPass(() -> some.forEach(this::leave));
                    }
                    case 3 -> {
                        here.removeAll(some);
                        gone.addAll(some);
                        WorldLoopExtension.runInPass(() -> some.forEach(this::loseClientAndLeave));
                    }
                    case 2 ->
                        WorldLoopExtension.runInPass(() -> some.stream()
                                .filter(player -> player.viewerCount() > 0)
                                .forEach(Player::becomeCrowd));
                    default -> {
                        final List<Player> newcomers =
                                IntStream.range(0, 6).mapToObj(_ -> player()).toList();
                        here.addAll(newcomers);
                        WorldLoopExtension.runInPass(() -> newcomers.forEach(this::enter));
                    }
                }
                if (random.nextBoolean()) {
                    passIntervals(1);
                }

                givenAgain += WorldLoopExtension.callInPass(() -> {
                    players.forEach(shown -> {
                        requireTheNumbersOfItsViewers(shown);
                        // From the pass of its exit on, though it is still in the lists of the others.
                        shown.forEachViewer(viewer -> assertThat(gone).doesNotContain(viewer));
                        if (shown.crowd() != null) {
                            assertThat(gone).noneMatch(shown.crowd()::isSeenBy);
                        }
                    });
                    int changed = 0;
                    for (Player player : players) {
                        final int number = player.clientView().number();
                        final Player before = number < 0 ? player : owners.put(number, player);
                        changed += before != null && before != player ? 1 : 0;
                    }
                    return changed;
                });
                requireThatAllViewersAreReached(players.get(random.nextInt(players.size())));
            }
            work.end();
        }

        passIntervals(3);
        WorldLoopExtension.runInPass(() -> players.forEach(shown -> {
            requireTheNumbersOfItsViewers(shown);
            final Set<Player> viewers = new HashSet<>();
            shown.forEachViewer(viewers::add);
            assertThat(viewers)
                    .isEqualTo(players.stream()
                            .filter(viewer -> viewer.clientView().contains(shown))
                            .collect(Collectors.toSet()));
        }));
        assertThat(givenAgain).as("numbers that went to somebody else").isPositive();
    }

    /** Its lists are left in turns; the same character may be back before they are done. */
    @Test
    void whoLeavesTheGame_shouldKeepItsNumberToTheEnd_whenTheSameCharacterComesBackMeanwhile() {
        final List<Player> crowd = crowd(6);
        final Player leaves = crowd.get(2);
        final Player shown = crowd.getFirst();
        final Player back = player();
        ReflectionTestUtils.setField(back, "objectId", WorldLoopExtension.callInPass(leaves::getObjectId));
        final List<String> happened = new ArrayList<>();
        final int number =
                WorldLoopExtension.callInPass(() -> leaves.clientView().number());

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                loseClientAndLeave(leaves);
                leaves.clientView().whenLeft(() -> happened.add("left"));
                assertThat(leaves.clientView().isEmpty()).isTrue();
                assertThat(leaves.clientView().number()).isEqualTo(number);

                enter(back);
                assertThat(back.clientView().number()).isNotEqualTo(number);
                shown.forEachViewer(viewer -> assertThat(viewer).isNotSameAs(leaves));
            });
            assertThat(happened).isEmpty();
            work.end();
        }

        assertThat(happened).containsExactly("left");
        WorldLoopExtension.runInPass(() -> {
            assertThat(leaves.clientView().number()).isNegative();
            final List<Player> viewers = new ArrayList<>();
            shown.forEachViewer(viewers::add);
            assertThat(viewers).hasSize(5).anyMatch(viewer -> viewer == back).noneMatch(viewer -> viewer == leaves);
            assertThat(shown.viewerCount()).isEqualTo(5);
        });
    }

    private final List<String> happened = new ArrayList<>();

    private void leaveTheGame(Player player) {
        MassWork.leaveGame(Kind.LEAVING, () -> {
            happened.add("goes " + player.getObjectId());
            loseClientAndLeave(player);
            player.clientView().whenLeft(() -> happened.add("gone " + player.getObjectId()));
        });
    }

    @Test
    void thoseWhoLeaveBehindEachOther_shouldLeaveTheListsTogether_inTheOrderTheyCame() {
        final List<Player> crowd = crowd(6);

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> crowd.subList(0, 3).forEach(this::leaveTheGame));
            work.end();
        }

        assertThat(happened).containsExactly("goes 0", "goes 1", "goes 2", "gone 0", "gone 1", "gone 2");
        requireThatOnlyTheseAreViewers(crowd.subList(3, 6));
    }

    @Test
    void whoLeavesFirst_shouldNotWaitForAllWhoLeaveBehindIt() {
        final List<Player> crowd = crowd(MassWork.MOST_TOGETHER + 4);

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(
                    () -> crowd.subList(0, MassWork.MOST_TOGETHER + 2).forEach(this::leaveTheGame));
            work.end();
        }

        assertThat(happened.indexOf("gone " + (MassWork.MOST_TOGETHER - 1)))
                .isLessThan(happened.indexOf("goes " + MassWork.MOST_TOGETHER));
        requireThatOnlyTheseAreViewers(crowd.subList(MassWork.MOST_TOGETHER + 2, MassWork.MOST_TOGETHER + 4));
    }

    /** More than may end together: those who left at their own word wait for nobody's turn to do their part. */
    @Test
    void allWhoLeaveInOnePass_shouldBeGone_howeverManyTheyAre() {
        final List<Player> crowd = crowd(2 * MassWork.MOST_TOGETHER + 5);

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> crowd.subList(0, 2 * MassWork.MOST_TOGETHER + 3)
                    .forEach(player -> {
                        loseClientAndLeave(player);
                        player.clientView().whenLeft(() -> happened.add("gone " + player.getObjectId()));
                    }));
            work.end();
        }

        assertThat(happened)
                .containsExactlyElementsOf(IntStream.range(0, 2 * MassWork.MOST_TOGETHER + 3)
                        .mapToObj(number -> "gone " + number)
                        .toList());
        requireThatOnlyTheseAreViewers(crowd.subList(2 * MassWork.MOST_TOGETHER + 3, crowd.size()));
    }

    /** As after a teleport, until its screen has loaded: it has no number either. */
    @Test
    void whoSeesNothing_shouldBeGoneAtOnce_amongOthersWhoLeave() {
        final List<Player> crowd = crowd(40);
        final Player loading = player();

        try (RecordedLogs logs = RecordedLogs.of(PlayerLifecycles.class);
                BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                leaveTheGame(crowd.getFirst());
                leaveTheGame(loading);
                leaveTheGame(crowd.get(1));
            });
            work.end();

            assertThat(logs.events()).isEmpty();
        }
        assertThat(happened).containsExactly("goes 0", "goes 40", "gone 40", "goes 1", "gone 0", "gone 1");
        requireThatOnlyTheseAreViewers(crowd.subList(2, 40));
    }

    @Test
    void whoLeavesWithOthers_shouldBeGone_whateverGoesWrongWithThem() {
        final List<Player> crowd = crowd(6);
        final Player inAListThatFails = crowd.get(1);
        final Player shown = crowd.get(4);
        final Viewers failing = spy((Viewers) ReflectionTestUtils.getField(shown, "viewers"));
        doThrow(new IllegalStateException("a list")).when(failing).remove(same(inAListThatFails), any());
        ReflectionTestUtils.setField(shown, "viewers", failing);

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                MassWork.leaveGame(Kind.LEAVING, () -> {
                    loseClientAndLeave(crowd.getFirst());
                    crowd.getFirst().clientView().whenLeft(() -> {
                        throw new IllegalStateException("who waits for the end");
                    });
                    crowd.getFirst().clientView().whenLeft(() -> happened.add("gone 0"));
                });
                leaveTheGame(inAListThatFails);
                MassWork.leaveGame(Kind.LEAVING, () -> {
                    throw new IllegalStateException("its own part");
                });
                leaveTheGame(crowd.get(2));
            });
            work.end();
        }

        assertThat(happened).containsExactly("goes 1", "goes 2", "gone 0", "gone 1", "gone 2");
        requireThatOnlyTheseAreViewers(crowd.get(3), List.of(crowd.get(4), crowd.get(5)));
        requireThatOnlyTheseAreViewers(crowd.get(5), List.of(crowd.get(3), crowd.get(4)));
        // The one it has failed for is still in it, but sees nothing.
        assertThat(WorldLoopExtension.<Integer>callInPass(shown::viewerCount)).isEqualTo(3);
    }

    private static void requireThatOnlyTheseAreViewers(List<Player> stay) {
        stay.forEach(shown -> requireThatOnlyTheseAreViewers(
                shown, stay.stream().filter(viewer -> viewer != shown).toList()));
    }

    private static void requireThatOnlyTheseAreViewers(Player shown, List<Player> expected) {
        WorldLoopExtension.runInPass(() -> {
            final List<Player> viewers = new ArrayList<>();
            shown.forEachViewer(viewers::add);
            assertThat(viewers).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(shown.viewerCount()).isEqualTo(expected.size());
        });
    }

    /** The first message builds the group of its viewers, and one of them may have no client any more. */
    /**
     * The lists of viewers find somebody in its group by this, and those of a crowd change only who comes and goes: whoever stays has
     * to stay in the same group. A player that comes back with another client is another player, with a view of its own.
     */
    @Test
    void lane_shouldStayTheFirstOne_whateverClientThePlayerHasLater() {
        connections = new CrowdConnections(new StubAdapter("stub", 267), 267, 2);
        final Player viewer = crowd(3).get(1);
        final Lane first =
                WorldLoopExtension.callInPass(() -> viewer.clientView().lane());
        final ClientPort other = Stream.generate(() -> new GameClientAdapter(connections.connect()))
                .filter(port -> !GameClientGroup.laneOf(port).equals(first))
                .findFirst()
                .orElseThrow();
        final GameClient client = mock(GameClient.class, withSettings().stubOnly());
        when(client.port()).thenReturn(other);
        when(client.session()).thenReturn(session);

        WorldLoopExtension.runInPass(() -> {
            leave(viewer);
            ReflectionTestUtils.setField(viewer, "client", client);
            enter(viewer);
        });

        assertThat(WorldLoopExtension.callInPass(() -> viewer.clientView().isEmpty()))
                .isFalse();
        assertThat(WorldLoopExtension.callInPass(() -> viewer.clientView().lane()))
                .isEqualTo(first);
    }

    @Test
    void broadcast_shouldReachTheOthers_whenOneOfThemHasLostItsClientAndLeavesInTurns() {
        connections = new CrowdConnections(new StubAdapter("stub", 267), 267, 1);
        final List<Player> crowd = crowd(6);

        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> loseClientAndLeave(crowd.get(2)));
            assertThat(requireThatAllViewersAreReached(crowd.getFirst())).isEqualTo(5);

            work.end();
        }

        assertThat(requireThatAllViewersAreReached(crowd.getFirst())).isEqualTo(4);
    }

    /** Those who leave the list in turns included. */
    private int requireThatAllViewersAreReached(Player shown) {
        final int expected = WorldLoopExtension.callInPass(shown::viewerCount);
        connections.drain();
        WorldLoopExtension.runInPass(() -> Audience.emit(new StubAdapter.Shown(1), shown::forEachViewerPort));
        assertThat(connections.drain()).isEqualTo(expected);
        return expected;
    }

    private void loseClientAndLeave(Player player) {
        ReflectionTestUtils.setField(player, "client", null);
        player.clientView().close();
        leave(player);
        ReflectionTestUtils.setField(player, "online", false);
    }

    /** Those of its list, who leaves it in turns included: until then nobody else may get the number. */
    private static void requireTheNumbersOfItsViewers(WorldObject shown) {
        final Viewers viewers = (Viewers) ReflectionTestUtils.getField(shown, "viewers");
        final BitSet expected = new BitSet();
        if (viewers != null) {
            viewers.forEach(viewer -> expected.set(viewer.clientView().number()));
        }
        final BitSet actual = new BitSet();
        shown.collectViewers(actual);
        assertThat(actual).isEqualTo(expected);
    }

    @Nested
    class SentAwayTogether {
        private final Set<Player> due = new HashSet<>();
        private final List<Player> seen = new ArrayList<>();
        private List<Player> party;
        private List<Player> others;

        @BeforeEach
        void gather() {
            final List<Player> crowd = crowd(12);
            party = crowd.subList(0, 10);
            others = crowd.subList(10, 12);
            due.addAll(party);
        }

        private void sendAway() {
            Parting.sendAway(party, due::contains, CrowdViewsTest.this::leave);
        }

        private Set<Look> among(List<Player> some) {
            return some.stream()
                    .flatMap(viewer ->
                            some.stream().filter(shown -> shown != viewer).map(shown -> new Look(viewer, shown)))
                    .collect(Collectors.toSet());
        }

        private Set<WorldObject> viewOf(Player viewer) {
            return WorldLoopExtension.callInPass(
                    () -> Set.copyOf(viewer.clientView().objects()));
        }

        private int viewersOf(WorldObject shown) {
            return WorldLoopExtension.callInPass(shown::viewerCount);
        }

        @Test
        void whoStaysAfterAll_shouldSeeTheOthersWhoStay_andBeSeenByThem() {
            final List<Player> staying = List.of(party.get(2), party.get(7));
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(this::sendAway);
                staying.forEach(due::remove);
                work.end();
            }
            passIntervals(3);

            final List<Player> left = List.of(staying.get(0), staying.get(1), others.get(0), others.get(1));
            final Set<Look> shownAgain = among(left);
            shownAgain.removeAll(among(others));
            assertThat(looks).containsOnlyKeys(shownAgain);
            assertThat(looks.values()).containsOnly(1);
            assertThat(left)
                    .allSatisfy(player -> assertThat(viewOf(player))
                            .containsExactlyInAnyOrderElementsOf(left.stream()
                                    .filter(other -> other != player)
                                    .toList()));
        }

        @Test
        void eachOfTheOthers_shouldLoseEverybodyOnce_andKeepWhoStays() {
            due.remove(party.getFirst());

            WorldLoopExtension.runInPass(this::sendAway);

            assertThat(others).allSatisfy(viewer -> {
                assertThat(despawns.entrySet().stream()
                                .filter(entry -> entry.getKey().viewer() == viewer)
                                .toList())
                        .hasSize(9)
                        .allMatch(entry -> entry.getValue() == 1);
                assertThat(viewOf(viewer)).contains(party.getFirst());
            });
            assertThat(looks).isEmpty();
        }

        @Test
        void eachOfThem_shouldBeToldOnceThatTheOthersAreGone() {
            WorldLoopExtension.runInPass(this::sendAway);

            assertThat(despawns).containsKeys(among(party).toArray(Look[]::new));
            assertThat(despawns.values()).containsOnly(1);
            assertThat(party).allSatisfy(player -> {
                assertThat(viewersOf(player)).isZero();
                assertThat(viewOf(player)).isEmpty();
            });
        }

        @Test
        void whoLeavesTheGameBeforeItsTurn_shouldBeSeenByNobody() {
            final Player gone = party.get(4);
            final Player staying = party.get(5);
            due.remove(staying);
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    sendAway();
                    leave(gone);
                    ReflectionTestUtils.setField(gone, "online", false);
                });
                work.end();
            }
            passIntervals(3);

            assertThat(viewersOf(gone)).isZero();
            assertThat(viewOf(gone)).isEmpty();
            assertThat(viewOf(staying)).containsExactlyInAnyOrderElementsOf(others);
            assertThat(looks).isEmpty();
        }

        @Test
        void whoComesMeanwhile_shouldStayAViewer_withTheNumberOfOneWhoLeftTheGame() {
            final Player gone = party.get(4);
            final Player shown = party.get(5);
            due.remove(shown);
            final Player newcomer = player();
            WorldLoopExtension.runInPass(shown::becomeCrowd);
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    sendAway();
                    leave(gone);
                    ReflectionTestUtils.setField(gone, "online", false);
                    enter(newcomer);
                });
                work.end();
            }

            WorldLoopExtension.runInPass(
                    () -> assertThat(shown.crowd().isSeenBy(newcomer)).isTrue());
        }

        /** The first crowd is still being forgotten: whoever leaves with the second is a viewer of those who stay until its own turn. */
        @Test
        void whoLeavesWithASecondCrowd_shouldBeNobodysViewer_whenBothAreGone() {
            final WorldObject shown = others.getFirst();
            WorldLoopExtension.runInPass(shown::becomeCrowd);
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    Parting.sendAway(party.subList(0, 5), _ -> true, CrowdViewsTest.this::leave);
                    Parting.sendAway(party.subList(5, 10), _ -> true, CrowdViewsTest.this::leave);
                });
                work.end();
            }

            WorldLoopExtension.runInPass(() -> {
                final BitSet numbers = new BitSet();
                shown.collectViewers(numbers);
                assertThat(numbers.stream())
                        .containsExactly(others.getLast().clientView().number());
            });
        }

        /** Its connection was lost in a fight: it stands there a while longer. */
        @Test
        void whoHasNoClient_shouldLeaveWithTheOthers() {
            final Player lost = party.get(4);
            WorldLoopExtension.runInPass(() -> {
                ReflectionTestUtils.setField(lost, "client", null);
                lost.clientView().close();
            });

            WorldLoopExtension.runInPass(this::sendAway);

            WorldLoopExtension.runInPass(() -> assertThat(party).allSatisfy(player -> {
                assertThat(player.isSpawned()).isFalse();
                assertThat(Parting.isInRoom(player)).isFalse();
                assertThat(player.clientView()).extracting("parting").isNull();
            }));
        }

        @Test
        void whoLosesItsClientBeforeItsTurn_shouldBeSeenByThoseWhoStay_andSeeNobody() {
            final Player lost = party.get(4);
            final Player staying = party.get(5);
            due.removeAll(List.of(lost, staying));
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    sendAway();
                    ReflectionTestUtils.setField(lost, "client", null);
                    lost.clientView().clear();
                });
                work.end();
            }
            passIntervals(3);

            assertThat(viewOf(lost)).isEmpty();
            assertThat(viewOf(staying)).containsExactlyInAnyOrder(lost, others.get(0), others.get(1));
            assertThat(viewersOf(staying)).isEqualTo(2);
        }

        @ParameterizedTest(name = "the owner stays: {0}")
        @ValueSource(booleans = {true, false})
        void whoHasASummon_shouldKeepItInView_whileTheOthersLoseIt(boolean stays) {
            final Player owner = party.get(2);
            final Summon summon = mock(Summon.class, CALLS_REAL_METHODS);
            ReflectionTestUtils.setField(summon, "owner", owner);
            ReflectionTestUtils.setField(summon, "objectId", 77);
            ReflectionTestUtils.setField(summon, "location", new Location(X, 0, 0));
            doNothing().when(summon).sendDespawn(any());
            doReturn(true).when(summon).isSpawned();
            doReturn(false).when(summon).hasAI();
            doReturn(null).when(summon).getTarget();
            ReflectionTestUtils.setField(owner, "summon", summon);
            WorldLoopExtension.runInPass(() -> {
                for (Player viewer : List.of(owner, party.get(3), others.getFirst())) {
                    viewer.clientView().take(summon);
                }
                summon.becomeCrowd();
            });
            final List<Integer> summonsViewers = new ArrayList<>();
            final List<Boolean> inViewOfItsOwner = new ArrayList<>();
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> Parting.sendAway(party, due::contains, going -> {
                    seen.add(going);
                    if (going == party.getFirst()) {
                        // Everybody has forgotten everybody, and the turn of the owner is yet to come.
                        summonsViewers.add(summon.viewerCount());
                        inViewOfItsOwner.add(owner.clientView().contains(summon));
                    }
                    leave(going);
                }));
                if (stays) {
                    due.remove(owner);
                }
                work.end();
            }

            assertThat(seen).hasSize(stays ? 9 : 10);
            assertThat(summonsViewers).containsExactly(1);
            assertThat(inViewOfItsOwner).containsExactly(true);
            ReflectionTestUtils.setField(owner, "summon", null);
        }

        /** It has an owner too, but does not go with him. */
        @Test
        void whoSeesATrapOfAnother_shouldKeepItOnBothSides() {
            final Trap trap = mock(Trap.class, CALLS_REAL_METHODS);
            ReflectionTestUtils.setField(trap, "objectId", 78);
            doReturn(party.getFirst()).when(trap).controller();
            doReturn(true).when(trap).isSpawned();
            doReturn(true).when(trap).isVisibleFor(any());
            final Player viewer = party.get(3);
            due.remove(viewer);
            WorldLoopExtension.runInPass(() -> viewer.clientView().take(trap));

            WorldLoopExtension.runInPass(this::sendAway);

            assertThat(viewOf(viewer)).contains(trap);
            assertThat(viewersOf(trap)).isOne();
        }

        @Test
        void whoseTeleportFails_shouldSeeTheOthersWhoStay() {
            final Player failing = party.get(1);
            final Player staying = party.get(2);
            due.remove(staying);

            WorldLoopExtension.runInPass(() -> Parting.sendAway(party, due::contains, going -> {
                if (going == failing) {
                    throw new IllegalStateException("nowhere to go");
                }
                leave(going);
            }));
            passIntervals(3);

            assertThat(viewOf(failing)).containsExactlyInAnyOrder(staying, others.get(0), others.get(1));
            assertThat(viewOf(staying)).containsExactlyInAnyOrder(failing, others.get(0), others.get(1));
        }

        @Test
        void whoWaitsForItsTurn_shouldReachNobody_andBeReachedByNobody() {
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    sendAway();
                    for (Player waiting : party.subList(0, 3)) {
                        for (Player other : List.of(party.get(3), others.getFirst())) {
                            assertThat(waiting.isInWorldWith(other)).isFalse();
                            assertThat(other.isInWorldWith(waiting)).isFalse();
                        }
                        assertThat(waiting.isInInstance()).isFalse();
                        assertThat(Parting.isInRoom(waiting)).isTrue();
                    }
                    assertThat(others.getFirst().isInWorldWith(others.getLast()))
                            .isTrue();
                });
                work.end();
            }
        }

        /** A step, a thing dropped, a shop: whatever the player asks for meanwhile waits with it. */
        @Test
        void inputOfWhoWaits_shouldWaitToo_untilItGoes() {
            final List<Player> alone = party.subList(0, 1);
            due.retainAll(alone);
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> Parting.sendAway(alone, due::contains, going -> {
                    verify(session).release();
                    leave(going);
                }));
                verify(session).hold();
                verify(session, never()).release();
                work.end();
            }

            final boolean isStillThere =
                    WorldLoopExtension.callInPass(() -> alone.getFirst().isSpawned());
            assertThat(isStillThere).isFalse();
        }

        @Test
        void whoGoes_shouldBeBackInItsInstance_beforeItGoes() {
            final WorldObject inInstance = party.get(3);
            WorldLoopExtension.runInPass(() -> inInstance.moveToInstance(7));
            final List<Integer> instances = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> Parting.sendAway(party, due::contains, going -> {
                instances.add(going.getInstanceId());
                leave(going);
            }));

            assertThat(instances).containsExactly(0, 0, 0, 7, 0, 0, 0, 0, 0, 0);
        }

        /** It dies or leaves the game: what it is owed is done first. */
        @Test
        void whoGoesBeforeItsTurn_shouldBeForgottenByEverybody_whereverItArrives() {
            final Player early = party.get(4);
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    sendAway();
                    MassWork.finish(early);
                    assertThat(early.isSpawned()).isFalse();
                    assertThat(early.getInstanceId()).isZero();
                    enter(early);
                });
                work.end();
            }
            passIntervals(3);

            assertThat(viewOf(early)).containsExactlyInAnyOrderElementsOf(others);
            assertThat(others).allSatisfy(viewer -> assertThat(viewOf(viewer)).contains(early));
            assertThat(viewersOf(early)).isEqualTo(2);
        }

        @Test
        void aimAtWhoGoes_shouldEnd_andAtSomebodyElseStay() {
            final CreatureAI own = mock(CreatureAI.class);
            final Player attacker = others.getFirst();
            final Player other = others.getLast();
            ReflectionTestUtils.setField(attacker, "ai", own);
            players.forEach(player -> ReflectionTestUtils.setField(player, "status", mock(PlayerStatus.class)));
            final List<Boolean> forgotten = new ArrayList<>();
            doAnswer(call -> {
                        final Predicate<WorldObject> asked = call.getArgument(0);
                        List.of(party.get(3), other, attacker).forEach(target -> forgotten.add(asked.test(target)));
                        return null;
                    })
                    .when(own)
                    .forgetTargets(any());
            ReflectionTestUtils.setField(attacker, "target", party.get(3));
            ReflectionTestUtils.setField(other, "target", attacker);

            // Nobody goes: only what the parting itself does is seen.
            WorldLoopExtension.runInPass(() -> Parting.sendAway(party, due::contains, _ -> {}));

            WorldLoopExtension.runInPass(() -> {
                assertThat(attacker.getTarget()).isNull();
                assertThat(other.getTarget()).isSameAs(attacker);
            });
            verify(own).notifyActionForgetObject(party.get(3));
            assertThat(forgotten).containsExactly(true, false, false);
        }
    }
}
