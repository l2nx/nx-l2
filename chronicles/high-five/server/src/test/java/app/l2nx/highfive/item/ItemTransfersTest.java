/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerWarehouse;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ExtendWith(PlayerInventoryHooksExtension.class)
class ItemTransfersTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SLOTS = 5;
    private static final int QUEST_SLOTS = 2;
    private static final int LOAD = 45;
    private static final long MAX_ADENA = 1000;

    private final long maxAdena = PlayerConfig.MAX_ADENA;
    private HeldItems items;
    private EtcItem potion;
    private EtcItem ring;
    private EtcItem scroll;
    private EtcItem mark;
    private EtcItem adena;

    @BeforeEach
    void setUp() {
        PlayerConfig.MAX_ADENA = MAX_ADENA;
        items = new HeldItems();
        adena = items.adena();
        potion = items.template(20_000_080, "is_stackable", true, "weight", 3);
        ring = items.template(20_000_081, "weight", 7);
        scroll = items.template(20_000_082, "is_stackable", true, "is_questitem", true);
        mark = items.template(20_000_083, "is_questitem", true, "weight", 1);
    }

    @AfterEach
    void tearDown() {
        items.close();
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    /** Checked against a plain count of what every container would have after the deal. */
    @Nested
    class AnyDeal {
        private static final int SEEDS = 2000;

        private final List<ItemContainer> containers = new ArrayList<>();
        private final Set<Item> pending = new HashSet<>();
        private final Set<Refusal> refusals = EnumSet.noneOf(Refusal.class);
        private int done;

        @Test
        void transfer_shouldMoveAllOrNothing_andNeitherLoseNorMakeAnItem() {
            for (int seed = 0; seed < SEEDS; seed++) {
                final SplittableRandom random = new SplittableRandom(seed);
                final String name = "seed " + seed;
                WorldLoopExtension.runInPass(() -> play(random, name));
            }

            assertThat(refusals).isEqualTo(EnumSet.allOf(Refusal.class));
            assertThat(done).isGreaterThan(SEEDS / 10);
        }

        private void play(SplittableRandom random, String name) {
            final Player one = items.player(SLOTS, QUEST_SLOTS, LOAD);
            final Player other = items.player(SLOTS, QUEST_SLOTS, LOAD);
            containers.clear();
            containers.addAll(List.of(one.getInventory(), other.getInventory(), new PlayerWarehouse(one)));
            pending.clear();
            containers.forEach(container -> fill(random, container));
            final IntList handles = new IntArrayList();
            pending.forEach(item -> handles.add(item.getObjectId()));
            WorldPartition.pendingItems().reserve(handles);
            try {
                check(random, one, name);
            } finally {
                WorldPartition.pendingItems().release(handles);
                HeldItems.forgetTheItems();
            }
        }

        private void check(SplittableRandom random, Player actor, String name) {
            final List<Transfer> deal = new ArrayList<>();
            for (int i = random.nextInt(4); i >= 0; i--) {
                deal.add(anyTransfer(random));
            }
            final List<List<String>> before =
                    containers.stream().map(ItemTransfersTest::content).toList();
            final List<Map<EtcItem, Long>> expected = expected(deal);
            final Set<Refusal> allowed = refusalsOf(deal, expected);

            final Refusal actual = ItemTransfers.transfer(ItemProcessType.TRANSFER, deal, actor, null);

            if (allowed.isEmpty()) {
                assertThat(actual).as(name).isNull();
                assertThat(containers.stream().map(ItemTransfersTest::counts))
                        .as(name)
                        .containsExactlyElementsOf(expected);
                done++;
            } else {
                assertThat(allowed).as(name).contains(actual);
                assertThat(containers.stream().map(ItemTransfersTest::content))
                        .as(name)
                        .containsExactlyElementsOf(before);
                refusals.add(actual);
            }
            for (ItemContainer container : containers) {
                assertThat(all(container)).as(name).allMatch(item -> item.getCount() > 0);
            }
        }

        private void fill(SplittableRandom random, ItemContainer container) {
            for (EtcItem template : List.of(adena, potion, scroll)) {
                if (random.nextInt(3) > 0) {
                    pend(random, items.hold(container, template, 1 + random.nextInt(template == adena ? 1200 : 12)));
                }
            }
            for (EtcItem template : List.of(ring, mark)) {
                for (int i = random.nextInt(3); i > 0; i--) {
                    final Item item = items.hold(container, template, 1);
                    if ((container instanceof PlayerInventory inventory) && (random.nextInt(3) == 0)) {
                        inventory.setPaperdollItem(Inventory.PAPERDOLL_DECO1 + random.nextInt(6), item);
                    }
                    pend(random, item);
                }
            }
        }

        private void pend(SplittableRandom random, Item item) {
            if (random.nextInt(8) == 0) {
                pending.add(item);
            }
        }

        private Transfer anyTransfer(SplittableRandom random) {
            final ItemContainer from = containers.get(random.nextInt(containers.size()));
            final ItemContainer to = containers.get(random.nextInt(containers.size()));
            final EtcItem template = List.of(adena, potion, ring, scroll, mark).get(random.nextInt(5));
            final long count = 1 + random.nextInt(template == adena ? 700 : template.isStackable() ? 10 : 2);
            final List<Item> held = all(from);
            return switch (held.isEmpty() ? 0 : random.nextInt(5)) {
                case 0 -> Transfer.give(template.getId(), count, to);
                case 1 -> Transfer.take(template.getId(), count, from);
                case 2 -> new Transfer(from, to == from ? null : to, null, template.getId(), count, null);
                default -> {
                    final Item item = held.get(random.nextInt(held.size()));
                    final long part = random.nextBoolean() ? item.getCount() : 1 + random.nextLong(item.getCount());
                    yield Transfer.of(item, part, from, to == from ? null : to);
                }
            };
        }

        private List<Map<EtcItem, Long>> expected(List<Transfer> deal) {
            final List<Map<EtcItem, Long>> after =
                    containers.stream().map(ItemTransfersTest::counts).toList();
            for (Transfer transfer : deal) {
                final EtcItem template = templateOf(transfer);
                if (transfer.from() != null) {
                    add(after.get(containers.indexOf(transfer.from())), template, -transfer.count());
                }
                if (transfer.to() != null) {
                    add(after.get(containers.indexOf(transfer.to())), template, transfer.count());
                }
            }
            return after;
        }

        // Some start above the adena limit, as after it was lowered, and adena finds its place without a free slot.
        private Set<Refusal> refusalsOf(List<Transfer> deal, List<Map<EtcItem, Long>> after) {
            if (!isHeld(deal)) {
                return EnumSet.of(Refusal.NOT_HELD);
            }

            final Set<Refusal> refusals = EnumSet.noneOf(Refusal.class);
            for (int i = 0; i < containers.size(); i++) {
                final Map<EtcItem, Long> had = counts(containers.get(i));
                final Map<EtcItem, Long> has = after.get(i);
                final boolean bag = containers.get(i) instanceof PlayerInventory;
                if (isWorse(had.getOrDefault(adena, 0L), has.getOrDefault(adena, 0L), MAX_ADENA)) {
                    refusals.add(Refusal.ADENA_LIMIT);
                }
                if (bag && isWorse(weight(had), weight(has), LOAD)) {
                    refusals.add(Refusal.TOO_HEAVY);
                }
                final int newAdena = !had.containsKey(adena) && has.containsKey(adena) ? 1 : 0;
                final boolean noSlot = bag
                        ? isWorse(slots(had, false), slots(has, false) - newAdena, SLOTS)
                                || isWorse(slots(had, true), slots(has, true), QUEST_SLOTS)
                        : isWorse(
                                slots(had, false) + slots(had, true),
                                slots(has, false) + slots(has, true) - newAdena,
                                SLOTS);
                if (noSlot) {
                    refusals.add(Refusal.NO_SLOTS);
                }
            }
            return refusals;
        }

        private boolean isHeld(List<Transfer> deal) {
            final Map<Item, Long> named = new HashMap<>();
            final Map<List<Object>, Long> wanted = new HashMap<>();
            for (Transfer transfer : deal) {
                if (transfer.from() == null) {
                    continue;
                }
                wanted.merge(List.of(transfer.from(), transfer.itemTemplateId()), transfer.count(), Long::sum);
                if (transfer.item() != null) {
                    named.merge(transfer.item(), transfer.count(), Long::sum);
                }
            }
            return named.entrySet().stream()
                            .allMatch(want -> !pending.contains(want.getKey())
                                    && (want.getKey().getCount() >= want.getValue()))
                    && wanted.entrySet().stream().allMatch(want -> {
                        final List<Object> key = want.getKey();
                        return all((ItemContainer) key.get(0)).stream()
                                        .filter(item -> (item.getId() == (int) key.get(1)) && !pending.contains(item))
                                        .mapToLong(Item::getCount)
                                        .sum()
                                >= want.getValue();
                    });
        }

        private EtcItem templateOf(Transfer transfer) {
            return List.of(adena, potion, ring, scroll, mark).stream()
                    .filter(template -> template.getId() == transfer.itemTemplateId())
                    .findFirst()
                    .orElseThrow();
        }

        private static boolean isWorse(long had, long has, long limit) {
            return (has > had) && (has > limit);
        }

        private static long weight(Map<EtcItem, Long> counts) {
            return counts.entrySet().stream()
                    .mapToLong(held -> held.getKey().getWeight() * held.getValue())
                    .sum();
        }

        private static long slots(Map<EtcItem, Long> counts, boolean quest) {
            return counts.entrySet().stream()
                    .filter(held -> held.getKey().isQuestItem() == quest)
                    .mapToLong(held -> held.getKey().isStackable() ? 1 : held.getValue())
                    .sum();
        }

        private static void add(Map<EtcItem, Long> counts, EtcItem template, long count) {
            counts.merge(template, count, (had, more) -> (had + more) == 0 ? null : had + more);
        }
    }

    @Test
    void transfer_shouldTakeTheWornOneLast_andOffThePlayer() {
        WorldLoopExtension.runInPass(() -> {
            final PlayerInventory inventory =
                    items.player(SLOTS, QUEST_SLOTS, LOAD).getInventory();
            final Item worn = items.hold(inventory, ring, 1);
            inventory.setPaperdollItem(Inventory.PAPERDOLL_DECO1, worn);
            items.hold(inventory, ring, 1);

            take(1, inventory);
            assertThat(all(inventory)).containsExactly(worn);

            take(1, inventory);
            assertThat(all(inventory)).isEmpty();
            assertThat(inventory.getPaperdollItem(Inventory.PAPERDOLL_DECO1)).isNull();
        });
    }

    @Test
    void transfer_shouldKeepWhatAnItemIs_whenItChangesHands() {
        WorldLoopExtension.runInPass(() -> {
            final PlayerInventory from = items.player(SLOTS, QUEST_SLOTS, LOAD).getInventory();
            final PlayerInventory to = items.player(SLOTS, QUEST_SLOTS, LOAD).getInventory();
            final Item enchanted = items.hold(from, ring, 1);
            enchanted.setEnchantLevel(7);

            ItemTransfers.transfer(
                    ItemProcessType.TRANSFER, List.of(Transfer.of(enchanted, 1, from, to)), from.getOwner(), null);

            assertThat(all(to)).containsExactly(enchanted);
            assertThat(enchanted.getEnchantLevel()).isEqualTo(7);
        });
    }

    /** A deal has one actor, but what comes to the other side is theirs. */
    @Test
    void transfer_shouldTellTheListenersWhoGotTheItem() {
        final EventDispatcher events = mock(EventDispatcher.class);
        when(events.hasListener(any(EventType.class), any(ListenersContainer.class)))
                .thenReturn(true);
        try (MockedStatic<EventDispatcher> dispatcher = mockStatic(EventDispatcher.class)) {
            dispatcher.when(EventDispatcher::getInstance).thenReturn(events);
            WorldLoopExtension.runInPass(() -> {
                final Player buyer = items.player(SLOTS, QUEST_SLOTS, LOAD);
                final Player seller = items.player(SLOTS, QUEST_SLOTS, LOAD);
                items.hold(buyer.getInventory(), adena, 5);

                ItemTransfers.transfer(
                        ItemProcessType.TRANSFER,
                        List.of(Transfer.move(Inventory.ADENA_ID, 5, buyer.getInventory(), seller.getInventory())),
                        buyer,
                        null);

                verify(events)
                        .notifyEventAsync(
                                new OnPlayerItemAdd(
                                        seller, seller.getInventory().getAdenaInstance()),
                                seller);
            });
        }
    }

    @Nested
    class Take {
        private PlayerInventory bag;
        private Player player;

        @BeforeEach
        void aPlayer() {
            player = items.player(SLOTS, QUEST_SLOTS, LOAD);
            bag = player.getInventory();
        }

        @ParameterizedTest(name = "{0} of 5: {1} left")
        @CsvSource({"0, 5", "2, 3", "5, 0", "6, 5"})
        void take_shouldTakeAllOrNothing(long count, long left) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(bag, potion, 5);

                assertThat(ItemTransfers.take(ItemProcessType.FEE, player, potion.getId(), count, null))
                        .isEqualTo(count <= 5);

                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(left);
            });
        }

        @ParameterizedTest(name = "{0} of 5: {1} left")
        @CsvSource({"0, 5", "2, 3", "5, 0", "6, 5"})
        void take_shouldTakeAllOrNothing_ofANamedItem(long count, long left) {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(bag, potion, 5);

                assertThat(ItemTransfers.take(ItemProcessType.FEE, player, stack, count, null))
                        .isEqualTo(count <= 5);

                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(left);
            });
        }

        @Test
        void take_shouldRefuseAnItemOfSomebodyElse() {
            WorldLoopExtension.runInPass(() -> {
                final Player other = items.player(SLOTS, QUEST_SLOTS, LOAD);
                final Item stack = items.hold(other.getInventory(), potion, 5);

                assertThat(ItemTransfers.take(ItemProcessType.FEE, player, stack, 1, null))
                        .isFalse();
                assertThat(stack.getCount()).isEqualTo(5);
            });
        }

        @ParameterizedTest(name = "{0} adena and {1} potions of 100 and 5")
        @CsvSource({"100, 5, true", "100, 6, false", "101, 5, false", "0, 5, true", "0, 0, true"})
        void chargeAll_shouldTakeTheWholePrice_orNothing(long adenaCount, long potions, boolean paid) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(bag, adena, 100);
                items.hold(bag, potion, 5);
                final List<ItemHolder> price = List.of(
                        new ItemHolder(Inventory.ADENA_ID, adenaCount), new ItemHolder(potion.getId(), potions));

                assertThat(Items.chargeAll(ItemProcessType.FEE, player, price, null))
                        .isEqualTo(paid);

                assertThat(bag.getAdena()).isEqualTo(paid ? 100 - adenaCount : 100);
                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(paid ? 5 - potions : 5);
            });
        }

        @Test
        void charge_shouldTellWhatWasPaid_orWhatIsMissing() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(bag, adena, 100);

                assertThat(Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, 60, null))
                        .isTrue();
                assertThat(Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, 60, null))
                        .isFalse();
            });

            verify(player).tell(Items.lost(Inventory.ADENA_ID, 60));
            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }
    }

    @Nested
    class Give {
        private PlayerInventory bag;
        private Player player;

        @BeforeEach
        void aPlayer() {
            player = items.player(SLOTS, QUEST_SLOTS, LOAD);
            bag = player.getInventory();
        }

        @Test
        void give_shouldPutARewardIntoAFullBag() {
            WorldLoopExtension.runInPass(() -> {
                fillTheBag();

                assertThat(ItemTransfers.give(ItemProcessType.REWARD, player, potion.getId(), 3, null))
                        .isNotNull();

                assertThat(bag.getInventoryItemCount(potion.getId(), -1)).isEqualTo(3);
                assertThat(bag.getSize()).isEqualTo(SLOTS + 1);
            });
        }

        @ParameterizedTest(name = "{0} held, {1} given: {2}")
        @CsvSource({"0, 0, 0", "0, 400, 400", "900, 400, 1000", "1000, 400, 1000"})
        void give_shouldFillTheAdenaToItsLimit(long held, long count, long expected) {
            WorldLoopExtension.runInPass(() -> {
                if (held > 0) {
                    items.hold(bag, adena, held);
                }

                ItemTransfers.give(ItemProcessType.REWARD, player, Inventory.ADENA_ID, count, null);

                assertThat(bag.getAdena()).isEqualTo(expected);
            });
        }

        @Test
        void grant_shouldTellWhatCameIn_andThatTheBagIsFull_onceForAStack() {
            WorldLoopExtension.runInPass(() -> {
                fillTheBag();

                Items.grant(ItemProcessType.REWARD, player, potion.getId(), 3, null);
                Items.grant(ItemProcessType.REWARD, player, potion.getId(), 2, null);
            });

            final InOrder told = inOrder(player.getPort());
            told.verify(player.getPort()).emit(Items.earned(potion.getId(), 3));
            told.verify(player.getPort()).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
            told.verify(player.getPort()).emit(Items.earned(potion.getId(), 2));
            told.verify(player.getPort(), never()).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
        }

        @ParameterizedTest(name = "{0} held")
        @CsvSource({"900, 100", "1000, 0"})
        void grant_shouldTellTheAdenaThatFits_andThatTheRestIsLost(long held, long fits) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(bag, adena, held);

                Items.grant(ItemProcessType.REWARD, player, Inventory.ADENA_ID, 400, null);
            });

            verify(player.getPort(), times(fits > 0 ? 1 : 0)).emit(Items.earned(Inventory.ADENA_ID, fits));
            verify(player.getPort(), times(fits > 0 ? 0 : 1))
                    .emit(MessageShown.of(MessageKey.YOU_HAVE_FAILED_TO_EARN_S1_ADENA, new MessageParam.Numeric(400)));
            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }

        private void fillTheBag() {
            for (int i = 0; i < SLOTS; i++) {
                items.hold(bag, ring, 1);
            }
        }
    }

    /** Merged into itself, a stack would be gone. */
    @Test
    void of_shouldRefuseATransferIntoTheSameContainer() {
        WorldLoopExtension.runInPass(() -> {
            final PlayerInventory inventory =
                    items.player(SLOTS, QUEST_SLOTS, LOAD).getInventory();
            final Item stack = items.hold(inventory, potion, 5);

            assertThatThrownBy(() -> Transfer.of(stack, 5, inventory, inventory))
                    .isInstanceOf(IllegalArgumentException.class);
        });
    }

    private void take(long count, PlayerInventory inventory) {
        assertThat(ItemTransfers.transfer(
                        ItemProcessType.QUEST,
                        List.of(Transfer.take(ring.getId(), count, inventory)),
                        inventory.getOwner(),
                        null))
                .isNull();
    }

    private static List<Item> all(ItemContainer container) {
        final List<Item> held = new ArrayList<>();
        container.collectItemsIncludingPending(held, _ -> true);
        return held;
    }

    private static List<String> content(ItemContainer container) {
        return all(container).stream()
                .map(item -> item.getObjectId() + ":" + item.getCount() + "@" + item.getItemLocation() + "/"
                        + item.getLocationSlot() + "/" + item.getOwnerId())
                .toList();
    }

    private static Map<EtcItem, Long> counts(ItemContainer container) {
        final Map<EtcItem, Long> counts = new HashMap<>();
        all(container).forEach(item -> counts.merge((EtcItem) item.getTemplate(), item.getCount(), Long::sum));
        return counts;
    }
}
