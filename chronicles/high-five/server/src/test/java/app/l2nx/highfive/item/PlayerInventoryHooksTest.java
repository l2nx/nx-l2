/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerInventoryHooksTest {
    private final Player player = mock(Player.class);

    @Test
    void settle_shouldFail_whenNothingGivesTheItemSkillGrants() {
        final PlayerInventory inventory = new PlayerInventory(player);

        assertThatThrownBy(() -> WorldLoopExtension.runInPass(inventory::settle))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nobody to give them");
    }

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
        return new PlayerInventoryHooks(List.of(slices), (_, _) -> {});
    }
}
