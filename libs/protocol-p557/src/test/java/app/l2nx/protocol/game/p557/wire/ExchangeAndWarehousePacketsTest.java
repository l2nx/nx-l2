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

/** No capture has these frames: the layouts are those the client is known to read. */
class ExchangeAndWarehousePacketsTest {
    private static final Item ARROWS =
            Item.builder().objectId(7).itemId(8).count(10).build();
    private static final String ITEM = itemHex();

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void serverPackets_shouldHaveTheLayoutOfTheClient(WirePacket packet, String expected) {
        assertThat(hex(packet)).isEqualTo(expected);
    }

    static Stream<Arguments> serverPackets_shouldHaveTheLayoutOfTheClient() {
        final List<Item> items = List.of(ARROWS);
        return Stream.of(
                arguments(new STradeRequest(7, 85), "70" + "07000000" + "55000000"),
                arguments(header(true, false, false), "14" + "01" + "07000000" + "01" + "55"),
                arguments(header(false, true, false), "14" + "01" + "07000000" + "02" + "55"),
                arguments(header(false, false, true), "14" + "01" + "07000000" + "08" + "55"),
                arguments(new STradeStart.Page(items), "14" + "02" + "01000000" + "01000000" + ITEM),
                arguments(
                        new STradeAdd(STradeAdd.Half.OWN, STradeAdd.Part.HEADER, ARROWS),
                        "1a" + "01" + "01000000" + ITEM),
                arguments(
                        new STradeAdd(STradeAdd.Half.PARTNER, STradeAdd.Part.PAGE, ARROWS),
                        "1b" + "02" + "01000000" + "01000000" + ITEM),
                arguments(new STradeUpdate.Header(), "81" + "01" + "01000000"),
                arguments(new STradeUpdate.Page(ARROWS, false), "81" + "02" + "01000000" + "01000000" + "0300" + ITEM),
                arguments(new STradeUpdate.Page(ARROWS, true), "81" + "02" + "01000000" + "01000000" + "0200" + ITEM),
                arguments(new STradePressOk(STradeAdd.Half.OWN), "53"),
                arguments(new STradePressOk(STradeAdd.Half.PARTNER), "82"),
                arguments(new STradeDone(true), "1c" + "01000000"),
                arguments(
                        new SWarehouseDepositList.Header(SWarehouseDepositList.CLAN, 70, 1),
                        "41" + "01" + "0400" + "4600000000000000" + "00000000" + "01000000"),
                arguments(
                        new SWarehouseDepositList.Page(SWarehouseDepositList.CLAN, items),
                        "41" + "02" + "04000000" + "01000000" + ITEM + "07000000"),
                arguments(
                        new SWarehouseWithdrawList.Header(SWarehouseWithdrawList.CLAN, 70, 12, 1),
                        "42" + "01" + "0200" + "4600000000000000" + "0c000000" + "01000000"),
                arguments(
                        new SWarehouseWithdrawList.Page(12, items),
                        "42" + "02" + "0000" + "0c000000" + "01000000" + ITEM + "07000000" + "00".repeat(8)),
                arguments(
                        new SPackageToList(List.of(new SPackageToList.Receiver(7, "A"))),
                        "c8" + "01000000" + "07000000" + "41000000"),
                // A guess: no description of this page is known.
                arguments(
                        new SPackageSendableList.Header(7, 70, 1),
                        "d2" + "01" + "07000000" + "4600000000000000" + "01000000"),
                arguments(
                        new SPackageSendableList.Page(items),
                        "d2" + "02" + "01000000" + "01000000" + ITEM + "07000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void clientPackets_shouldReadWhatTheClientSends(
            WirePacket packet, String expected, Function<ByteBuf, WirePacket> decoder) {
        assertThat(hex(packet)).isEqualTo(expected);
        assertThat(decoder.apply(written(packet).skipBytes(1))).isEqualTo(packet);
    }

    static Stream<Arguments> clientPackets_shouldReadWhatTheClientSends() {
        final List<WarehouseItem> items = List.of(new WarehouseItem(7, 2));
        final String listed = "01000000" + "07000000" + "0200000000000000";
        return Stream.of(
                client(new CTradeRequest(7), "1a" + "07000000", CTradeRequest::decode),
                client(new CTradeStart(true), "55" + "01000000", CTradeStart::decode),
                client(new CTradeAdd(1, 7, 2), "1b" + "01000000" + "07000000" + "0200000000000000", CTradeAdd::decode),
                client(new CTradeDone(false), "1c" + "00000000", CTradeDone::decode),
                client(new CWarehouseDepositList(items), "3b" + listed, CWarehouseDepositList::decode),
                client(new CWarehouseWithdrawList(items), "3c" + listed, CWarehouseWithdrawList::decode),
                client(new CPackageSend(9, items), "a8" + "09000000" + listed, CPackageSend::decode));
    }

    @Test
    void warehouse_shouldRefuseMoreItemsThanTheFrameHolds() {
        final ByteBuf body = Unpooled.buffer().writeIntLE(Integer.MAX_VALUE);

        assertThatThrownBy(() -> CWarehouseDepositList.decode(body)).isInstanceOf(PacketDecodeException.class);
    }

    private static Arguments client(WirePacket packet, String expected, Function<ByteBuf, WirePacket> decoder) {
        return arguments(packet, expected, decoder);
    }

    private static STradeStart.Header header(boolean friend, boolean clanMate, boolean ally) {
        return STradeStart.Header.builder()
                .objectId(7)
                .level(85)
                .friend(friend)
                .clanMate(clanMate)
                .ally(ally)
                .build();
    }

    private static String itemHex() {
        final ByteBuf out = Unpooled.buffer();
        ItemList.write(out, ARROWS);
        return ByteBufUtil.hexDump(out);
    }

    private static String hex(WirePacket packet) {
        return ByteBufUtil.hexDump(written(packet));
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
