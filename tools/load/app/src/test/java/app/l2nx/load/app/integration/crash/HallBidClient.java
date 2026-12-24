/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldBids;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The leader of a clan that bids for clan halls with the adena of its warehouse, takes the bid back and bids for another
 * one, or sells the hall of the clan.
 */
final class HallBidClient extends DialogClient<HeldBids> {
    static final int AUCTIONEER = 30_767;

    private static final int BID_TOO_LOW = 677;
    private static final int BID_GIVEN_BACK = 679;
    private static final int BID_TAKEN = 1_006;

    private static final Pattern LOWEST_BID = Pattern.compile("minimum amount that can be bid is <[^>]*>(\\d+)<");

    private static final int LARGEST_RAISE = 100_000;

    private final SplittableRandom random;
    /** What it still has to do, in this order. */
    private final Deque<Deed> due = new ArrayDeque<>();
    /** The halls it bids for at random once nothing is due; empty while it does not play. */
    private List<Integer> played = List.of();

    private Deed deed;
    private int listPage;

    /** @param hall of a bid, 0 for the rest: a clan has one bid and one hall */
    private record Deed(Kind kind, int hall) {}

    private enum Kind {
        BID,
        TAKE_BACK,
        SELL,
        CANCEL_THE_SALE
    }

    HallBidClient(EventLoop loop, String name, SplittableRandom random) {
        super(loop, name);
        this.random = random;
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
        if (has().bids().containsKey(hall)) {
            return;
        }
        if (!has().bids().isEmpty()) {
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

    @Override
    protected boolean hasMoreToDo() {
        return !due.isEmpty();
    }

    @Override
    protected void beginTheNext() {
        if (!due.isEmpty()) {
            begin(due.removeFirst());
        } else if (!played.isEmpty()) {
            final int hall =
                    has().bids().keySet().stream().findAny().orElseGet(() -> played.get(random.nextInt(played.size())));
            begin(
                    has().bids().isEmpty() || random.nextInt(3) > 0
                            ? new Deed(Kind.BID, hall)
                            : new Deed(Kind.TAKE_BACK, 0));
        }
    }

    private void begin(Deed next) {
        deed = next;
        listPage = 1;
        talk(
                AUCTIONEER,
                switch (deed.kind()) {
                    case BID -> List.of("list", "bidding " + deed.hall(), "bid1 " + deed.hall());
                    case TAKE_BACK -> List.of("selectedItems", "cancelBid");
                    case SELL -> List.of("selectedItems", "sale", "sale2");
                    case CANCEL_THE_SALE -> List.of("selectedItems", "cancelAuction");
                });
    }

    /** A sale that has begun since the start of the server is on the last page. */
    @Override
    protected void missing(String link) {
        if (isOffered("list " + (listPage + 1))) {
            listPage++;
            open("list " + listPage);
        }
    }

    @Override
    protected void atTheLastPage() {
        switch (deed.kind()) {
            case BID -> offerMoreThanThePageAsksFor();
            case TAKE_BACK -> {
                if (isOffered("doCancelBid")) {
                    ask("doCancelBid", afterTakingBack());
                }
            }
            case SELL -> offerForSale();
            case CANCEL_THE_SALE -> {
                if (isOffered("doCancelAuction")) {
                    // The server answers with a text; the scene looks into the database.
                    open("doCancelAuction");
                    done();
                }
            }
        }
    }

    private void offerMoreThanThePageAsksFor() {
        final Matcher lowest = LOWEST_BID.matcher(page());
        if (lowest.find()) {
            final int hall = deed.hall();
            final long offered = Long.parseLong(lowest.group(1)) + 1 + random.nextInt(LARGEST_RAISE);
            final long before = has().bids().getOrDefault(hall, 0L);
            ask("bid " + hall + " " + offered, new HeldBids(has().adena() - offered + before, Map.of(hall, offered)));
        }
    }

    /** For the shortest time, which is a day. The page after it has the link that confirms the sale, which nothing answers. */
    private void offerForSale() {
        if (isOffered("auction $day $minbid")) {
            open("auction 1 " + HallScenes.STARTING_BID);
        } else if (isOffered("confirmAuction")) {
            ask("confirmAuction", new HeldBids(has().adena() - HallScenes.LEASE, has().bids()));
            agreed();
        }
    }

    @Override
    protected boolean isAnAnswer(int number) {
        return number == BID_TOO_LOW || number == BID_GIVEN_BACK || number == BID_TAKEN;
    }

    @Override
    protected void answered(int number) {
        // Somebody else may have bid more in the meantime.
        if (number == BID_TOO_LOW) {
            done();
        } else {
            agreed();
        }
    }

    @Override
    protected String deed() {
        return String.valueOf(deed);
    }

    private HeldBids afterTakingBack() {
        final long bid = has().bids().values().iterator().next();
        return new HeldBids(has().adena() + HallLaws.returned(bid), Map.of());
    }
}
