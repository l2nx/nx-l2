/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExQuestItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InventoryMappersTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SWORD_ID = 20_000_070;
    private static final int QUEST_ITEM_ID = 20_000_071;
    private static final int MAIL_ID = 20_000_072;
    private static final int PLAYER = 0x1000_0002;
    private static final int LOAD = 0x0304;
    private static final InventoryTotals TOTALS = InventoryTotals.builder()
            .load(LOAD)
            .maxLoad(9_000)
            .usedSlots(2)
            .adena(70)
            .build();
    private static final String LOAD_SHOWN = "18" + "02000010" + "01000000" + "0e000000" + "04030000";

    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID, new Weapon(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword"))),
            MAIL_ID, new Armor(new StatSet(Map.of("item_id", MAIL_ID, "name", "Mail"))),
            QUEST_ITEM_ID,
                    new EtcItem(new StatSet(Map.of("item_id", QUEST_ITEM_ID, "name", "Seal", "is_questitem", true))));
    private final ItemData items = mock(ItemData.class);
    private final EnchantItemOptionsData enchantOptions = mock(EnchantItemOptionsData.class);
    private final GameClient viewer = mock(GameClient.class);
    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new InventoryMappers(items)));

    private MockedStatic<ItemData> itemData;
    private MockedStatic<EnchantItemOptionsData> enchantOptionsData;
    private MockedStatic<OptionData> optionData;

    @BeforeEach
    void bindStaticData() {
        when(items.getTemplate(anyInt())).thenAnswer(call -> templates.get(call.<Integer>getArgument(0)));
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(items);
        enchantOptionsData = mockStatic(EnchantItemOptionsData.class);
        enchantOptionsData.when(EnchantItemOptionsData::getInstance).thenReturn(enchantOptions);
        optionData = mockStatic(OptionData.class);
        optionData.when(OptionData::getInstance).thenReturn(mock(OptionData.class));
    }

    @AfterEach
    void releaseStaticData() {
        itemData.close();
        enchantOptionsData.close();
        optionData.close();
    }

    /** What nobody but the client reads is right only when every field lands where the old packet put it. */
    @Test
    void changed_shouldWriteTheBytesOfTheOldUpdate_andTheLoad() {
        final EnchantOptions options = new EnchantOptions(7);
        options.setOption((byte) 0, 101);
        options.setOption((byte) 2, 103);
        when(enchantOptions.getOptions(SWORD_ID, 7)).thenReturn(options);
        when(enchantOptions.getOptions(any(Item.class))).thenReturn(options);

        WorldLoopExtension.runInPass(() -> {
            final Item sword = Item.restoreCommitted(
                    PLAYER,
                    row(SWORD_ID).toBuilder()
                            .enchantLevel(7)
                            .customType1(1)
                            .customType2(2)
                            .mana(30)
                            .expiresAt(Instant.parse("2027-01-15T09:00:00Z"))
                            .build(),
                    0x9C41_3E80,
                    List.of(ItemElemental.builder()
                            .element(Elementals.FIRE)
                            .value(150)
                            .build()));

            assertThat(bytes(changed(new Change(Kind.MODIFIED, ItemViews.of(sword)))))
                    .containsExactly(old(new ItemInfo(sword, 2)), LOAD_SHOWN);
        });
    }

    @Test
    void changed_shouldTakeAWornItemOffBeforeItIsGone() {
        WorldLoopExtension.runInPass(() -> {
            final ItemView worn =
                    ItemViews.of(Item.restoreCommitted(PLAYER, row(SWORD_ID), null, List.of())).toBuilder()
                            .worn(true)
                            .slot(5)
                            .build();
            final ItemView inTheBag = worn.toBuilder().worn(false).slot(0).build();
            final ItemTemplate sword = templates.get(SWORD_ID);

            assertThat(bytes(changed(new Change(Kind.REMOVED, worn))))
                    .containsExactly(
                            old(new ItemInfo(inTheBag, sword, 2)), old(new ItemInfo(inTheBag, sword, 3)), LOAD_SHOWN);
        });
    }

    @Test
    void shown_shouldWriteTheBytesOfBothOldLists() {
        WorldLoopExtension.runInPass(() -> {
            final Item seal = Item.restoreCommitted(PLAYER, row(QUEST_ITEM_ID), null, List.of());
            final Item mail = Item.restoreCommitted(
                    PLAYER,
                    row(MAIL_ID).toBuilder()
                            .location(ItemLocation.PAPERDOLL)
                            .locationSlot(6)
                            .expiresAt(Instant.EPOCH.plusSeconds(1))
                            .build(),
                    null,
                    List.of(ItemElemental.builder()
                            .element(Elementals.HOLY)
                            .value(60)
                            .build()));
            final List<Item> bag = List.of(seal, mail);
            final PlayerInventory inventory = mock(PlayerInventory.class);
            doAnswer(call -> {
                        bag.stream()
                                .filter(call.<Predicate<Item>>getArgument(1))
                                .forEach(call.<List<Item>>getArgument(0)::add);
                        return null;
                    })
                    .when(inventory)
                    .collectItemsIncludingPending(any(), any());
            when(inventory.hasInventoryBlock()).thenReturn(true);
            when(inventory.getBlockItemCount()).thenReturn(1);
            when(inventory.getBlockMode()).thenReturn(1);
            when(inventory.getBlockItem(0)).thenReturn(MAIL_ID);
            final Player player = mock(Player.class);
            when(player.getInventory()).thenReturn(inventory);

            final List<String> actual = bytes(new InventoryShown(
                    PLAYER,
                    bag.stream().map(ItemViews::of).toList(),
                    TOTALS,
                    true,
                    new InventoryShown.Block(true, List.of(MAIL_ID))));

            assertThat(actual).containsExactly(old(new ItemList(player, true)), old(new ExQuestItemList(player)));
        });
    }

    private static InventoryChanged changed(Change change) {
        return new InventoryChanged(PLAYER, List.of(change), TOTALS);
    }

    private static ItemRow row(int itemTemplateId) {
        return ItemRow.builder()
                .objectId(0x1000_0001)
                .itemId(itemTemplateId)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .mana(-1)
                .build();
    }

    private String old(ItemInfo item) {
        return old(new InventoryUpdate(List.of(item)));
    }

    private String old(ServerPacket packet) {
        return hex(packet.serialize(viewer, UnpooledByteBufAllocator.DEFAULT));
    }

    private List<String> bytes(ViewEvent event) {
        return mappers.serialize(event, viewer, UnpooledByteBufAllocator.DEFAULT).stream()
                .map(InventoryMappersTest::hex)
                .toList();
    }

    private static String hex(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
