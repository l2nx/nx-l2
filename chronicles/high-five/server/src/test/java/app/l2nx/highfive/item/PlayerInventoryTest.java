/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class, EmptyDatapackExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerInventoryTest {
    private static final int QUEST_ITEM_ID = 20_000_040;
    private static final int RING_ID = 20_000_041;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem questItem =
            new EtcItem(new StatSet(Map.of("item_id", QUEST_ITEM_ID, "name", "Quest", "is_questitem", true)));
    private final EtcItem adena = new EtcItem(
            new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true, "weight", 1)));
    private final EtcItem ring = new EtcItem(new StatSet(Map.of("item_id", RING_ID, "name", "Ring")));

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
    }

    @Nested
    class AddItem {
        @Test
        void addItem_shouldCountAQuestItemOnce_whenTheSameItemIsAddedAgain() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Item item = item(questItem);
                inventory.addItem(item);
                inventory.addItem(item);
                return inventory.getQuestSize();
            });

            assertThat(actual).isOne();
        }
    }

    @Nested
    class RemoveItem {
        @Test
        void removeItem_shouldLowerTheQuestSize_whenTheQuestItemIsHeld() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Item item = item(questItem);
                inventory.addItem(item);
                inventory.removeItem(item);
                return inventory.getQuestSize();
            });

            assertThat(actual).isZero();
        }

        @Test
        void removeItem_shouldKeepTheQuestSize_whenTheItemIsNotHeld() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final int actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(item(questItem));
                inventory.removeItem(item(questItem));
                return inventory.getQuestSize();
            });

            assertThat(actual).isOne();
        }

        @Test
        void removeItem_shouldKeepTheAdena_whenTheAdenaItemIsNotHeld() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final long actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(ItemProcessType.NONE, stack(adena, 100), null, null);
                inventory.removeItem(stack(adena, 5));
                return inventory.getAdena();
            });

            assertThat(actual).isEqualTo(100);
        }
    }

    @Nested
    class CheckInventorySlotsAndWeight {
        /** A reward may have filled the bag above its limit: what is swept then joins the stacks. */
        @ParameterizedTest
        @CsvSource({"true, true", "false, false"})
        void checkInventorySlotsAndWeight_shouldAllowOnlyWhatJoinsAStack_whenTheBagIsAboveItsLimit(
                boolean held, boolean expected) {
            final Player owner = mock(Player.class);
            when(owner.getInventoryLimit()).thenReturn(1);
            when(owner.getMaxLoad()).thenReturn(1_000);
            final PlayerInventory inventory = new PlayerInventory(owner);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(item(ring));
                inventory.addItem(item(held ? adena : ring));
                return inventory.checkInventorySlotsAndWeight(List.of(adena), false, false);
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class PlanTake {
        @Test
        void planTake_shouldPlanTheUnequippedItemsFirst_whenWornOnesMayBeTaken() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Item[] unequipped = new Item[1];
            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            final long actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(worn(item(ring)));
                unequipped[0] = item(ring);
                inventory.addItem(unequipped[0]);
                return inventory.planTake(RING_ID, 1, true, plan);
            });

            assertThat(actual).isZero();
            assertThat(plan).containsExactly(Map.entry(unequipped[0], 1L));
        }

        @Test
        void planTake_shouldReturnTheShortfallAndLeaveThePlan_whenOnlyWornOrPendingItemsCouldCoverIt() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            final long actual = WorldLoopExtension.callInPass(() -> {
                final Item pending = item(ring);
                inventory.addItem(pending);
                inventory.addItem(worn(item(ring)));
                inventory.addItem(item(ring));
                return ItemContainerTest.whilePending(pending, () -> inventory.planTake(RING_ID, 3, false, plan));
            });

            assertThat(actual).isEqualTo(2);
            assertThat(plan).isEmpty();
        }

        @Test
        void planTake_shouldPlanOnTopOfThePlan_whenATemplateIsPlannedTwice() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Item[] stack = new Item[1];
            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                stack[0] = stack(adena, 10);
                inventory.addItem(stack[0]);
                return new long[] {
                    inventory.planTake(Inventory.ADENA_ID, 6, false, plan),
                    inventory.planTake(Inventory.ADENA_ID, 6, false, plan),
                    inventory.planTake(Inventory.ADENA_ID, 4, false, plan)
                };
            });

            assertThat(actual).containsExactly(0, 2, 0);
            assertThat(plan).containsExactly(Map.entry(stack[0], 10L));
        }

        @Test
        void planTake_shouldPlanEveryFreeItem_whenTheCountIsNegative() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Item[] held = new Item[2];
            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            final long actual = WorldLoopExtension.callInPass(() -> {
                held[0] = worn(item(ring));
                held[1] = item(ring);
                inventory.addItem(held[0]);
                inventory.addItem(held[1]);
                return inventory.planTake(RING_ID, -1, true, plan);
            });

            assertThat(actual).isZero();
            assertThat(plan).containsExactly(Map.entry(held[1], 1L), Map.entry(held[0], 1L));
        }
    }

    @Nested
    class Pending {
        @Test
        void adenaQueries_shouldLeaveOutThePendingStack_whileTheIncludingOnesSeeIt() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Item[] stack = new Item[1];
            final Object[] actual = WorldLoopExtension.callInPass(() -> {
                stack[0] = stack(adena, 100);
                inventory.addItem(ItemProcessType.NONE, stack[0], null, null);
                return ItemContainerTest.whilePending(stack[0], () -> new Object[] {
                    inventory.getAdena(),
                    inventory.getAdenaInstance(),
                    inventory.getAdenaIncludingPending(),
                    inventory.getAdenaInstanceIncludingPending()
                });
            });

            assertThat(actual).containsExactly(0L, null, 100L, stack[0]);
        }

        @Test
        void getTotalWeight_shouldCountThePendingStack() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final int actual = WorldLoopExtension.callInPass(() -> {
                final Item stack = stack(adena, 100);
                inventory.addItem(ItemProcessType.NONE, stack, null, null);
                return ItemContainerTest.whilePending(stack, () -> {
                    inventory.refreshWeight();
                    return inventory.getTotalWeight();
                });
            });

            assertThat(actual).isEqualTo(100);
        }

        @Test
        void getUniqueItems_shouldLeaveOutThePendingItem() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final Item[] free = new Item[1];
            final List<Item> actual = WorldLoopExtension.callInPass(() -> {
                final Item pending = item(ring);
                free[0] = stack(adena, 100);
                inventory.addItem(pending);
                inventory.addItem(free[0]);
                return ItemContainerTest.whilePending(pending, () -> inventory.getUniqueItems(true, true, false));
            });

            assertThat(actual).containsExactly(free[0]);
        }
    }

    @Nested
    class AddCommitted {
        @Test
        void addCommitted_shouldTrackTheAdena() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final long actual = WorldLoopExtension.callInPass(() -> {
                inventory.addCommitted(stack(adena, 70));
                return inventory.getAdena();
            });

            assertThat(actual).isEqualTo(70);
        }
    }

    @Nested
    class Receipt {
        private final Player owner = mock(Player.class);
        private final PlayerInventory inventory = new PlayerInventory(owner);
        private final EventDispatcher events = mock(EventDispatcher.class);

        @BeforeEach
        void somebodyListens() {
            when(events.hasListener(EventType.ON_PLAYER_ITEM_ADD, owner)).thenReturn(true);
        }

        @Test
        void addCommitted_shouldTellTheListenersOnce() {
            whileListening(() -> {
                final Item received = item(ring);

                inventory.addCommitted(received);

                verify(events).notifyEventAsync(new OnPlayerItemAdd(owner, received), owner);
            });
        }

        @Test
        void addItem_shouldTellTheListenersOnce_whenItHasAnActor() {
            whileListening(() -> {
                final Item received = item(ring);

                inventory.addItem(ItemProcessType.TRANSFER, received, owner, null);

                verify(events).notifyEventAsync(new OnPlayerItemAdd(owner, received), owner);
            });
        }

        @Test
        void restore_shouldNotTellTheListeners() {
            final ItemEntity stored = ItemEntity.builder()
                    .id(EntityIds.next())
                    .itemTemplateId(RING_ID)
                    .count(1)
                    .location(ItemLocation.INVENTORY)
                    .locationSlot(0)
                    .build();
            final ItemData data = mock(ItemData.class);
            when(data.getTemplate(RING_ID)).thenReturn(ring);

            try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
                itemData.when(ItemData::getInstance).thenReturn(data);
                whileListening(() -> {
                    inventory.restore(List.of(stored));
                    assertThat(inventory.getInventoryItemCount(RING_ID, -1)).isOne();
                });
            }

            verify(events, never()).notifyEventAsync(any(), any(ListenersContainer.class));
        }

        private void whileListening(Runnable change) {
            try (MockedStatic<EventDispatcher> dispatcher = mockStatic(EventDispatcher.class)) {
                dispatcher.when(EventDispatcher::getInstance).thenReturn(events);
                WorldLoopExtension.runInPass(change::run);
            }
        }
    }

    @Nested
    class DeleteMe {
        @Test
        void deleteMe_shouldResetTheQuestSize() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final int actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(item(questItem));
                inventory.deleteMe();
                return inventory.getQuestSize();
            });

            assertThat(actual).isZero();
        }

        @Test
        void deleteMe_shouldForgetTheAdena() {
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));
            final long actual = WorldLoopExtension.callInPass(() -> {
                inventory.addItem(ItemProcessType.NONE, stack(adena, 100), null, null);
                inventory.deleteMe();
                return inventory.getAdena();
            });

            assertThat(actual).isZero();
        }
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldBuildTheStoredItemsAndAllocateTheirHandles() {
            final UUID adenaId = EntityIds.next();
            final ItemEntity stored = ItemEntity.builder()
                    .id(adenaId)
                    .itemTemplateId(Inventory.ADENA_ID)
                    .count(1_000)
                    .location(ItemLocation.INVENTORY)
                    .locationSlot(0)
                    .transmogId(7)
                    .build();
            final ItemData data = mock(ItemData.class);
            when(data.getTemplate(Inventory.ADENA_ID)).thenReturn(adena);
            final PlayerInventory inventory = new PlayerInventory(mock(Player.class));

            try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
                itemData.when(ItemData::getInstance).thenReturn(data);
                final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                    inventory.restore(List.of(stored));
                    final Item adenaItem = inventory.getAdenaInstance();
                    return List.of((long) adenaItem.getObjectId(), adenaItem.getCount(), (long)
                            adenaItem.toEntity(adenaId, null).transmogId());
                });

                assertThat(actual)
                        .as("handle, count and the stored looks, not a read")
                        .containsExactly((long) registry.findHandle(adenaId).orElseThrow(), 1_000L, 7L);
            }
        }
    }

    /** Others see what a player wears, whoever changes it. */
    @Nested
    class SetPaperdollItem {
        @Test
        void setPaperdollItem_shouldRefreshTheLookOnce_forEachChange() {
            final Player owner = mock(Player.class);
            when(owner.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            final PlayerInventory inventory = new PlayerInventory(owner);

            WorldLoopExtension.runInPass(() -> {
                final Item item = item(ring);
                inventory.addItem(item);
                inventory.setPaperdollItem(Inventory.PAPERDOLL_LFINGER, item);
                inventory.setPaperdollItem(Inventory.PAPERDOLL_LFINGER, item);
                inventory.setPaperdollItem(Inventory.PAPERDOLL_LFINGER, null);
            });

            verify(owner, times(2)).broadcastUserInfo();
        }
    }

    @Nested
    class SpendTalisman {
        private static final int ENERGY = 3;
        private static final int SHARED_SKILL = 3315;

        private final Skill skill = mock(Skill.class);

        @BeforeEach
        void nameTheSkill() {
            when(skill.getId()).thenReturn(SHARED_SKILL);
        }

        @Test
        void spendTalisman_shouldSpendTheOwnTalisman_whenAnotherPlayerWearsADifferentOneWithTheSameSkill() {
            final Item first = talisman(10);
            final Item second = talisman(10);

            WorldLoopExtension.runInPass(() -> {
                final PlayerInventory one = wearing(first);
                final PlayerInventory other = wearing(second);
                one.spendTalisman(skill);
                other.spendTalisman(skill);
                one.spendTalisman(skill);
            });

            verify(first, times(2)).decreaseMana(false, ENERGY);
            verify(second).decreaseMana(false, ENERGY);
        }

        @Test
        void spendTalisman_shouldSpendTheOneWithEnergy_whenAnotherWornOneIsEmpty() {
            final Item empty = talisman(ENERGY - 1);
            final Item charged = talisman(ENERGY);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> wearing(empty, charged).spendTalisman(skill));

            assertThat(actual).isTrue();
            verify(empty, never()).decreaseMana(anyBoolean(), anyInt());
            verify(charged).decreaseMana(false, ENERGY);
        }

        @Test
        void spendTalisman_shouldRefuse_whenNoTalismanHasEnergyLeft() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> wearing(talisman(ENERGY - 1)).spendTalisman(skill));

            assertThat(actual).isFalse();
        }

        @Test
        void spendTalisman_shouldAllowTheCast_whenNoTalismanGrantsTheSkill() {
            when(skill.getId()).thenReturn(1);

            final boolean actual =
                    WorldLoopExtension.callInPass(() -> wearing(talisman(0)).spendTalisman(skill));

            assertThat(actual).isTrue();
        }

        private static Item talisman(int energy) {
            final Item talisman = mock(Item.class);
            when(talisman.gives(any()))
                    .thenAnswer(call -> call.<Skill>getArgument(0).getId() == SHARED_SKILL);
            when(talisman.isShadowItem()).thenReturn(true);
            when(talisman.getMana()).thenReturn(energy);
            when(talisman.useSkillDisTime()).thenReturn(ENERGY);
            return talisman;
        }

        private static PlayerInventory wearing(Item... talismans) {
            final PlayerInventory inventory = spy(new PlayerInventory(mock(Player.class)));
            for (int i = 0; i < talismans.length; i++) {
                doReturn(talismans[i]).when(inventory).getPaperdollItem(Inventory.PAPERDOLL_DECO1 + i);
            }
            return inventory;
        }
    }

    private Item item(EtcItem template) {
        return new Item(registry.allocateTransient(), template);
    }

    private static Item worn(Item item) {
        item.setItemLocation(ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RFINGER);
        return item;
    }

    private Item stack(EtcItem template, long count) {
        final Item item = item(template);
        item.setCount(count);
        return item;
    }
}
