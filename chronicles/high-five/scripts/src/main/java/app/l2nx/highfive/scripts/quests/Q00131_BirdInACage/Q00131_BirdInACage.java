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
package app.l2nx.highfive.scripts.quests.Q00131_BirdInACage;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Bird in a Cage (131)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00131_BirdInACage implements Script {
    // NPCs
    private static final int KANIS = 32264;
    private static final int PARME = 32271;

    // Items
    private static final int ECHO_CRYSTAL_OF_FREE_THOUGHT = 9783;
    private static final int PARMES_LETTER = 9784;
    private static final int FIRE_STONE = 9546;

    // Locations
    private static final Location INSTANCE_EXIT = new Location(143281, 148843, -12004);

    // Misc
    private static final int MIN_LEVEL = 78;

    private static final int HEAR_THE_STORY = 1;
    private static final int RESCUE_PARME = 2;
    private static final int DELIVER_THE_LETTER = 3;

    /** Where Kanis stands within a step: both talks have a break the player may leave at. */
    private static final QuestCounter FIRST_HALF_HEARD = QuestCounter.named("firstHalfHeard");

    private static final QuestCounter LETTER_HANDED_OVER = QuestCounter.named("letterHandedOver");

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 131).items(ECHO_CRYSTAL_OF_FREE_THOUGHT, PARMES_LETTER);

        quest.start(KANIS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32264-02.html")
                .offer("32264-01.htm")
                .accept("32264-04.html");
        quest.talk(KANIS).atStep(HEAR_THE_STORY).run(this::continueTheStory);
        quest.talk(KANIS).atStep(RESCUE_PARME).open("32264-13.html");
        quest.talk(KANIS).atStep(DELIVER_THE_LETTER).run(this::askForTheLetter);
        quest.giveAgain(items, KANIS, ECHO_CRYSTAL_OF_FREE_THOUGHT, RESCUE_PARME, DELIVER_THE_LETTER);

        quest.link(KANIS, "32264-06.html")
                .atStep(HEAR_THE_STORY)
                .run(click -> showAt(click, FIRST_HALF_HEARD, false, "32264-06.html"));
        quest.link(KANIS, "32264-07.html").atStep(HEAR_THE_STORY).run(this::hearTheFirstHalf);
        for (String page : new String[] {"32264-09.html", "32264-10.html", "32264-11.html"}) {
            quest.link(KANIS, page).atStep(HEAR_THE_STORY).run(click -> showAt(click, FIRST_HALF_HEARD, true, page));
        }
        quest.link(KANIS, "32264-12.html").atStep(HEAR_THE_STORY).run(this::takeTheCrystal);
        quest.link(KANIS, "32264-14.html", "32264-15.html").atStep(RESCUE_PARME).open();
        quest.link(KANIS, "32264-17.html").atStep(DELIVER_THE_LETTER).run(this::handOverTheLetter);
        quest.link(KANIS, "32264-19.html").atStep(DELIVER_THE_LETTER).run(this::reward);

        quest.talk(PARME).atStep(HEAR_THE_STORY).open("32271-01.html");
        // Who has lost her letter comes back for another one.
        quest.talk(PARME).atStep(RESCUE_PARME, DELIVER_THE_LETTER).open("32271-02.html");
        quest.link(PARME, "32271-03.html")
                .atStep(RESCUE_PARME, DELIVER_THE_LETTER)
                .open();
        quest.link(PARME, "32271-04.html")
                .atStep(RESCUE_PARME, DELIVER_THE_LETTER)
                .run(this::leaveTheCave);
    }

    private void continueTheStory(QuestTalk talk) {
        talk.open(talk.progress().get(FIRST_HALF_HEARD) > 0 ? "32264-08.html" : "32264-05.html");
    }

    private void askForTheLetter(QuestTalk talk) {
        talk.open(talk.progress().get(LETTER_HANDED_OVER) > 0 ? "32264-18.html" : "32264-16.html");
    }

    private void showAt(QuestClick click, QuestCounter counter, boolean passed, String page) {
        if ((click.progress().get(counter) > 0) == passed) {
            click.open(page);
        }
    }

    private void hearTheFirstHalf(QuestClick click) {
        if (click.progress().get(FIRST_HALF_HEARD) == 0) {
            click.progress().set(FIRST_HALF_HEARD, 1);
            click.open("32264-07.html");
        }
    }

    private void takeTheCrystal(QuestClick click) {
        if (click.progress().get(FIRST_HALF_HEARD) > 0) {
            items.give(click.player(), ECHO_CRYSTAL_OF_FREE_THOUGHT, 1);
            click.progress().advanceTo(RESCUE_PARME);
            click.open("32264-12.html");
        }
    }

    private void leaveTheCave(QuestClick click) {
        if ((click.progress().get(LETTER_HANDED_OVER) == 0) && !items.has(click.player(), PARMES_LETTER)) {
            items.give(click.player(), PARMES_LETTER, 1);
        }
        if (click.progress().isAtStep(RESCUE_PARME)) {
            click.progress().advanceTo(DELIVER_THE_LETTER);
        }
        movements.teleport(click.player(), INSTANCE_EXIT, 0);
        click.open("32271-04.html");
    }

    private void handOverTheLetter(QuestClick click) {
        if ((click.progress().get(LETTER_HANDED_OVER) == 0) && items.has(click.player(), PARMES_LETTER)) {
            items.takeAll(click.player(), PARMES_LETTER);
            click.progress().set(LETTER_HANDED_OVER, 1);
            click.open("32264-17.html");
        }
    }

    private void reward(QuestClick click) {
        if ((click.progress().get(LETTER_HANDED_OVER) == 0)
                || !items.has(click.player(), ECHO_CRYSTAL_OF_FREE_THOUGHT)) {
            return;
        }

        quests.rewardExperience(click.player(), 250677, 25019);
        items.give(click.player(), FIRE_STONE + ClockBridge.random().nextInt(4), 4);
        click.progress().finish();
        click.open("32264-19.html");
    }
}
