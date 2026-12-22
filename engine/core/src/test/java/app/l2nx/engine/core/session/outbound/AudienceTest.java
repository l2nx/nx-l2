/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class AudienceTest {
    record Said(String text) implements ViewEvent {}

    @Test
    void emit_shouldDeliverTheEventToEveryPort() {
        final Said said = new Said("hi");
        final List<RecordingPort> ports = List.of(new RecordingPort(), new RecordingPort(), new RecordingPort());

        Audience.emit(said, ports::forEach);

        assertThat(ports).allSatisfy(port -> assertThat(port.events()).containsExactly(said));
    }
}
