/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.util.LocationUtil;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/** Two players with small bags: what reaches them from the ground or from a monster, and what they are told. */
final class LootScene implements AutoCloseable {
    static final int SLOTS = 2;
    static final int MAX_ADENA = 1000;

    final HeldItems held = new HeldItems();
    final EtcItem ring = held.template(20_000_061);
    final EtcItem potion = held.template(20_000_062, "is_stackable", true);
    final EtcItem herb = held.template(20_000_063, "immediate_effect", true, "ex_immediate_effect", true);
    final EtcItem bound = held.template(20_000_066, "is_dropable", false);
    final EtcItem stone = held.template(20_000_064);
    final EtcItem adena = held.adena();
    final CursedWeaponsManager cursedWeapons = mock(CursedWeaponsManager.class);
    final FortSiegeManager forts = mock(FortSiegeManager.class);
    final Player player = held.player(SLOTS, SLOTS, 1000);
    final Player member = held.player(SLOTS, SLOTS, 1000);
    final List<String> told = new ArrayList<>();

    private final long maxAdena = PlayerConfig.MAX_ADENA;
    private final boolean autoLootSlotLimit = PlayerConfig.AUTO_LOOT_SLOT_LIMIT;
    private final Set<Integer> autoLootItems = PlayerConfig.AUTO_LOOT_ITEM_IDS;
    private final boolean multipleItemDrop = GeneralConfig.MULTIPLE_ITEM_DROP;
    private final Set<Integer> protectedItems = GeneralConfig.LIST_PROTECTED_ITEMS;
    private final Map<Class<?>, MockedStatic<?>> bridges = new HashMap<>();

    LootScene() {
        PlayerConfig.MAX_ADENA = MAX_ADENA;
        PlayerConfig.AUTO_LOOT_SLOT_LIMIT = true;
        PlayerConfig.AUTO_LOOT_ITEM_IDS = Set.of();
        GeneralConfig.MULTIPLE_ITEM_DROP = true;
        GeneralConfig.LIST_PROTECTED_ITEMS = Set.of();

        bind(CursedWeaponsManager.class, CursedWeaponsManager::getInstance, cursedWeapons);
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, forts);
        bind(MercTicketManager.class, MercTicketManager::getInstance, mock(MercTicketManager.class));
        final MockedStatic<Geo> geo = bridge(Geo.class);
        geo.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new Location(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
        bridge(LocationUtil.class)
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);

        prepare(player, "Player", "");
        prepare(member, "Member", "member: ");
    }

    @SuppressWarnings("unchecked")
    <T> MockedStatic<T> bridge(Class<T> type) {
        return (MockedStatic<T>) bridges.computeIfAbsent(type, Mockito::mockStatic);
    }

    <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        bridge(type).when(getInstance).thenReturn(instance);
    }

    @Override
    public void close() {
        WorldLoopExtension.runInPass(() -> onTheGround().forEach(Item::decayMe));
        bridges.values().forEach(MockedStatic::close);
        held.close();
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.AUTO_LOOT_SLOT_LIMIT = autoLootSlotLimit;
        PlayerConfig.AUTO_LOOT_ITEM_IDS = autoLootItems;
        GeneralConfig.MULTIPLE_ITEM_DROP = multipleItemDrop;
        GeneralConfig.LIST_PROTECTED_ITEMS = protectedItems;
    }

    /** Where the items of the template are and how many, then what was told, in its order. */
    String outcome(int itemTemplateId, ItemContainer bag) {
        final List<String> places = new ArrayList<>();
        final List<Item> lying =
                onTheGround().filter(item -> item.getId() == itemTemplateId).toList();
        if (!lying.isEmpty()) {
            places.add("ground " + lying.stream().mapToLong(Item::getCount).sum()
                    + (lying.stream().allMatch(item -> item.getDropProtection().isProtected()) ? " protected" : ""));
        }
        addCount(places, "bag", bag, itemTemplateId);
        if (bag != player.getInventory()) {
            addCount(places, "player", player.getInventory(), itemTemplateId);
        }
        addCount(places, "member", member.getInventory(), itemTemplateId);
        return ((places.isEmpty() ? "nowhere" : String.join(" and ", places)) + ": " + String.join(", ", told))
                .stripTrailing();
    }

    static Stream<Item> onTheGround() {
        return World.getVisibleObjects().stream()
                .filter(Item.class::isInstance)
                .map(Item.class::cast)
                .filter(Item::isSpawned);
    }

    private static void addCount(List<String> places, String place, ItemContainer container, int itemTemplateId) {
        final long count = container.getItems().stream()
                .filter(item -> item.getId() == itemTemplateId)
                .mapToLong(Item::getCount)
                .sum();
        if (count > 0) {
            places.add(place + " " + count);
        }
    }

    void fill(ItemContainer container) {
        for (int i = 0; i < SLOTS; i++) {
            held.hold(container, stone, 1);
        }
    }

    void inAParty(PartyDistributionType distribution) {
        final Party party = new Party(player, distribution);
        party.addPartyMember(member);
        for (Player each : List.of(player, member)) {
            set(Player.class, "party", each, party);
            when(each.isInParty()).thenReturn(true);
            when(each.getParty()).thenReturn(party);
        }
    }

    private void prepare(Player who, String name, String prefix) {
        PartyTestObjects.shownInAParty(who);
        when(who.getName()).thenReturn(name);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(who.getAppearance()).thenReturn(appearance);
        final ClientPort port = who.getPort();
        doAnswer(call -> {
                    note(prefix, call.getArgument(0));
                    return null;
                })
                .when(port)
                .emit(any(ViewEvent.class));
        doCallRealMethod().when(port).emitShared(any());
        doCallRealMethod().when(who).tell(any(ViewEvent.class));
        doCallRealMethod().when(who).tell(any(MessageKey.class));
        doCallRealMethod().when(who).doPickupItem(any());
        doCallRealMethod().when(who).addAdena(any(), anyLong(), any(), anyBoolean());
        doCallRealMethod().when(who).addItem(any(), any(Item.class), any(), anyBoolean());
        doCallRealMethod()
                .when(who)
                .dropItem(any(ItemProcessType.class), any(Item.class), any(), anyBoolean(), anyBoolean());
        doCallRealMethod().when(who).dropItem(any(ItemProcessType.class), any(Item.class), any(), anyBoolean());
    }

    private void note(String prefix, ViewEvent event) {
        if (event instanceof MessageShown message) {
            told.add(prefix + message.key().name());
        } else if (event instanceof ActionCancelled) {
            told.add(prefix + "cancelled");
        }
    }

    static void set(Class<?> type, String name, Object target, Object value) {
        try {
            final Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
