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
package app.l2nx.highfive.scripts.quests.Q00308_ReedFieldMaintenance;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00238_SuccessFailureOfBusiness.Q00238_SuccessFailureOfBusiness;
import app.l2nx.highfive.scripts.quests.Q00309_ForAGoodCause.Q00309_ForAGoodCause;
import app.l2nx.highfive.scripts.quests.mucrokian.MucrokianCourse;
import app.l2nx.highfive.scripts.quests.mucrokian.MucrokianHunt;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Reed Field Maintenance (308)<br>
 * Original Jython script by Bloodshed.
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00308_ReedFieldMaintenance implements Script {
    // NPC
    private static final int KATENSA = 32646;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final MucrokianHunt HUNT = MucrokianHunt.builder()
            .npc(KATENSA)
            .prerequisite(Q00238_SuccessFailureOfBusiness.class)
            .monsters(Map.of(
                    22650, 218, // Mucrokian Fanatic
                    22651, 258, // Mucrokian Ascetic
                    22652, 248, // Mucrokian Savior
                    22653, 290, // Mucrokian Preacher
                    22654, 220, // Contaminated Mucrokian
                    22655, 124)) // Awakened Mucrokian
            .doubleHideMonster(22655)
            .hide(14871) // Mucrokian Hide
            .doubleHide(14872) // Awakened Mucrokian Hide
            .doubleHidesOfAKill(1)
            .fullPricePage("32646-12.html")
            .cheapPage("32646-09.html")
            .paidPage("32646-14.html")
            .shortPage("32646-13.html")
            .build();

    private final Quests quests;
    private final MucrokianCourse course;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 308);

        quest.start(KATENSA)
                .requires(player -> !isAtTheOtherSide(player), "32646-15.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32646-00.html")
                .offer("32646-01.htm")
                .pages("32646-02.htm", "32646-03.htm")
                .accept("32646-04.html", this::showTheWay);
        quest.talk(KATENSA).atAnyStep().run(this::greet);
        quest.link(KATENSA, "32646-06.html", "32646-07.html", "32646-08.html", "32646-10.html")
                .atAnyStep()
                .open();
        quest.link(KATENSA, "32646-11.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("32646-11.html");
        });

        course.register(quest, HUNT);
    }

    private boolean isAtTheOtherSide(Player player) {
        return quests.of(player, Q00309_ForAGoodCause.class).isStarted();
    }

    private void showTheWay(QuestClick click) {
        Radar.flag(click.player(), 77325, 205773, -3432);
        click.open("32646-04.html");
    }

    private void greet(QuestTalk talk) {
        if (isAtTheOtherSide(talk.player())) {
            talk.open("32646-15.html");
            return;
        }

        talk.open(course.hasHides(talk.player(), HUNT) ? "32646-06.html" : "32646-05.html");
    }
}
