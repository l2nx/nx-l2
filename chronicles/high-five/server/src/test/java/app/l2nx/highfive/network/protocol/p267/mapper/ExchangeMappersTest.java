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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.mechanics.options.EnchantOptions;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeItem;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SendTradeRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOtherAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOtherDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeOwnAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeStart;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TradeUpdate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ExchangeMappersTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int SWORD_ID = 20_000_070;
    private static final int ARROW_ID = 20_000_071;
    private static final int PLAYER = 0x1000_0002;
    private static final int PARTNER = 0x1000_0003;

    private final Map<Integer, ItemTemplate> templates = Map.of(
            SWORD_ID, new Weapon(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword"))),
            ARROW_ID, new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true))));
    private final ItemData items = mock(ItemData.class);
    private final EnchantItemOptionsData enchantOptions = mock(EnchantItemOptionsData.class);
    private final GameClient viewer = mock(GameClient.class);
    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new ExchangeMappers(items)));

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

    private Item sword() {
        final EnchantOptions options = new EnchantOptions(7);
        options.setOption((byte) 0, 101);
        when(enchantOptions.getOptions(SWORD_ID, 7)).thenReturn(options);
        when(enchantOptions.getOptions(any(Item.class)))
                .thenAnswer(call -> call.<Item>getArgument(0).getId() == SWORD_ID ? options : null);
        return Item.restoreCommitted(
                PLAYER,
                row(SWORD_ID, 1).toBuilder()
                        .enchantLevel(7)
                        .customType1(1)
                        .customType2(2)
                        .build(),
                0x9C41_3E80,
                List.of(ItemElemental.builder()
                        .element(Elementals.FIRE)
                        .value(150)
                        .build()));
    }

    private static Item arrows(long count) {
        return Item.restoreCommitted(PLAYER, row(ARROW_ID, count), null, List.of());
    }

    private static ItemRow row(int itemTemplateId, long count) {
        return ItemRow.builder()
                .objectId(0x1000_0001)
                .itemId(itemTemplateId)
                .count(count)
                .location(ItemLocation.INVENTORY)
                .mana(-1)
                .build();
    }

    // The packets of TradeList are the ones the client has been getting so far.
    @Test
    void offered_shouldWriteTheBytesOfTheOldWindow() {
        WorldLoopExtension.runInPass(() -> {
            final Item sword = sword();
            final TradeItem before = new TradeItem(sword, 1, 0);

            assertThat(bytes(new ItemOffered(ItemViews.of(sword), 0)))
                    .containsExactly(old(new TradeOwnAdd(before)), old(new TradeUpdate(holderOf(sword), before)));
            assertThat(bytes(new PartnerOfferedItem(ItemViews.of(sword))))
                    .containsExactly(old(new TradeOtherAdd(before)));
        });
    }

    @ParameterizedTest(name = "{0} of 10")
    @ValueSource(longs = {4, 10})
    void offered_shouldWriteTheBytesOfTheOldWindow_forAPartOfAStack(long count) {
        WorldLoopExtension.runInPass(() -> {
            final Item arrows = arrows(10);
            final TradeItem before = new TradeItem(arrows, count, 0);

            assertThat(bytes(new ItemOffered(
                            ItemViews.of(arrows).toBuilder().count(count).build(), 10 - count)))
                    .containsExactly(old(new TradeOwnAdd(before)), old(new TradeUpdate(holderOf(arrows), before)));
        });
    }

    @Test
    void opened_shouldWriteTheBytesOfTheOldWindow() {
        WorldLoopExtension.runInPass(() -> {
            final List<Item> bag = List.of(sword(), arrows(10));

            assertThat(bytes(new ExchangeOpened(
                            PARTNER, bag.stream().map(ItemViews::of).toList())))
                    .containsExactly(old(new TradeStart(
                            PARTNER, bag.stream().map(ItemInfo::new).toList())));
        });
    }

    @Test
    void window_shouldWriteTheBytesOfTheOldPackets() {
        assertThat(bytes(new ExchangeAsked(PARTNER))).containsExactly(old(new SendTradeRequest(PARTNER)));
        assertThat(bytes(new PartnerConfirmed())).containsExactly(old(TradeOtherDone.STATIC_PACKET));
        assertThat(bytes(new ExchangeClosed(true))).containsExactly(old(new TradeDone(1)));
        assertThat(bytes(new ExchangeClosed(false))).containsExactly(old(new TradeDone(0)));
    }

    private static Player holderOf(Item item) {
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemByObjectId(item.getObjectId())).thenReturn(item);
        final Player player = mock(Player.class);
        when(player.getInventory()).thenReturn(inventory);
        return player;
    }

    private String old(ServerPacket packet) {
        return hex(packet.serialize(viewer, UnpooledByteBufAllocator.DEFAULT));
    }

    private List<String> bytes(ViewEvent event) {
        return mappers.serialize(event, viewer, UnpooledByteBufAllocator.DEFAULT).stream()
                .map(ExchangeMappersTest::hex)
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
