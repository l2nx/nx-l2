/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldPurchases;
import io.netty.channel.EventLoop;
import java.util.List;
import java.util.SplittableRandom;

/** Spends the points of its account in the item mall, and adena on days of premium at the community board. */
final class MallClient extends DialogClient<HeldPurchases> {
    static final String NAME = "crashmall";

    private static final int EXTENDED_REQUEST = 0xD0;
    private static final int BUY = 0x8C;
    private static final int MOST_AT_ONCE = 5;
    /** Those the page of the board offers and a purse allows many times. */
    private static final List<Integer> DAYS = List.of(1, 3, 7);

    private final SplittableRandom random;
    private final boolean paysWithCoins;
    private boolean buysPremium;
    private int days;

    /** @param paysWithCoins whether the item mall of this server takes them */
    MallClient(EventLoop loop, SplittableRandom random, boolean paysWithCoins) {
        super(loop, NAME);
        this.random = random;
        this.paysWithCoins = paysWithCoins;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        buysPremium = random.nextInt(3) == 0;
        if (buysPremium) {
            days = DAYS.get(random.nextInt(DAYS.size()));
            openTheBoard(List.of("_bbstop;premium/main.html"));
        } else {
            final int count = 1 + random.nextInt(MOST_AT_ONCE);
            final long price = count * MallLaws.PRICE_OF_THE_PRODUCT;
            askAtOnce(
                    () -> write(out -> out.writeByte(EXTENDED_REQUEST)
                            .writeShortLE(BUY)
                            .writeIntLE(MallLaws.PRODUCT)
                            .writeIntLE(count)),
                    has().toBuilder()
                            .points(has().points() - (paysWithCoins ? 0 : price))
                            .coins(has().coins() - (paysWithCoins ? price : 0))
                            .pieces(has().pieces() + count)
                            .build());
        }
    }

    @Override
    protected void atTheLastPage() {
        final String offer = "_bbspremium;" + days;
        if (isOffered(offer)) {
            ask(
                    offer,
                    has().toBuilder()
                            .adena(has().adena() - days * MallLaws.PRICE_OF_A_DAY)
                            .days(has().days() + days)
                            .build());
        }
    }

    /** The bag tells of both: each purchase changes the adena or the pieces in it. */
    @Override
    protected void waitsForAnAnswer() {
        final HeldPurchases after = asked().getFirst();
        if (adena() == after.adena()
                && count(MallLaws.COIN) == after.coins()
                && count(MallLaws.PIECE) == after.pieces()) {
            agreed();
        }
    }

    @Override
    protected String deed() {
        return buysPremium ? "a purchase of premium" : "a purchase in the item mall";
    }
}
