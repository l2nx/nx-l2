/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import app.l2nx.load.app.seed.place.SiegePlaces;
import app.l2nx.load.bot.model.Position;
import java.util.List;

/**
 * Who is who in a siege, by the index of a load bot: clans of consecutive indexes, three clans in an alliance, whole
 * alliances on one side. The first clan owns the castle.
 */
public final class SiegeArmy {
    /** Characters of a slot of their own: the other plans keep theirs. */
    public static final int SLOT = 2;

    /** The main part of a clan holds no more. */
    static final int CLAN = 40;

    /** {@code AltMaxNumOfClansInAlly} of the server. */
    static final int ALLIANCE = 3;

    /** Two alliances, one for each side, even with a handful of load bots. */
    private static final int LEAST_CLANS = 2 * ALLIANCE;

    private final SiegePlaces places;
    private final int defendingEvery;
    private final int bots;
    private final int clanSize;

    /** @param defendingEvery the first alliance and then one of so many defend, the others attack */
    public SiegeArmy(String castle, int defendingEvery, int bots) {
        places = SiegePlaces.of(castle);
        this.defendingEvery = defendingEvery;
        this.bots = bots;
        clanSize = Math.clamp(Math.ceilDiv(bots, LEAST_CLANS), 1, CLAN);
    }

    public String castle() {
        return places.castle();
    }

    public String characterName(String accountPrefix, int index) {
        return accountPrefix + "s" + index;
    }

    public int clanOf(int index) {
        return index / clanSize;
    }

    public int leaderOf(int clan) {
        return clan * clanSize;
    }

    public boolean leads(int index) {
        return index % clanSize == 0;
    }

    /** The indexes of the clan past its last member. */
    public int endOf(int clan) {
        return Math.min(bots, leaderOf(clan) + clanSize);
    }

    public int allianceOf(int clan) {
        return clan / ALLIANCE;
    }

    public boolean leadsAlliance(int clan) {
        return clan % ALLIANCE == 0;
    }

    public int firstClanOf(int alliance) {
        return alliance * ALLIANCE;
    }

    public int endOfAlliance(int alliance) {
        return Math.min(clans(), firstClanOf(alliance) + ALLIANCE);
    }

    public boolean defends(int clan) {
        return allianceOf(clan) % defendingEvery == 0;
    }

    public boolean ownsTheCastle(int clan) {
        return clan == 0;
    }

    /** Defenders inside, attackers in their camp, a clan together. */
    public Position position(int index) {
        final int clan = clanOf(index);
        final List<Position> side = defends(clan) ? places.inside() : places.camp();
        int before = index - leaderOf(clan);
        for (int other = 0; other < clan; other++) {
            if (defends(other) == defends(clan)) {
                before += clanSize;
            }
        }
        return side.get(before % side.size());
    }

    private int clans() {
        return Math.ceilDiv(bots, clanSize);
    }
}
