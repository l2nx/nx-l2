/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** No real client confirms these frames: the layouts are those the client is known to read. */
class StorePacketsTest {
    private static final Item ARROWS =
            Item.builder().objectId(7).itemId(8).count(10).build();
    private static final StoreItem PRICED = new StoreItem(ARROWS, 5, 4);
    private static final OfferedItem OFFERED = new OfferedItem(ARROWS, 4);
    private static final String ITEM = itemHex();
    private static final String FIVE = "0500000000000000";
    private static final String FOUR = "0400000000000000";
    private static final String SEVENTY = "4600000000000000";
    private static final String ONE = "01000000";
    private static final String OWNER = "09000000";

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void serverPackets_shouldHaveTheLayoutOfTheClient(WirePacket packet, String expected) {
        assertThat(ByteBufUtil.hexDump(written(packet))).isEqualTo(expected);
    }

    static Stream<Arguments> serverPackets_shouldHaveTheLayoutOfTheClient() {
        return Stream.of(
                arguments(
                        new SPrivateStoreList(9, true, 70, List.of(PRICED)),
                        "a1" + OWNER + ONE + SEVENTY + "00000000" + ONE + ITEM + FIVE + FOUR),
                arguments(
                        new SPrivateStoreBuyList(9, 70, List.of(new SPrivateStoreBuyList.Row(ARROWS, 5, 4, 70))),
                        "be" + OWNER + SEVENTY + "00000000" + ONE + ITEM + ONE + FIVE + FOUR + SEVENTY),
                arguments(
                        new SPrivateStoreManageList.Header(9, false, 70, List.of(PRICED), 1),
                        "a0" + "01" + OWNER + "00000000" + SEVENTY + ONE + ITEM + FIVE + FOUR + ONE),
                arguments(new SPrivateStoreManageList.Page(List.of(OFFERED)), "a0" + "02" + ONE + ONE + ITEM + FOUR),
                arguments(
                        new SPrivateStoreBuyManageList.Header(9, 70, List.of(PRICED), 1),
                        "bd" + "01" + OWNER + SEVENTY + ONE + ITEM + FIVE + FOUR + "0a00000000000000" + ONE),
                arguments(new SPrivateStoreBuyManageList.Page(List.of(OFFERED)), "bd" + "02" + ONE + ONE + ITEM + FOUR),
                arguments(new SPrivateStoreSign(SPrivateStoreSign.Kind.SELL, 9, "A"), "a2" + OWNER + "41000000"),
                arguments(new SPrivateStoreSign(SPrivateStoreSign.Kind.BUY, 9, null), "bf" + OWNER + "0000"),
                arguments(
                        new SPrivateStoreSign(SPrivateStoreSign.Kind.PACKAGE_SELL, 9, "A"),
                        "fe8100" + OWNER + "41000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void clientPackets_shouldReadEveryRow(WirePacket packet, int length, Function<ByteBuf, WirePacket> decoder) {
        final ByteBuf frame = written(packet);

        assertThat(frame.readableBytes()).isEqualTo(length);
        assertThat(decoder.apply(frame.skipBytes(1))).isEqualTo(packet);
    }

    static Stream<Arguments> clientPackets_shouldReadEveryRow() {
        final int text = 2;
        return Stream.of(
                client(
                        new CPrivateStoreBuyListSend(
                                9,
                                List.of(
                                        new CPrivateStoreBuyListSend.Row(7, 2, 5),
                                        new CPrivateStoreBuyListSend.Row(8, 3, 6))),
                        1 + 4 + 4 + (2 * 20),
                        CPrivateStoreBuyListSend::decode),
                client(
                        new CPrivateStoreBuyBuyListSend(
                                9,
                                List.of(
                                        new CPrivateStoreBuyBuyListSend.Row(7, 17, 2, 5),
                                        new CPrivateStoreBuyBuyListSend.Row(8, 18, 3, 6))),
                        1 + 4 + 4 + (2 * (12 + 16 + 16 + 2)),
                        CPrivateStoreBuyBuyListSend::decode),
                client(
                        new CPrivateStoreListSet(
                                true,
                                List.of(new CPrivateStoreListSet.Row(7, 2, 5), new CPrivateStoreListSet.Row(8, 3, 6))),
                        1 + 4 + 4 + (2 * (20 + text)),
                        CPrivateStoreListSet::decode),
                client(
                        new CPrivateStoreBuyListSet(List.of(
                                new CPrivateStoreBuyListSet.Row(17, 5, 2, 5),
                                new CPrivateStoreBuyListSet.Row(18, 0, 3, 6))),
                        1 + 4 + (2 * (8 + 16 + 12 + 16 + 4 + 2 + 5 + text)),
                        CPrivateStoreBuyListSet::decode));
    }

    @Test
    void rows_shouldSkipSoulCrystals() {
        final ByteBuf body =
                Unpooled.buffer().writeIntLE(9).writeIntLE(1).writeIntLE(7).writeIntLE(17);
        body.writeZero(4).writeLongLE(2).writeLongLE(5).writeZero(16);
        body.writeByte(2).writeZero(8).writeByte(1).writeZero(4);

        assertThat(CPrivateStoreBuyBuyListSend.decode(body).rows())
                .containsExactly(new CPrivateStoreBuyBuyListSend.Row(7, 17, 2, 5));
    }

    @Test
    void rows_shouldBeRefused_whenTheFrameCannotHoldThem() {
        final ByteBuf body = Unpooled.buffer().writeIntLE(9).writeIntLE(Integer.MAX_VALUE);

        assertThatThrownBy(() -> CPrivateStoreBuyListSend.decode(body)).isInstanceOf(PacketDecodeException.class);
    }

    private static Arguments client(WirePacket packet, int length, Function<ByteBuf, WirePacket> decoder) {
        return arguments(packet, length, decoder);
    }

    private static String itemHex() {
        final ByteBuf out = Unpooled.buffer();
        ItemList.write(out, ARROWS);
        return ByteBufUtil.hexDump(out);
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
