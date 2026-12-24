/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.HeldBids;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/** Bids at the auctions of items and takes back what others have outbid. */
final class AuctionClient extends DialogClient<HeldBids> {
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int BID = 0x39;
    private static final int EXTENDED = 0xFE;
    private static final int AUCTION = 0x68;

    private static final int BID_TAKEN = 678;
    private static final int BID_GIVEN_BACK = 679;
    private static final int NO_BID_TO_GIVE_BACK = 1_883;
    private static final int BID_TOO_LOW = 2_077;
    private static final int OWN_BID_IS_HIGHEST = 2_079;
    private static final Set<Integer> ANSWERS =
            Set.of(BID_TAKEN, BID_GIVEN_BACK, NO_BID_TO_GIVE_BACK, BID_TOO_LOW, OWN_BID_IS_HIGHEST);

    private static final String SHOW = "ItemAuction show";
    private static final String CANCEL = "ItemAuction cancel";

    private static final int LARGEST_RAISE = 5_000;

    private final SplittableRandom random;
    /** What it still has to do, in this order; at random once the list is empty and it plays. */
    private final Deque<Deed> due = new ArrayDeque<>();

    private boolean playing;
    private Deed deed;
    private boolean isShowing;
    private Long highest;

    /** @param bids whether it bids a little more than the highest one, or takes its own bid back */
    private record Deed(int auctioneer, boolean bids) {}

    AuctionClient(EventLoop loop, String name, SplittableRandom random) {
        super(loop, name);
        this.random = random;
    }

    /** From now on it bids and takes bids back at random. */
    void play() {
        playing = true;
    }

    void rest() {
        playing = false;
    }

    void bid(int auctioneer) {
        due.add(new Deed(auctioneer, true));
    }

    void takeBack(int auctioneer) {
        due.add(new Deed(auctioneer, false));
    }

    /** Also the adena it was told of has come into the bag. */
    @Override
    boolean isIdle() {
        return super.isIdle() && adena() == has().adena();
    }

    @Override
    protected boolean hasMoreToDo() {
        return !due.isEmpty();
    }

    @Override
    protected void beginTheNext() {
        if (!due.isEmpty()) {
            begin(due.removeFirst());
        } else if (playing) {
            final int auctioneer = AuctionScenes.AUCTIONEERS.get(random.nextInt(AuctionScenes.AUCTIONEERS.size()));
            begin(new Deed(auctioneer, !has().bids().containsKey(auctioneer) || random.nextInt(3) > 0));
        }
    }

    private void begin(Deed next) {
        deed = next;
        isShowing = false;
        highest = null;
        talk(deed.auctioneer(), List.of());
    }

    @Override
    protected void atTheLastPage() {
        if (!deed.bids()) {
            if (isOffered(CANCEL)) {
                ask(CANCEL, afterTakingBack());
            }
        } else if (highest != null) {
            final long offered = highest + 1 + random.nextInt(LARGEST_RAISE);
            askWith(
                    () -> write(out -> out.writeByte(EXTENDED_REQUEST)
                            .writeShortLE(BID)
                            .writeIntLE(deed.auctioneer())
                            .writeLongLE(offered)),
                    afterABidOf(offered));
        } else if (!isShowing && isOffered(SHOW)) {
            // It opens a window, no page.
            isShowing = true;
            follow(deed.auctioneer(), SHOW);
        }
    }

    @Override
    protected boolean isAnAnswer(int number) {
        return ANSWERS.contains(number);
    }

    @Override
    protected void answered(int number) {
        if (number == BID_TAKEN || number == BID_GIVEN_BACK) {
            agreed();
        } else {
            // Somebody else may have bid more in the meantime.
            done();
        }
    }

    @Override
    protected String deed() {
        return String.valueOf(deed);
    }

    private HeldBids afterABidOf(long offered) {
        final Map<Integer, Long> bids = new HashMap<>(has().bids());
        final Long before = bids.put(deed.auctioneer(), offered);
        return new HeldBids(has().adena() - offered + (before == null ? 0 : before), bids);
    }

    private HeldBids afterTakingBack() {
        final Map<Integer, Long> bids = new HashMap<>(has().bids());
        final Long returned = bids.remove(deed.auctioneer());
        return new HeldBids(has().adena() + (returned == null ? 0 : returned), bids);
    }

    private long adena() {
        return bag().values().stream()
                .filter(item -> item.templateId() == SeededItems.ADENA)
                .mapToLong(HeldItem::count)
                .sum();
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == EXTENDED && own.readUnsignedShortLE() == AUCTION) {
            own.skipBytes(Byte.BYTES); // asked for or a refresh
            if (deed != null && own.readIntLE() == deed.auctioneer()) {
                highest = own.readLongLE();
            }
        }
    }
}
