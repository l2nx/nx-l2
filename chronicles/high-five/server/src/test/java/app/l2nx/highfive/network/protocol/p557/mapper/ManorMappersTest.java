/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.Weapons;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.protocol.game.p557.wire.SBuyListSeed;
import java.util.List;
import org.junit.jupiter.api.Test;

class ManorMappersTest {
    private static final SeedsForSaleShown SEEDS =
            new SeedsForSaleShown(1_000, 3, List.of(new SeedsForSaleShown.Offer(81, 4, 50)));

    /** An item differs between the clients, all around it does not. */
    @Test
    void seedsForSale_shouldHaveItemsAsInTheOtherLists() {
        final P557Items items = new P557Items(Weapons.ONE);

        assertThat(Rows.packet(new ManorMappers(items).rows(), SEEDS))
                .isEqualTo(new SBuyListSeed(
                        1_000,
                        3,
                        List.of(new SBuyListSeed.Product(
                                items.item(ItemView.builder()
                                        .handle(81)
                                        .itemTemplateId(81)
                                        .count(4)
                                        .enchantOptions(List.of())
                                        .build()),
                                50))));
        assertThat(P557Frames.of(SEEDS))
                .startsWith("e9e803000000000000" + "00000000" + "03000000" + "0100")
                .endsWith("3200000000000000");
    }

    @Test
    void seedsForSale_shouldStayAsTheyWere_inP267() {
        assertThat(P267Frames.of(SEEDS))
                .isEqualTo("e9e80300000000000003000000" + "0100"
                        + "5100000051000000" + "00000000" + "0400000000000000" + "0500" + "0000" + "0000" + "00000000"
                        + "0000" + "0000" + "00000000" + "ffffffff" + "f1d8ffff" + "00000000" + "0000".repeat(6)
                        + "0000".repeat(3) + "3200000000000000");
    }
}
