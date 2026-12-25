/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.trade.command.BuyFromStore;
import app.l2nx.highfive.trade.command.CloseStore;
import app.l2nx.highfive.trade.command.OpenBuyStore;
import app.l2nx.highfive.trade.command.OpenSellStore;
import app.l2nx.highfive.trade.command.SellToStore;
import app.l2nx.highfive.trade.command.WriteSign;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSend;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreBuyListSet;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreListSet;
import app.l2nx.protocol.game.p557.wire.CPrivateStoreSetMsg;
import io.netty.buffer.ByteBuf;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/** The bounds are those of the High Five client. */
public final class StoreDecoders {
    private static final int LONGEST_TITLE = 29;

    private StoreDecoders() {}

    public static Object buy(ByteBuf frame, GameConnection connection) {
        final CPrivateStoreBuyListSend packet = CPrivateStoreBuyListSend.decode(frame);
        check(packet.rows(), 1);
        return new BuyFromStore(
                packet.ownerId(),
                packet.rows().stream().map(StoreDecoders::purchase).toList());
    }

    public static Object sell(ByteBuf frame, GameConnection connection) {
        final CPrivateStoreBuyBuyListSend packet = CPrivateStoreBuyBuyListSend.decode(frame);
        check(packet.rows(), 1);
        return new SellToStore(
                packet.ownerId(),
                packet.rows().stream().map(StoreDecoders::sale).toList());
    }

    public static Object openSelling(ByteBuf frame, GameConnection connection) {
        final CPrivateStoreListSet packet = CPrivateStoreListSet.decode(frame);
        check(packet.rows(), 0);
        return new OpenSellStore(
                packet.soldAsAWhole(),
                packet.rows().stream().map(StoreDecoders::onSale).toList());
    }

    /** What else the client says about a row, its enchant among it, a store does not keep. */
    public static Object openBuying(ByteBuf frame, GameConnection connection) {
        final CPrivateStoreBuyListSet packet = CPrivateStoreBuyListSet.decode(frame);
        check(packet.rows(), 0);
        return new OpenBuyStore(
                packet.rows().stream().map(StoreDecoders::askedFor).toList());
    }

    public static Object close(ByteBuf frame, GameConnection connection) {
        return new CloseStore();
    }

    public static Object signOfSelling(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.SELL, frame);
    }

    public static Object signOfPackage(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.PACKAGE_SELL, frame);
    }

    public static Object signOfBuying(ByteBuf frame, GameConnection connection) {
        return sign(PrivateStoreType.BUY, frame);
    }

    private static WriteSign sign(PrivateStoreType kind, ByteBuf frame) {
        final String title = CPrivateStoreSetMsg.decode(frame).title();
        if (title.length() > LONGEST_TITLE) {
            throw new PacketDecodeException("A title of " + title.length() + " characters");
        }
        return new WriteSign(kind, StringUtils.trimToNull(title));
    }

    private static BuyFromStore.Row purchase(CPrivateStoreBuyListSend.Row row) {
        check(row.objectId(), row.count(), row.price());
        return new BuyFromStore.Row(row.objectId(), row.count(), row.price());
    }

    private static SellToStore.Row sale(CPrivateStoreBuyBuyListSend.Row row) {
        check(row.objectId(), row.count(), row.price());
        return new SellToStore.Row(row.objectId(), row.itemId(), row.count(), row.price());
    }

    private static OpenSellStore.Row onSale(CPrivateStoreListSet.Row row) {
        check(row.objectId(), row.count(), row.price());
        return new OpenSellStore.Row(row.objectId(), row.count(), row.price());
    }

    private static OpenBuyStore.Row askedFor(CPrivateStoreBuyListSet.Row row) {
        check(row.itemId(), row.count(), row.price());
        return new OpenBuyStore.Row(row.itemId(), row.count(), row.price());
    }

    private static void check(List<?> rows, int fewest) {
        if ((rows.size() < fewest)
                || (rows.size() > GameSettings.INVENTORY.get().slots().most())) {
            throw new PacketDecodeException("A store list with " + rows.size() + " rows");
        }
    }

    private static void check(int item, long count, long price) {
        if ((item < 1) || (count < 1) || (price < 0)) {
            throw new PacketDecodeException(count + " of the item " + item + " for " + price);
        }
    }
}
