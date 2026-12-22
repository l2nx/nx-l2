/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.trade.view.BuyListEditorShown;
import app.l2nx.highfive.trade.view.BuyListShown;
import app.l2nx.highfive.trade.view.PricedItem;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import app.l2nx.highfive.trade.view.SellListShown;
import app.l2nx.highfive.trade.view.StoreSignShown;
import app.l2nx.highfive.trade.view.WantedItem;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.wire.OfferedItem;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreBuyList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreBuyManageList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreManageList;
import app.l2nx.protocol.game.p557.wire.SPrivateStoreSign;
import app.l2nx.protocol.game.p557.wire.StoreItem;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StoreMappersTest {
    private static final int ARROW_ID = 20_000_071;
    private static final int OWNER = 9;

    private final ItemData templates = mock(ItemData.class);
    private final P557Items items = new P557Items(templates);
    private final ItemView arrows = ItemView.builder()
            .handle(7)
            .itemTemplateId(ARROW_ID)
            .count(10)
            .enchantOptions(List.of())
            .build();
    private Item shown;

    @BeforeEach
    void setUp() {
        when(templates.getTemplate(ARROW_ID))
                .thenReturn(new EtcItem(
                        new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true, "price", 2))));
        shown = items.item(arrows);
    }

    @Test
    void lists_shouldShowTheCustomerThePricesBesideThoseOfTheGame() {
        assertThat(packet(new SellListShown(OWNER, true, 70, List.of(new PricedItem(arrows, 5)))))
                .isEqualTo(new SPrivateStoreList(OWNER, true, 70, List.of(new StoreItem(shown, 5, 4))));
        assertThat(packet(new BuyListShown(OWNER, 70, List.of(new WantedItem(arrows, 5, 100)))))
                .isEqualTo(
                        new SPrivateStoreBuyList(OWNER, 70, List.of(new SPrivateStoreBuyList.Row(shown, 5, 4, 100))));
    }

    @Test
    void editors_shouldShowTheLastList_andThenWhatCanBeAdded() {
        final List<PricedItem> last = List.of(new PricedItem(arrows, 5));

        assertThat(packet(new SellListEditorShown(OWNER, true, 70, List.of(arrows, arrows), last)))
                .isEqualTo(List.of(
                        new SPrivateStoreManageList.Header(OWNER, true, 70, List.of(new StoreItem(shown, 5, 4)), 2),
                        new SPrivateStoreManageList.Page(
                                List.of(new OfferedItem(shown, 4), new OfferedItem(shown, 4)))));
        assertThat(packet(new BuyListEditorShown(OWNER, 70, List.of(arrows), last)))
                .isEqualTo(List.of(
                        new SPrivateStoreBuyManageList.Header(OWNER, 70, List.of(new StoreItem(shown, 5, 4)), 1),
                        new SPrivateStoreBuyManageList.Page(List.of(new OfferedItem(shown, 4)))));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"SELL, SELL", "PACKAGE_SELL, PACKAGE_SELL", "BUY, BUY"})
    void sign_shouldBeThatOfItsStore(PrivateStoreType kind, SPrivateStoreSign.Kind expected) {
        assertThat(packet(new StoreSignShown(OWNER, kind, "Cheap")))
                .isEqualTo(new SPrivateStoreSign(expected, OWNER, "Cheap"));
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(new StoreMappers(templates, items).rows(), event);
    }
}
