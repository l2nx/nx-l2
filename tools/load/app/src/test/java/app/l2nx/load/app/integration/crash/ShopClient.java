/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * Buys, sells and takes back at a merchant, one deal after another, and hands what it has just bought to a partner. All
 * methods are called on the event loop.
 */
final class ShopClient extends TownClient {
    static final List<String> NAMES = List.of("crashshop", "crashbuyer");
    /** In Gludio, within reach of {@link #MERCHANT} and of the keeper of {@link Window#SHOP_CLAN_DEPOSIT}. */
    static final String PLACE = "x = -12936, y = 124790, z = -3120";

    static final int MERCHANT = 31_426;

    private static final int BUY = 0x40;
    private static final int SELL = 0x37;
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int TAKE_BACK = 0x75;
    private static final int DEPOSIT = 0x3B;
    private static final int WITHDRAW = 0x3C;
    private static final int REQUEST_TRADE = 0x1A;
    private static final int OFFER = 0x1B;
    private static final int CONFIRM = 0x1C;
    private static final int ANSWER_TRADE = 0x55;

    private static final int EXTENDED = 0xFE;
    private static final int SHOP = 0xB7;
    private static final int OFFERS = 0;
    private static final int TRADE_REQUESTED = 0x70;
    private static final int TRADE_STARTED = 0x14;
    private static final int PARTNER_OFFERED = 0x1B;
    private static final int PAGE = 0x19;
    private static final int SYSTEM_MESSAGE = 0x62;

    private static final int PAUSE_MS = 150;
    private static final int MOST_GOODS = 12;
    private static final int MOST_BOOKS = 5;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final EventLoop loop;
    private final SplittableRandom random;
    private final ShopGoods goods;

    /** What the merchant has to sell, by template; 0 pieces of what has no limit. */
    private Map<Integer, Long> offers = Map.of();

    private int refunds;
    private int deals;
    private int refusals;
    private int lists;
    private String page = "";
    /** The numbers of what the server has said since the last page. */
    private final List<Integer> messages = new ArrayList<>();

    /** Every bag the server has shown, the last one is the bag of now. */
    private final List<SeenBag> seenBags = new ArrayList<>();

    private HeldItem handedOver;
    private int dealsBefore;
    private boolean asked;
    private long askedAt;

    /** @param since of {@link System#nanoTime} */
    record SeenBag(Map<Integer, Long> counts, long since) {}

    ShopClient(EventLoop loop, String name, SplittableRandom random, ShopGoods goods) {
        super(loop, name, null, 0);
        this.loop = loop;
        this.random = random;
        this.goods = goods;
    }

    /** The first click selects the NPC, the second one talks to it. */
    void talkTo(int npc) {
        page = "";
        clickNpc(npc);
        clickNpc(npc);
    }

    /** Whether the page that is open has this link of an NPC; the server passes over a link it does not show. */
    boolean isOffered(String link) {
        return page.contains("_" + link + "\"");
    }

    /** How often the merchant has shown what it sells. */
    int lists() {
        return lists;
    }

    Map<Integer, Long> offers() {
        return offers;
    }

    /** How many deals the merchant has agreed to. */
    int deals() {
        return deals;
    }

    /** How many deals the merchant has refused and closed the window for. */
    int refusals() {
        return refusals;
    }

    /** What the server showed and said last, for a step that does not come to its end. */
    String lastWords() {
        return "messages %s after the page %s".formatted(messages, page);
    }

    void buy(int template, long count) {
        write(out -> out.writeByte(BUY)
                .writeIntLE(ShopGoods.LIST)
                .writeIntLE(1)
                .writeIntLE(template)
                .writeLongLE(count));
    }

    void sell(HeldItem item, long count) {
        write(out -> out.writeByte(SELL)
                .writeIntLE(ShopGoods.LIST)
                .writeIntLE(1)
                .writeIntLE(item.objectId())
                .writeIntLE(item.templateId())
                .writeLongLE(count));
    }

    /** Of what it has sold, the thing sold last. */
    void takeBackTheLast() {
        write(out -> out.writeByte(EXTENDED_REQUEST)
                .writeShortLE(TAKE_BACK)
                .writeIntLE(ShopGoods.LIST)
                .writeIntLE(1)
                .writeIntLE(refunds - 1));
    }

    void handOver(HeldItem item, ShopClient partner) {
        handedOver = item;
        write(out -> out.writeByte(REQUEST_TRADE).writeIntLE(partner.objectId()));
    }

    void deposit(HeldItem item) {
        write(out ->
                out.writeByte(DEPOSIT).writeIntLE(1).writeIntLE(item.objectId()).writeLongLE(1));
    }

    void withdraw(HeldItem item) {
        write(out -> out.writeByte(WITHDRAW)
                .writeIntLE(1)
                .writeIntLE(item.objectId())
                .writeLongLE(1));
    }

    /** Deals at random from now on; the list of the merchant is open. */
    void play() {
        turnLater();
    }

    List<SeenBag> seenBags() {
        return List.copyOf(seenBags);
    }

    private void lookIntoTheBag() {
        final Map<Integer, Long> counts = new TreeMap<>();
        bag().values().forEach(item -> counts.merge(item.templateId(), item.count(), Long::sum));
        if (seenBags.isEmpty() || !seenBags.getLast().counts().equals(counts)) {
            seenBags.add(new SeenBag(Map.copyOf(counts), System.nanoTime()));
        }
    }

    private void turnLater() {
        // A scheduled task keeps its exception to itself.
        loop.schedule(this::turn, PAUSE_MS, TimeUnit.MILLISECONDS).addListener(turn -> {
            if (!turn.isSuccess()) {
                failed(turn.cause());
            }
        });
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (asked && deals == dealsBefore) {
            if (System.nanoTime() - askedAt > PATIENCE_NANOS) {
                throw new IllegalStateException(
                        "%s waits for an answer after %d deals, %s".formatted(account(), deals, lastWords()));
            }
            turnLater();
            return;
        }
        asked = false;
        final List<HeldItem> held = new ArrayList<>(bag().values());
        // Of what has a limited stock nothing is sold: the pieces held and the stock have to add up.
        held.removeIf(
                item -> goods.priceOf(item.templateId()) == 0 || goods.limited().containsKey(item.templateId()));
        dealsBefore = deals;
        final int choice = held.size() >= MOST_GOODS ? 2 : random.nextInt(4);
        if (choice == 3 && refunds > 0) {
            takeBackTheLast();
        } else if (choice >= 2 && !held.isEmpty()) {
            final HeldItem item = held.get(random.nextInt(held.size()));
            sell(item, random.nextLong(item.count()) + 1);
        } else if (random.nextBoolean()) {
            buy(ShopGoods.NECKLACE, 1);
        } else {
            buy(random.nextInt(3) == 0 ? ShopGoods.LIMITED_BOOK : ShopGoods.BOOK, random.nextInt(MOST_BOOKS) + 1);
        }
        asked = true;
        askedAt = System.nanoTime();
        turnLater();
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        lookIntoTheBag();
        switch (opcode) {
            case EXTENDED -> {
                if (own.readUnsignedShortLE() == SHOP) {
                    if (own.readIntLE() == OFFERS) {
                        readOffers(own);
                    } else {
                        readOwnGoods(own);
                    }
                }
            }
            case PAGE -> {
                own.skipBytes(Integer.BYTES); // the NPC
                page = Wire.readString(own);
                messages.clear();
            }
            case SYSTEM_MESSAGE -> messages.add(own.readIntLE());
            case TRADE_REQUESTED -> write(out -> out.writeByte(ANSWER_TRADE).writeIntLE(1));
            case TRADE_STARTED -> {
                if (handedOver != null) {
                    final int partner = own.readIntLE();
                    write(out -> out.writeByte(OFFER)
                            .writeIntLE(partner)
                            .writeIntLE(handedOver.objectId())
                            .writeLongLE(1));
                    write(out -> out.writeByte(CONFIRM).writeIntLE(1));
                    handedOver = null;
                }
            }
            case PARTNER_OFFERED -> write(out -> out.writeByte(CONFIRM).writeIntLE(1));
            default -> {}
        }
    }

    private void readOffers(ByteBuf in) {
        in.skipBytes(Long.BYTES + Integer.BYTES); // adena of the player, number of the list
        final Map<Integer, Long> listed = new HashMap<>();
        for (int left = in.readUnsignedShortLE(); left > 0; left--) {
            final HeldItem item = HeldItem.read(in);
            listed.put(item.templateId(), item.count());
            in.skipBytes(Long.BYTES); // price
        }
        offers = Map.copyOf(listed);
        lists++;
    }

    private void readOwnGoods(ByteBuf in) {
        final int toSell = in.readUnsignedShortLE();
        for (int left = toSell; left > 0; left--) {
            HeldItem.read(in);
            in.skipBytes(Long.BYTES); // price
        }
        final int toTakeBack = in.readUnsignedShortLE();
        for (int left = toTakeBack; left > 0; left--) {
            HeldItem.read(in);
            in.skipBytes(Integer.BYTES + Long.BYTES); // position, price
        }
        final boolean closed = in.readByte() != 0;
        // What a deal has moved is in one of the lists; a refusal closes the window with both empty.
        if (closed && toSell == 0 && toTakeBack == 0) {
            refusals++;
            if (asked) {
                failed(new IllegalStateException(
                        "The merchant refused %s after %d deals, %s".formatted(account(), deals, lastWords())));
            }
            return;
        }
        refunds = toTakeBack;
        if (closed) {
            deals++;
        }
    }
}
