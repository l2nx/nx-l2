/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import io.netty.channel.EventLoop;
import java.util.List;

/** A novice who gets weapon coupons from a newbie guide, once in its life. It tells how many it has. */
final class NoviceClient extends DialogClient<Long> {
    static final String NAME = "crashnovice";
    /** Of Gludin. */
    static final int GUIDE = 31_076;

    private static final String LINK = "Script NewbieGuide ";
    private static final String COUPONS = LINK + "-1000;1";

    NoviceClient(EventLoop loop) {
        super(loop, NAME);
    }

    @Override
    protected boolean hasMoreToDo() {
        return has() == 0;
    }

    @Override
    protected void beginTheNext() {
        if (has() == 0) {
            talk(GUIDE, List.of(LINK + "newbie-guide-001.htm"));
        }
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(COUPONS)) {
            ask(COUPONS, NoviceLaws.COUPONS_OF_A_NOVICE);
        }
    }

    @Override
    protected void waitsForAnAnswer() {
        if (count(NoviceLaws.COUPON) == NoviceLaws.COUPONS_OF_A_NOVICE) {
            agreed();
        }
    }

    @Override
    protected String deed() {
        return "the coupons of a novice";
    }
}
