/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The settings a page may name between percent signs, as {@code %l2nx.olympiad.match.buffs%}. A time is told in minutes. */
public final class SettingsOnPages {
    private static final Pattern NAME = Pattern.compile("%(l2nx[^%\\s]*)%");

    private static final Map<String, IntSupplier> VALUES = Map.ofEntries(
            Map.entry(
                    "l2nx.clan.create-after", () -> days(GameSettings.CLAN.get().createAfter())),
            Map.entry(
                    "l2nx.clan.dissolution-again-after",
                    () -> days(GameSettings.CLAN.get().dissolutionAgainAfter())),
            Map.entry(
                    "l2nx.clan.dissolved-after",
                    () -> days(GameSettings.CLAN.get().dissolvedAfter())),
            Map.entry(
                    "l2nx.clan.reputation.academy.least",
                    () -> GameSettings.CLAN.get().reputation().academy().least()),
            Map.entry(
                    "l2nx.clan.reputation.academy.most",
                    () -> GameSettings.CLAN.get().reputation().academy().most()),
            Map.entry(
                    "l2nx.clan.reputation.ballista",
                    () -> GameSettings.CLAN.get().reputation().ballista()),
            Map.entry(
                    "l2nx.clan.reputation.castle-defended",
                    () -> GameSettings.CLAN.get().reputation().castleDefended()),
            Map.entry(
                    "l2nx.clan.reputation.castle-lost",
                    () -> GameSettings.CLAN.get().reputation().castleLost()),
            Map.entry(
                    "l2nx.clan.reputation.castle-taken",
                    () -> GameSettings.CLAN.get().reputation().castleTaken()),
            Map.entry(
                    "l2nx.clan.reputation.festival-won",
                    () -> GameSettings.CLAN.get().reputation().festivalWon()),
            Map.entry(
                    "l2nx.clan.reputation.fortress-taken",
                    () -> GameSettings.CLAN.get().reputation().fortressTaken()),
            Map.entry(
                    "l2nx.clan.reputation.hero",
                    () -> GameSettings.CLAN.get().reputation().hero()),
            Map.entry(
                    "l2nx.clan.reputation.kill",
                    () -> GameSettings.CLAN.get().reputation().kill()),
            Map.entry(
                    "l2nx.clan.reputation.order-of-knights",
                    () -> GameSettings.CLAN.get().reputation().orderOfKnights()),
            Map.entry(
                    "l2nx.clan.reputation.order-reinforced",
                    () -> GameSettings.CLAN.get().reputation().orderReinforced()),
            Map.entry(
                    "l2nx.clan.reputation.royal-guard",
                    () -> GameSettings.CLAN.get().reputation().royalGuard()),
            Map.entry(
                    "l2nx.clan-hall-siege.min-clan-level",
                    () -> GameSettings.CLAN_HALL_SIEGE.get().minClanLevel()),
            Map.entry(
                    "l2nx.fortress.max-supply-level",
                    () -> GameSettings.FORTRESS.get().maxSupplyLevel()),
            Map.entry("l2nx.fortress.tribute", () -> GameSettings.FORTRESS.get().tribute()),
            Map.entry(
                    "l2nx.fortress.tribute-every",
                    () -> hours(GameSettings.FORTRESS.get().tributeEvery())),
            Map.entry(
                    "l2nx.fort-siege.min-clan-level",
                    () -> GameSettings.FORT_SIEGE.get().minClanLevel()),
            Map.entry(
                    "l2nx.fort-siege.barracks-restored-after",
                    () -> minutes(GameSettings.FORT_SIEGE.get().barracksRestoredAfter())),
            Map.entry(
                    "l2nx.gracia.destruction.min-players",
                    () -> GameSettings.GRACIA.get().destruction().minPlayers()),
            Map.entry(
                    "l2nx.gracia.destruction.max-players",
                    () -> GameSettings.GRACIA.get().destruction().maxPlayers()),
            Map.entry(
                    "l2nx.gracia.erosion-attack.min-players",
                    () -> GameSettings.GRACIA.get().erosionAttack().minPlayers()),
            Map.entry(
                    "l2nx.gracia.erosion-attack.max-players",
                    () -> GameSettings.GRACIA.get().erosionAttack().maxPlayers()),
            Map.entry(
                    "l2nx.gracia.erosion-defence.min-players",
                    () -> GameSettings.GRACIA.get().erosionDefence().minPlayers()),
            Map.entry(
                    "l2nx.gracia.erosion-defence.max-players",
                    () -> GameSettings.GRACIA.get().erosionDefence().maxPlayers()),
            Map.entry(
                    "l2nx.gracia.heart-attack.min-players",
                    () -> GameSettings.GRACIA.get().heartAttack().minPlayers()),
            Map.entry(
                    "l2nx.gracia.heart-attack.max-players",
                    () -> GameSettings.GRACIA.get().heartAttack().maxPlayers()),
            Map.entry(
                    "l2nx.gracia.heart-defence.min-players",
                    () -> GameSettings.GRACIA.get().heartDefence().minPlayers()),
            Map.entry(
                    "l2nx.gracia.heart-defence.max-players",
                    () -> GameSettings.GRACIA.get().heartDefence().maxPlayers()),
            Map.entry(
                    "l2nx.gracia.heart-defence.devourer-limit",
                    () -> GameSettings.GRACIA.get().heartDefence().devourerLimit()),
            Map.entry(
                    "l2nx.seven-signs.certificate.per-castle",
                    () -> GameSettings.SEVEN_SIGNS.get().certificate().perCastle()),
            Map.entry(
                    "l2nx.seven-signs.dawn-fee",
                    () -> GameSettings.SEVEN_SIGNS.get().dawnFee()),
            Map.entry(
                    "l2nx.seven-signs.festival.length",
                    () -> minutes(GameSettings.SEVEN_SIGNS.get().festival().length())),
            Map.entry(
                    "l2nx.seven-signs.festival.min-party",
                    () -> GameSettings.SEVEN_SIGNS.get().festival().minParty()),
            Map.entry(
                    "l2nx.seven-signs.festival.pause",
                    () -> minutes(GameSettings.SEVEN_SIGNS.get().festival().pause())),
            Map.entry(
                    "l2nx.olympiad.match.buffs",
                    () -> GameSettings.OLYMPIAD.get().match().buffs()),
            Map.entry(
                    "l2nx.olympiad.passes.hero",
                    () -> GameSettings.OLYMPIAD.get().passes().hero()),
            Map.entry(
                    "l2nx.olympiad.passes.min-matches",
                    () -> GameSettings.OLYMPIAD.get().passes().minMatches()),
            Map.entry(
                    "l2nx.olympiad.passes.per-point",
                    () -> GameSettings.OLYMPIAD.get().passes().perPoint()),
            Map.entry(
                    "l2nx.olympiad.passes.rank1",
                    () -> GameSettings.OLYMPIAD.get().passes().rank1()),
            Map.entry(
                    "l2nx.olympiad.passes.rank2",
                    () -> GameSettings.OLYMPIAD.get().passes().rank2()),
            Map.entry(
                    "l2nx.olympiad.passes.rank3",
                    () -> GameSettings.OLYMPIAD.get().passes().rank3()),
            Map.entry(
                    "l2nx.olympiad.passes.rank4",
                    () -> GameSettings.OLYMPIAD.get().passes().rank4()),
            Map.entry(
                    "l2nx.olympiad.passes.rank5",
                    () -> GameSettings.OLYMPIAD.get().passes().rank5()),
            Map.entry(
                    "l2nx.olympiad.points.divider-classed",
                    () -> GameSettings.OLYMPIAD.get().points().dividerClassed()),
            Map.entry(
                    "l2nx.olympiad.points.divider-non-classed",
                    () -> GameSettings.OLYMPIAD.get().points().dividerNonClassed()),
            Map.entry(
                    "l2nx.olympiad.points.max-per-match",
                    () -> GameSettings.OLYMPIAD.get().points().maxPerMatch()),
            Map.entry(
                    "l2nx.olympiad.points.start",
                    () -> GameSettings.OLYMPIAD.get().points().start()),
            Map.entry(
                    "l2nx.olympiad.points.weekly",
                    () -> GameSettings.OLYMPIAD.get().points().weekly()),
            Map.entry(
                    "l2nx.pvp.drop.min-murders",
                    () -> GameSettings.PVP.get().drop().minMurders()),
            Map.entry(
                    "l2nx.raid-boss.beleth.min-players",
                    () -> GameSettings.RAID_BOSS.get().beleth().minPlayers()),
            Map.entry(
                    "l2nx.underground-coliseum.party-size",
                    () -> GameSettings.UNDERGROUND_COLISEUM.get().partySize()));

    private SettingsOnPages() {}

    private static int days(Duration time) {
        return roundedUp(time, ChronoUnit.DAYS);
    }

    private static int hours(Duration time) {
        return roundedUp(time, ChronoUnit.HOURS);
    }

    private static int minutes(Duration time) {
        return roundedUp(time, ChronoUnit.MINUTES);
    }

    /** A page never tells a shorter time than there is. */
    private static int roundedUp(Duration time, ChronoUnit unit) {
        final Duration one = unit.getDuration();
        return Math.toIntExact(time.plus(one).minusNanos(1).dividedBy(one));
    }

    public static Set<String> names() {
        return VALUES.keySet();
    }

    /**
     * @return whether the page names any
     * @throws IllegalArgumentException when it names one that is not on the list
     */
    public static boolean areNamedIn(String page) {
        final Matcher names = NAME.matcher(page);
        boolean any = false;
        while (names.find()) {
            if (!VALUES.containsKey(names.group(1))) {
                throw new IllegalArgumentException("a page cannot show the setting " + names.group(1));
            }
            any = true;
        }
        return any;
    }

    /** Of a page whose names are known, see {@link #areNamedIn}. */
    public static String fill(String page) {
        return NAME.matcher(page)
                .replaceAll(name -> String.valueOf(VALUES.get(name.group(1)).getAsInt()));
    }
}
