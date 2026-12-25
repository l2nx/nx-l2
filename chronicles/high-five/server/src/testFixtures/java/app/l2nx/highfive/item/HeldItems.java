/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.mockito.MockedStatic;

/** Players with real inventories and the item templates of a test, for tests that move items. */
public final class HeldItems implements AutoCloseable {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final Map<Integer, ItemTemplate> templates = new HashMap<>();
    private final MockedStatic<ItemData> itemData;
    private final MockedStatic<EnchantItemOptionsData> enchantOptions;
    private final MockedStatic<OptionData> options;

    public HeldItems() {
        new IdManager(registry);
        final ItemRepository rows = mock(ItemRepository.class);
        when(rows.save(any(ItemEntity.class))).thenAnswer(call -> call.getArgument(0));
        new ItemManager(rows, registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        final ItemData data = mock(ItemData.class, withSettings().stubOnly());
        when(data.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        itemData = mockStatic(ItemData.class, withSettings().stubOnly());
        // Their files name items and skills of the datapack, which are not here.
        final EnchantItemOptionsData noEnchantOptions = mock(EnchantItemOptionsData.class);
        enchantOptions = mockStatic(EnchantItemOptionsData.class, withSettings().stubOnly());
        enchantOptions.when(EnchantItemOptionsData::getInstance).thenReturn(noEnchantOptions);
        final OptionData noOptions = mock(OptionData.class);
        options = mockStatic(OptionData.class, withSettings().stubOnly());
        options.when(OptionData::getInstance).thenReturn(noOptions);
        itemData.when(ItemData::getInstance).thenReturn(data);
    }

    public IdentityRegistry registry() {
        return registry;
    }

    public EtcItem template(int id, Object... stats) {
        return known(new EtcItem(statsOf(id, stats)));
    }

    public Weapon weapon(int id, Object... stats) {
        return known(new Weapon(statsOf(id, stats)));
    }

    /** For what is neither, as an armor. */
    public <T extends ItemTemplate> T known(T template) {
        templates.put(template.getId(), template);
        return template;
    }

    private static StatSet statsOf(int id, Object... stats) {
        final Map<String, Object> values = new HashMap<>(Map.of("item_id", id, "name", "Item " + id));
        for (int i = 0; i < stats.length; i += 2) {
            values.put((String) stats[i], stats[i + 1]);
        }
        return new StatSet(values);
    }

    public Player player(int slots, int questSlots, int load) {
        final Player player = mock(Player.class);
        giveBag(player, slots, questSlots, load);
        return player;
    }

    /** For a player a test mocks its own way. */
    public void giveBag(Player player, int slots, int questSlots, int load) {
        final PlayerInventory inventory = new PlayerInventory(player);
        try {
            // Final methods read the field.
            final Field field = Player.class.getDeclaredField("inventory");
            field.setAccessible(true);
            field.set(player, inventory);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        final UUID characterId = EntityIds.next();
        final int handle = registry.handleOf(characterId);
        final ClientPort port = mock(ClientPort.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, _ -> {}));
        when(player.getPort()).thenReturn(port);
        when(player.changedState(any())).thenReturn(new ChangedState());
        when(player.getInventoryLimit()).thenReturn(slots);
        when(player.getWareHouseLimit()).thenReturn(slots);
        when(player.getQuestInventoryLimit()).thenReturn(questSlots);
        when(player.getMaxLoad()).thenReturn(load);
        when(player.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
    }

    /** A real warehouse, spied on for the tests that look at how it pays. */
    public ItemContainer warehouse(Clan clan) {
        final ItemContainer warehouse = spy(new ClanWarehouse(clan));
        when(clan.getWarehouse()).thenReturn(warehouse);
        return warehouse;
    }

    public Item hold(ItemContainer container, ItemTemplate template, long count) {
        final Item item = new Item(registry.handleOf(EntityIds.next()), template);
        item.setCount(count);
        LiveItems.add(item);
        return container.addItem(ItemProcessType.NONE, item, null, null);
    }

    public EtcItem adena() {
        return template(Inventory.ADENA_ID, "is_stackable", true);
    }

    /** On the world loop. All of them: the next registry gives the same handles again, and the first one keeps it. */
    public static void forgetTheItems() {
        World.getVisibleObjects().stream().filter(GroundItem.class::isInstance).forEach(World::removeObject);
        LiveItems.forgetAll();
    }

    @Override
    public void close() {
        WorldLoopExtension.runInPass(HeldItems::forgetTheItems);
        itemData.close();
        enchantOptions.close();
        options.close();
    }
}
