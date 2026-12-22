/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestUnEquipItemTest {
    private static final int RIGHT_HAND = 0x80;

    @ParameterizedTest(name = "holds a cursed weapon: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldTakeOffTheWeapon_unlessItIsCursed(boolean cursed) {
        final Item weapon = mock(Item.class);
        when(weapon.isWeapon()).thenReturn(true);
        when(weapon.getWeaponItem()).thenReturn(mock(Weapon.class));
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getPaperdollItemByBodyPart(any())).thenReturn(weapon);
        when(inventory.canManipulateWithItemId(weapon.getId())).thenReturn(true);
        when(inventory.unEquipItemInBodySlotAndRecord(any())).thenReturn(List.of());
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        when(player.isCursedWeaponEquipped()).thenReturn(cursed);
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final ByteBuf frame = Unpooled.buffer().writeIntLE(RIGHT_HAND);
        final RequestUnEquipItem packet = new RequestUnEquipItem();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        WorldLoopExtension.runInPass(packet::run);

        verify(inventory, times(cursed ? 0 : 1)).unEquipItemInBodySlotAndRecord(any(BodyPart.class));
    }
}
