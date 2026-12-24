/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldClan;
import io.netty.channel.EventLoop;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/** Leads a clan from its first level up, and earns the reputation for it. */
final class ClanClient extends DialogClient<HeldClan> {
    static final String NAME = "crashleader";
    static final int MASTER = 30_026;
    static final int TRADER = 32_024;
    static final int MANAGER_OF_FAME = 36_479;
    static final int CONTROLLER_OF_AIRSHIPS = 32_606;

    private static final int LEVEL_REACHED = 274;
    private static final int REPUTATION_ADDED = 1781;
    private static final int REPUTATION_FOR_FAME = 2326;
    private static final int LICENCE_ENTERED = 2777;

    /** Before it a clan has no reputation and no airship. */
    private static final int LEVEL_WITH_REPUTATION = 5;

    /** Not each time: the last levels shall come late in a round. */
    private static final int ONE_IN = 10;

    private final SplittableRandom random;
    private Deed deed;

    /** @param last the link that does it, on the page the links lead to */
    private record Deed(int npc, List<String> links, String last, int answer, HeldClan after) {}

    ClanClient(EventLoop loop, SplittableRandom random) {
        super(loop, NAME);
        this.random = random;
    }

    @Override
    protected boolean hasMoreToDo() {
        return false;
    }

    @Override
    protected void beginTheNext() {
        final boolean isYoung = has().level() < LEVEL_WITH_REPUTATION;
        if (isYoung || (ClanLaws.LEVELS.containsKey(has().level()) && random.nextInt(ONE_IN) == 0)) {
            deed = level();
        } else if (!has().airship() && random.nextInt(ONE_IN) == 0) {
            deed = airship();
        } else {
            final List<Integer> items =
                    ClanLaws.EXCHANGES.keySet().stream().sorted().toList();
            // The server lets nobody have more fame than the leader begins with: it may come to an end.
            final int choices = items.size() + (has().fame() >= ClanLaws.FAME ? 1 : 0);
            final int choice = random.nextInt(choices);
            deed = choice == items.size() ? fame() : exchange(items.get(choice));
        }
        talk(deed.npc(), deed.links());
    }

    private Deed level() {
        final ClanLaws.Price price = ClanLaws.LEVELS.get(has().level());
        return new Deed(
                MASTER,
                List.of("Script ClanMaster", "Script ClanMaster 9000-03.htm"),
                "increase_clan_level",
                LEVEL_REACHED,
                has().toBuilder()
                        .level(has().level() + 1)
                        .sp(has().sp() - price.sp())
                        .reputation(has().reputation() - price.reputation())
                        .items(without(price.item(), price.count()))
                        .build());
    }

    private Deed exchange(int item) {
        final ClanLaws.Exchange exchange = ClanLaws.EXCHANGES.get(item);
        return new Deed(
                TRADER,
                List.of("Script ClanTrader repinfo"),
                "Script ClanTrader " + exchange.event(),
                REPUTATION_ADDED,
                has().toBuilder()
                        .reputation(has().reputation() + exchange.reputation())
                        .items(without(item, exchange.count()))
                        .build());
    }

    private Deed airship() {
        return new Deed(
                CONTROLLER_OF_AIRSHIPS,
                List.of(),
                "Script KeucereusNorthController register",
                LICENCE_ENTERED,
                has().toBuilder()
                        .airship(true)
                        .items(without(ClanLaws.AIRSHIP_LICENCE, 1))
                        .build());
    }

    private Deed fame() {
        return new Deed(
                MANAGER_OF_FAME,
                List.of(),
                "Script FameManager clanRep",
                REPUTATION_FOR_FAME,
                has().toBuilder()
                        .fame(has().fame() - ClanLaws.FAME)
                        .reputation(has().reputation() + ClanLaws.REPUTATION_FOR_FAME)
                        .build());
    }

    private Map<Integer, Long> without(int item, long count) {
        final Map<Integer, Long> left = new HashMap<>(has().items());
        left.computeIfPresent(item, (_, held) -> held == count ? null : held - count);
        return left;
    }

    @Override
    protected void atTheLastPage() {
        if (isOffered(deed.last())) {
            ask(deed.last(), deed.after());
        }
    }

    @Override
    protected boolean isAnAnswer(int number) {
        return deed != null && number == deed.answer();
    }

    @Override
    protected void answered(int number) {
        agreed();
    }

    @Override
    protected String deed() {
        return String.valueOf(deed);
    }
}
