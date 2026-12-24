/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AmmunitionTest {
    private static final int ARROWS = 20_000_071;

    private final HeldItems items = new HeldItems();

    @AfterEach
    void tearDown() {
        items.close();
    }

    @Test
    void useOne_shouldTakeOneAtATime_andEmptyTheHandAfterTheLast() {
        final Player archer = items.player(80, 20, 1_000);
        final PlayerInventory bag = archer.getInventory();

        WorldLoopExtension.runInPass(() -> {
            final Item arrows = items.hold(bag, items.template(ARROWS, "is_stackable", true), 2);
            bag.setPaperdollItem(Inventory.PAPERDOLL_LHAND, arrows);

            Ammunition.useOne(archer);

            assertThat(arrows.getCount()).isEqualTo(1);
            assertThat(bag.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).isSameAs(arrows);

            Ammunition.useOne(archer);

            assertThat(bag.getInventoryItemCount(ARROWS, -1)).isZero();
            assertThat(bag.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).isNull();
        });
    }

    @ParameterizedTest(name = "a bow {0}, its ammunition pending {1}: {2}")
    @CsvSource({"true, true, false", "true, false, true", "false, true, false", "false, false, true"})
    void takeInHand_shouldAllowTheShotOnlyFromALiveStack(boolean bow, boolean pending, boolean expected) {
        final Player archer = mock(Player.class);
        final PlayerInventory bag = mock(PlayerInventory.class);
        final Item ammunition = mock(Item.class);
        final Weapon weapon = mock(Weapon.class);
        when(archer.getInventory()).thenReturn(bag);
        when(weapon.isBow()).thenReturn(bow);
        when(ammunition.isPending()).thenReturn(pending);
        when(bag.getPaperdollItem(Inventory.PAPERDOLL_LHAND)).thenReturn(ammunition);

        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Ammunition.takeInHand(archer, weapon)))
                .isEqualTo(expected);
    }
}
