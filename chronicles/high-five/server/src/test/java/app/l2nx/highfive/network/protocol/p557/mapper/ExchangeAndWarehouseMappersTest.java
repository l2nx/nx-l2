/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeConfirmed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.FreightReceiversShown.Receiver;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SEnchantResult;
import app.l2nx.protocol.game.p557.wire.SGmViewWarehouseWithdrawList;
import app.l2nx.protocol.game.p557.wire.SPackageSendableList;
import app.l2nx.protocol.game.p557.wire.SPackageToList;
import app.l2nx.protocol.game.p557.wire.STradeAdd;
import app.l2nx.protocol.game.p557.wire.STradeDone;
import app.l2nx.protocol.game.p557.wire.STradePressOk;
import app.l2nx.protocol.game.p557.wire.STradeRequest;
import app.l2nx.protocol.game.p557.wire.STradeStart;
import app.l2nx.protocol.game.p557.wire.STradeUpdate;
import app.l2nx.protocol.game.p557.wire.SWarehouseDepositList;
import app.l2nx.protocol.game.p557.wire.SWarehouseWithdrawList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ExchangeAndWarehouseMappersTest {
    private static final int PARTNER = 0x1000_0003;

    // Without templates an item is shown as its bare id, which is enough here.
    private final P557Items items = new P557Items(mock(ItemData.class));
    private final List<ViewMapping<?>> exchange = new ExchangeMappers(items).rows();
    private final List<ViewMapping<?>> warehouse = new WarehouseMappers(items).rows();
    private final ItemView arrows = ItemView.builder()
            .handle(7)
            .itemTemplateId(17)
            .count(4)
            .enchantOptions(List.of())
            .build();
    private final Item shown = items.item(arrows);

    @Test
    void inspectedWarehouse_shouldBeAHeaderAndAPage() {
        assertThat(Rows.packet(warehouse, new WarehouseInspected("Al", 70, List.of(arrows))))
                .isEqualTo(List.of(
                        new SGmViewWarehouseWithdrawList.Header("Al", 70, 1),
                        new SGmViewWarehouseWithdrawList.Page(List.of(shown))));
    }

    @Test
    void asked_shouldTellTheLevel() {
        assertThat(Rows.packet(exchange, new ExchangeAsked(PARTNER, 85))).isEqualTo(new STradeRequest(PARTNER, 85));
    }

    @Test
    void opened_shouldShowThePartner_andThenTheItems() {
        final ExchangeOpened.Partner partner = ExchangeOpened.Partner.builder()
                .handle(PARTNER)
                .level(85)
                .clanMate(true)
                .build();

        assertThat(Rows.packet(exchange, new ExchangeOpened(partner, List.of(arrows))))
                .isEqualTo(List.of(
                        STradeStart.Header.builder()
                                .objectId(PARTNER)
                                .level(85)
                                .clanMate(true)
                                .build(),
                        new STradeStart.Page(List.of(shown))));
    }

    @ParameterizedTest(name = "{0} left")
    @ValueSource(longs = {0, 6})
    void offered_shouldAddTheItem_andTellWhatIsLeft(long left) {
        final Item rest = shown.toBuilder().count(left).build();

        assertThat(Rows.packet(exchange, new ItemOffered(arrows, left)))
                .isEqualTo(List.of(
                        new STradeAdd(STradeAdd.Half.OWN, STradeAdd.Part.HEADER, shown),
                        new STradeAdd(STradeAdd.Half.OWN, STradeAdd.Part.PAGE, shown),
                        new STradeUpdate.Header(),
                        new STradeUpdate.Page(rest, left == 0)));
    }

    @Test
    void partner_shouldBeShownInItsHalfOfTheWindow() {
        assertThat(Rows.packet(exchange, new PartnerOfferedItem(arrows)))
                .isEqualTo(List.of(
                        new STradeAdd(STradeAdd.Half.PARTNER, STradeAdd.Part.HEADER, shown),
                        new STradeAdd(STradeAdd.Half.PARTNER, STradeAdd.Part.PAGE, shown)));
        assertThat(Rows.packet(exchange, new PartnerConfirmed())).isEqualTo(new STradePressOk(STradeAdd.Half.PARTNER));
    }

    @Test
    void own_shouldBeShownInItsHalfOfTheWindow_whenConfirmed() {
        assertThat(Rows.packet(exchange, new ExchangeConfirmed())).isEqualTo(new STradePressOk(STradeAdd.Half.OWN));
        assertThat(Rows.packet(exchange, new ExchangeClosed(true))).isEqualTo(new STradeDone(true));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"OWN, 1, 1", "CLAN, 4, 2", "FREIGHT, 1, 1"})
    void warehouse_shouldNameItself_andShowTheItems(WarehouseKind kind, int deposit, int withdrawal) {
        assertThat(packet(new DepositShown(kind, 70, List.of(arrows))))
                .isEqualTo(List.of(
                        new SWarehouseDepositList.Header(deposit, 70, 1),
                        new SWarehouseDepositList.Page(deposit, List.of(shown))));
        assertThat(packet(new WithdrawalShown(kind, 70, 12, List.of(arrows))))
                .isEqualTo(List.of(
                        new SWarehouseWithdrawList.Header(withdrawal, 70, 12, 1),
                        new SWarehouseWithdrawList.Page(12, List.of(shown))));
    }

    @Test
    void freight_shouldNameTheCharacters_andWhatMayGoToTheChosenOne() {
        assertThat(packet(new FreightReceiversShown(List.of(new Receiver(7, "Al")))))
                .isEqualTo(new SPackageToList(List.of(new SPackageToList.Receiver(7, "Al"))));
        assertThat(packet(new SendableFreightShown(7, 70, List.of(arrows))))
                .isEqualTo(List.of(
                        new SPackageSendableList.Header(7, 70, 1), new SPackageSendableList.Page(List.of(shown))));
    }

    @Test
    void enchant_shouldBeCancelled() {
        assertThat(Rows.packet(new EnchantMappers().rows(), new ScrollEnchantCancelled()))
                .isEqualTo(SEnchantResult.builder()
                        .result(SEnchantResult.CANCELLED)
                        .build());
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(warehouse, event);
    }
}
