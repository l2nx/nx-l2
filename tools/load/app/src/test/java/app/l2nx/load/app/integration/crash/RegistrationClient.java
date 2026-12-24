/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import io.netty.channel.EventLoop;
import java.util.List;

/** The leader of a clan that registers it for a siege, once. It tells how much it has of what that costs. */
final class RegistrationClient extends DialogClient<Long> {
    private final int npc;
    private final List<String> links;
    private final String last;
    private final int currency;
    private final long price;
    private boolean registered;

    /** @param registered whether the database has the clan already */
    RegistrationClient(EventLoop loop, String name, Office office, boolean registered) {
        super(loop, name);
        npc = office.npc();
        links = office.links();
        last = office.last();
        currency = office.currency();
        price = office.price();
        this.registered = registered;
    }

    /**
     * Who registers clans.
     *
     * @param links from its first page to the one that offers the last
     */
    record Office(int npc, List<String> links, String last, int currency, long price) {}

    @Override
    protected boolean hasMoreToDo() {
        return !registered;
    }

    @Override
    protected void beginTheNext() {
        if (!registered) {
            talk(npc, links);
        }
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(last)) {
            ask(last, has() - price);
        }
    }

    @Override
    protected void waitsForAnAnswer() {
        if (count(currency) == has() - price) {
            registered = true;
            agreed();
        }
    }

    @Override
    protected String deed() {
        return "the registration at " + npc;
    }
}
