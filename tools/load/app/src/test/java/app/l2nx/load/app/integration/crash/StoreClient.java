/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.StoreLine;
import app.l2nx.load.app.integration.crash.model.StoreList;
import app.l2nx.load.bot.intent.CreateCharacter;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A client that keeps a private store and trades with those of others; used on the event loop. */
class StoreClient extends MailClient {
    private static final int LOGOUT = 0x00;
    private static final int SELL = 0x31;
    private static final int BUY = 0x9A;
    private static final int BUY_FROM_STORE = 0x83;
    private static final int SELL_TO_STORE = 0x9F;
    private static final int STOP_SELLING = 0x96;
    private static final int STOP_BUYING = 0x9C;

    private static final int SYSTEM_MESSAGE = 0x62;
    /** You have purchased one item, or some of a stack, from somebody. */
    private static final Set<Integer> PURCHASED = Set.of(559, 561);

    private static final int EXTENDED = 0xFE;
    private static final int PACKAGE_TITLE = 0x80;
    private static final int SELL_TITLE = 0xA2;
    private static final int BUY_TITLE = 0xBF;
    private static final int SELL_LIST = 0xA1;
    private static final int BUY_LIST = 0xBE;

    /** Who sits with a store in sight, by object id, whether somebody plays the character or not. */
    private final Set<Integer> stores = new HashSet<>();

    private StoreList shown;
    private int purchases;

    StoreClient(EventLoop loop, String account, CreateCharacter newCharacter, int slot) {
        super(loop, account, newCharacter, slot);
    }

    /** What the store opened last sells or wants; {@code null} until the server has answered. */
    StoreList shownStore() {
        return shown;
    }

    /** Lines the client was told it bought, in a store of others or in its own. */
    int purchases() {
        return purchases;
    }

    List<Integer> stores() {
        return List.copyOf(stores);
    }

    void forgetStore(int ownerObjectId) {
        stores.remove(ownerObjectId);
    }

    /** Two steps: the first click selects the owner, the second one opens the store. */
    List<Runnable> look(int ownerObjectId) {
        return List.of(
                () -> {
                    shown = null;
                    click(ownerObjectId);
                },
                () -> click(ownerObjectId));
    }

    void openToSell(List<StoreLine> lines, boolean packaged) {
        write(out -> {
            out.writeByte(SELL).writeIntLE(packaged ? 1 : 0).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.objectId()).writeLongLE(line.count()).writeLongLE(line.price());
            }
        });
    }

    void openToBuy(List<StoreLine> lines) {
        write(out -> {
            out.writeByte(BUY).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.templateId()).writeIntLE(0);
                out.writeLongLE(line.count()).writeLongLE(line.price());
                out.writeZero(4 * Integer.BYTES);
            }
        });
    }

    /** Not {@link #leave}, which goes back to the characters: the server refuses that to the owner of a store. */
    void logOutWithStore() {
        write(out -> out.writeByte(LOGOUT));
    }

    void closeStore() {
        write(out -> out.writeByte(STOP_SELLING));
        write(out -> out.writeByte(STOP_BUYING));
    }

    void buy(int ownerObjectId, List<StoreLine> lines) {
        write(out -> {
            out.writeByte(BUY_FROM_STORE).writeIntLE(ownerObjectId).writeIntLE(lines.size());
            for (StoreLine line : lines) {
                out.writeIntLE(line.objectId()).writeLongLE(line.count()).writeLongLE(line.price());
            }
        });
    }

    void sell(int ownerObjectId, StoreLine line) {
        write(out -> out.writeByte(SELL_TO_STORE)
                .writeIntLE(ownerObjectId)
                .writeIntLE(1)
                .writeIntLE(line.objectId())
                .writeIntLE(line.templateId())
                .writeIntLE(0)
                .writeLongLE(line.count())
                .writeLongLE(line.price()));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case SELL_LIST -> shown = readStore(own, true);
            case BUY_LIST -> shown = readStore(own, false);
            case SYSTEM_MESSAGE -> purchases += PURCHASED.contains(own.readIntLE()) ? 1 : 0;
            case SELL_TITLE, BUY_TITLE -> stores.add(own.readIntLE());
            case EXTENDED -> {
                if (own.readUnsignedShortLE() == PACKAGE_TITLE) {
                    stores.add(own.readIntLE());
                }
            }
            default -> {}
        }
    }

    private static StoreList readStore(ByteBuf in, boolean selling) {
        final StoreList.StoreListBuilder store =
                StoreList.builder().ownerObjectId(in.readIntLE()).selling(selling);
        store.packaged(selling && in.readIntLE() == 1);
        in.skipBytes(Long.BYTES); // adena of the player
        final List<StoreLine> lines = new ArrayList<>();
        for (int left = in.readIntLE(); left > 0; left--) {
            final HeldItem item = HeldItem.read(in);
            if (!selling) {
                in.skipBytes(Integer.BYTES); // the object id once more
            }
            final long price = in.readLongLE();
            in.skipBytes(Long.BYTES); // price of the merchants
            lines.add(StoreLine.builder()
                    .objectId(item.objectId())
                    .templateId(item.templateId())
                    .count(selling ? item.count() : in.readLongLE())
                    .price(price)
                    .build());
        }
        return store.lines(lines).build();
    }
}
