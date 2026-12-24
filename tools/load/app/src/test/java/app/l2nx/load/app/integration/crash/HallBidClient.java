/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldBids;
import app.l2nx.load.app.integration.crash.model.Told;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The leader of a clan that bids for a clan hall with the adena of its warehouse, and takes the bid back. All methods are
 * called on the event loop.
 */
final class HallBidClient extends TownClient {
    static final int AUCTIONEER = 30_767;

    private static final int PAGE = 0x19;
    private static final int SYSTEM_MESSAGE = 0x62;

    private static final int BID_TOO_LOW = 677;
    private static final int BID_GIVEN_BACK = 679;
    private static final int BID_TAKEN = 1_006;

    private static final Pattern LOWEST_BID = Pattern.compile("minimum amount that can be bid is <[^>]*>(\\d+)<");

    private static final int PAUSE_MS = 150;
    private static final int LARGEST_RAISE = 100_000;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final SplittableRandom random;
    private final int hall;
    private final List<Told<HeldBids>> told = new ArrayList<>();
    /** The links that are still to be followed, each once the page before it is there. */
    private final Deque<String> links = new ArrayDeque<>();

    private HeldBids has;
    private boolean playing;
    private boolean bidIsDue;
    /** What the clan has once the server agrees, {@code null} while nothing is asked for. */
    private HeldBids asked;

    private boolean bids;
    private boolean busy;
    private long since;
    private String page = "";
    private Integer answer;

    HallBidClient(EventLoop loop, String name, SplittableRandom random, int hall) {
        super(loop, name, null, 0);
        this.random = random;
        this.hall = hall;
    }

    void begin(HeldBids stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
    }

    /** From now on it bids and takes the bid back at random. */
    void play() {
        playing = true;
    }

    void rest() {
        playing = false;
    }

    void bid() {
        bidIsDue = true;
    }

    boolean isIdle() {
        return !busy && !bidIsDue;
    }

    HeldBids has() {
        return has;
    }

    List<Told<HeldBids>> told() {
        return List.copyOf(told);
    }

    /** What may be stored already although the server did not say so any more. */
    List<HeldBids> asked() {
        return asked == null ? List.of() : List.of(asked);
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (busy) {
            goOn();
        } else if (bidIsDue || playing) {
            begin(bidIsDue || !has.bids().containsKey(hall) || random.nextInt(4) > 0);
            bidIsDue = false;
        }
        turnLater(this::turn, PAUSE_MS);
    }

    private void begin(boolean toBid) {
        busy = true;
        bids = toBid;
        links.clear();
        links.addAll(
                bids
                        ? List.of("list", "bidding " + hall, "bid1 " + hall)
                        : List.of("selectedItems", "cancelBid", "doCancelBid"));
        page = "";
        answer = null;
        since = System.nanoTime();
        clickNpc(AUCTIONEER);
        clickNpc(AUCTIONEER);
    }

    private void goOn() {
        if (answer != null) {
            // Somebody else may have bid more in the meantime.
            if (answer != BID_TOO_LOW) {
                tell(asked);
            }
            asked = null;
            busy = false;
        } else if (asked == null && !links.isEmpty() && page.contains("_" + links.getFirst() + "\"")) {
            final String link = links.removeFirst();
            if (links.isEmpty() && !bids) {
                asked = afterTakingBack();
            }
            page = "";
            follow(AUCTIONEER, link);
        } else if (asked == null && links.isEmpty() && bids) {
            offerMoreThanThePageAsksFor();
        } else if (System.nanoTime() - since > PATIENCE_NANOS) {
            throw new IllegalStateException(
                    "%s does not get on, it bids: %s, has %s, still to follow %s after the page %s"
                            .formatted(account(), bids, has, links, page));
        }
    }

    private void offerMoreThanThePageAsksFor() {
        final Matcher lowest = LOWEST_BID.matcher(page);
        if (lowest.find()) {
            final long offered = Long.parseLong(lowest.group(1)) + 1 + random.nextInt(LARGEST_RAISE);
            asked = new HeldBids(has.adena() - offered + has.bids().getOrDefault(hall, 0L), Map.of(hall, offered));
            follow(AUCTIONEER, "bid " + hall + " " + offered);
        }
    }

    private HeldBids afterTakingBack() {
        return new HeldBids(has.adena() + HallLaws.returned(has.bids().get(hall)), Map.of());
    }

    private void tell(HeldBids state) {
        has = state;
        told.add(new Told<>(state, System.nanoTime()));
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == PAGE) {
            own.skipBytes(Integer.BYTES); // the NPC
            page = Wire.readString(own);
        } else if (opcode == SYSTEM_MESSAGE) {
            final int message = own.readIntLE();
            if (List.of(BID_TOO_LOW, BID_GIVEN_BACK, BID_TAKEN).contains(message)) {
                answer = message;
            }
        }
    }
}
