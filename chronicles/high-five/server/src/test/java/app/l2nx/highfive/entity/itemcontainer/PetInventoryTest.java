/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.itemcontainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInventoryUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
@ResourceLock("PlayerConfig")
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
    class Carrying {
        private final HeldItems held = new HeldItems();
        private final long maxAdena = PlayerConfig.MAX_ADENA;
        private final EtcItem adena = held.template(Inventory.ADENA_ID, "is_stackable", true);
        private final EtcItem potion = held.template(20_000_031, "is_stackable", true, "weight", 5);
        private final EtcItem ring = held.template(20_000_032);
        private final Player holder = held.player(2, 2, 100);
        private final PlayerInventory bag = holder.getInventory();
        private final PetInventory inventory = new PetInventory(pet);

        @BeforeEach
        void petOfTheHolder() {
            PlayerConfig.MAX_ADENA = 1000;
            when(pet.getOwner()).thenReturn(holder);
            when(pet.getInventoryLimit()).thenReturn(2);
            when(pet.getMaxLoad()).thenReturn(30);
        }

        @AfterEach
        void tearDown() {
            held.close();
            PlayerConfig.MAX_ADENA = maxAdena;
        }

        @Test
        void takeFromMaster_shouldMoveAPartOfTheStack() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held.hold(bag, potion, 9);

                assertThat(inventory.takeFromMaster(stack, 6)).isNull();

                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(3);
                assertThat(inventory.getInventoryItemCount(potion.getId(), -1)).isEqualTo(6);
            });
            verify(holder).sendPacket(any(PetInventoryUpdate.class));
        }

        @Test
        void takeFromMaster_shouldMoveNothing_whenThePetCannotCarryIt() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held.hold(bag, potion, 9);

                assertThat(inventory.takeFromMaster(stack, 7)).isEqualTo(Refusal.TOO_HEAVY);

                assertThat(stack.getCount()).isEqualTo(9);
                assertThat(inventory.getItems()).isEmpty();
            });
        }

        @Test
        void giveToMaster_shouldMoveNothing_whenTheBagIsFull() {
            WorldLoopExtension.runInPass(() -> {
                final Item carried = held.hold(inventory, ring, 1);
                held.hold(bag, ring, 1);
                held.hold(bag, ring, 1);

                assertThat(inventory.giveToMaster(carried, 1)).isEqualTo(Refusal.NO_SLOTS);

                assertThat(inventory.getItems()).containsExactly(carried);
            });
        }

        @Test
        void transferItemsToOwner_shouldGiveEverything_alsoAboveTheSlots() {
            WorldLoopExtension.runInPass(() -> {
                held.hold(bag, ring, 1);
                held.hold(bag, ring, 1);
                final Item last = held.hold(inventory, ring, 1);

                inventory.transferItemsToOwner();

                assertThat(bag.getItems()).hasSize(3).contains(last);
                assertThat(inventory.getItems()).isEmpty();
            });
        }

        /** With its row it would lie next to the stack of a delivery that is still being written. */
        @Test
        void transferItemsToOwner_shouldGiveASavedStackAsANewOne() {
            WorldLoopExtension.runInPass(() -> {
                held.hold(inventory, potion, 4).setVersion(1);

                inventory.transferItemsToOwner();

                final Item given = bag.getItemByItemId(potion.getId());
                assertThat(given.getCount()).isEqualTo(4);
                assertThat(given.hasRow()).isFalse();
            });
        }

        @Test
        void transferItemsToOwner_shouldGiveAStackThatWaitsForADelivery() {
            WorldLoopExtension.runInPass(() -> {
                held.hold(inventory, potion, 4);
                final IntList awaited = IntList.of(potion.getId());
                WorldPartition.awaitedStacks().await(holder.getObjectId(), awaited);
                try {
                    inventory.transferItemsToOwner();
                } finally {
                    WorldPartition.awaitedStacks().release(holder.getObjectId(), awaited);
                }

                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(4);
                assertThat(inventory.getItems()).isEmpty();
            });
        }

        /** What the pet still holds is deleted with it. */
        @ParameterizedTest(name = "the master holds {0} of 1000: gets {1} of 500")
        @CsvSource({"1, 500", "900, 100", "1000, 0"})
        void transferItemsToOwner_shouldGiveAllTheAdenaThatFits(long before, long given) {
            WorldLoopExtension.runInPass(() -> {
                held.hold(bag, adena, before);
                held.hold(inventory, adena, 500);

                inventory.transferItemsToOwner();

                assertThat(bag.getAdena()).isEqualTo(before + given);
                assertThat(inventory.getInventoryItemCount(Inventory.ADENA_ID, -1))
                        .isEqualTo(500 - given);
            });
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
