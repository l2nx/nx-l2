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
package app.l2nx.highfive.scripts.quests.Q00183_RelicExploration;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Scripts;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import lombok.RequiredArgsConstructor;

/**
 * Relic Exploration (183)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00183_RelicExploration implements Script {
    // NPCs
    private static final int HEAD_BLACKSMITH_KUSTO = 30512;
    private static final int MAESTRO_NIKOLA = 30621;
    private static final int RESEARCHER_LORAIN = 30673;

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int MAX_LEVEL_FOR_EXP_SP = 46;

    private static final int MEET_LORAIN = 1;
    private static final int MEET_NIKOLA = 2;

    private final Quests quests;
    private final Items items;
    private final Scripts scripts;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 183);

        quest.start(HEAD_BLACKSMITH_KUSTO)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30512-03.html")
                .offer("30512-01.htm")
                .pages("30512-02.htm")
                .accept("30512-04.htm");
        quest.talk(HEAD_BLACKSMITH_KUSTO).atAnyStep().open("30512-05.html");

        quest.talk(RESEARCHER_LORAIN).atStep(MEET_LORAIN).open("30673-01.html");
        quest.link(RESEARCHER_LORAIN, "30673-02.html", "30673-03.html")
                .atStep(MEET_LORAIN)
                .open();
        quest.link(RESEARCHER_LORAIN, "30673-04.html").atStep(MEET_LORAIN).run(click -> {
            click.progress().advanceTo(MEET_NIKOLA);
            click.open("30673-04.html");
        });
        quest.talk(RESEARCHER_LORAIN).atStep(MEET_NIKOLA).open("30673-05.html");

        quest.talk(MAESTRO_NIKOLA).atStep(MEET_NIKOLA).open("30621-01.html");
        quest.link(MAESTRO_NIKOLA, "30621-02.html").atStep(MEET_NIKOLA).run(this::reward);
        // The page of the reward offers the next quest: one of two.
        on.npc(MAESTRO_NIKOLA)
                .link("Contract", click -> offer(click, Q00184_ArtOfPersuasion.class))
                .link("Consideration", click -> offer(click, Q00185_NikolasCooperation.class));
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 18100);
        if (click.player().getLevel() < MAX_LEVEL_FOR_EXP_SP) {
            quests.rewardExperience(click.player(), 60000, 3000);
        }
        click.progress().finish();
        click.open("30621-02.html");
    }

    private void offer(Click click, Class<? extends Script> quest) {
        scripts.click(quest.getSimpleName(), MetallographErrand.FIRST_PAGE, click.player(), click.npc());
    }
}
