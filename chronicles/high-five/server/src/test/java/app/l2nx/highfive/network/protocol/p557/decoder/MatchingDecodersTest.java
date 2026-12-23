/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.command.ChangePartyRoom;
import app.l2nx.highfive.matching.command.EnterAnyPartyRoom;
import app.l2nx.highfive.matching.command.EnterPartyRoom;
import app.l2nx.highfive.matching.command.ListPartyRooms;
import app.l2nx.highfive.matching.command.ListPartySeekers;
import app.l2nx.highfive.matching.command.OpenPartyRoom;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MatchingDecodersTest {
    @Test
    void manage_shouldOpenOrChangeARoom_ofNoMoreThanTheClientOffers() {
        final RoomSettings expected = RoomSettings.builder()
                .title("A")
                .lootType(1)
                .minLevel(20)
                .maxLevel(30)
                .maxMembers(12)
                .build();

        assertThat(MatchingDecoders.manage(body("0000000010270000140000001e0000000100000041000000"), null))
                .isEqualTo(new OpenPartyRoom(expected));
        assertThat(MatchingDecoders.manage(body("0700000010270000140000001e0000000100000041000000"), null))
                .isEqualTo(new ChangePartyRoom(7, expected));
    }

    @Test
    void enter_shouldNameTheRoom_orHowToFindOne() {
        assertThat(MatchingDecoders.enter(body("0700000000000000000000000000000000000000"), null))
                .isEqualTo(new EnterPartyRoom(7));
        assertThat(MatchingDecoders.enter(body("ffffffffffffffff010000000100000001000000"), null))
                .isEqualTo(new EnterAnyPartyRoom(new RoomSearch(RoomSearch.EVERYWHERE, true)));
    }

    @Test
    void lists_shouldNameThePage() {
        assertThat(MatchingDecoders.listRooms(body("020000000500000000000000"), null))
                .isEqualTo(new ListPartyRooms(2, new RoomSearch(5, false)));
        assertThat(MatchingDecoders.listSeekers(body("01000000140000001e000000000000000000"), null))
                .isEqualTo(ListPartySeekers.builder()
                        .page(1)
                        .minLevel(20)
                        .maxLevel(30)
                        .classIds(Set.of())
                        .build());
        assertThat(MatchingDecoders.listSeekers(body("01000000140000001e00000002000000580000005900000042000000"), null))
                .isEqualTo(ListPartySeekers.builder()
                        .page(1)
                        .minLevel(20)
                        .maxLevel(30)
                        .classIds(Set.of(88, 89))
                        .name("B")
                        .build());
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
