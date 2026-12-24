/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.model.Position;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** A client that opens warehouses the way a player does, through the dialogs: the server refuses a link it never showed. */
class TownClient extends GameClient {
    /** Between {@link #KEEPER} and {@link #FREIGHT_MERCHANT}, within reach of both. */
    static final String PLACE = "x = -81880, y = 243447, z = -3720";

    static final int KEEPER = 30055;
    static final int FREIGHT_MERCHANT = 32478;
    /** At {@link ShopClient#PLACE}. */
    private static final int SHOP_KEEPER = 30322;

    private static final int FOLLOW_LINK = 0x23;

    private static final int NPC_INFO = 0x0C;
    private static final int DEPOSIT_LIST = 0x41;
    private static final int WITHDRAW_LIST = 0x42;

    private static final int NPC_TEMPLATE_BASE = 1_000_000;
    private static final int PRIVATE_KIND = 1;
    private static final int CLAN_KIND = 4;

    private final EventLoop loop;
    private final Map<Integer, SeenNpc> npcs = new ConcurrentHashMap<>();
    private volatile Map<Integer, HeldItem> shelf = Map.of();
    private int depositKind;

    private record SeenNpc(int objectId, Position at) {}

    TownClient(EventLoop loop, String account, CreateCharacter newCharacter, int slot) {
        super(loop, account, account, newCharacter, slot);
        this.loop = loop;
    }

    /** A turn that fails ends the client: a scheduled task keeps its exception to itself. */
    void turnLater(Runnable turn, int pauseMs) {
        loop.schedule(turn, pauseMs, TimeUnit.MILLISECONDS).addListener(done -> {
            if (!done.isSuccess()) {
                failed(done.cause());
            }
        });
    }

    /** What a player does to have the warehouse open, one step after another. */
    List<Runnable> open(Window window) {
        final List<Runnable> steps = new ArrayList<>();
        // The first click selects the NPC, the second one talks to it.
        steps.add(() -> clickNpc(window.npc()));
        steps.add(() -> clickNpc(window.npc()));
        if (window.page() != null) {
            steps.add(() -> follow(window.npc(), window.page()));
        }
        steps.add(() -> {
            shelf = Map.of();
            depositKind = 0;
            follow(window.npc(), window.link());
        });
        return steps;
    }

    /** What the last opened warehouse holds, by object id; empty until the server has answered. */
    Map<Integer, HeldItem> shelf() {
        return shelf;
    }

    /**
     * Whether the server has opened this window for a deposit. It may refuse a step on the way, and a deposit would then go
     * into the warehouse of the last visit.
     */
    boolean isOpenForDeposit(Window window) {
        return depositKind == (window == Window.DEPOSIT ? PRIVATE_KIND : CLAN_KIND);
    }

    void clickNpc(int npc) {
        final SeenNpc seen = npcs.get(npc);
        if (seen != null) {
            click(seen.objectId());
        }
    }

    void follow(int npc, String link) {
        followScript("npc_" + npcs.get(npc).objectId() + "_" + link);
    }

    /** The links of a script do not name the NPC. */
    void followScript(String link) {
        write(out -> {
            out.writeByte(FOLLOW_LINK);
            Wire.writeString(out, link);
        });
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        switch (opcode) {
            case NPC_INFO -> {
                final int npcObjectId = own.readIntLE();
                final int npc = own.readIntLE() - NPC_TEMPLATE_BASE;
                own.skipBytes(Integer.BYTES); // whether it may be attacked
                final SeenNpc seen =
                        new SeenNpc(npcObjectId, new Position(own.readIntLE(), own.readIntLE(), own.readIntLE()));
                npcs.merge(npc, seen, this::nearer);
            }
            case DEPOSIT_LIST -> depositKind = own.readUnsignedShortLE();
            case WITHDRAW_LIST -> {
                own.skipBytes(Short.BYTES + Long.BYTES); // kind of warehouse, adena of the player
                final Map<Integer, HeldItem> items = new HashMap<>();
                for (int left = own.readUnsignedShortLE(); left > 0; left--) {
                    final HeldItem item = HeldItem.read(own);
                    items.put(item.objectId(), item);
                    own.skipBytes(Integer.BYTES); // the object id once more
                }
                shelf = Map.copyOf(items);
            }
            default -> {}
        }
    }

    /** A town may have two of a kind. */
    private SeenNpc nearer(SeenNpc known, SeenNpc seen) {
        return known.objectId() != seen.objectId() && distanceTo(known) < distanceTo(seen) ? known : seen;
    }

    private double distanceTo(SeenNpc npc) {
        return Math.hypot(
                npc.at().x() - position().x(), npc.at().y() - position().y());
    }

    enum Window {
        DEPOSIT(KEEPER, "Chat 1", "DepositP"),
        WITHDRAW(KEEPER, "Chat 1", "WithdrawP"),
        CLAN_DEPOSIT(KEEPER, "Chat 2", "DepositC"),
        CLAN_WITHDRAW(KEEPER, "Chat 2", "WithdrawC"),
        SHOP_CLAN_DEPOSIT(SHOP_KEEPER, "Link warehouse/clanwh.htm", "DepositC"),
        SHOP_CLAN_WITHDRAW(SHOP_KEEPER, "Link warehouse/clanwh.htm", "WithdrawC"),
        FREIGHT_SEND(FREIGHT_MERCHANT, null, "package_deposit"),
        FREIGHT_WITHDRAW(FREIGHT_MERCHANT, null, "package_withdraw"),
        EXCHANGE(KEEPER, "Link common/g_cube_warehouse001.htm", "multisell " + SeededItems.EXCHANGE_LIST);

        private final int npc;
        /** The link to the page that has {@link #link}; {@code null} when the first page has it. */
        private final String page;

        private final String link;

        Window(int npc, String page, String link) {
            this.npc = npc;
            this.page = page;
            this.link = link;
        }

        int npc() {
            return npc;
        }

        String page() {
            return page;
        }

        String link() {
            return link;
        }
    }
}
