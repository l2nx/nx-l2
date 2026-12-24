/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TakeOffItemHandlerTest {
    private static final int SWORD_ID = 70;

    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item sword = mock(Item.class);

    @BeforeEach
    void setUp() {
        when(player.getInventory()).thenReturn(inventory);
        when(sword.getId()).thenReturn(SWORD_ID);
        when(sword.isWeapon()).thenReturn(true);
        when(sword.getWeaponItem()).thenReturn(mock(Weapon.class));
        when(inventory.getPaperdollItemByBodyPart(BodyPart.R_HAND)).thenReturn(sword);
        when(inventory.canManipulateWithItemId(SWORD_ID)).thenReturn(true);
    }

    @Test
    void handle_shouldTakeOffWhatIsWornThere() {
        takeOff(BodyPart.R_HAND);

        verify(inventory).takeOff(sword);
        verify(player)
                .tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED)
                        .item(SWORD_ID)
                        .build());
    }

    @Test
    void handle_shouldDoNothing_whenNothingIsWornThere() {
        takeOff(BodyPart.HEAD);
        takeOff(BodyPart.NONE);

        verify(inventory, never()).takeOff(any());
    }

    @Test
    void handle_shouldKeepACursedWeapon() {
        WorldLoopExtension.runInPass(() -> CursedHolders.take(player, 8_190));

        takeOff(BodyPart.R_HAND);

        verify(inventory, never()).takeOff(any());
    }

    @Test
    void handle_shouldKeepTheArrows() {
        final Item arrows = mock(Item.class);
        when(arrows.getTemplate()).thenReturn(mock(EtcItem.class));
        when(inventory.getPaperdollItemByBodyPart(BodyPart.L_HAND)).thenReturn(arrows);

        takeOff(BodyPart.L_HAND);

        verify(inventory, never()).takeOff(any());
    }

    @Test
    void handle_shouldRefuse_duringAnAttack() {
        when(player.isAttackingNow()).thenReturn(true);

        takeOff(BodyPart.R_HAND);

        verify(player).tell(MessageKey.YOU_CANNOT_CHANGE_WEAPONS_DURING_AN_ATTACK);
        verify(inventory, never()).takeOff(any());
    }

    private void takeOff(BodyPart bodyPart) {
        WorldLoopExtension.runInPass(() -> new TakeOffItemHandler().handle(player, new TakeOffItem(bodyPart)));
    }
}
