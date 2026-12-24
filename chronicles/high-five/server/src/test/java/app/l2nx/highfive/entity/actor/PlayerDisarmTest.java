/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doCallRealMethod;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerDisarmTest {
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(10, 10, 1_000);

    @BeforeEach
    void setUp() {
        doCallRealMethod().when(player).disarmWeapons();
    }

    @AfterEach
    void tearDown() {
        items.close();
    }

    @Test
    void disarmWeapons_shouldEmptyTheHand() {
        assertThat(disarm(items.weapon(20_000_221, "bodypart", "rhand"))).isTrue();
        assertThat(inHand()).isFalse();
    }

    /** The datapack has 50 of them, each looks like a weapon. */
    @Test
    void disarmWeapons_shouldEmptyTheHand_whenTheItemIsNoWeapon() {
        assertThat(disarm(items.template(20_000_222, "bodypart", "rhand"))).isTrue();
        assertThat(inHand()).isFalse();
    }

    @Test
    void disarmWeapons_shouldLeaveAFlagInTheHand() {
        assertThat(disarm(items.weapon(20_000_223, "bodypart", "rhand", "isForceEquip", true)))
                .isFalse();
        assertThat(inHand()).isTrue();
    }

    private boolean disarm(ItemTemplate held) {
        return WorldLoopExtension.callInPass(() -> {
            player.getInventory().equipItem(items.hold(player.getInventory(), held, 1));
            return player.disarmWeapons();
        });
    }

    private boolean inHand() {
        return WorldLoopExtension.callInPass(
                () -> player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND) != null);
    }
}
