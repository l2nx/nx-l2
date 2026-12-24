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
package app.l2nx.highfive.scripts.quests.Q00192_SevenSignsSeriesOfDoubt;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.Movie;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Seven Signs, Series of Doubt (192)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00192_SevenSignsSeriesOfDoubt implements Script {
    // NPCs
    private static final int HOLLINT = 30191;
    private static final int HECTOR = 30197;
    private static final int STAN = 30200;
    private static final int CROOP = 30676;
    private static final int UNIDENTIFIED_BODY = 32568;

    // Items
    private static final int CROOPS_INTRODUCTION = 13813;
    private static final int JACOBS_NECKLACE = 13814;
    private static final int CROOPS_LETTER = 13815;

    // Misc
    private static final int MIN_LEVEL = 79;
    private static final Duration LENGTH_OF_THE_MOVIE = Duration.ofSeconds(32);
    private static final Location BESIDE_CROOP = new Location(81654, 54851, -1513);

    private static final int HEAR_THE_STORIES = 1;
    private static final int ASK_CROOP_AGAIN = 2;
    private static final int ASK_HECTOR = 3;
    private static final int ASK_STAN = 4;
    private static final int SEARCH_THE_SCENE = 5;
    private static final int BRING_THE_NECKLACE = 6;
    private static final int ARRANGE_THE_SERVICE = 7;

    private final Quests quests;
    private final Items items;
    private final Scenes scenes;
    private final Movements movements;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 192).items(CROOPS_INTRODUCTION, JACOBS_NECKLACE, CROOPS_LETTER);

        registerCroop(quest);

        quest.talk(HECTOR).atStep(ASK_HECTOR).run(talk -> openFor(talk, CROOPS_INTRODUCTION, "30197-01.html"));
        quest.link(HECTOR, "30197-02.html").atStep(ASK_HECTOR).open();
        quest.link(HECTOR, "30197-03.html").atStep(ASK_HECTOR).run(this::showTheIntroduction);
        quest.talk(HECTOR)
                .atStep(ASK_STAN, SEARCH_THE_SCENE, BRING_THE_NECKLACE, ARRANGE_THE_SERVICE)
                .open("30197-04.html");

        quest.talk(STAN).atStep(ASK_STAN).open("30200-01.html");
        quest.link(STAN, "30200-02.html", "30200-03.html").atStep(ASK_STAN).open();
        quest.link(STAN, "30200-04.html").atStep(ASK_STAN).run(click -> {
            click.progress().advanceTo(SEARCH_THE_SCENE);
            click.open("30200-04.html");
        });
        quest.talk(STAN)
                .atStep(SEARCH_THE_SCENE, BRING_THE_NECKLACE, ARRANGE_THE_SERVICE)
                .open("30200-05.html");

        registerTheBody(quest);

        quest.talk(HOLLINT).atStep(ARRANGE_THE_SERVICE).run(talk -> openFor(talk, CROOPS_LETTER, "30191-01.html"));
        quest.link(HOLLINT, "30191-02.html").atStep(ARRANGE_THE_SERVICE).open();
        quest.link(HOLLINT, "reward").atStep(ARRANGE_THE_SERVICE).run(this::reward);
    }

    private void registerCroop(QuestRegistration quest) {
        quest.start(CROOP)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30676-04.html")
                .offer("30676-01.htm")
                .pages("30676-02.htm")
                .accept("30676-03.html");
        quest.talk(CROOP).atStep(HEAR_THE_STORIES).open("30676-06.html");
        quest.link(CROOP, "video").atStep(HEAR_THE_STORIES).run(this::showTheMovie);
        quest.talk(CROOP).atStep(ASK_CROOP_AGAIN).run(talk -> {
            items.give(talk.player(), CROOPS_INTRODUCTION, 1);
            talk.progress().advanceTo(ASK_HECTOR);
            talk.open("30676-07.html");
        });
        quest.talk(CROOP).atStep(ASK_HECTOR, ASK_STAN, SEARCH_THE_SCENE).open("30676-08.html");
        quest.giveAgain(items, CROOP, CROOPS_INTRODUCTION, ASK_HECTOR);

        quest.talk(CROOP).atStep(BRING_THE_NECKLACE).run(talk -> openFor(talk, JACOBS_NECKLACE, "30676-09.html"));
        quest.link(CROOP, "30676-10.html", "30676-11.html", "30676-12.html", "30676-13.html")
                .atStep(BRING_THE_NECKLACE)
                .open();
        quest.link(CROOP, "30676-14.html").atStep(BRING_THE_NECKLACE).run(this::exchangeTheNecklace);
        quest.giveAgain(items, CROOP, CROOPS_LETTER, ARRANGE_THE_SERVICE);
        quest.talkAfterwards(CROOP).open("30676-05.html");
    }

    private void registerTheBody(QuestRegistration quest) {
        quest.start(UNIDENTIFIED_BODY).closed("32568-04.html");
        quest.talk(UNIDENTIFIED_BODY)
                .atStep(HEAR_THE_STORIES, ASK_CROOP_AGAIN, ASK_HECTOR, ASK_STAN)
                .open("32568-03.html");
        quest.talk(UNIDENTIFIED_BODY).atStep(SEARCH_THE_SCENE).open("32568-01.html");
        quest.link(UNIDENTIFIED_BODY, "32568-02.html").atStep(SEARCH_THE_SCENE).run(click -> {
            items.give(click.player(), JACOBS_NECKLACE, 1);
            click.progress().advanceTo(BRING_THE_NECKLACE);
            click.open("32568-02.html");
        });
        quest.giveAgain(items, UNIDENTIFIED_BODY, JACOBS_NECKLACE, BRING_THE_NECKLACE);
        quest.talkAfterwards(UNIDENTIFIED_BODY).open("32568-04.html");
    }

    private void openFor(QuestTalk talk, int item, String page) {
        if (items.has(talk.player(), item)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void showTheMovie(QuestClick click) {
        final Player player = click.player();
        click.progress().advanceTo(ASK_CROOP_AGAIN);
        scenes.movie(player, Movie.SSQ_SUSPICIOUS_DEATHS);
        timers.with(player).after(LENGTH_OF_THE_MOVIE, () -> {
            // Who breaks the movie off can give the quest up meanwhile.
            if (quests.of(player, getClass()).isStarted()) {
                movements.teleport(player, BESIDE_CROOP);
            }
        });
    }

    private void showTheIntroduction(QuestClick click) {
        if (items.has(click.player(), CROOPS_INTRODUCTION)) {
            items.takeAll(click.player(), CROOPS_INTRODUCTION);
            click.progress().advanceTo(ASK_STAN);
            click.open("30197-03.html");
        }
    }

    private void exchangeTheNecklace(QuestClick click) {
        if (items.has(click.player(), JACOBS_NECKLACE)) {
            items.give(click.player(), CROOPS_LETTER, 1);
            items.takeAll(click.player(), JACOBS_NECKLACE);
            click.progress().advanceTo(ARRANGE_THE_SERVICE);
            click.open("30676-14.html");
        }
    }

    private void reward(QuestClick click) {
        if (!items.has(click.player(), CROOPS_LETTER)) {
            return;
        }
        if (click.player().getLevel() < MIN_LEVEL) {
            click.open("level_check.html");
            return;
        }

        quests.rewardExperience(click.player(), 52_518_015, 5_817_677);
        click.progress().finish();
        click.open("30191-03.html");
    }
}
