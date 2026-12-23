/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.inventory.view.AutoShotsSwitched;
import app.l2nx.highfive.inventory.view.GroupReuseShown;
import app.l2nx.highfive.inventory.view.LinkedItemShown;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.InventoryChanged;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.item.view.InventoryTotals;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
            final Item sword = item(row(SWORD_ID).toBuilder()
                    .enchantLevel(7)
                    .customType1(1)
                    .customType2(2)
                    .mana(30)
                    .expiresAt(Instant.parse("2027-01-15T09:00:00Z"))
                    .augmentationId(0x9C41_3E80)
                    .elementals(Set.of(ItemElemental.builder()
                            .element(Elementals.FIRE)
                            .value(150)
                            .build()))
                    .build());

            assertThat(bytes(changed(new Change(Kind.MODIFIED, ItemViews.of(sword)))))
                    .containsExactly(old(new ItemInfo(sword, 2)), LOAD_SHOWN);
        });
    }

    @Test
    void linkedItem_shouldBeWrittenAsAnItemOfTheList() {
        WorldLoopExtension.runInPass(() -> {
            final ItemView mail =
                    ItemViews.of(item(row(MAIL_ID).toBuilder().locationSlot(6).build()));

            assertThat(bytes(new LinkedItemShown(mail)))
                    .containsExactly("fe6c00" + "01000010" + "482d3101" + "06000000" + "0100000000000000" + "0100"
                            + "0000" + "0000" + "00000000" + "0000" + "0000" + "00000000" + "ffffffff" + "f1d8ffff"
                            + "feff" + "0000" + "000000000000000000000000" + "000000000000");
        });
    }

    @Test
    void groupReuse_shouldCountInSeconds() {
        assertThat(bytes(new GroupReuseShown(1539, 8, Duration.ofMillis(9_900), Duration.ofSeconds(15))))
                .containsExactly("fe" + "4a00" + "03060000" + "08000000" + "09000000" + "0f000000");
    }

    @Test
    void autoShots_shouldNameTheShotAndWhetherItIsInUse() {
        assertThat(bytes(new AutoShotsSwitched(1835, true))).containsExactly("fe" + "0c00" + "2b070000" + "01000000");
        assertThat(bytes(new AutoShotsSwitched(1835, false))).containsExactly("fe" + "0c00" + "2b070000" + "00000000");
    }

    @Test
    void changed_shouldTakeAWornItemOffBeforeItIsGone() {
        WorldLoopExtension.runInPass(() -> {
            final ItemView worn = ItemViews.of(item(row(SWORD_ID))).toBuilder()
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
    void shown_shouldWriteTheItemsAndTheQuestItemsAsTwoLists() {
        WorldLoopExtension.runInPass(() -> {
            final Item seal = item(row(QUEST_ITEM_ID));
            final Item mail = item(row(MAIL_ID).toBuilder()
                    .location(ItemLocation.PAPERDOLL)
                    .locationSlot(6)
                    .expiresAt(Instant.EPOCH.plusSeconds(1))
                    .elementals(Set.of(ItemElemental.builder()
                            .element(Elementals.HOLY)
                            .value(60)
                            .build()))
                    .build());
            final List<Item> bag = List.of(seal, mail);
            final List<String> actual = bytes(new InventoryShown(
                    PLAYER,
                    bag.stream().map(ItemViews::of).toList(),
                    TOTALS,
                    true,
                    new InventoryShown.Block(true, List.of(MAIL_ID))));

            // As the packets of the two lists wrote them.
            assertThat(actual)
                    .containsExactly(
                            "110100010001000010482d3101060000000100000000000000010000000100000000000000000000"
                                    + "000000ffffffff4158a496feff000000000000000000003c000000000000000000010001482d3101",
                            "fec600010001000010472d3101000000000100000000000000030000000000000000000000000000"
                                    + "000000fffffffff1d8fffffeff0000000000000000000000000000000000000000010001482d3101");
        });
    }

    private static InventoryChanged changed(Change change) {
        return new InventoryChanged(PLAYER, List.of(change), TOTALS);
    }

    private static Item item(ItemRow row) {
        return Item.restore(0x1000_0001, row, 1);
    }

    private static ItemRow row(int itemTemplateId) {
        return ItemRow.builder()
                .ownerId(PLAYER)
                .itemTemplateId(itemTemplateId)
                .count(1)
                .location(ItemLocation.INVENTORY)
                .mana(-1)
                .build();
    }

    private String old(ItemInfo item) {
        return hex(new InventoryUpdate(List.of(item)).serialize(viewer, UnpooledByteBufAllocator.DEFAULT));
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
