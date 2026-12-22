/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ViewersTest {
    private final Viewers viewers = new Viewers();
    private final RecordingExecutor one = new RecordingExecutor();
    private final RecordingExecutor other = new RecordingExecutor();
    private final StubAdapter protocol = new StubAdapter("stub", 273);
    private final List<EmbeddedChannel> channels = new ArrayList<>();

    @AfterEach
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
        void forEachPort_shouldLeaveOutAClientThatHasLeftItsPlayer() {
            final Player stays = viewer(one, protocol);
            final Player left = viewer(one, protocol);
            final ClientPort expected = stays.getPort();
            add(stays);
            add(left);
            when(left.getPort()).thenReturn(ClientPort.DETACHED);

            assertThat(ports()).containsExactly(expected);
        }

        @Test
        void remove_shouldKeepTheOthersInOrder_whenAWalkIsOver() {
            final Player first = viewer(one, protocol);
            final Player second = viewer(one, protocol);
            final Player third = viewer(one, protocol);
            add(first);
            add(second);
            add(third);

            remove(second);
            add(second);

            assertThat(players()).containsExactly(first, third, second);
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

        @Test
        void remove_shouldFindEveryGroup_whenOneBeforeItIsGone() {
            final List<Player> all = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                all.add(viewer(new RecordingExecutor(), protocol));
            }
            all.forEach(ViewersTest.this::add);
            remove(all.get(1));
            final Player late = viewer(one, protocol);
            add(late);
            final Player beside = viewer(one, protocol);
            add(beside);

            assertThat(ports()).hasSize(5);
            assertThat(players()).containsExactly(all.get(0), all.get(2), all.get(3), all.get(4), late, beside);

            players().forEach(ViewersTest.this::remove);
            assertThat(viewers.isEmpty()).isTrue();
        }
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
        final OutboundQueue outbound = new OutboundQueue(cipher, NetworkProperties.defaults(), metrics);
        channel.pipeline().addLast(eventLoop, outbound);
        final GameConnection connection =
                new GameConnection(channel, cipher, outbound, metrics, NetworkProperties.defaults());
        connection.accept(adapter, 273);
        final Player player = mock(Player.class);
        final ClientPort port = new GameClientAdapter(connection);
        when(player.getPort()).thenReturn(port);
        return player;
    }
}
