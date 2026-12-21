/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GameProtocolRegistryTest {
    @Nested
    class Find {
        @Test
        void find_shouldReturnTheAdapterOfTheVersion() {
            final StubAdapter adapter = new StubAdapter("a", 267);
            final GameProtocolRegistry registry = new GameProtocolRegistry(List.of(adapter));

            assertThat(registry.find(267)).containsSame(adapter);
            assertThat(registry.find(140)).isEmpty();
        }
    }

    @Nested
    class Constructor {
        @Test
        void constructor_shouldRefuseNoAdapter() {
            assertThatThrownBy(() -> new GameProtocolRegistry(List.of())).isInstanceOf(IllegalStateException.class);
        }

        @Test
        void constructor_shouldAcceptAdaptersOfDifferentVersions() {
            assertThat(new GameProtocolRegistry(List.of(new StubAdapter("a", 267), new StubAdapter("b", 557)))
                            .adapters())
                    .hasSize(2);
        }

        @Test
        void constructor_shouldRefuseTwoAdaptersOfOneVersion() {
            assertThatThrownBy(() ->
                            new GameProtocolRegistry(List.of(new StubAdapter("a", 267), new StubAdapter("b", 267))))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("267");
        }
    }
}
