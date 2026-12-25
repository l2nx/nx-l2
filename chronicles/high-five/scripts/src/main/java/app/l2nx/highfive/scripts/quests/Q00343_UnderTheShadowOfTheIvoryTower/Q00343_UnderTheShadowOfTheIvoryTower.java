/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00343_UnderTheShadowOfTheIvoryTower;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Under The Shadow Of The Ivory Tower (343)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00343_UnderTheShadowOfTheIvoryTower implements Script {
    // NPCs
    private static final int MAGIC_TRADER_CEMA = 30834;
    private static final int LICH_KING_ICARUS = 30835;
    private static final int COLLECTOR_MARSHA = 30934;
    private static final int COLLECTOR_TRUMPIN = 30935;

    // Items
    private static final int NEBULITE_ORB = 4364;
    private static final int ECTOPLASM_LIQUEUR = 4365;
    private static final int PRICE_OF_AN_ORB = 120;
    private static final int STAKE = 10;

    // Rewards
    private static final int TOWER_SHIELD = 103;
    private static final int NECKLACE_OF_MAGIC = 118;
    private static final int SAGES_BLOOD = 316;
    private static final int SQUARE_SHIELD = 630;
    private static final int SCROLL_OF_ESCAPE = 736;
    private static final int RING_OF_AGES = 885;
    private static final int NECKLACE_OF_MERMAID = 917;
    private static final int SCROLL_ENCHANT_WEAPON_C_GRADE = 951;
    private static final int SCROLL_ENCHANT_WEAPON_D_GRADE = 955;
    private static final int SPIRITSHOT_D_GRADE = 2510;
    private static final int SPIRITSHOT_C_GRADE = 2511;

    /** What Icarus gives for a draw out of 1000 below the number. */
    private static final NavigableMap<Integer, Integer> GIFTS_OF_ICARUS = new TreeMap<>(Map.ofEntries(
            Map.entry(120, SCROLL_ENCHANT_WEAPON_D_GRADE),
            Map.entry(170, SCROLL_ENCHANT_WEAPON_C_GRADE),
            Map.entry(330, SPIRITSHOT_C_GRADE),
            Map.entry(560, SPIRITSHOT_D_GRADE),
            Map.entry(562, SAGES_BLOOD),
            Map.entry(579, SQUARE_SHIELD),
            Map.entry(580, NECKLACE_OF_MAGIC),
            Map.entry(582, RING_OF_AGES),
            Map.entry(583, TOWER_SHIELD),
            Map.entry(585, NECKLACE_OF_MERMAID),
            Map.entry(1000, SCROLL_OF_ESCAPE)));

    // Monsters
    private static final Map<Integer, Prey> MONSTERS = Map.of(
            20563, // Manashen Gargoyle
            Prey.builder().chanceOfAnOrb(0.63).percentForMarsha(13).build(),
            20564, // Enchanted Monstereye
            Prey.builder().chanceOfAnOrb(0.63).percentForMarsha(13).build(),
            20565, // Enchanted Stone Golem
            Prey.builder().chanceOfAnOrb(0.65).percentForMarsha(13).build(),
            20566, // Enchanted Iron Golem
            Prey.builder().chanceOfAnOrb(0.68).percentForMarsha(14).build());

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int NO_LIMIT = 0;
    private static final int COLLECT_NEBULITE_ORBS = 1;

    // Marsha
    private static final QuestCounter HAS_MET_MARSHA = QuestCounter.named("hasMetMarsha");
    private static final QuestCounter STAKE_WITH_MARSHA = QuestCounter.named("stakeWithMarsha");
    /** The place of her sign in {@link Sign} and one more, 0 before she has given it. */
    private static final QuestCounter SIGN_OF_MARSHA = QuestCounter.named("signOfMarsha");
    /** Grows with her clearest sign and falls with the hunt of the player. */
    private static final QuestCounter LOSSES_OF_MARSHA = QuestCounter.named("lossesOfMarsha");

    private static final int LOSSES_BY_A_CLEAR_SIGN = 4;
    private static final int LOSSES_THAT_RUIN_HER = 24;

    // Trumpin
    private static final QuestCounter ROUNDS_WON = QuestCounter.named("roundsWon");
    private static final QuestCounter COIN_IS_TOSSED = QuestCounter.named("coinIsTossed");
    /** By the rounds won in a row, beside the stake. */
    private static final int[] PRIZES = {0, 10, 30, 70, 150, 310};

    private static final int MOST_ROUNDS = PRIZES.length - 1;
    private static final List<String> WON_BY_HEADS =
            List.of("30935-05.html", "30935-05a.html", "30935-05b.html", "30935-05c.html", "30935-05d.html");
    private static final List<String> WON_BY_TAILS =
            List.of("30935-08.html", "30935-08a.html", "30935-08b.html", "30935-08c.html", "30935-08d.html");

    /** @param percentForMarsha the chance that Marsha recovers one of her losses */
    @Builder(toBuilder = true)
    private record Prey(double chanceOfAnOrb, int percentForMarsha) {}

    /** With the pages of a game against her scissors, rock and paper. */
    @RequiredArgsConstructor
    private enum Hand {
        SCISSORS(List.of("30934-11a.html", "30934-11b.html", "30934-11c.html")),
        ROCK(List.of("30934-12a.html", "30934-12b.html", "30934-12c.html")),
        PAPER(List.of("30934-13a.html", "30934-13b.html", "30934-13c.html"));

        private final List<String> pages;

        private Hand beatenBy() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** How Marsha counts tells what she may show. */
    @RequiredArgsConstructor
    private enum Sign {
        SCISSORS("30934-08a.html", List.of(Hand.SCISSORS)),
        ROCK("30934-08b.html", List.of(Hand.ROCK)),
        PAPER("30934-08c.html", List.of(Hand.PAPER)),
        SCISSORS_OR_ROCK("30934-09a.html", List.of(Hand.SCISSORS, Hand.ROCK)),
        ROCK_OR_PAPER("30934-09b.html", List.of(Hand.ROCK, Hand.PAPER)),
        PAPER_OR_SCISSORS("30934-09c.html", List.of(Hand.PAPER, Hand.SCISSORS)),
        NONE("30934-10.html", List.of(Hand.values()));

        private final String page;
        private final List<Hand> hands;
    }

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 343);

        registerCema(quest);
        registerIcarus(quest);
        registerMarsha(quest);
        registerTrumpin(quest);

        MONSTERS.forEach((monster, prey) ->
                quest.kill(monster).atStep(COLLECT_NEBULITE_ORBS).byKiller().run(kill -> hunt(kill, prey)));
    }

    private void registerCema(QuestRegistration quest) {
        quest.start(MAGIC_TRADER_CEMA)
                .requires(player -> player.isInCategory(CategoryType.WIZARD_GROUP), "30834-01.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30834-02.htm")
                .offer("30834-03.htm")
                .pages("30834-04.htm", "30834-04a.html")
                .accept("30834-05.htm");
        quest.talk(MAGIC_TRADER_CEMA)
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(talk -> talk.open(items.has(talk.player(), NEBULITE_ORB) ? "30834-07.html" : "30834-06.html"));
        quest.link(
                        MAGIC_TRADER_CEMA,
                        "30834-06a.html",
                        "30834-09.html",
                        "30834-09a.html",
                        "30834-09b.html",
                        "30834-10.html",
                        "30834-11a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .open();
        quest.link(MAGIC_TRADER_CEMA, "30834-08.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::sellTheOrbs);
        quest.link(MAGIC_TRADER_CEMA, "30834-11.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> {
                    click.progress().finishRepeatable();
                    click.open("30834-11.html");
                });
    }

    private void registerIcarus(QuestRegistration quest) {
        quest.talk(LICH_KING_ICARUS).atStep(COLLECT_NEBULITE_ORBS).open("30835-01.html");
        quest.link(LICH_KING_ICARUS, "30835-04.html", "30835-05.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .open();
        quest.link(LICH_KING_ICARUS, "30835-02.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::treatIcarus);
    }

    private void registerMarsha(QuestRegistration quest) {
        quest.talk(COLLECTOR_MARSHA).atStep(COLLECT_NEBULITE_ORBS).run(this::meetMarsha);
        quest.link(COLLECTOR_MARSHA, "30934-03a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .open();
        quest.link(COLLECTOR_MARSHA, "30934-05.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::betWithMarsha);
        quest.link(COLLECTOR_MARSHA, "30934-08a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::watchMarsha);
        quest.link(COLLECTOR_MARSHA, "30934-11a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> show(Hand.SCISSORS, click));
        quest.link(COLLECTOR_MARSHA, "30934-12a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> show(Hand.ROCK, click));
        quest.link(COLLECTOR_MARSHA, "30934-13a.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> show(Hand.PAPER, click));
    }

    private void registerTrumpin(QuestRegistration quest) {
        quest.talk(COLLECTOR_TRUMPIN).atStep(COLLECT_NEBULITE_ORBS).run(this::meetTrumpin);
        quest.link(COLLECTOR_TRUMPIN, "30935-01.html", "30935-01a.html", "30935-01b.html", "30935-10.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .open();
        quest.link(COLLECTOR_TRUMPIN, "30935-03.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::tossTheCoin);
        quest.link(COLLECTOR_TRUMPIN, "30935-05.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> call(true, click));
        quest.link(COLLECTOR_TRUMPIN, "30935-07.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(click -> call(false, click));
        quest.link(COLLECTOR_TRUMPIN, "30935-09.html")
                .atStep(COLLECT_NEBULITE_ORBS)
                .run(this::takeThePrize);
    }

    private void hunt(QuestKill kill, Prey prey) {
        items.collect(kill.player(), kill.npc(), NEBULITE_ORB, 1, NO_LIMIT, prey.chanceOfAnOrb());

        final int losses = kill.progress().get(LOSSES_OF_MARSHA);
        if ((losses > 0) && (ClockBridge.random().nextInt(100) < prey.percentForMarsha())) {
            kill.progress().set(LOSSES_OF_MARSHA, losses - 1);
        }
    }

    private void sellTheOrbs(QuestClick click) {
        final Player player = click.player();
        final long orbs = items.count(player, NEBULITE_ORB);
        if (orbs == 0) {
            click.open("30834-08a.html");
            return;
        }

        items.takeAll(player, NEBULITE_ORB);
        items.rewardAdena(player, orbs * PRICE_OF_AN_ORB);
        click.open("30834-08.html");
    }

    private void treatIcarus(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, ECTOPLASM_LIQUEUR, 1)) {
            click.open("30835-02.html");
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        final int gift = GIFTS_OF_ICARUS.higherEntry(random.nextInt(1000)).getValue();
        final boolean isShots = (gift == SPIRITSHOT_C_GRADE) || (gift == SPIRITSHOT_D_GRADE);
        items.give(player, gift, isShots ? random.nextInt(200) + 401 : 1);
        click.open("30835-03.html");
    }

    private void meetMarsha(QuestTalk talk) {
        final QuestProgress progress = talk.progress();
        if (progress.get(STAKE_WITH_MARSHA) == 1) {
            talk.open(pageOfTheGame(progress));
        } else if (progress.get(HAS_MET_MARSHA) == 1) {
            talk.open("30934-04.html");
        } else {
            progress.set(HAS_MET_MARSHA, 1);
            talk.open("30934-03.html");
        }
    }

    private void betWithMarsha(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (progress.get(STAKE_WITH_MARSHA) == 1) {
            click.open(pageOfTheGame(progress));
        } else if (progress.get(LOSSES_OF_MARSHA) >= LOSSES_THAT_RUIN_HER) {
            click.open("30934-05.html");
        } else if (items.take(click.player(), NEBULITE_ORB, STAKE)) {
            progress.set(STAKE_WITH_MARSHA, 1);
            click.open("30934-07.html");
        } else {
            click.open("30934-06.html");
        }
    }

    private static String pageOfTheGame(QuestProgress progress) {
        final int sign = progress.get(SIGN_OF_MARSHA);
        return sign == 0 ? "30934-07.html" : Sign.values()[sign - 1].page;
    }

    private void watchMarsha(QuestClick click) {
        final QuestProgress progress = click.progress();
        if (progress.get(STAKE_WITH_MARSHA) == 0) {
            click.openNothingHere();
            return;
        }

        // Once for each stake: whoever may ask again would wait for a sign that gives her away.
        if (progress.get(SIGN_OF_MARSHA) == 0) {
            final Sign sign = drawASign();
            progress.set(SIGN_OF_MARSHA, sign.ordinal() + 1);
            if (sign == Sign.SCISSORS) {
                progress.set(LOSSES_OF_MARSHA, progress.get(LOSSES_OF_MARSHA) + LOSSES_BY_A_CLEAR_SIGN);
            }
        }
        click.open(pageOfTheGame(progress));
    }

    private static Sign drawASign() {
        final RandomGenerator random = ClockBridge.random();
        final int clearness = random.nextInt(100);
        if (clearness >= 50) {
            return Sign.NONE;
        }

        final List<Sign> signs = clearness < 20
                ? List.of(Sign.SCISSORS, Sign.ROCK, Sign.PAPER)
                : List.of(Sign.SCISSORS_OR_ROCK, Sign.ROCK_OR_PAPER, Sign.PAPER_OR_SCISSORS);
        return signs.get(random.nextInt(3));
    }

    private void show(Hand mine, QuestClick click) {
        final QuestProgress progress = click.progress();
        final int sign = progress.get(SIGN_OF_MARSHA);
        if (sign == 0) {
            click.openNothingHere();
            return;
        }

        progress.set(STAKE_WITH_MARSHA, 0);
        progress.set(SIGN_OF_MARSHA, 0);
        final List<Hand> possible = Sign.values()[sign - 1].hands;
        final Hand hers = possible.get(ClockBridge.random().nextInt(possible.size()));
        if (hers == mine) {
            items.give(click.player(), NEBULITE_ORB, STAKE);
        } else if (hers.beatenBy() == mine) {
            items.give(click.player(), NEBULITE_ORB, 2 * STAKE);
        }
        click.open(mine.pages.get(hers.ordinal()));
    }

    private void meetTrumpin(QuestTalk talk) {
        final int won = talk.progress().get(ROUNDS_WON);
        if (talk.progress().get(COIN_IS_TOSSED) == 1) {
            talk.open("30935-04.html");
        } else {
            talk.open(won == 0 ? "30935-01.html" : pageOfAWin(true, won));
        }
    }

    private void tossTheCoin(QuestClick click) {
        final QuestProgress progress = click.progress();
        final boolean isStakePaid = (progress.get(COIN_IS_TOSSED) == 1) || (progress.get(ROUNDS_WON) > 0);
        if (!isStakePaid && !items.take(click.player(), NEBULITE_ORB, STAKE)) {
            click.open("30935-03.html");
            return;
        }

        progress.set(COIN_IS_TOSSED, 1);
        click.open("30935-04.html");
    }

    private void call(boolean heads, QuestClick click) {
        final QuestProgress progress = click.progress();
        if (progress.get(COIN_IS_TOSSED) == 0) {
            click.openNothingHere();
            return;
        }

        progress.set(COIN_IS_TOSSED, 0);
        final boolean isHeads = ClockBridge.random().nextInt(2) == 0;
        if (isHeads != heads) {
            progress.set(ROUNDS_WON, 0);
            click.open(heads ? "30935-06.html" : "30935-07.html");
            return;
        }

        final int won = progress.get(ROUNDS_WON) + 1;
        progress.set(ROUNDS_WON, won);
        if (won == MOST_ROUNDS) {
            payThePrize(click);
        }
        click.open(pageOfAWin(heads, won));
    }

    private static String pageOfAWin(boolean heads, int won) {
        return (heads ? WON_BY_HEADS : WON_BY_TAILS).get(won - 1);
    }

    private void takeThePrize(QuestClick click) {
        final int won = click.progress().get(ROUNDS_WON);
        if ((won == 0) || (click.progress().get(COIN_IS_TOSSED) == 1)) {
            click.openNothingHere();
            return;
        }

        payThePrize(click);
        click.open(
                switch (won) {
                    case 1 -> "30935-09.html";
                    case 2 -> "30935-09a.html";
                    case 3 -> "30935-09b.html";
                    default -> "30935-09c.html";
                });
    }

    private void payThePrize(QuestClick click) {
        items.give(click.player(), NEBULITE_ORB, STAKE + PRIZES[click.progress().get(ROUNDS_WON)]);
        click.progress().set(ROUNDS_WON, 0);
    }
}
