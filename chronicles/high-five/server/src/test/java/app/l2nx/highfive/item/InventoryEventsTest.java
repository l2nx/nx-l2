/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** Nobody tells the client what to show: it follows from what happened to the inventory. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ExtendWith(PlayerInventoryHooksExtension.class)
class InventoryEventsTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SEEDS = 300;
    private static final int STEPS = 80;
    private static final int[] SLOTS = {Inventory.PAPERDOLL_DECO1, Inventory.PAPERDOLL_DECO2};

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem potion = new EtcItem(
            new StatSet(Map.of("item_id", 20_000_080, "name", "Potion", "is_stackable", true, "weight", 5)));
    private final EtcItem ring = new EtcItem(new StatSet(Map.of("item_id", 20_000_081, "name", "Ring", "weight", 7)));

    private final EnchantItemOptionsData options = stub(EnchantItemOptionsData.class);
    private MockedStatic<EnchantItemOptionsData> enchantOptions;
    private MockedStatic<OptionData> optionData;
    private MockedStatic<ItemData> itemData;

    @BeforeEach
    void managers() {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        enchantOptions = mockStatic(EnchantItemOptionsData.class, withSettings().stubOnly());
        enchantOptions.when(EnchantItemOptionsData::getInstance).thenReturn(options);
        final OptionData unknown = stub(OptionData.class);
        optionData = mockStatic(OptionData.class, withSettings().stubOnly());
        optionData.when(OptionData::getInstance).thenReturn(unknown);
        final ItemData data = stub(ItemData.class);
        when(data.getTemplate(potion.getId())).thenReturn(potion);
        when(data.getTemplate(ring.getId())).thenReturn(ring);
        itemData = mockStatic(ItemData.class, withSettings().stubOnly());
        itemData.when(ItemData::getInstance).thenReturn(data);
    }

    @AfterEach
    void releaseStaticData() {
        enchantOptions.close();
        optionData.close();
        itemData.close();
    }

    /** A player, its inventory and what its client shows. */
    private final class Side {
        private final ClientPort port = stub(ClientPort.class);
        private final Player player = stub(Player.class);
        private final PlayerInventory inventory = new PlayerInventory(player);
        private final Map<Integer, ItemView> shown = new HashMap<>();
        // A full list nobody asked for hides a change that could not be told.
        private boolean asked = true;

        private Side() {
            final UUID characterId = EntityIds.next();
            final int handle = registry.handleOf(characterId);
            when(player.getObjectId()).thenReturn(handle);
            when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, inventory::willDiffer));
            when(player.getPort()).thenReturn(port);
            when(player.changedState(any())).thenReturn(new ChangedState());
            doAnswer(call -> {
                        show(call.getArgument(0));
                        return null;
                    })
                    .when(port)
                    .emit(any());
            WorldLoopExtension.runInPass(inventory::showFirst);
        }

        private void show(ViewEvent event) {
            switch (event) {
                case InventoryChanged changed -> {
                    assertThat(changed.changes()).isNotEmpty();
                    changed.changes().forEach(this::apply);
                }
                case InventoryShown all -> {
                    assertThat(asked).as("somebody asked for the full list").isTrue();
                    shown.clear();
                    all.items().forEach(item -> shown.put(item.handle(), item));
                }
                default -> throw new AssertionError(event);
            }
        }

        private void apply(Change change) {
            final ItemView item = change.item();
            final ItemView before =
                    change.kind() == Kind.REMOVED ? shown.remove(item.handle()) : shown.put(item.handle(), item);
            assertThat(before == null).as("%s is new to the client", change).isEqualTo(change.kind() == Kind.ADDED);
            if (change.kind() == Kind.REMOVED) {
                assertThat(item.worn()).as("%s as the client shows it", change).isEqualTo(before.worn());
            }
        }

        private void assertShown(String when) {
            final Map<Integer, ItemView> held = new HashMap<>();
            inventory.getItems().forEach(item -> held.put(item.getObjectId(), ItemViews.of(item)));
            assertThat(shown).as(when).isEqualTo(held);
        }
    }

    @Test
    void tellClient_shouldLeaveTheClientWithWhatTheInventoryHolds_whateverHappened() {
        for (int seed = 0; seed < SEEDS; seed++) {
            final SplittableRandom random = new SplittableRandom(seed);
            final List<Side> sides = List.of(new Side(), new Side());
            for (int step = 0; step < STEPS; step++) {
                final Side side = sides.get(random.nextInt(2));
                final Side other = side == sides.getFirst() ? sides.getLast() : sides.getFirst();
                final String when = "seed " + seed + ", step " + step;
                WorldLoopExtension.runInPass(() -> {
                    for (int i = random.nextInt(4); i >= 0; i--) {
                        change(random, side, other);
                    }
                    for (Side told : sides) {
                        told.inventory.tellClient();
                        told.assertShown(when);
                        told.asked = false;
                    }
                });
            }
        }
    }

    private void change(SplittableRandom random, Side side, Side other) {
        final PlayerInventory inventory = side.inventory;
        final List<Item> held = inventory.getItems();
        final Item item = held.isEmpty() ? null : held.get(random.nextInt(held.size()));
        final int kind = item == null ? 0 : random.nextInt(9);
        switch (kind) {
            case 0, 1 -> {
                final Item found = item(random.nextBoolean() ? potion : ring);
                if (found.isStackable()) {
                    found.setCount(1 + random.nextInt(20));
                }
                inventory.addItem(ItemProcessType.NONE, found, null, null);
            }
            case 2 -> inventory.destroyItem(ItemProcessType.NONE, item, part(random, item), null, null);
            case 3 ->
                inventory.transferItem(
                        ItemProcessType.NONE, item.getObjectId(), part(random, item), other.inventory, null, null);
            case 4, 5 -> {
                if (item.isEquipped()) {
                    inventory.unEquipItemInSlot(item.getLocationSlot());
                } else if (!item.isStackable()) {
                    inventory.setPaperdollItem(SLOTS[random.nextInt(SLOTS.length)], item);
                }
            }
            case 6 -> item.setEnchantLevel(random.nextInt(5));
            case 7 -> {
                final Item arrow = item(ring);
                inventory.addItem(ItemProcessType.NONE, arrow, null, null);
                inventory.setPaperdollItem(SLOTS[random.nextInt(SLOTS.length)], arrow);
                inventory.destroyItem(ItemProcessType.NONE, arrow, null, null);
            }
            default -> {
                side.asked = true;
                inventory.show(random.nextBoolean());
            }
        }
    }

    private static long part(SplittableRandom random, Item item) {
        return random.nextBoolean() ? item.getCount() : 1 + random.nextLong(item.getCount());
    }

    @Test
    void tellClient_shouldShowEverything_whenOneItemCannotBeShown() {
        final Side side = new Side();
        WorldLoopExtension.runInPass(() -> {
            side.inventory.tellClient();
            when(options.getOptions(anyInt(), anyInt()))
                    .thenThrow(new IllegalStateException("broken"))
                    .thenReturn(null);
            side.inventory.addItem(ItemProcessType.NONE, item(ring), null, null);

            side.inventory.tellClient();
            side.assertShown("at once");

            side.inventory.addItem(ItemProcessType.NONE, item(ring), null, null);
            side.inventory.tellClient();
            side.assertShown("and the next change");
        });
    }

    /** The only arrow of an archer: picked up, put on and shot before the client was told of it. */
    @Test
    void tellClient_shouldTellNothing_whenAnItemCameWasWornAndLeft() {
        final Side side = new Side();
        WorldLoopExtension.runInPass(() -> {
            side.inventory.tellClient();
            side.asked = false;
            final Item arrow = item(ring);
            side.inventory.addItem(ItemProcessType.NONE, arrow, null, null);
            side.inventory.setPaperdollItem(Inventory.PAPERDOLL_DECO1, arrow);
            side.inventory.destroyItem(ItemProcessType.NONE, arrow, null, null);
            side.inventory.tellClient();
            assertThat(side.shown).isEmpty();

            side.inventory.addItem(ItemProcessType.NONE, item(ring), null, null);
            side.inventory.tellClient();
            side.assertShown("the next item");
        });
    }

    /** The client did it itself and shows it already. */
    @Test
    void arrange_shouldTellTheClientNothing() {
        final Side side = new Side();
        WorldLoopExtension.runInPass(() -> {
            final Item held = item(ring);
            side.inventory.addItem(ItemProcessType.NONE, held, null, null);
            side.inventory.tellClient();
            side.shown.clear();

            side.inventory.arrange(held, 7);
            side.inventory.tellClient();

            assertThat(held.getLocationSlot()).isEqualTo(7);
            assertThat(side.shown).isEmpty();
        });
    }

    @Test
    void tellClient_shouldShowEverything_afterAFailure() {
        final Side side = new Side();
        WorldLoopExtension.runInPass(() -> {
            side.inventory.addItem(ItemProcessType.NONE, item(ring), null, null);
            final ClientPort broken = stub(ClientPort.class);
            doThrow(new IllegalStateException("broken")).when(broken).emit(any());
            when(side.player.getPort()).thenReturn(broken);
            assertThatThrownBy(side.inventory::tellClient).hasMessage("broken");
            when(side.player.getPort()).thenReturn(side.port);

            side.inventory.addItem(ItemProcessType.NONE, item(ring), null, null);
            side.inventory.tellClient();

            side.assertShown("after the failure");
        });
    }

    // Millions of calls: a mock that remembers them fills the heap.
    private static <T> T stub(Class<T> type) {
        return mock(type, withSettings().stubOnly());
    }

    private Item item(EtcItem template) {
        return new Item(registry.handleOf(EntityIds.next()), template);
    }
}
