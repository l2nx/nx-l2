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
package app.l2nx.highfive.scripts.quests.Q10288_SecretMission;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Secret Mission (10288)
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class Q10288_SecretMission implements Script {
    // NPCs
    private static final int DOMINIC = 31350;
    private static final int AQUILANI = 32780;
    private static final int GREYMORE = 32757;

    // Item
    private static final int LETTER = 15529;

    // Location
    private static final Location BESIDE_GREYMORE = new Location(118833, -80589, -2688);

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final int MEET_AQUILANI = 1;
    private static final int MEET_GREYMORE = 2;

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10288).items(LETTER);

        quest.start(DOMINIC)
                .offer("31350-01.htm")
                .requires(click -> isStrongEnough(click.player()), "31350-02b.html")
                .pages("31350-02.html", "31350-04.htm")
                .link("31350-03.html", player -> isStrongEnough(player) ? "31350-03.html" : "31350-02b.html")
                .accept("31350-05.htm", this::begin);
        quest.talk(DOMINIC).atStep(MEET_AQUILANI).open("31350-06.html");
        quest.giveAgain(items, DOMINIC, LETTER, MEET_AQUILANI, MEET_GREYMORE);
        quest.talkAfterwards(DOMINIC).open("31350-07.html");

        quest.talk(AQUILANI).atStep(MEET_AQUILANI).run(talk -> askForTheLetter(talk, "32780-01.html"));
        quest.link(AQUILANI, "32780-02.html").atStep(MEET_AQUILANI).open();
        quest.link(AQUILANI, "32780-03.html").atStep(MEET_AQUILANI).run(this::showTheLetter);
        quest.talk(AQUILANI).atStep(MEET_GREYMORE).open("32780-04.html");

        quest.talk(GREYMORE).atStep(MEET_GREYMORE).run(talk -> askForTheLetter(talk, "32757-01.html"));
        quest.link(GREYMORE, "32757-02.html").atStep(MEET_GREYMORE).open();
        quest.link(GREYMORE, "32757-03.html").atStep(MEET_GREYMORE).run(this::deliverTheLetter);

        on.requirePage("32780-06.html");
        on.npc(AQUILANI)
                .firstTalk(talk -> talk.open(isOfTheFamily(talk.player()) ? "32780-05.html" : "32780.html"))
                .link("32780-06.html", click -> forTheFamily(click, () -> click.open("32780-06.html")))
                .link(
                        "teleport",
                        click -> forTheFamily(click, () -> movements.teleport(click.player(), BESIDE_GREYMORE)));
    }

    private static boolean isStrongEnough(Player player) {
        return player.getLevel() >= MIN_LEVEL;
    }

    /** Who has done the mission is brought to Greymore by Aquilani from then on. */
    private boolean isOfTheFamily(Player player) {
        return quests.of(player, getClass()).isCompleted();
    }

    private void forTheFamily(Click click, Runnable favor) {
        if (isOfTheFamily(click.player())) {
            favor.run();
        } else {
            click.openNothingHere();
        }
    }

    private void begin(QuestClick click) {
        items.give(click.player(), LETTER, 1);
        click.open("31350-05.htm");
    }

    private void askForTheLetter(QuestTalk talk, String page) {
        if (items.has(talk.player(), LETTER)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private void showTheLetter(QuestClick click) {
        if (!items.has(click.player(), LETTER)) {
            click.openNothingHere();
            return;
        }

        click.progress().advanceTo(MEET_GREYMORE);
        click.open("32780-03.html");
    }

    private void deliverTheLetter(QuestClick click) {
        final Player player = click.player();
        if (!items.has(player, LETTER)) {
            click.openNothingHere();
            return;
        }

        items.rewardAdena(player, 106_583);
        quests.rewardExperience(player, 417_788, 46_320);
        click.progress().finish();
        click.open("32757-03.html");
    }
}
