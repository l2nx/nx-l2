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
 * The leader of a clan that bids for clan halls with the adena of its warehouse, takes the bid back and bids for another
 * one, or sells the hall of the clan. All methods are called on the event loop.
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
    private final List<Told<HeldBids>> told = new ArrayList<>();
    /** The links that are still to be followed, each once the page before it is there. */
    private final Deque<String> links = new ArrayDeque<>();

    private HeldBids has;
    /** What it still has to do, in this order. */
    private final Deque<Deed> due = new ArrayDeque<>();
    /** The halls it bids for at random once nothing is due; empty while it does not play. */
    private List<Integer> played = List.of();

    private Deed deed;
    private int listPage;
    /** What the clan has once the server agrees, {@code null} while nothing is asked for. */
    private HeldBids asked;

    private long since;
    private String page = "";
    private Integer answer;

    /** @param hall of a bid, 0 for the rest: a clan has one bid and one hall */
    private record Deed(Kind kind, int hall) {}

    private enum Kind {
        BID,
        TAKE_BACK,
        SELL,
        CANCEL_THE_SALE
    }

    HallBidClient(EventLoop loop, String name, SplittableRandom random) {
        super(loop, name, null, 0);
        this.random = random;
    }

    void begin(HeldBids stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
    }

    /** From now on it bids for these halls and takes the bid back at random. */
    void play(List<Integer> halls) {
        played = List.copyOf(halls);
    }

    void rest() {
        played = List.of();
    }

    /** Has a bid for this hall in the end, and none for another one. */
    void settleOn(int hall) {
        if (has.bids().containsKey(hall)) {
            return;
        }
        if (!has.bids().isEmpty()) {
            due.add(new Deed(Kind.TAKE_BACK, 0));
        }
        due.add(new Deed(Kind.BID, hall));
    }

    void sell() {
        due.add(new Deed(Kind.SELL, 0));
    }

    void cancelTheSale() {
        due.add(new Deed(Kind.CANCEL_THE_SALE, 0));
    }

    /** The seller has cancelled the sale it had a bid for. */
    void bidWasReturned() {
        tell(afterTakingBack());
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
        return asked == null ? List.of() : List.of(asked);
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (deed != null) {
            goOn();
        } else if (!due.isEmpty()) {
            begin(due.removeFirst());
        } else if (!played.isEmpty()) {
            final int hall =
                    has.bids().keySet().stream().findAny().orElseGet(() -> played.get(random.nextInt(played.size())));
            begin(
                    has.bids().isEmpty() || random.nextInt(3) > 0
                            ? new Deed(Kind.BID, hall)
                            : new Deed(Kind.TAKE_BACK, 0));
        }
        turnLater(this::turn, PAUSE_MS);
    }

    private void begin(Deed next) {
        deed = next;
        links.clear();
        links.addAll(
                switch (deed.kind()) {
                    case BID -> List.of("list", "bidding " + deed.hall(), "bid1 " + deed.hall());
                    case TAKE_BACK -> List.of("selectedItems", "cancelBid", "doCancelBid");
                    case SELL -> List.of("selectedItems", "sale", "sale2");
                    case CANCEL_THE_SALE -> List.of("selectedItems", "cancelAuction", "doCancelAuction");
                });
        listPage = 1;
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
            deed = null;
        } else if (asked == null && !links.isEmpty() && isOffered(links.getFirst())) {
            followTheNextLink();
        } else if (asked == null && !links.isEmpty() && isOffered("list " + (listPage + 1))) {
            // A sale that has begun since the start of the server is on the last page.
            listPage++;
            open("list " + listPage);
        } else if (asked == null && links.isEmpty() && deed.kind() == Kind.BID) {
            offerMoreThanThePageAsksFor();
        } else if (asked == null && links.isEmpty() && deed.kind() == Kind.SELL) {
            offerForSale();
        } else if (System.nanoTime() - since > PATIENCE_NANOS) {
            throw new IllegalStateException("%s does not get on with %s, has %s, still to follow %s after the page %s"
                    .formatted(account(), deed, has, links, page));
        }
    }

    private void followTheNextLink() {
        final String link = links.removeFirst();
        if (links.isEmpty() && deed.kind() == Kind.TAKE_BACK) {
            asked = afterTakingBack();
        }
        open(link);
        if (links.isEmpty() && deed.kind() == Kind.CANCEL_THE_SALE) {
            // The server answers with a text; the scene looks into the database.
            deed = null;
        }
    }

    private void open(String link) {
        page = "";
        follow(AUCTIONEER, link);
    }

    private boolean isOffered(String link) {
        return page.contains("_" + link + "\"");
    }

    private void offerMoreThanThePageAsksFor() {
        final Matcher lowest = LOWEST_BID.matcher(page);
        if (lowest.find()) {
            final int hall = deed.hall();
            final long offered = Long.parseLong(lowest.group(1)) + 1 + random.nextInt(LARGEST_RAISE);
            asked = new HeldBids(has.adena() - offered + has.bids().getOrDefault(hall, 0L), Map.of(hall, offered));
            follow(AUCTIONEER, "bid " + hall + " " + offered);
        }
    }

    /** For the shortest time, which is a day. The page after it has the link that confirms the sale, which nothing answers. */
    private void offerForSale() {
        if (isOffered("auction $day $minbid")) {
            open("auction 1 " + HallScenes.STARTING_BID);
        } else if (isOffered("confirmAuction")) {
            open("confirmAuction");
            tell(new HeldBids(has.adena() - HallScenes.LEASE, has.bids()));
            deed = null;
        }
    }

    private HeldBids afterTakingBack() {
        final long bid = has.bids().values().iterator().next();
        return new HeldBids(has.adena() + HallLaws.returned(bid), Map.of());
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
