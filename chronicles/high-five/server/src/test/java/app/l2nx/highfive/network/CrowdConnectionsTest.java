/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.network.protocol.StubAdapter;
import app.l2nx.network.test.TestChannels;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CrowdConnectionsTest {
    @Test
    void connect_shouldSpreadTheConnectionsOverTheEventLoops() {
        try (CrowdConnections crowd = new CrowdConnections(new StubAdapter("stub", 273), 273, 4)) {
            assertThat(Stream.generate(crowd::connect)
                            .limit(10)
                            .map(connection -> GameClientGroup.laneOf(new GameClientAdapter(connection)))
                            .distinct())
                    .hasSize(4);
        }
    }

    @Test
    void drain_shouldCountTheConnectionsThatGotSomething() {
        try (CrowdConnections crowd = new CrowdConnections(new StubAdapter("stub", 273), 273, 2)) {
            final List<GameConnection> connections =
                    Stream.generate(crowd::connect).limit(3).toList();
            connections.getFirst().outbound().send(TestChannels.frame(1));
            connections.getLast().outbound().send(TestChannels.frame(1));

            assertThat(crowd.drain()).isEqualTo(2);
            assertThat(crowd.drain()).isZero();
        }
    }

    @Test
    void drain_shouldReachAConnectionEachTime_whenItIsWrittenToMoreOftenThanAServerWould() {
        try (CrowdConnections crowd = new CrowdConnections(new StubAdapter("stub", 273), 273, 1)) {
            final GameConnection connection = crowd.connect();
            for (int i = 0; i < 20; i++) {
                connection.outbound().send(TestChannels.frame(1));

                assertThat(crowd.drain()).isEqualTo(1);
            }
        }
    }
}
