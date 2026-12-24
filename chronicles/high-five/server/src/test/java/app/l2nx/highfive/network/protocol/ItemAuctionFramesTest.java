/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown.Next;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** An item differs between the clients, all around it does not. */
class ItemAuctionFramesTest {
    private static final ItemView ITEM = ItemView.builder()
            .handle(9)
            .itemTemplateId(8)
            .count(1)
            .enchantOptions(List.of())
            .build();
    private static final ItemAuctionShown ALONE =
            new ItemAuctionShown(7, false, 100, Duration.ofSeconds(5), ITEM, null);
    private static final ItemAuctionShown FOLLOWED = ALONE.toBuilder()
            .refreshed(true)
            .next(new Next(200, Instant.ofEpochSecond(9), ITEM))
            .build();

    private static final String BODY = "07000000" + "6400000000000000" + "05000000";
    private static final String NEXT = "c800000000000000" + "09000000";

    private static void assertFrames(String opened, String followed, String opcode) {
        assertThat(opened).startsWith(opcode + "01" + BODY);
        final String item = opened.substring((opcode + "01" + BODY).length());
        assertThat(item).isNotEmpty();
        assertThat(followed).isEqualTo(opcode + "00" + BODY + item + NEXT + item);
    }

    @Test
    void auction_shouldHaveTheSameFrameInBothClients() {
        assertFrames(P267Frames.of(ALONE), P267Frames.of(FOLLOWED), "fe6800");
        assertFrames(P557Frames.of(ALONE), P557Frames.of(FOLLOWED), "fe6900");
    }

    /** As the packet of High Five wrote it, from the handle to the options of the enchant. */
    @Test
    void item_shouldStayAsItWas_inP267() {
        assertThat(P267Frames.of(ALONE))
                .endsWith("09000000" + "08000000" + "00000000" + "0100000000000000" + "0000" + "0000" + "0000"
                        + "80000000" + "0000" + "0000" + "00000000" + "ffffffff" + "f1d8ffff" + "feff" + "0000"
                        + "0000".repeat(6) + "0000".repeat(3));
    }
}
