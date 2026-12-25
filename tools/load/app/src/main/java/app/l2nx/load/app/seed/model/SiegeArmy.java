/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import app.l2nx.load.app.seed.place.SiegePlaces;
import app.l2nx.load.bot.model.Position;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Who is who in a siege, by the index of a load bot. The first is the marshal, a game master who begins the siege and
 * opens the gates. After him come clans of consecutive indexes, three clans in an alliance, whole alliances on one side.
 * The first clan owns the castle.
 */
public final class SiegeArmy {
    /** Characters of a slot of their own: the other plans keep theirs. */
    public static final int SLOT = 2;

    public static final int MARSHAL = 0;

    private static final int FIRST_SOLDIER = MARSHAL + 1;

    /** The main part of a clan holds no more. */
    static final int CLAN = 40;

    /** {@code AltMaxNumOfClansInAlly} of the server. */
    static final int ALLIANCE = 3;

    private static final int PARTY = 9;

    private static final int PERCENT = 100;

    /** Prime to 100, so that no part falls on one kit, one clan or one side. */
    private static final int SPREAD = 37;

    /** Two alliances, one for each side, even with a handful of load bots. */
    private static final int LEAST_CLANS = 2 * ALLIANCE;

    private final SiegePlaces places;
    private final int defendingEvery;
    private final int healPercent;
    private final boolean buffed;
    private final int bots;
    private final int clanSize;

    /**
     * @param defendingEvery the first alliance and then one of so many defend, the others attack
     * @param healPercent so many of 100 are healers
     * @param buffed everybody has the buffs of its kit and keeps them over a death, and every clan has its skills
     */
    public SiegeArmy(String castle, int defendingEvery, int healPercent, boolean buffed, int bots) {
        places = SiegePlaces.of(castle);
        this.defendingEvery = defendingEvery;
        this.healPercent = healPercent;
        this.buffed = buffed;
        this.bots = bots;
        clanSize = Math.clamp(Math.ceilDiv(bots - FIRST_SOLDIER, LEAST_CLANS), 1, CLAN);
    }

    public String castle() {
        return places.castle();
    }

    public boolean isBuffed() {
        return buffed;
    }

    public String characterName(String accountPrefix, int index) {
        return accountPrefix + "s" + index;
    }

    /** A number from 0 to 99 that says which part a load bot plays: those of a share lie evenly in every clan. */
    public static int placeOf(int index) {
        return index % PERCENT * SPREAD % PERCENT;
    }

    public boolean heals(int index) {
        return index != MARSHAL && placeOf(index) >= PERCENT - healPercent;
    }

    public CharacterKit kitOf(int index) {
        return heals(index) ? CharacterKit.HEALER : CharacterKit.of(index);
    }

    public int clanOf(int index) {
        return (index - FIRST_SOLDIER) / clanSize;
    }

    /** Neighbours of one clan, the leader of the party first; the last party of a clan is smaller. */
    public List<Integer> partyOf(int index) {
        final int clan = clanOf(index);
        final int leader = index - (index - leaderOf(clan)) % PARTY;
        return IntStream.range(leader, Math.min(leader + PARTY, endOf(clan)))
                .boxed()
                .toList();
    }

    public int leaderOf(int clan) {
        return FIRST_SOLDIER + clan * clanSize;
    }

    public boolean leads(int index) {
        return index == leaderOf(clanOf(index));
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

    /** Whether a blow of one may reach the other: attackers are allies until the castle falls for the first time. */
    public boolean areEnemies(int index, int other) {
        return index != MARSHAL && other != MARSHAL && defends(clanOf(index)) != defends(clanOf(other));
    }

    public SiegePlaces places() {
        return places;
    }

    /** Defenders inside, attackers in their camp, a clan together; the marshal out of the way, at the far end of the camp. */
    public Position position(int index) {
        return index == MARSHAL
                ? places.camp().getLast()
                : among(defends(clanOf(index)) ? places.inside() : places.camp(), index);
    }

    /** A point of the list for each of one side, clans together. */
    public Position among(List<Position> points, int index) {
        final int clan = clanOf(index);
        int before = index - leaderOf(clan);
        for (int other = 0; other < clan; other++) {
            if (defends(other) == defends(clan)) {
                before += clanSize;
            }
        }
        return points.get(before % points.size());
    }

    private int clans() {
        return Math.ceilDiv(bots - FIRST_SOLDIER, clanSize);
    }
}
