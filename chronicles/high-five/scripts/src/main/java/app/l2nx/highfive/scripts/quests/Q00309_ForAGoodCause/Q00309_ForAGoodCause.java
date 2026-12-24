/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00309_ForAGoodCause;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00239_WontYouJoinUs.Q00239_WontYouJoinUs;
import app.l2nx.highfive.scripts.quests.Q00308_ReedFieldMaintenance.Q00308_ReedFieldMaintenance;
import app.l2nx.highfive.scripts.quests.mucrokian.MucrokianCourse;
import app.l2nx.highfive.scripts.quests.mucrokian.MucrokianHunt;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * For A Good Cause (309)
 * @author nonom, Zoey76, Joxit
 * @version 2011/09/30 based on official server Naia
 */
@RequiredArgsConstructor
public final class Q00309_ForAGoodCause implements Script {
    // NPC
    private static final int ATRA = 32647;

    // Misc
    private static final int MIN_LEVEL = 82;

    private static final MucrokianHunt HUNT = MucrokianHunt.builder()
            .npc(ATRA)
            .prerequisite(Q00239_WontYouJoinUs.class)
            .monsters(Map.of(
                    22650, 218, // Mucrokian Fanatic
                    22651, 258, // Mucrokian Ascetic
                    22652, 248, // Mucrokian Savior
                    22653, 290, // Mucrokian Preacher
                    22654, 124, // Contaminated Mucrokian
                    22655, 220)) // Awakened Mucrokian
            .doubleHideMonster(22654)
            .hide(14873) // Mucrokian Hide
            .doubleHide(14874) // Fallen Mucrokian Hide
            .doubleHidesOfAKill(2)
            .fullPricePage("32647-09.html")
            .cheapPage("32647-11.html")
            .paidPage("32647-16.html")
            .shortPage("32647-15.html")
            .build();

    private final Quests quests;
    private final MucrokianCourse course;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 309);

        quest.start(ATRA)
                .requires(player -> !isAtTheOtherSide(player), "32647-17.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32647-00.html")
                .offer("32647-01.htm")
                .pages("32647-02.htm", "32647-03.htm", "32647-04.htm")
                .accept("32647-05.html", this::showTheWay);
        on.requirePage("32647-07.html");
        // The refusal sounds like a finished quest, and no quest is there to finish.
        on.npc(ATRA).link("32647-07.html", click -> {
            if (quests.of(click.player(), getClass()).mayBegin()) {
                click.player().tell(new SoundPlayed("ItemSound.quest_finish"));
                click.open("32647-07.html");
            }
        });
        quest.talk(ATRA).atAnyStep().run(this::greet);
        quest.link(ATRA, "32647-08.html", "32647-10.html", "32647-12.html", "32647-13.html")
                .atAnyStep()
                .open();
        quest.link(ATRA, "32647-14.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("32647-14.html");
        });

        course.register(quest, HUNT);
    }

    private boolean isAtTheOtherSide(Player player) {
        return quests.of(player, Q00308_ReedFieldMaintenance.class).isStarted();
    }

    private void showTheWay(QuestClick click) {
        Radar.flag(click.player(), 77325, 205773, -3432);
        click.open("32647-05.html");
    }

    private void greet(QuestTalk talk) {
        if (isAtTheOtherSide(talk.player())) {
            talk.open("32647-17.html");
            return;
        }

        talk.open(course.hasHides(talk.player(), HUNT) ? "32647-08.html" : "32647-06.html");
    }
}
