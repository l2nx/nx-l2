/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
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
class DisarmTest {
    private final HeldItems held = new HeldItems();
    private final Weapon sword = held.weapon(20_000_211, "bodypart", "rhand");
    private final Weapon flag = held.weapon(20_000_212, "bodypart", "rhand", "isForceEquip", true);
    private final Player player = held.player(10, 10, 1000);
    private final Disarm disarm = new Disarm(null, null, new StatSet(Map.of("name", "Disarm")), null);

    @BeforeEach
    void setUp() {
        when(player.asPlayer()).thenReturn(player);
    }

    @AfterEach
    void tearDown() {
        held.close();
    }

    @Test
    void onStart_shouldTakeTheWeapon_andOnExitShouldGiveItBack() {
        WorldLoopExtension.runInPass(() -> {
            final Item own = equip(sword);

            disarm.onStart(null, player, null);
            assertThat(inHand()).isNull();
            disarm.onExit(null, player, null);

            assertThat(inHand()).isSameAs(own);
        });
    }

    @Test
    void onStart_shouldLeaveAFlagInTheHand() {
        WorldLoopExtension.runInPass(() -> {
            final Item carried = equip(flag);

            disarm.onStart(null, player, null);

            assertThat(inHand()).isSameAs(carried);
            disarm.onExit(null, player, null);
        });
    }

    @Test
    void onExit_shouldLeaveAFlagInTheHand_thatWasTakenUpMeanwhile() {
        WorldLoopExtension.runInPass(() -> {
            equip(sword);
            disarm.onStart(null, player, null);
            final Item carried = equip(flag);

            disarm.onExit(null, player, null);

            assertThat(inHand()).isSameAs(carried);
        });
    }

    private Item equip(Weapon weapon) {
        final Item item = held.hold(player.getInventory(), weapon, 1);
        player.getInventory().equipItem(item);
        return item;
    }

    private Item inHand() {
        return player.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
    }
}
