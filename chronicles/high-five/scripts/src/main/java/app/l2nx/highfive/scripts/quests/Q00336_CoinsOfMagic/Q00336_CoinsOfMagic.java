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
package app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.StepChoice;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic.CoinCollector.Ware;
import app.l2nx.highfive.scripts.quests.Q00336_CoinsOfMagic.GuessingGame.Colour;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Coin Of Magic (336)
 * @author Zealar
 */
@RequiredArgsConstructor
public final class Q00336_CoinsOfMagic implements Script {
    private static final int QUEST_ID = 336;

    // NPCs
    private static final int WAREHOUSE_KEEPER_SORINT = 30232;
    private static final int UNION_PRESIDENT_BERNARD = 30702;

    // Items
    private static final int COIN_DIAGRAM = 3811;
    private static final int KALDIS_GOLD_DRAGON = 3812;
    private static final int MEMBERSHIP_1 = 3813;
    private static final int MEMBERSHIP_2 = 3814;
    private static final int MEMBERSHIP_3 = 3815;
    private static final List<ItemHolder> COINS_FOR_LEVEL_2 = List.of(
            Coin.BLOOD_DREVANUL.times(1),
            Coin.BLOOD_WEREWOLF.times(1),
            Coin.GOLD_KNIGHT.times(1),
            Coin.GOLD_DRAKE.times(1),
            Coin.SILVER_FAIRY.times(1),
            Coin.SILVER_GOLEM.times(1));
    private static final List<ItemHolder> COINS_FOR_LEVEL_1 = List.of(
            Coin.BLOOD_BASILISK.times(1),
            Coin.BLOOD_SUCCUBUS.times(1),
            Coin.GOLD_GIANT.times(1),
            Coin.GOLD_WYRM.times(1),
            Coin.SILVER_UNDINE.times(1),
            Coin.SILVER_DRYAD.times(1));

    // Monsters
    private static final int HARIT_LIZARDMAN_SHAMAN = 20644;
    private static final int HARIT_LIZARDMAN_MATRIARCH = 20645;
    private static final double CHANCE_OF_KALDIS_GOLD_DRAGON = 0.063;

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int NO_LIMIT = 0;
    /** Of the membership; the first level is the highest. */
    private static final int LOWEST_LEVEL = 3;

    // Steps; the journal never goes back, whatever a member asks about once more
    private static final int MEET_BERNARD = 1;
    private static final int FIND_THE_COIN = 2;
    private static final int RETURN_TO_SORINT = 3;
    private static final int LEVEL_3_MEMBER = 4;
    private static final int LEVEL_3_COLLECTORS = 5;
    private static final int QUESTION_FOR_BERNARD = 6;
    private static final int MONSTERS_WITH_COINS = 7;
    private static final int MOVING_UP_TO_LEVEL_2 = 8;
    private static final int LEVEL_2_MEMBER = 9;
    private static final int MOVING_UP_TO_LEVEL_1 = 10;
    private static final int LEVEL_1_MEMBER = 11;

    /** The item id of the coin the player asks a collector for. */
    private static final QuestCounter COIN_ASKED_FOR = QuestCounter.named("coinAskedFor");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID)
                .items(COIN_DIAGRAM, KALDIS_GOLD_DRAGON, MEMBERSHIP_1, MEMBERSHIP_2, MEMBERSHIP_3);

        registerTheErrand(quest);
        registerTheGuild(quest);
        registerThePrizes(quest);
        CoinCollector.ALL.forEach(collector -> registerACollector(quest, collector));
        CoinMonsters.CHANCES.forEach((coin, monsters) ->
                monsters.forEach((monster, chance) -> toMembers(quest.kill(monster), LOWEST_LEVEL)
                        .byRandomMember()
                        .run(kill -> items.collect(kill.player(), kill.npc(), coin.getItemId(), 1, NO_LIMIT, chance))));
    }

    private void registerTheErrand(QuestRegistration quest) {
        quest.start(WAREHOUSE_KEEPER_SORINT)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30232-01.htm")
                .offer("30232-02.htm")
                .link("1", _ -> "30232-03.html")
                .link("2", _ -> "30232-04.html")
                .accept("QUEST_ACCEPTED", this::begin);
        quest.talk(WAREHOUSE_KEEPER_SORINT)
                .atStep(MEET_BERNARD, FIND_THE_COIN, RETURN_TO_SORINT)
                .run(this::joinTheGuild);

        quest.talk(UNION_PRESIDENT_BERNARD).atStep(MEET_BERNARD).open("30702-01.html");
        quest.link(UNION_PRESIDENT_BERNARD, "1").atStep(MEET_BERNARD).run(click -> click.open("30702-02.html"));
        quest.link(UNION_PRESIDENT_BERNARD, "2")
                .atStep(MEET_BERNARD)
                .run(click -> hearOfTheForest(click, "30702-03.html"));
        quest.link(UNION_PRESIDENT_BERNARD, "3")
                .atStep(MEET_BERNARD)
                .run(click -> hearOfTheForest(click, "30702-04.html"));
        quest.talk(UNION_PRESIDENT_BERNARD)
                .atStep(FIND_THE_COIN, RETURN_TO_SORINT)
                .open("30702-02a.html");

        quest.kill(HARIT_LIZARDMAN_SHAMAN, HARIT_LIZARDMAN_MATRIARCH)
                .atStep(FIND_THE_COIN, RETURN_TO_SORINT)
                .byRandomMember(member -> !items.has(member, KALDIS_GOLD_DRAGON))
                .run(this::findKaldisGoldDragon);
    }

    private void registerTheGuild(QuestRegistration quest) {
        final int[] later = steps(LEVEL_3_COLLECTORS, MOVING_UP_TO_LEVEL_2);
        quest.talk(WAREHOUSE_KEEPER_SORINT).atStep(LEVEL_3_MEMBER, later).run(this::greetALevel3Member);
        quest.giveAgain(items, WAREHOUSE_KEEPER_SORINT, MEMBERSHIP_2, LEVEL_2_MEMBER, MOVING_UP_TO_LEVEL_1);
        quest.talk(WAREHOUSE_KEEPER_SORINT)
                .atStep(LEVEL_2_MEMBER, MOVING_UP_TO_LEVEL_1)
                .open("30232-11.html");
        quest.giveAgain(items, WAREHOUSE_KEEPER_SORINT, MEMBERSHIP_1, LEVEL_1_MEMBER);
        quest.talk(WAREHOUSE_KEEPER_SORINT).atStep(LEVEL_1_MEMBER).open("30232-12.html");

        Map.of("3", "30232-08.html", "4", "30232-09.html", "6", "30232-18.html")
                .forEach((event, page) -> toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, event), LOWEST_LEVEL)
                        .run(click -> click.open(page)));
        toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, "5"), LOWEST_LEVEL).run(this::raiseTheLevel);
        toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, "10"), LOWEST_LEVEL).run(this::askWhereCoinsAre);
        toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, "11"), LOWEST_LEVEL).run(this::askForTheMembers);
        toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, "100"), LOWEST_LEVEL).run(click -> {
            click.progress().finishRepeatable();
            click.open("30232-18a.html");
        });

        toMembers(quest.talk(UNION_PRESIDENT_BERNARD), LOWEST_LEVEL).open("30702-05.html");
        toMembers(quest.link(UNION_PRESIDENT_BERNARD, "4"), LOWEST_LEVEL).run(this::hearOfTheMonsters);
    }

    private void registerThePrizes(QuestRegistration quest) {
        Map.of("7", "30232-19.html", "8", "30232-20.html", "9", "30232-21.html")
                .forEach((event, page) -> toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, event), LOWEST_LEVEL)
                        .run(click -> click.open(page)));
        toMembers(
                        quest.link(
                                WAREHOUSE_KEEPER_SORINT,
                                "30232-19.html",
                                "30232-19a.html",
                                "30232-19b.html",
                                "30232-19c.html",
                                "30232-19d.html",
                                "30232-20.html",
                                "30232-20a.html",
                                "30232-20b.html",
                                "30232-20c.html",
                                "30232-20d.html",
                                "30232-21.html",
                                "30232-21a.html",
                                "30232-21b.html",
                                "30232-21c.html",
                                "30232-21d.html"),
                        LOWEST_LEVEL)
                .open();
        Prize.ALL.forEach(prize -> toMembers(quest.link(WAREHOUSE_KEEPER_SORINT, prize.link()), LOWEST_LEVEL)
                .run(click -> buy(click, prize)));
    }

    private void registerACollector(QuestRegistration quest, CoinCollector collector) {
        final int npc = collector.npc();
        final int firstStep = firstStepOf(collector.level());
        if (firstStep > LEVEL_3_MEMBER) {
            quest.talk(npc)
                    .atStep(LEVEL_3_MEMBER, steps(LEVEL_3_COLLECTORS, firstStep - 1))
                    .open(npc + "-54.html");
        }
        toMembers(quest.talk(npc), collector.level()).run(this::meetACollector);

        for (int place = 0; place < collector.wares().size(); place++) {
            final int coin = collector.wares().get(place).coin().getItemId();
            final String page = npc + "-0" + (place + 2) + ".html";
            beforeAGame(quest, collector, String.valueOf(place + 1), click -> {
                click.progress().set(COIN_ASKED_FOR, coin);
                click.open(page);
            });
        }
        Map.of("5", npc + "-06.html", "9", npc + "-53.html", "22", npc + "-01.html")
                .forEach((event, page) -> beforeAGame(quest, collector, event, click -> click.open(page)));
        Map.of("10", 1, "11", 5, "12", 10)
                .forEach(
                        (event, count) -> beforeAGame(quest, collector, event, click -> swap(click, collector, count)));
        Map.of("6", 2, "7", 3, "8", 4)
                .forEach((event, tries) ->
                        beforeAGame(quest, collector, event, click -> beginAGame(click, collector, tries)));

        for (int place = 0; place < GuessingGame.COINS; place++) {
            for (Colour colour : Colour.values()) {
                final int turn = place;
                final int event = 13 + (place * Colour.values().length) + colour.ordinal();
                toMembers(quest.link(npc, String.valueOf(event)), collector.level())
                        .run(click -> guess(click, turn, colour));
            }
        }
    }

    /** While a game is open the collector talks of nothing else. */
    private static void beforeAGame(
            QuestRegistration quest, CoinCollector collector, String event, Consumer<QuestClick> handler) {
        toMembers(quest.link(collector.npc(), event), collector.level()).run(click -> {
            final GuessingGame game = gameOf(click);
            if (game.isOpen()) {
                click.open(game.page());
            } else {
                handler.accept(click);
            }
        });
    }

    /** At the steps of a member of this level or a higher one. */
    private static <T> T toMembers(StepChoice<T> choice, int level) {
        final int first = firstStepOf(level);
        return choice.atStep(first, steps(first + 1, LEVEL_1_MEMBER));
    }

    private static int firstStepOf(int level) {
        return switch (level) {
            case 1 -> LEVEL_1_MEMBER;
            case 2 -> LEVEL_2_MEMBER;
            default -> LEVEL_3_MEMBER;
        };
    }

    private static int[] steps(int first, int last) {
        return IntStream.rangeClosed(first, last).toArray();
    }

    private void begin(QuestClick click) {
        final Player player = click.player();
        items.give(player, COIN_DIAGRAM, 1);
        showTheMark(player);
        quests.playMilestone(player);
        click.open("30232-05.htm");
    }

    private static void enter(Player player, QuestProgress progress, int step) {
        progress.advanceTo(step);
        showTheMark(player);
    }

    /** The question mark at the edge of the screen. */
    private static void showTheMark(Player player) {
        player.tell(new TutorialMarkShown(QUEST_ID));
    }

    private void hearOfTheForest(QuestClick click, String page) {
        enter(click.player(), click.progress(), FIND_THE_COIN);
        click.open(page);
    }

    private void findKaldisGoldDragon(QuestKill kill) {
        final Player player = kill.player();
        if (items.collect(player, kill.npc(), KALDIS_GOLD_DRAGON, 1, 1, CHANCE_OF_KALDIS_GOLD_DRAGON)) {
            kill.progress().advanceQuietlyTo(RETURN_TO_SORINT);
            showTheMark(player);
        }
    }

    private void joinTheGuild(QuestTalk talk) {
        final Player player = talk.player();
        if (!items.take(player, KALDIS_GOLD_DRAGON, 1)) {
            talk.open("30232-06.html");
            return;
        }

        items.takeAll(player, COIN_DIAGRAM);
        items.give(player, MEMBERSHIP_3, 1);
        enter(player, talk.progress(), LEVEL_3_MEMBER);
        talk.open("30232-07.html");
    }

    /** The old quest turned the journal of a higher member back here, only the card tells their level. */
    private void greetALevel3Member(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, MEMBERSHIP_1)) {
            talk.progress().advanceQuietlyTo(LEVEL_1_MEMBER);
            talk.open("30232-12.html");
        } else if (items.has(player, MEMBERSHIP_2)) {
            talk.progress().advanceQuietlyTo(LEVEL_2_MEMBER);
            talk.open("30232-11.html");
        } else {
            if (!items.has(player, MEMBERSHIP_3)) {
                items.give(player, MEMBERSHIP_3, 1);
            }
            talk.open("30232-10.html");
        }
    }

    private void askForTheMembers(QuestClick click) {
        if (click.progress().isAtStep(LEVEL_3_MEMBER)) {
            enter(click.player(), click.progress(), LEVEL_3_COLLECTORS);
        }
        click.open("30232-23.html");
    }

    private void askWhereCoinsAre(QuestClick click) {
        if (click.progress().isAtStep(LEVEL_3_MEMBER, LEVEL_3_COLLECTORS)) {
            enter(click.player(), click.progress(), QUESTION_FOR_BERNARD);
        }
        click.open("30232-22.html");
    }

    private void hearOfTheMonsters(QuestClick click) {
        if (click.progress().isAtStep(LEVEL_3_MEMBER, LEVEL_3_COLLECTORS, QUESTION_FOR_BERNARD)) {
            enter(click.player(), click.progress(), MONSTERS_WITH_COINS);
        }
        click.open("30702-06.html");
    }

    private void raiseTheLevel(QuestClick click) {
        if (click.progress().isAtStep(LEVEL_1_MEMBER)) {
            click.open("30232-15.html");
        } else if (click.progress().isAtStep(LEVEL_2_MEMBER, MOVING_UP_TO_LEVEL_1)) {
            moveUpToLevel1(click);
        } else {
            moveUpToLevel2(click);
        }
    }

    private void moveUpToLevel2(QuestClick click) {
        final Player player = click.player();
        final QuestProgress progress = click.progress();
        if (items.take(player, COINS_FOR_LEVEL_2)) {
            items.takeAll(player, MEMBERSHIP_3);
            items.give(player, MEMBERSHIP_2, 1);
            enter(player, progress, LEVEL_2_MEMBER);
            click.open("30232-16.html");
            return;
        }

        if (!progress.isAtStep(MOVING_UP_TO_LEVEL_2)) {
            enter(player, progress, MOVING_UP_TO_LEVEL_2);
        }
        click.open("30232-13.html");
    }

    private void moveUpToLevel1(QuestClick click) {
        final Player player = click.player();
        final QuestProgress progress = click.progress();
        if (items.take(player, COINS_FOR_LEVEL_1)) {
            items.takeAll(player, MEMBERSHIP_2);
            items.give(player, MEMBERSHIP_1, 1);
            enter(player, progress, LEVEL_1_MEMBER);
            click.open("30232-17.html");
            return;
        }

        if (!progress.isAtStep(MOVING_UP_TO_LEVEL_1)) {
            enter(player, progress, MOVING_UP_TO_LEVEL_1);
        }
        click.open("30232-14.html");
    }

    private void buy(QuestClick click, Prize prize) {
        switch (items.exchange(click.player(), prize.price(), List.of(Items.item(prize.item(), 1)))) {
            case DONE -> {
                quests.playMilestone(click.player());
                click.open(prize.page());
            }
            case NOT_ENOUGH -> click.open("30232-24.html");
            case REFUSED -> {}
        }
    }

    private static GuessingGame gameOf(QuestClick click) {
        return new GuessingGame(click.progress(), click.npc().getId());
    }

    private void meetACollector(QuestTalk talk) {
        final int npc = talk.npc().getId();
        final GuessingGame game = new GuessingGame(talk.progress(), npc);
        talk.progress().set(COIN_ASKED_FOR, 0);
        talk.open(game.isOpen() ? game.page() : npc + "-01.html");
    }

    private void swap(QuestClick click, CoinCollector collector, int count) {
        final Optional<Ware> ware = collector.wareOf(click.progress().get(COIN_ASKED_FOR));
        final Exchanged outcome = ware.map(asked -> items.exchange(
                        click.player(),
                        asked.priceOf(count),
                        List.of(asked.coin().times(count))))
                .orElse(Exchanged.NOT_ENOUGH);
        switch (outcome) {
            case DONE -> {
                click.progress().set(COIN_ASKED_FOR, 0);
                quests.playMilestone(click.player());
                click.open(collector.npc() + "-07.html");
            }
            case NOT_ENOUGH -> click.open(collector.npc() + "-10.html");
            case REFUSED -> {}
        }
    }

    private void beginAGame(QuestClick click, CoinCollector collector, int tries) {
        final Optional<Ware> ware = collector.wareOf(click.progress().get(COIN_ASKED_FOR));
        if (ware.isEmpty() || !items.take(click.player(), ware.get().stakeFor(tries))) {
            click.open(collector.npc() + "-10.html");
            return;
        }

        click.progress().set(COIN_ASKED_FOR, 0);
        final GuessingGame game = gameOf(click);
        game.begin(ware.get().coin().getItemId(), tries);
        click.open(game.page());
    }

    private void guess(QuestClick click, int turn, Colour colour) {
        final GuessingGame game = gameOf(click);
        if (!game.isOpen()) {
            click.openNothingHere();
        } else if (game.name(turn, colour)) {
            items.give(click.player(), game.prize(), 1);
            click.open(click.npc().getId() + "-20.html");
        } else {
            click.open(game.page());
        }
    }
}
