/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.HeldBids;
import app.l2nx.load.app.integration.crash.model.Told;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

/** Bids at the auctions of items and takes back what others have outbid. All methods are called on the event loop. */
final class AuctionClient extends TownClient {
    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int BID = 0x39;
    private static final int EXTENDED = 0xFE;
    private static final int AUCTION = 0x68;
    private static final int PAGE = 0x19;
    private static final int SYSTEM_MESSAGE = 0x62;

    private static final int BID_TAKEN = 678;
    private static final int BID_GIVEN_BACK = 679;
    private static final int NO_BID_TO_GIVE_BACK = 1_883;
    private static final int BID_TOO_LOW = 2_077;
    private static final int OWN_BID_IS_HIGHEST = 2_079;

    private static final String SHOW = "ItemAuction show";
    private static final String CANCEL = "ItemAuction cancel";

    private static final int PAUSE_MS = 150;
    private static final int LARGEST_RAISE = 5_000;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final SplittableRandom random;
    private final List<Told<HeldBids>> told = new ArrayList<>();
    /** What it still has to do, in this order; at random once the list is empty and it plays. */
    private final List<Deed> due = new ArrayList<>();

    private HeldBids has;
    private boolean playing;
    private Deed deed;
    private Step step;
    private long since;
    private String page = "";
    private Long highest;
    private long offered;
    private Integer answer;

    /** @param bids whether it bids a little more than the highest one, or takes its own bid back */
    private record Deed(int auctioneer, boolean bids) {}

    private enum Step {
        AWAITS_THE_PAGE,
        AWAITS_THE_AUCTION,
        AWAITS_THE_ANSWER,
        AWAITS_THE_ADENA
    }

    AuctionClient(EventLoop loop, String name, SplittableRandom random) {
        super(loop, name, null, 0);
        this.random = random;
    }

    void begin(HeldBids stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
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

    boolean isIdle() {
        return deed == null && due.isEmpty();
    }

    HeldBids has() {
        return has;
    }

    List<Told<HeldBids>> told() {
        return List.copyOf(told);
    }

    /** What may be stored already although the server did not say so any more. */
    List<HeldBids> asked() {
        if (step != Step.AWAITS_THE_ANSWER) {
            return List.of();
        }
        return List.of(deed.bids() ? afterTheBid() : afterTakingBack());
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (deed != null) {
            goOn();
        } else if (!due.isEmpty()) {
            begin(due.removeFirst());
        } else if (playing) {
            final int auctioneer = AuctionScenes.AUCTIONEERS.get(random.nextInt(AuctionScenes.AUCTIONEERS.size()));
            begin(new Deed(auctioneer, !has.bids().containsKey(auctioneer) || random.nextInt(3) > 0));
        }
        turnLater(this::turn, PAUSE_MS);
    }

    private void begin(Deed next) {
        deed = next;
        page = "";
        clickNpc(deed.auctioneer());
        clickNpc(deed.auctioneer());
        awaitNow(Step.AWAITS_THE_PAGE);
    }

    private void goOn() {
        final boolean done = switch (step) {
            case AWAITS_THE_PAGE -> followThePage();
            case AWAITS_THE_AUCTION -> bidAtTheAuction();
            case AWAITS_THE_ANSWER -> takeTheAnswer();
            case AWAITS_THE_ADENA -> adena() == has.adena();
        };
        if (step == Step.AWAITS_THE_ADENA && done) {
            deed = null;
            step = null;
        } else if (!done && System.nanoTime() - since > PATIENCE_NANOS) {
            throw new IllegalStateException(
                    "%s does not get on with %s: %s, has %s and %d adena in the bag, the last answer is %s, the page %s"
                            .formatted(account(), deed, step, has, adena(), answer, page));
        }
    }

    private boolean followThePage() {
        final String link = deed.bids() ? SHOW : CANCEL;
        if (!page.contains("_" + link + "\"")) {
            return false;
        }
        highest = null;
        answer = null;
        follow(deed.auctioneer(), link);
        awaitNow(deed.bids() ? Step.AWAITS_THE_AUCTION : Step.AWAITS_THE_ANSWER);
        return true;
    }

    private boolean bidAtTheAuction() {
        if (highest == null) {
            return false;
        }
        offered = highest + 1 + random.nextInt(LARGEST_RAISE);
        answer = null;
        write(out -> out.writeByte(EXTENDED_REQUEST)
                .writeShortLE(BID)
                .writeIntLE(deed.auctioneer())
                .writeLongLE(offered));
        awaitNow(Step.AWAITS_THE_ANSWER);
        return true;
    }

    private boolean takeTheAnswer() {
        if (answer == null) {
            return false;
        }
        // Somebody else may have bid more in the meantime.
        if (answer == BID_TAKEN) {
            tell(afterTheBid());
        } else if (answer == BID_GIVEN_BACK) {
            tell(afterTakingBack());
        }
        awaitNow(Step.AWAITS_THE_ADENA);
        return true;
    }

    private HeldBids afterTheBid() {
        final Map<Integer, Long> bids = new HashMap<>(has.bids());
        final Long before = bids.put(deed.auctioneer(), offered);
        return new HeldBids(has.adena() - offered + (before == null ? 0 : before), bids);
    }

    private HeldBids afterTakingBack() {
        final Map<Integer, Long> bids = new HashMap<>(has.bids());
        final Long returned = bids.remove(deed.auctioneer());
        return new HeldBids(has.adena() + (returned == null ? 0 : returned), bids);
    }

    private void tell(HeldBids state) {
        has = state;
        told.add(new Told<>(state, System.nanoTime()));
    }

    private void awaitNow(Step next) {
        step = next;
        since = System.nanoTime();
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
        switch (opcode) {
            case PAGE -> {
                own.skipBytes(Integer.BYTES); // the NPC
                page = Wire.readString(own);
            }
            case SYSTEM_MESSAGE -> {
                final int message = own.readIntLE();
                if (List.of(BID_TAKEN, BID_GIVEN_BACK, NO_BID_TO_GIVE_BACK, BID_TOO_LOW, OWN_BID_IS_HIGHEST)
                        .contains(message)) {
                    answer = message;
                }
            }
            case EXTENDED -> {
                if (own.readUnsignedShortLE() == AUCTION) {
                    own.skipBytes(Byte.BYTES); // asked for or a refresh
                    if (deed != null && own.readIntLE() == deed.auctioneer()) {
                        highest = own.readLongLE();
                    }
                }
            }
            default -> {}
        }
    }
}
