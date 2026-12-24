/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * Who of a party gets what a kill gives. The killer has several lots, each other member one. First the draw, then the
 * distance: when it falls on a member farther than {@code AltPartyRange} from the monster, or in another instance, nobody
 * gets anything.
 */
public final class PartyDraw {
    private static final int LOTS_OF_THE_KILLER = 3;

    private PartyDraw() {}

    /** @return {@code null} when nobody gets it */
    public static Player draw(Player killer, Npc npc, Predicate<Player> takesPart) {
        return draw(killer, LOTS_OF_THE_KILLER, npc, takesPart);
    }

    /** @return {@code null} when nobody gets it */
    public static Player draw(Player killer, int lotsOfTheKiller, Npc npc, Predicate<Player> takesPart) {
        final Party party = killer.getParty();
        if (party == null) {
            return takesPart.test(killer) ? killer : null;
        }

        final List<Player> members = new ArrayList<>();
        party.collectMembers(members);
        final List<Player> lots = new ArrayList<>();
        if (takesPart.test(killer)) {
            lots.addAll(Collections.nCopies(lotsOfTheKiller, killer));
        }
        for (Player member : members) {
            if ((member != killer) && takesPart.test(member)) {
                lots.add(member);
            }
        }
        if (lots.isEmpty()) {
            return null;
        }
        final Player drawn = lots.get(ClockBridge.random().nextInt(lots.size()));
        return isInReach(drawn, killer, npc) ? drawn : null;
    }

    /** The killer always is: the hook of a kill runs seconds after it, when they may have left the place. */
    public static boolean isInReach(Player member, Player killer, Npc npc) {
        return isInReach(member, killer, npc, PlayerConfig.ALT_PARTY_RANGE);
    }

    static boolean isInReach(Player member, Player killer, Npc npc, int reach) {
        return (member == killer) || LocationUtil.checkIfInRange(reach, member, npc, true);
    }
}
