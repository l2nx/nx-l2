/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreOpener;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.trade.command.OpenSellStore;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Deals with a private store as both High Five clients see them: the bytes sent and every byte received, in order. */
@ResourceLock("GameSettings.ITEM")
class StoreTranscriptTest extends TranscriptOfTwoClients {
    StoreTranscriptTest() {
        super(
                List.of(StoreOpener.class, OpenSellStore.class, Duels.class),
                items -> List.of(new StoreMappers(items), new ActionMappers()));
    }

    private void sells(PrivateStoreType type, long price) {
        WorldLoopExtension.runInPass(() -> {
            StoreLists.sellListOf(seller.player).setSoldAsAWhole(type == PrivateStoreType.PACKAGE_SELL);
            StoreTestObjects.putOnSale(seller.player, held.get(0), 1, price);
            StoreTestObjects.putOnSale(seller.player, held.get(1), 10, 2);
            PrivateStores.open(seller.player, type);
            StoreLists.shownTo(buyer.player, seller.player);
        });
    }

    private void buys(long price) {
        WorldLoopExtension.runInPass(() -> {
            StoreTestObjects.askFor(buyer.player, sword.getId(), 1, price);
            PrivateStores.open(buyer.player, PrivateStoreType.BUY);
        });
    }

    private static String hex(long value, int bytes) {
        final StringBuilder hex = new StringBuilder();
        for (int i = 0; i < bytes; i++) {
            hex.append(String.format("%02x", (value >>> (8 * i)) & 0xFF));
        }
        return hex.toString();
    }

    /** Pairs of count and price for each handle. */
    private static String purchase(long... rows) {
        final StringBuilder packet = new StringBuilder("83" + hex(SELLER, 4) + hex(rows.length / 3, 4));
        for (int i = 0; i < rows.length; i += 3) {
            packet.append(hex(rows[i], 4)).append(hex(rows[i + 1], 8)).append(hex(rows[i + 2], 8));
        }
        return packet.toString();
    }

    private String sale(long price) {
        return "9f" + hex(BUYER, 4) + hex(1, 4) + hex(SWORD, 4) + hex(sword.getId(), 4) + hex(0, 4) + hex(1, 8)
                + hex(price, 8);
    }

    @Test
    void purchase_shouldShowBothClientsTheRecordedBytes() {
        sells(PrivateStoreType.SELL, 100);
        buyer.sends(purchase(SWORD, 1, 100, ARROWS, 4, 2));

        assertThat(transcript)
                .containsExactly(
                        "Buyer sends "
                                + "83010000100200000011000010010000000000000064000000000000001200001004000000000000"
                                + "000200000000000000",
                        "Seller gets 627a0100000200000000000000420075007900650072000000030000003c2d3101",
                        "Buyer gets 622f0200000200000000000000530065006c006c00650072000000030000003c2d3101",
                        "Seller gets "
                                + "627c0100000300000000000000420075007900650072000000030000003d2d310106000000040000"
                                + "0000000000",
                        "Buyer gets "
                                + "62310200000300000000000000530065006c006c00650072000000030000003d2d31010600000004"
                                + "00000000000000");
    }

    @Test
    void purchaseOfAPackage_shouldShowBothClientsTheRecordedBytes_andCloseTheStore() {
        sells(PrivateStoreType.PACKAGE_SELL, 100);
        buyer.sends(purchase(SWORD, 1, 100, ARROWS, 10, 2));

        assertThat(transcript)
                .containsExactly(
                        "Buyer sends "
                                + "8301000010020000001100001001000000000000006400000000000000120000100a000000000000"
                                + "000200000000000000",
                        "Seller gets 627a0100000200000000000000420075007900650072000000030000003c2d3101",
                        "Buyer gets 622f0200000200000000000000530065006c006c00650072000000030000003c2d3101",
                        "Seller gets "
                                + "627c0100000300000000000000420075007900650072000000030000003d2d3101060000000a0000"
                                + "0000000000",
                        "Buyer gets "
                                + "62310200000300000000000000530065006c006c00650072000000030000003d2d3101060000000a"
                                + "00000000000000",
                        "Seller shows itself anew");
    }

    @Test
    void purchase_shouldShowTheRecordedBytes_whenTheAdenaIsShort() {
        sells(PrivateStoreType.SELL, 501);
        buyer.sends(purchase(SWORD, 1, 501));

        assertThat(transcript)
                .containsExactly(
                        "Buyer sends 830100001001000000110000100100000000000000f501000000000000",
                        "Buyer gets 621701000000000000",
                        "Buyer gets 1f",
                        "Buyer gets a10100001000000000f40100000000000002000000110000103c2d31010000000001000000000"
                                + "00000050000000000000000000000000000000000fffffffff1d8fffffeff000000000000000000000000000"
                                + "0000000000000f5010000000000003200000000000000120000103d2d3101000000000a00000000000000050"
                                + "000000000000000000000000000000000fffffffff1d8fffffeff00000000000000000000000000000000000"
                                + "0000002000000000000003200000000000000");
    }

    @Test
    void sale_shouldShowBothClientsTheRecordedBytes() {
        buys(300);
        seller.sends(sale(300));

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 9f0200001001000000110000103c2d31010000000001000000000000002c01000000000000",
                        "Seller gets 627a0100000200000000000000420075007900650072000000030000003c2d3101",
                        "Buyer gets 622f0200000200000000000000530065006c006c00650072000000030000003c2d3101",
                        "Buyer shows itself anew");
    }
}
