/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.exchange.command.OfferItem;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** A whole exchange as two High Five clients see it: the bytes they send and every byte they get, in order. */
@ResourceLock("GameSettings.ITEM")
class ExchangeTranscriptTest extends TranscriptOfTwoClients {
    private static final String ACCEPT = "55" + "01000000";
    private static final String DENY = "55" + "00000000";
    private static final String CONFIRM = "1c" + "01000000";
    private static final String CANCEL = "1c" + "00000000";

    ExchangeTranscriptTest() {
        super(List.of(OfferItem.class), items -> List.of(new ExchangeMappers(items), new ActionMappers()));
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_untilBothHaveConfirmed() {
        seller.sends("1a" + "02000010");
        buyer.sends(ACCEPT);
        seller.sends("1b" + "02000010" + "11000010" + "0100000000000000");
        seller.sends("1b" + "02000010" + "12000010" + "0400000000000000");
        buyer.sends("1b" + "01000010" + "13000010" + "c800000000000000");
        seller.sends(CONFIRM);
        buyer.sends("1b" + "01000010" + "13000010" + "0100000000000000");
        buyer.sends(CONFIRM);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5501000000",
                        "Seller gets 6278000000010000000c000000420075007900650072000000",
                        "Seller gets " + "14020000100200"
                                + "110000103c2d3101000000000100000000000000050000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000120000103d2d3101"
                                + "000000000a00000000000000050000000000000000000000000000000000fffffffff1d8ffff"
                                + "feff0000000000000000000000000000000000000000",
                        "Buyer gets 6278000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets " + "14010000100100"
                                + "130000103900000000000000f401000000000000040000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000",
                        "Seller sends 1b02000010110000100100000000000000",
                        "Seller gets " + "1a010004001100"
                                + "00103c2d310101000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller gets " + "81010002000400"
                                + "110000103c2d310101000000000000000500000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Buyer gets " + "1b010004001100"
                                + "00103c2d310101000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller sends 1b02000010120000100400000000000000",
                        "Seller gets " + "1a010004001200"
                                + "00103d2d310104000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller gets " + "81010003000400"
                                + "120000103d2d310104000000000000000500000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Buyer gets " + "1b010004001200"
                                + "00103d2d310104000000000000000500000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Buyer sends 1b0100001013000010c800000000000000",
                        "Buyer gets " + "1a010004001300"
                                + "001039000000c8000000000000000400000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Buyer gets " + "81010003000400"
                                + "1300001039000000c8000000000000000400000000000000000000000000feff000000000000"
                                + "0000000000000000000000000000",
                        "Seller gets " + "1b010004001300"
                                + "001039000000c8000000000000000400000000000000000000000000feff0000000000000000"
                                + "000000000000000000000000",
                        "Seller sends 1c01000000",
                        "Buyer gets 6279000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets 82",
                        "Buyer sends 1b01000010130000100100000000000000",
                        "Buyer gets 627a00000000000000",
                        "Buyer sends 1c01000000",
                        "Buyer gets the whole inventory",
                        "Seller gets the whole inventory",
                        "Seller gets 1c01000000",
                        "Buyer gets 1c01000000",
                        "Buyer gets 627b00000000000000",
                        "Seller gets 627b00000000000000");
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_whenOneCancels() {
        seller.sends("1a" + "02000010");
        buyer.sends(ACCEPT);
        buyer.sends(CANCEL);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5501000000",
                        "Seller gets 6278000000010000000c000000420075007900650072000000",
                        "Seller gets " + "14020000100200"
                                + "110000103c2d3101000000000100000000000000050000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000120000103d2d3101"
                                + "000000000a00000000000000050000000000000000000000000000000000fffffffff1d8ffff"
                                + "feff0000000000000000000000000000000000000000",
                        "Buyer gets 6278000000010000000c000000530065006c006c00650072000000",
                        "Buyer gets " + "14010000100100"
                                + "130000103900000000000000f401000000000000040000000000000000000000000000000000"
                                + "fffffffff1d8fffffeff0000000000000000000000000000000000000000",
                        "Buyer sends 1c00000000",
                        "Seller gets 1c00000000",
                        "Buyer gets 1c00000000",
                        "Buyer gets 627c000000010000000c000000420075007900650072000000",
                        "Seller gets 627c000000010000000c000000420075007900650072000000");
    }

    @Test
    void exchange_shouldShowBothClientsTheRecordedBytes_whenTheRequestIsDenied() {
        seller.sends("1a" + "02000010");
        buyer.sends(DENY);

        assertThat(transcript)
                .containsExactly(
                        "Seller sends 1a02000010",
                        "Buyer gets 7001000010",
                        "Seller gets 6276000000010000000c000000420075007900650072000000",
                        "Buyer sends 5500000000",
                        "Seller gets 6277000000010000000c000000420075007900650072000000");
    }
}
