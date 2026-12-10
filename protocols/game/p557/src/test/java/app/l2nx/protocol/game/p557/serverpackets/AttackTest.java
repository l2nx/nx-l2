/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class AttackTest {
    @Test
    void constructor_shouldRefuse_whenThereIsNoHit() {
        assertThatThrownBy(() -> Attack.builder().hits(List.of()).build()).isInstanceOf(IllegalArgumentException.class);
    }
}
