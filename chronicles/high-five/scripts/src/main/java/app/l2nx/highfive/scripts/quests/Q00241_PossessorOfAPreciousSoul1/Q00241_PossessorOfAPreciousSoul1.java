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
package app.l2nx.highfive.scripts.quests.Q00241_PossessorOfAPreciousSoul1;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/**
 * Possessor Of A PreciousSoul part 1 (241)<br>
 * Original Jython script by disKret.
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00241_PossessorOfAPreciousSoul1 implements Script {
    // NPCs
    private static final int STEDMIEL = 30692;
    private static final int GABRIELLE = 30753;
    private static final int GILMORE = 30754;
    private static final int KANTABILON = 31042;
    private static final int RAHORAKTI = 31336;
    private static final int TALIEN = 31739;
    private static final int CARADINE = 31740;
    private static final int VIRGIL = 31742;
    private static final int KASSANDRA = 31743;
    private static final int OGMAR = 31744;

    // Mobs
    private static final int BARAHAM = 27113;
    private static final int MALRUK_SUCCUBUS_1 = 20244;
    private static final int MALRUK_SUCCUBUS_TUREN_1 = 20245;
    private static final int MALRUK_SUCCUBUS_2 = 20283;
    private static final int MALRUK_SUCCUBUS_TUREN_2 = 20284;
    private static final int TAIK_ORC_SUPPLY_LEADER = 20669;

    // Items
    private static final int LEGEND_OF_SEVENTEEN = 7587;
    private static final int MALRUK_SUCCUBUS_CLAW = 7597;
    private static final int ECHO_CRYSTAL = 7589;
    private static final int POETRY_BOOK = 7588;
    private static final int CRIMSON_MOSS = 7598;
    private static final int RAHORAKTIS_MEDICINE = 7599;
    private static final int VIRGILS_LETTER = 7677;

    // Misc
    private static final int MIN_LEVEL = 50;
    private static final int CLAWS = 10;
    private static final int MOSSES = 5;
    private static final double CHANCE_OF_A_CLAW = 0.61;
    private static final double CHANCE_OF_A_MOSS = 0.31;
    private static final String NO_SUBCLASS = "no_sub.html";

    private static final int MEET_GABRIELLE = 1;
    private static final int MEET_GILMORE = 2;
    private static final int KILL_BARAHAM = 3;
    private static final int BRING_THE_LEGEND = 4;
    private static final int MEET_KANTABILON = 5;
    private static final int COLLECT_CLAWS = 6;
    private static final int BRING_THE_CLAWS = 7;
    private static final int BRING_THE_CRYSTAL = 8;
    private static final int MEET_STEDMIEL = 9;
    private static final int BRING_THE_BOOK = 10;
    private static final int MEET_VIRGIL = 11;
    private static final int MEET_OGMAR = 12;
    private static final int MEET_RAHORAKTI = 13;
    private static final int COLLECT_MOSS = 14;
    private static final int BRING_THE_MOSS = 15;
    private static final int BRING_THE_MEDICINE = 16;
    private static final int RETURN_TO_VIRGIL = 17;
    private static final int MEET_CARADINE = 18;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 241)
                .items(
                        LEGEND_OF_SEVENTEEN,
                        MALRUK_SUCCUBUS_CLAW,
                        ECHO_CRYSTAL,
                        POETRY_BOOK,
                        CRIMSON_MOSS,
                        RAHORAKTIS_MEDICINE);

        quest.start(TALIEN)
                .requires(player -> (player.getLevel() >= MIN_LEVEL) && playsSubclass(player), "31739-00.htm")
                .offer("31739-01.htm")
                .accept("31739-02.html");

        registerTheLegend(quest);
        registerTheSong(quest);
        registerTheMedicine(quest);

        talk(quest, CARADINE, MEET_CARADINE, "31740-01.html");
        link(quest, CARADINE, MEET_CARADINE, "31740-04.html", click -> click.open("31740-04.html"));
        link(quest, CARADINE, MEET_CARADINE, "31740-05.html", this::reward);
    }

    private void registerTheLegend(QuestRegistration quest) {
        talk(quest, TALIEN, MEET_GABRIELLE, "31739-03.html");
        talk(quest, GABRIELLE, MEET_GABRIELLE, "30753-01.html");
        link(quest, GABRIELLE, MEET_GABRIELLE, "30753-02.html", moveOn("30753-02.html", MEET_GILMORE));
        talk(quest, GABRIELLE, MEET_GILMORE, "30753-03.html");
        talk(quest, GILMORE, MEET_GILMORE, "30754-01.html");
        link(quest, GILMORE, MEET_GILMORE, "30754-02.html", moveOn("30754-02.html", KILL_BARAHAM));
        talk(quest, GILMORE, KILL_BARAHAM, "30754-03.html");

        quest.kill(BARAHAM).atStep(KILL_BARAHAM).byRandomMember().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), LEGEND_OF_SEVENTEEN, 1, 1)) {
                kill.progress().advanceQuietlyTo(BRING_THE_LEGEND);
            }
        });

        talkAbout(quest, TALIEN, BRING_THE_LEGEND, holds(LEGEND_OF_SEVENTEEN, 1), "31739-04.html");
        link(quest, TALIEN, BRING_THE_LEGEND, "31739-05.html", click -> {
            if (handOver(click, LEGEND_OF_SEVENTEEN, 1)) {
                click.progress().advanceTo(MEET_KANTABILON);
                click.open("31739-05.html");
            }
        });
        talk(quest, TALIEN, MEET_KANTABILON, "31739-06.html");
    }

    private void registerTheSong(QuestRegistration quest) {
        talk(quest, KANTABILON, MEET_KANTABILON, "31042-01.html");
        link(quest, KANTABILON, MEET_KANTABILON, "31042-02.html", moveOn("31042-02.html", COLLECT_CLAWS));
        talk(quest, KANTABILON, COLLECT_CLAWS, "31042-04.html");

        quest.kill(MALRUK_SUCCUBUS_1, MALRUK_SUCCUBUS_TUREN_1, MALRUK_SUCCUBUS_2, MALRUK_SUCCUBUS_TUREN_2)
                .atStep(COLLECT_CLAWS)
                .byRandomMember()
                .run(kill -> {
                    if (items.collect(kill.player(), kill.npc(), MALRUK_SUCCUBUS_CLAW, 1, CLAWS, CHANCE_OF_A_CLAW)) {
                        kill.progress().advanceQuietlyTo(BRING_THE_CLAWS);
                    }
                });

        talkAbout(quest, KANTABILON, BRING_THE_CLAWS, holds(MALRUK_SUCCUBUS_CLAW, CLAWS), "31042-03.html");
        link(quest, KANTABILON, BRING_THE_CLAWS, "31042-05.html", click -> {
            if (handOver(click, MALRUK_SUCCUBUS_CLAW, CLAWS)) {
                items.give(click.player(), ECHO_CRYSTAL, 1);
                click.progress().advanceTo(BRING_THE_CRYSTAL);
                click.open("31042-05.html");
            }
        });
        talk(quest, KANTABILON, BRING_THE_CRYSTAL, "31042-06.html");
        talkAbout(quest, TALIEN, BRING_THE_CRYSTAL, holds(ECHO_CRYSTAL, 1), "31739-07.html");
        link(quest, TALIEN, BRING_THE_CRYSTAL, "31739-08.html", click -> {
            if (handOver(click, ECHO_CRYSTAL, 1)) {
                click.progress().advanceTo(MEET_STEDMIEL);
                click.open("31739-08.html");
            }
        });
        talk(quest, TALIEN, MEET_STEDMIEL, "31739-09.html");

        talk(quest, STEDMIEL, MEET_STEDMIEL, "30692-01.html");
        link(quest, STEDMIEL, MEET_STEDMIEL, "30692-02.html", click -> {
            items.give(click.player(), POETRY_BOOK, 1);
            click.progress().advanceTo(BRING_THE_BOOK);
            click.open("30692-02.html");
        });
        talk(quest, STEDMIEL, BRING_THE_BOOK, "30692-03.html");
        talkAbout(quest, TALIEN, BRING_THE_BOOK, holds(POETRY_BOOK, 1), "31739-10.html");
        link(quest, TALIEN, BRING_THE_BOOK, "31739-11.html", click -> {
            if (handOver(click, POETRY_BOOK, 1)) {
                click.progress().advanceTo(MEET_VIRGIL);
                click.open("31739-11.html");
            }
        });
        talk(quest, TALIEN, MEET_VIRGIL, "31739-12.html");
    }

    private void registerTheMedicine(QuestRegistration quest) {
        talk(quest, VIRGIL, MEET_VIRGIL, "31742-01.html");
        link(quest, VIRGIL, MEET_VIRGIL, "31742-02.html", moveOn("31742-02.html", MEET_OGMAR));
        talk(quest, VIRGIL, MEET_OGMAR, "31742-03.html");
        talk(quest, OGMAR, MEET_OGMAR, "31744-01.html");
        link(quest, OGMAR, MEET_OGMAR, "31744-02.html", moveOn("31744-02.html", MEET_RAHORAKTI));
        talk(quest, OGMAR, MEET_RAHORAKTI, "31744-03.html");
        talk(quest, RAHORAKTI, MEET_RAHORAKTI, "31336-01.html");
        link(quest, RAHORAKTI, MEET_RAHORAKTI, "31336-02.html", moveOn("31336-02.html", COLLECT_MOSS));
        talk(quest, RAHORAKTI, COLLECT_MOSS, "31336-04.html");

        quest.kill(TAIK_ORC_SUPPLY_LEADER).atStep(COLLECT_MOSS).byRandomMember().run(kill -> {
            if (items.collect(kill.player(), kill.npc(), CRIMSON_MOSS, 1, MOSSES, CHANCE_OF_A_MOSS)) {
                kill.progress().advanceQuietlyTo(BRING_THE_MOSS);
            }
        });

        talkAbout(quest, RAHORAKTI, BRING_THE_MOSS, holds(CRIMSON_MOSS, MOSSES), "31336-03.html");
        link(quest, RAHORAKTI, BRING_THE_MOSS, "31336-05.html", click -> {
            if (handOver(click, CRIMSON_MOSS, MOSSES)) {
                items.give(click.player(), RAHORAKTIS_MEDICINE, 1);
                click.progress().advanceTo(BRING_THE_MEDICINE);
                click.open("31336-05.html");
            }
        });
        talk(quest, RAHORAKTI, BRING_THE_MEDICINE, "31336-06.html");
        talkAbout(quest, KASSANDRA, BRING_THE_MEDICINE, holds(RAHORAKTIS_MEDICINE, 1), "31743-01.html");
        link(quest, KASSANDRA, BRING_THE_MEDICINE, "31743-02.html", click -> {
            if (handOver(click, RAHORAKTIS_MEDICINE, 1)) {
                click.progress().advanceTo(RETURN_TO_VIRGIL);
                click.open("31743-02.html");
            }
        });
        talk(quest, KASSANDRA, RETURN_TO_VIRGIL, "31743-03.html");
        talk(quest, VIRGIL, RETURN_TO_VIRGIL, "31742-04.html");
        link(quest, VIRGIL, RETURN_TO_VIRGIL, "31742-05.html", moveOn("31742-05.html", MEET_CARADINE));
        talk(quest, VIRGIL, MEET_CARADINE, "31742-06.html");
    }

    private void reward(QuestClick click) {
        items.give(click.player(), VIRGILS_LETTER, 1);
        quests.rewardExperience(click.player(), 263_043, 0);
        click.progress().finish();
        click.open("31740-05.html");
    }

    private void talk(QuestRegistration quest, int npc, int step, String page) {
        talkAbout(quest, npc, step, _ -> true, page);
    }

    /** Who does not meet the condition finds nothing here. */
    private void talkAbout(QuestRegistration quest, int npc, int step, Predicate<Player> condition, String page) {
        quest.talk(npc).atStep(step).run(talk -> {
            if (!playsSubclass(talk.player())) {
                talk.open(NO_SUBCLASS);
            } else if (condition.test(talk.player())) {
                talk.open(page);
            } else {
                talk.openNothingHere();
            }
        });
    }

    private void link(QuestRegistration quest, int npc, int step, String event, Consumer<QuestClick> handler) {
        quest.link(npc, event).atStep(step).run(click -> {
            if (playsSubclass(click.player())) {
                handler.accept(click);
            } else {
                click.open(NO_SUBCLASS);
            }
        });
    }

    private static Consumer<QuestClick> moveOn(String page, int nextStep) {
        return click -> {
            click.progress().advanceTo(nextStep);
            click.open(page);
        };
    }

    private Predicate<Player> holds(int item, int count) {
        return player -> items.count(player, item) >= count;
    }

    /** Takes all of them; who has fewer than asked for reads that there is nothing here. */
    private boolean handOver(QuestClick click, int item, int count) {
        if (items.count(click.player(), item) < count) {
            click.openNothingHere();
            return false;
        }
        items.takeAll(click.player(), item);
        return true;
    }

    private static boolean playsSubclass(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay();
    }
}
