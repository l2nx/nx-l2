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
package app.l2nx.highfive.scripts.quests.Q00119_LastImperialPrince;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Last Imperial Prince (119)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00119_LastImperialPrince implements Script {
    // NPCs
    private static final int NAMELESS_SPIRIT = 31453;
    private static final int DEVORIN = 32009;

    // Item
    private static final int ANTIQUE_BROOCH = 7262;

    // Misc
    private static final int MIN_LEVEL = 74;

    private static final int GO_TO_NURSE_DEVORIN = 1;
    private static final int RETURN_TO_THE_NAMELESS_SPIRIT = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 119);

        quest.start(NAMELESS_SPIRIT)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL) && items.has(player, ANTIQUE_BROOCH),
                        "31453-05.html")
                .offer("31453-01.htm")
                .pages("31453-02.htm", "31453-03.htm")
                .accept("31453-04.html");
        quest.talk(NAMELESS_SPIRIT).atStep(GO_TO_NURSE_DEVORIN).run(this::askAboutTheBrooch);
        quest.talk(NAMELESS_SPIRIT).atStep(RETURN_TO_THE_NAMELESS_SPIRIT).open("31453-09.html");
        quest.link(NAMELESS_SPIRIT, "31453-10.html")
                .atStep(RETURN_TO_THE_NAMELESS_SPIRIT)
                .open();
        quest.link(NAMELESS_SPIRIT, "31453-11.html")
                .atStep(RETURN_TO_THE_NAMELESS_SPIRIT)
                .run(this::reward);
        quest.talkAfterwards(NAMELESS_SPIRIT).open("31453-06.html");

        quest.talk(DEVORIN).atStep(GO_TO_NURSE_DEVORIN).open("32009-01.html");
        quest.talk(DEVORIN).atStep(RETURN_TO_THE_NAMELESS_SPIRIT).open("32009-05.html");
        quest.link(DEVORIN, "brooch").atStep(GO_TO_NURSE_DEVORIN).run(this::showTheBrooch);
        quest.link(DEVORIN, "32009-04.html").atStep(GO_TO_NURSE_DEVORIN).run(this::hearTheLullaby);
    }

    private void askAboutTheBrooch(QuestTalk talk) {
        if (items.has(talk.player(), ANTIQUE_BROOCH)) {
            talk.open("31453-07.html");
        } else {
            talk.progress().drop();
            talk.open("31453-08.html");
        }
    }

    private void showTheBrooch(QuestClick click) {
        click.open(items.has(click.player(), ANTIQUE_BROOCH) ? "32009-02.html" : "32009-03.html");
    }

    private void hearTheLullaby(QuestClick click) {
        if (items.has(click.player(), ANTIQUE_BROOCH)) {
            click.progress().advanceTo(RETURN_TO_THE_NAMELESS_SPIRIT);
            click.open("32009-04.html");
        }
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 150292);
        quests.rewardExperience(click.player(), 902439, 90067);
        click.progress().finish();
        click.open("31453-11.html");
    }
}
