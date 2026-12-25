/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClientAdapter;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.StubAdapter;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.RecordingExecutor;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;
import net.jqwik.api.lifecycle.AfterProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ViewersTest {
    /** Between two broadcasts nobody waits: the executors of this test run no timers. */
    private static final NetworkProperties AT_ONCE = NetworkProperties.defaults().toBuilder()
            .flushInterval(Duration.ofNanos(1))
            .build();

    private static final List<Player> NUMBERED = numbered();

    private final Viewers viewers = new Viewers();
    private final RecordingExecutor one = new RecordingExecutor();
    private final RecordingExecutor other = new RecordingExecutor();
    private final StubAdapter protocol = new StubAdapter("stub", 273);
    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private final List<Player> crowd = new ArrayList<>();

    @AfterEach
    @AfterProperty
    void closeChannels() {
        channels.forEach(EmbeddedChannel::finishAndReleaseAll);
    }

    @Nested
    class Ports {
        @Test
        void forEachPort_shouldGiveOnePortPerEventLoopAndProtocol() {
            add(viewer(one, protocol));
            add(viewer(other, protocol));
            add(viewer(one, protocol));
            add(viewer(one, new StubAdapter("second", 557)));

            assertThat(ports()).hasSize(3);
        }

        @Test
        void forEachPort_shouldGiveThePortOfTheClient_whenItIsAloneInItsGroup() {
            final Player viewer = viewer(one, protocol);
            final ClientPort expected = viewer.getPort();
            add(viewer);

            assertThat(ports()).containsExactly(expected);
        }

        @Test
        void forEachPort_shouldKeepThePortOfAGroup_whenItsViewersChange() {
            final Player leaves = viewer(one, protocol);
            add(viewer(one, protocol));
            add(leaves);
            add(viewer(one, protocol));
            final List<ClientPort> before = ports();

            remove(leaves);
            add(viewer(one, protocol));

            assertThat(ports()).hasSize(1).isEqualTo(before);
        }

        /** The port of a group is made of all its clients, for thousands of crowds every two seconds. */
        @Test
        void become_shouldKeepThePortsOfAllGroups_whenOneComesAndOneGoes() {
            final Player stays = viewer(one, protocol);
            final Player goes = viewer(one, protocol);
            final Player comes = viewer(one, protocol);
            final List<Player> others = List.of(viewer(other, protocol), viewer(other, protocol));
            List.of(stays, viewer(one, protocol), goes).forEach(ViewersTest.this::add);
            others.forEach(ViewersTest.this::add);
            final List<Player> next = new ArrayList<>(players());
            final List<ClientPort> before = ports();
            next.remove(goes);
            next.add(comes);

            viewers.become(next, numbersOf(next));

            assertThat(players()).containsExactlyInAnyOrderElementsOf(next);
            assertThat(ports()).hasSize(2).isEqualTo(before);
        }

        /** An offline shop, or a lost connection: the lane is known, the client is not. */
        @Test
        void forEachPort_shouldReachTheOthers_whenAClientIsLostInAGroupThatHasSent() {
            final Player stays = viewer(one, protocol);
            final Player lost = viewer(one, protocol);
            final Player staysToo = viewer(one, protocol);
            List.of(stays, lost, staysToo).forEach(ViewersTest.this::add);
            final Lane lane = GameClientGroup.laneOf(lost.getPort());
            ports();
            when(lost.getPort()).thenReturn(ClientPort.DETACHED);

            viewers.remove(lost, lane);

            assertThat(reached()).containsExactly(true, false, true);
        }

        /** The new connection may be of another event loop. */
        @Test
        void forEachPort_shouldReachTheNewClientOnly_whenThePlayerIsBackAtOnce() {
            final Player stays = viewer(one, protocol);
            final Player before = viewer(one, protocol);
            final Player back = viewer(other, protocol);
            final Player backOnTheSame = viewer(one, protocol);
            List.of(stays, before).forEach(ViewersTest.this::add);
            ports();

            remove(before);
            add(back);
            add(backOnTheSame);

            assertThat(reached()).containsExactly(true, false, true, true);
        }

        /** By a broadcast, each client in the order they were made. */
        private List<Boolean> reached() {
            Audience.emit(new StubAdapter.Shown(1), viewers::forEachPort);
            one.runAll();
            other.runAll();
            return channels.stream()
                    .map(channel -> {
                        channel.runPendingTasks();
                        return channel.releaseOutbound();
                    })
                    .toList();
        }

        @Test
        void forEachPort_shouldNotReachAViewerThatLeft() {
            final Player stays = viewer(one, protocol);
            final Player leaves = viewer(one, protocol);
            final ClientPort expected = stays.getPort();
            add(stays);
            add(leaves);
            ports();

            remove(leaves);

            assertThat(ports()).containsExactly(expected);
        }
    }

    @Nested
    class Players {
        @Test
        void remove_shouldFindTheViewer_whenItsClientHasLeftIt() {
            final Player first = viewer(one, protocol);
            final Player second = viewer(other, protocol);
            add(first);
            add(second);
            final Lane lane = GameClientGroup.laneOf(second.getPort());
            when(second.getPort()).thenReturn(ClientPort.DETACHED);

            viewers.remove(second, lane);

            assertThat(players()).containsExactly(first);
        }

        @Test
        void remove_shouldLeaveNobody_whenTheLastViewerGoes() {
            final Player viewer = viewer(one, protocol);
            add(viewer);

            remove(viewer);

            assertThat(viewers.isEmpty()).isTrue();
        }

        @Test
        void forEach_shouldGoOverThoseItStartedWith_whenTheActionChangesThem() {
            final Player first = viewer(one, protocol);
            final Player second = viewer(one, protocol);
            add(first);
            add(second);
            final List<Player> visited = new ArrayList<>();

            viewers.forEach(viewer -> {
                visited.add(viewer);
                remove(viewer);
                add(viewer(other, protocol));
            });

            assertThat(visited).containsExactly(first, second);
        }
    }

    /** Those who are asked for and those who get a broadcast lie in arrays side by side: they must not come apart. */
    @Property(tries = 200)
    void removeAndAdd_shouldReachThoseWhoAreLeft_whoeverComesAndGoes(
            @ForAll @Size(max = 60) List<@IntRange(max = 11) Integer> changes) {
        final Viewers changed = new Viewers();
        final List<Player> all = crowd(12);
        final Set<Player> expected = new LinkedHashSet<>();

        for (int change : changes) {
            final Player player = all.get(change);
            final Lane lane = GameClientGroup.laneOf(player.getPort());
            if (expected.remove(player)) {
                changed.remove(player, lane);
            } else {
                expected.add(player);
                changed.add(player, lane);
            }
            // From the first broadcast on the ports are kept beside the viewers.
            changed.forEachPort(_ -> {});
        }

        final List<Player> actual = new ArrayList<>();
        changed.forEach(actual::add);
        assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
        Audience.emit(new StubAdapter.Shown(1), changed::forEachPort);
        one.runAll();
        other.runAll();
        assertThat(channels.stream()
                        .map(channel -> {
                            channel.runPendingTasks();
                            return channel.releaseOutbound();
                        })
                        .toList())
                .isEqualTo(all.stream().map(expected::contains).toList());
    }

    /** Changed step by step, or made anew: the same viewers in the same groups, and a broadcast reaches the same clients. */
    @Property(tries = 200)
    void become_shouldGiveTheViewersOfAListMadeAnew_whoeverIsChosen_comesOrLeaves(
            @ForAll @Size(max = 25) List<@Size(max = 30) Set<@IntRange(max = 29) Integer>> choices,
            @ForAll @Size(max = 25) List<@IntRange(max = 29) Integer> between) {
        final Viewers changed = new Viewers();
        final List<Player> all = crowd(30);
        Viewers anew = new Viewers();

        for (int i = 0; i < choices.size(); i++) {
            final List<Player> chosen = choices.get(i).stream().map(all::get).toList();
            changed.become(chosen, numbersOf(chosen));
            anew = Viewers.of(chosen);
            // Somebody who selects it is added at once, whoever leaves the game is taken out.
            if (i < between.size()) {
                final Player player = all.get(between.get(i));
                final Lane lane = player.clientView().lane();
                for (Viewers list : List.of(changed, anew)) {
                    if (list.includes(player)) {
                        list.remove(player, lane);
                    } else {
                        list.add(player, lane);
                    }
                }
            }
            changed.forEachPort(_ -> {});

            assertThat(numbersOf(changed)).isEqualTo(numbersOf(anew));
            assertThat(changed.size()).isEqualTo(anew.size());
            assertThat(all.stream().filter(changed::includes).toList())
                    .isEqualTo(all.stream().filter(anew::includes).toList());
        }

        final Viewers expected = anew;
        Audience.emit(new StubAdapter.Shown(1), changed::forEachPort);
        one.runAll();
        other.runAll();
        assertThat(channels.stream()
                        .map(channel -> {
                            channel.runPendingTasks();
                            return channel.releaseOutbound();
                        })
                        .toList())
                .isEqualTo(all.stream().map(expected::includes).toList());
    }

    /** Few are read one by one, more have a row of bits: both have to say the same, also while a crowd is sent away. */
    @Property(tries = 300)
    void numbers_shouldBeThoseOfTheViewers_whoeverComesOrGoesOrIsSentAway(
            @ForAll @Size(max = 150) List<@IntRange(max = 43) Integer> changes) {
        final Viewers changed = new Viewers();
        final Set<Integer> expected = new TreeSet<>();

        for (int change : changes) {
            if (change >= NUMBERED.size()) {
                final Predicate<Integer> goes = number -> number % 4 == change - NUMBERED.size();
                final Viewers gone = changed.takeOut(partingOf(goes));
                assertThat(gone == null ? 0 : gone.size())
                        .isEqualTo((int) expected.stream().filter(goes).count());
                assertThat(gone == null ? Set.of() : numbersOf(gone))
                        .isEqualTo(expected.stream().filter(goes).collect(Collectors.toSet()));
                expected.removeIf(goes);
            } else if (expected.remove(change)) {
                changed.remove(NUMBERED.get(change), null);
            } else {
                expected.add(change);
                changed.add(NUMBERED.get(change), null);
            }

            assertThat(numbersOf(changed)).isEqualTo(expected);
            assertThat(changed.size()).isEqualTo(expected.size());
            assertThat(NUMBERED.stream()
                            .filter(changed::includes)
                            .map(viewer -> viewer.clientView().number()))
                    .containsExactlyElementsOf(expected);
        }
    }

    @Test
    void rowOfNumbers_shouldBeMadeOnce_whileViewersComeAndGoAtTheLimit() {
        NUMBERED.subList(0, Viewers.FEW).forEach(viewer -> viewers.add(viewer, null));
        assertThat(row()).isNull();

        viewers.add(NUMBERED.get(Viewers.FEW), null);
        final Object made = row();
        assertThat(made).isNotNull();
        for (int i = 0; i < 3; i++) {
            NUMBERED.subList(Viewers.FEW - 1, Viewers.FEW + 1).forEach(viewer -> viewers.remove(viewer, null));
            assertThat(row()).isSameAs(made);
            NUMBERED.subList(Viewers.FEW - 1, Viewers.FEW + 1).forEach(viewer -> viewers.add(viewer, null));
        }

        NUMBERED.subList(Viewers.FEW / 2, Viewers.FEW + 1).forEach(viewer -> viewers.remove(viewer, null));
        assertThat(row()).isNull();
    }

    /** The same for all tries of a property, which are of one instance: to make them costs far more than to play a try. */
    private List<Player> crowd(int size) {
        if (crowd.isEmpty()) {
            for (int i = 0; i < size; i++) {
                crowd.add(viewer(i % 3 == 0 ? other : one, protocol));
            }
        }
        // A try that failed has left its broadcast behind.
        one.runAll();
        other.runAll();
        channels.forEach(channel -> {
            channel.runPendingTasks();
            channel.releaseOutbound();
        });
        return crowd;
    }

    private Object row() {
        return ReflectionTestUtils.getField(viewers, "numbers");
    }

    private static Set<Integer> numbersOf(Viewers viewers) {
        final BitSet numbers = new BitSet();
        viewers.collectNumbers(numbers);
        return numbers.stream().boxed().collect(Collectors.toSet());
    }

    private static Parting partingOf(Predicate<Integer> goes) {
        final BitSet numbers = new BitSet();
        final Parting parting = mock(Parting.class, withSettings().stubOnly());
        when(parting.numbers()).thenReturn(numbers);
        for (Player viewer : NUMBERED) {
            final int number = viewer.clientView().number();
            numbers.set(number, goes.test(number));
            when(parting.includes(viewer)).thenReturn(goes.test(number));
        }
        return parting;
    }

    /** More than twice as many as are read one by one. They live as long as the class: millions of remembered calls would fill the heap. */
    private static List<Player> numbered() {
        final List<Player> viewers = new ArrayList<>();
        for (int number = 0; number < 40; number++) {
            final ClientView view = mock(ClientView.class, withSettings().stubOnly());
            when(view.number()).thenReturn(number);
            final Player viewer = mock(Player.class, withSettings().stubOnly());
            when(viewer.clientView()).thenReturn(view);
            when(viewer.getObjectId()).thenReturn(1_000 + number);
            viewers.add(viewer);
        }
        return viewers;
    }

    private static BitSet numbersOf(List<Player> players) {
        final BitSet numbers = new BitSet();
        players.forEach(player -> numbers.set(player.clientView().number()));
        return numbers;
    }

    private void add(Player viewer) {
        viewers.add(viewer, GameClientGroup.laneOf(viewer.getPort()));
    }

    private void remove(Player viewer) {
        viewers.remove(viewer, GameClientGroup.laneOf(viewer.getPort()));
    }

    private List<ClientPort> ports() {
        final List<ClientPort> ports = new ArrayList<>();
        viewers.forEachPort(ports::add);
        return ports;
    }

    private List<Player> players() {
        final List<Player> players = new ArrayList<>();
        viewers.forEach(players::add);
        return players;
    }

    private Player viewer(RecordingExecutor eventLoop, StubAdapter adapter) {
        final EmbeddedChannel channel = TestChannels.embedded();
        channels.add(channel);
        final NetworkMetrics metrics = Connections.metrics(channel);
        final GameFrameCipher cipher = GameFrameCipher.server();
        final OutboundQueue outbound = new OutboundQueue(cipher, AT_ONCE, metrics);
        channel.pipeline().addLast(eventLoop, outbound);
        final GameConnection connection = new GameConnection(channel, cipher, outbound, metrics, AT_ONCE);
        connection.accept(adapter, 273);
        final Player player = mock(Player.class, withSettings().stubOnly());
        when(player.getObjectId()).thenReturn(channels.size());
        final ClientPort port = new GameClientAdapter(connection);
        when(player.getPort()).thenReturn(port);
        final ClientView view = mock(ClientView.class, withSettings().stubOnly());
        when(view.address()).thenReturn(port);
        when(view.number()).thenReturn(channels.size());
        when(view.lane()).thenReturn(GameClientGroup.laneOf(port));
        when(player.clientView()).thenReturn(view);
        return player;
    }
}
