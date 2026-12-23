/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlayerInventoryHooksTest {
    private final Player player = mock(Player.class);

    @Test
    void allowsToPutOn_shouldRefuse_whenOneSliceDoes() {
        final PlayerInventoryHook refusing = new PlayerInventoryHook() {
            @Override
            public boolean allowsToPutOn(Player asked) {
                return false;
            }
        };
        final PlayerInventoryHook silent = new PlayerInventoryHook() {};

        assertThat(hooks(silent, refusing).allowsToPutOn(player)).isFalse();
        assertThat(hooks(silent).allowsToPutOn(player)).isTrue();
    }

    private static PlayerInventoryHooks hooks(PlayerInventoryHook... slices) {
        return new PlayerInventoryHooks(List.of(slices));
    }
}
