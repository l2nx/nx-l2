/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.itemcontainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetInventoryTest {
    private static final int FOOD_ID = 20_000_030;
    private static final int MASTER_ID = 268_480_010;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ItemRepository items = mock(ItemRepository.class);
    private final EtcItem template = new EtcItem(new StatSet(Map.of("item_id", FOOD_ID, "name", "Food")));
    private final Player master = mock(Player.class);
    private final Pet pet = mock(Pet.class);
    private final ItemHolding holding = new ItemHolding(() -> null, _ -> {});

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(items, registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        when(pet.getOwner()).thenReturn(master);
        when(master.getObjectId()).thenReturn(MASTER_ID);
        when(master.getItemHolding()).thenReturn(holding);
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldTakeThePetItemsTheMasterKeeps_asItemsItHolds() {
            final Item food = food();
            when(master.takePetItems()).thenReturn(List.of(food));

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final PetInventory inventory = new PetInventory(pet);
                inventory.restore();
                return List.of(inventory.getItemByObjectId(food.getObjectId()) == food, food.getHolder() == holding);
            });

            assertThat(actual).containsExactly(true, true);
            verifyNoInteractions(items);
        }
    }

    @Nested
    class DeleteMe {
        @Test
        void deleteMe_shouldGiveThePetItemsBackToTheMaster_withoutAWrite() {
            final Item food = food();
            when(master.takePetItems()).thenReturn(List.of(food));

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final PetInventory inventory = new PetInventory(pet);
                inventory.restore();
                inventory.deleteMe();
                return inventory.getItemByObjectId(food.getObjectId()) == null;
            });

            assertThat(actual).isTrue();
            verify(master).keepPetItems(List.of(food));
            verifyNoInteractions(items);
        }
    }

    @Nested
    class TransferItemsToOwner {
        /** The pet is deleted after this with all it still holds. */
        @ParameterizedTest(name = "the master has room for {0} of 500: gets {1}")
        @CsvSource({"1000, 500", "100, 100", "0, 0"})
        void transferItemsToOwner_shouldGiveTheMasterAllTheAdenaThatFits(long room, long given) {
            final PlayerInventory purse = mock(PlayerInventory.class);
            when(master.getInventory()).thenReturn(purse);
            when(purse.adenaRoom()).thenReturn(room);
            when(purse.hasRoomForAdena(500)).thenReturn(room >= 500);
            final Item adena = WorldLoopExtension.callInPass(() -> {
                final Item stack = new Item(
                        registry.handleOf(EntityIds.next()),
                        new EtcItem(new StatSet(
                                Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true))));
                stack.setOwnerId(MASTER_ID);
                stack.setItemLocation(ItemLocation.PET);
                stack.setVersion(1);
                stack.setCount(500);
                return stack;
            });
            when(master.takePetItems()).thenReturn(List.of(adena));

            WorldLoopExtension.runInPass(() -> {
                final PetInventory inventory = new PetInventory(pet);
                inventory.restore();
                inventory.transferItemsToOwner();
            });

            final int adenaId = WorldLoopExtension.callInPass(adena::getObjectId);
            verify(pet).transferItem(ItemProcessType.TRANSFER, adenaId, given, purse, master, pet);
        }
    }

    private Item food() {
        return WorldLoopExtension.callInPass(() -> {
            final Item item = new Item(registry.handleOf(EntityIds.next()), template);
            item.setOwnerId(MASTER_ID);
            item.setItemLocation(ItemLocation.PET);
            item.setVersion(1);
            return item;
        });
    }
}
