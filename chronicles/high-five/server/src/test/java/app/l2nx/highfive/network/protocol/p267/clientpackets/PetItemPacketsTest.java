/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PetInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInventoryUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetItemPacketsTest {
    private final HeldItems items = new HeldItems();
    private final EtcItem potion = items.template(20_000_031, "is_stackable", true, "weight", 5);
    private final EtcItem ring = items.template(20_000_032);
    private final Player player = items.player(2, 2, 100);
    private final PlayerInventory bag = player.getInventory();
    private final Pet pet = mock(Pet.class);
    private final PetInventory carried = new PetInventory(pet);
    private final GameClient client = mock(GameClient.class);

    @BeforeEach
    void petOfThePlayer() {
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        when(player.hasPet()).thenReturn(true);
        when(player.getSummon()).thenReturn(pet);
        when(pet.asPet()).thenReturn(pet);
        when(pet.getOwner()).thenReturn(player);
        when(pet.getInventory()).thenReturn(carried);
        when(pet.getInventoryLimit()).thenReturn(2);
        when(pet.getMaxLoad()).thenReturn(30);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(items::forgetTheItems);
        items.close();
    }

    @Test
    void give_shouldMoveAPartOfTheStack() {
        WorldLoopExtension.runInPass(() -> {
            final Item stack = items.hold(bag, potion, 9);

            give(stack, 6);

            assertThat(stack.getCount()).isEqualTo(3);
            assertThat(carried.getInventoryItemCount(potion.getId(), -1)).isEqualTo(6);
        });
        verify(player).sendPacket(any(PetInventoryUpdate.class));
    }

    @Test
    void give_shouldMoveNothing_whenThePetCannotCarryIt() {
        WorldLoopExtension.runInPass(() -> {
            final Item stack = items.hold(bag, potion, 9);

            give(stack, 7);

            assertThat(stack.getCount()).isEqualTo(9);
            assertThat(carried.getItems()).isEmpty();
        });
        verify(player).sendPacket(SystemMessageId.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS);
        verify(player, never()).sendPacket(any(PetInventoryUpdate.class));
    }

    @Test
    void takeBack_shouldMoveTheItem() {
        WorldLoopExtension.runInPass(() -> {
            final Item item = items.hold(carried, ring, 1);

            takeBack(item);

            assertThat(bag.getItems()).containsExactly(item);
            assertThat(carried.getItems()).isEmpty();
        });
        verify(player).sendPacket(any(PetInventoryUpdate.class));
    }

    @Test
    void takeBack_shouldMoveNothing_whenTheBagIsFull() {
        WorldLoopExtension.runInPass(() -> {
            final Item item = items.hold(carried, ring, 1);
            items.hold(bag, ring, 1);
            items.hold(bag, ring, 1);

            takeBack(item);

            assertThat(carried.getItems()).containsExactly(item);
        });
        verify(player.getPort()).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
    }

    private void give(Item item, long count) {
        run(
                new RequestGiveItemToPet(),
                Unpooled.buffer().writeIntLE(item.getObjectId()).writeLongLE(count));
    }

    private void takeBack(Item item) {
        run(
                new RequestGetItemFromPet(),
                Unpooled.buffer().writeIntLE(item.getObjectId()).writeLongLE(1).writeIntLE(0));
    }

    private void run(ClientPacket packet, ByteBuf frame) {
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
