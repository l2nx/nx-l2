/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.pet.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.config.FloodProtectorConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.PetInventory;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetBagHandlersTest {
    private static final int GONE = 77;

    private final HeldItems items = new HeldItems();
    private final EtcItem potion = items.template(20_000_031, "is_stackable", true, "weight", 5);
    private final EtcItem ring = items.template(20_000_032);
    private final EtcItem bound = items.template(20_000_033, "is_tradable", false);
    private final Player player = items.player(2, 2, 100);
    private final PlayerInventory bag = player.getInventory();
    private final Pet pet = mock(Pet.class);
    private final PetInventory carried = new PetInventory(pet);
    private final FloodProtectors limits = mock(FloodProtectors.class);

    @BeforeEach
    void petOfThePlayer() {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(limits.admits(PacketLimit.USE_ITEM)).thenReturn(true);
        when(player.getClient()).thenReturn(client);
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
        items.close();
    }

    private void give(int handle, long count) {
        new GiveToPetHandler().handle(player, new GiveToPet(handle, count));
    }

    private void take(int handle, long count) {
        new TakeFromPetHandler().handle(player, new TakeFromPet(handle, count));
    }

    private void verifyRefused(MessageKey reason) {
        final InOrder order = inOrder(player);
        order.verify(player).tell(reason);
        order.verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void every_shouldSayThatThereIsNoPet() {
        when(player.hasPet()).thenReturn(false);
        final Runnable[] orders = {
            () -> give(GONE, 1),
            () -> take(GONE, 1),
            () -> new UsePetItemHandler().handle(player, new UsePetItem(GONE)),
            () -> new SendPetToPickUpHandler().handle(player, new SendPetToPickUp(GONE))
        };

        for (Runnable order : orders) {
            WorldLoopExtension.runInPass(order);
        }

        verify(player, times(orders.length)).tell(MessageKey.YOU_DO_NOT_HAVE_A_PET);
    }

    @Nested
    class Give {
        private void refuses(EtcItem template, long held, long count) {
            WorldLoopExtension.runInPass(() -> {
                final Item item = items.hold(bag, template, held);

                give(item.getObjectId(), count);

                assertThat(item.getCount()).isEqualTo(held);
                assertThat(bag.getItems()).containsExactly(item);
                assertThat(carried.getItems()).isEmpty();
            });
        }

        @Test
        void handle_shouldMoveAPartOfTheStack() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(bag, potion, 9);

                give(stack.getObjectId(), 6);

                assertThat(stack.getCount()).isEqualTo(3);
                assertThat(carried.getInventoryItemCount(potion.getId(), -1)).isEqualTo(6);
            });
            verify(player, never()).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldRefuse_whenThePetCannotCarryIt() {
            refuses(potion, 9, 7);

            verifyRefused(MessageKey.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS);
        }

        @ParameterizedTest(name = "{0} of 9")
        @ValueSource(longs = {-1, 0, 10})
        void handle_shouldRefuseACountThePlayerDoesNotHave(long count) {
            refuses(potion, 9, count);

            verifyRefused(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void handle_shouldRefuseWhatNobodyElseMayHave() {
            refuses(bound, 1, 1);

            verifyRefused(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
        }

        @Test
        void handle_shouldRefuse_whenThePetIsDead() {
            when(pet.isDead()).thenReturn(true);

            refuses(ring, 1, 1);

            verifyRefused(MessageKey.YOUR_PET_IS_DEAD_AND_ANY_ATTEMPT_YOU_MAKE_TO_GIVE_IT_SOMETHING_GOES_UNRECOGNIZED);
        }

        @Test
        void handle_shouldRefuse_whenTheStoreOfThePlayerIsOpen() {
            try (MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class)) {
                stores.when(() -> PrivateStores.isOpen(player)).thenReturn(true);

                refuses(ring, 1, 1);
            }

            verify(player).tell(ServerText.CANNOT_GIVE_WHILE_TRADING);
        }

        @Test
        void handle_shouldRefuse_whenTheKarmaForbidsIt() {
            final boolean mayTrade = PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE;
            PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE = false;
            WorldLoopExtension.runInPass(() -> Karma.set(player, 1));
            try {
                refuses(ring, 1, 1);
            } finally {
                PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE = mayTrade;
            }

            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldRefuse_whenTheItemIsBusyOrGone() {
            doReturn(null).when(player).checkItemManipulation(anyInt(), anyLong(), anyString());
            refuses(ring, 1, 1);
            WorldLoopExtension.runInPass(() -> give(GONE, 1));

            verify(player, times(2)).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldRefuse_whenThePlayerIsTooFast() {
            when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(false);

            refuses(ring, 1, 1);

            verify(player).tell(ServerText.GIVING_TO_PET_TOO_FAST);
        }

        @Test
        void handle_shouldCloseAnOpenScrollInstead() {
            try (MockedStatic<EnchantWindows> windows = mockStatic(EnchantWindows.class)) {
                windows.when(() -> EnchantWindows.isScrollOpen(player)).thenReturn(true);

                refuses(ring, 1, 1);

                windows.verify(() -> EnchantWindows.cancelScroll(player));
            }
        }
    }

    @Nested
    class Take {
        @Test
        void handle_shouldMoveTheItem_alsoFromADeadPet() {
            when(pet.isDead()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                final Item item = items.hold(carried, ring, 1);

                take(item.getObjectId(), 1);

                assertThat(bag.getItems()).containsExactly(item);
                assertThat(carried.getItems()).isEmpty();
            });
        }

        @Test
        void handle_shouldRefuse_whenTheBagIsFull() {
            WorldLoopExtension.runInPass(() -> {
                final Item item = items.hold(carried, ring, 1);
                items.hold(bag, ring, 1);
                items.hold(bag, ring, 1);

                take(item.getObjectId(), 1);

                assertThat(carried.getItems()).containsExactly(item);
            });
            verifyRefused(MessageKey.YOUR_INVENTORY_IS_FULL);
        }

        @Test
        void handle_shouldRefuseWithoutPunishing_whenThePetHasEatenMeanwhile() {
            WorldLoopExtension.runInPass(() -> {
                final Item meals = items.hold(carried, potion, 4);

                take(meals.getObjectId(), 5);

                assertThat(meals.getCount()).isEqualTo(4);
            });
            verifyRefused(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void handle_shouldRefuse_whenTheItemIsGoneOrThePlayerTooFast() {
            WorldLoopExtension.runInPass(() -> take(GONE, 1));
            when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(false);
            WorldLoopExtension.runInPass(() -> take(GONE, 1));

            verify(player, times(2)).tell(ActionCancelled.INSTANCE);
            verify(player).tell(ServerText.TAKING_FROM_PET_TOO_FAST);
        }
    }

    @Nested
    class Use {
        private final PetInventory held = mock(PetInventory.class);
        private final Item item = mock(Item.class);
        private final EtcItem template = mock(EtcItem.class);

        @BeforeEach
        void food() {
            when(pet.getInventory()).thenReturn(held);
            when(held.getItemByObjectId(1)).thenReturn(item);
            when(item.getTemplate()).thenReturn(template);
            when(item.getEtcItem()).thenReturn(template);
            when(template.isForNpc()).thenReturn(true);
            when(template.checkCondition(pet, pet, true)).thenReturn(true);
        }

        private void use() {
            WorldLoopExtension.runInPass(() -> new UsePetItemHandler().handle(player, new UsePetItem(1)));
        }

        private void useWith(IItemHandler handler) {
            final ItemHandler handlers = mock(ItemHandler.class);
            when(handlers.getHandler(template)).thenReturn(handler);
            try (MockedStatic<ItemHandler> bound = mockStatic(ItemHandler.class)) {
                bound.when(ItemHandler::getInstance).thenReturn(handlers);
                use();
            }
        }

        @Test
        void handle_shouldFeedThePet() {
            final IItemHandler food = mock(IItemHandler.class);
            when(food.onItemUse(pet, item, false)).thenReturn(true);

            useWith(food);

            verify(pet).updateAndBroadcastStatus();
            verify(player, never()).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldAnswer_whenTheHandlerRefusesOrThereIsNone() {
            useWith(mock(IItemHandler.class));
            useWith(null);

            verify(player, times(2)).tell(ActionCancelled.INSTANCE);
            verify(player).tell(MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
        }

        @Test
        void handle_shouldPutOnAndTakeOff() {
            when(item.isEquipable()).thenReturn(true);
            when(template.isConditionAttached()).thenReturn(true);
            when(item.getLocationSlot()).thenReturn(5);

            use();
            when(item.isEquipped()).thenReturn(true);
            use();

            final InOrder order = inOrder(held);
            order.verify(held).equipItem(item);
            order.verify(held).unEquipItemInSlot(5);
        }

        @Test
        void handle_shouldRefuseWhatIsNotForPets() {
            when(template.isForNpc()).thenReturn(false);

            use();

            verifyRefused(MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
        }

        @Test
        void handle_shouldRefuse_whenThePetIsDead() {
            when(pet.isDead()).thenReturn(true);

            use();

            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldFeedNoMoreThanTheLimitOfItems() {
            FloodProtectorConfig.load();
            final FloodProtectors own = new FloodProtectors(player.getClient());
            when(player.getClient().getFloodProtectors()).thenReturn(own);
            final IItemHandler food = mock(IItemHandler.class);
            when(food.onItemUse(pet, item, false)).thenReturn(true);

            for (int packet = 0; packet < 50; packet++) {
                useWith(food);
            }

            verify(food, times(20)).onItemUse(pet, item, false);
            verify(player, times(30)).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void handle_shouldAnswer_whenTheConditionFailsOrThePlayerIsTooFast() {
            when(template.checkCondition(pet, pet, true)).thenReturn(false);
            use();
            when(limits.admits(PacketLimit.USE_ITEM)).thenReturn(false);
            use();

            verify(player, times(2)).tell(ActionCancelled.INSTANCE);
        }
    }

    @Nested
    class PickUp {
        private final SummonAI mind = mock(SummonAI.class);
        private final GroundItem ground = mock(GroundItem.class);
        private final MercTicketManager tickets = mock(MercTicketManager.class);
        private final FortSiegeManager sieges = mock(FortSiegeManager.class);

        @BeforeEach
        void item() {
            when(pet.getAI()).thenReturn(mind);
            when(ground.getId()).thenReturn(ring.getId());
        }

        private void pickUp() {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<World> world = mockStatic(World.class);
                        MockedStatic<MercTicketManager> merc = mockStatic(MercTicketManager.class);
                        MockedStatic<FortSiegeManager> fort = mockStatic(FortSiegeManager.class)) {
                    world.when(() -> World.findObject(1)).thenReturn(ground);
                    merc.when(MercTicketManager::getInstance).thenReturn(tickets);
                    fort.when(FortSiegeManager::getInstance).thenReturn(sieges);
                    new SendPetToPickUpHandler().handle(player, new SendPetToPickUp(1));
                }
            });
        }

        @Test
        void handle_shouldSendThePet() {
            pickUp();

            verify(mind).setIntentionPickUp(ground);
        }

        @Test
        void handle_shouldRefuse_whenThePetStarves() {
            when(pet.isUncontrollable()).thenReturn(true);

            pickUp();

            verifyRefused(MessageKey.YOUR_PET_IS_STARVING_AND_WILL_NOT_OBEY_UNTIL_IT_GETS_IT_S_FOOD_FEED_YOUR_PET);
        }

        @Test
        void handle_shouldAnswer_whenItIsNothingForAPet() {
            refuses(() -> when(tickets.getTicketCastleId(ring.getId())).thenReturn(1));
            refuses(() -> when(sieges.isCombat(ring.getId())).thenReturn(true));
            refuses(() -> when(pet.isDead()).thenReturn(true));

            verify(mind, never()).setIntentionPickUp(any());
            verify(player, times(3)).tell(ActionCancelled.INSTANCE);
        }

        private void refuses(Runnable because) {
            reset(tickets, sieges);
            because.run();
            pickUp();
        }
    }
}
