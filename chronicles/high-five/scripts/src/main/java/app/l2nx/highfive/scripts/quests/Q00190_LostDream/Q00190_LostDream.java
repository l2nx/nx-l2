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
package app.l2nx.highfive.scripts.quests.Q00190_LostDream;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00187_NikolasHeart.Q00187_NikolasHeart;
import lombok.RequiredArgsConstructor;

/**
 * Lost Dream (190)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00190_LostDream implements Script {
    // NPCs
    private static final int JURIS = 30113;
    private static final int HEAD_BLACKSMITH_KUSTO = 30512;
    private static final int MAESTRO_NIKOLA = 30621;
    private static final int RESEARCHER_LORAIN = 30673;

    // Misc
    private static final int MIN_LEVEL = 42;
    private static final int MAX_LEVEL_FOR_EXP_SP = 48;

    private static final int ASK_JURIS = 1;
    private static final int TELL_KUSTO = 2;
    private static final int VISIT_LORAIN = 3;
    private static final int VISIT_NIKOLA = 4;
    private static final int RETURN_TO_KUSTO = 5;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 190);

        quest.start(HEAD_BLACKSMITH_KUSTO)
                .onlyFor(player -> quests.of(player, Q00187_NikolasHeart.class).isCompleted())
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30512-02.htm")
                .offer("30512-01.htm")
                .accept("30512-03.htm");
        quest.talk(HEAD_BLACKSMITH_KUSTO).atStep(ASK_JURIS).open("30512-04.html");
        quest.talk(HEAD_BLACKSMITH_KUSTO).atStep(TELL_KUSTO).open("30512-05.html");
        quest.link(HEAD_BLACKSMITH_KUSTO, "30512-06.html").atStep(TELL_KUSTO).run(click -> {
            click.progress().advanceTo(VISIT_LORAIN);
            click.open("30512-06.html");
        });
        quest.talk(HEAD_BLACKSMITH_KUSTO).atStep(VISIT_LORAIN, VISIT_NIKOLA).open("30512-07.html");
        quest.talk(HEAD_BLACKSMITH_KUSTO).atStep(RETURN_TO_KUSTO).run(this::reward);

        quest.talk(JURIS).atStep(ASK_JURIS).open("30113-01.html");
        quest.link(JURIS, "30113-02.html").atStep(ASK_JURIS).open();
        quest.link(JURIS, "30113-03.html").atStep(ASK_JURIS).run(click -> {
            click.progress().advanceTo(TELL_KUSTO);
            click.open("30113-03.html");
        });
        quest.talk(JURIS).atStep(TELL_KUSTO).open("30113-04.html");

        quest.talk(RESEARCHER_LORAIN).atStep(VISIT_LORAIN).run(talk -> {
            talk.progress().advanceTo(VISIT_NIKOLA);
            talk.open("30673-01.html");
        });
        quest.talk(RESEARCHER_LORAIN).atStep(VISIT_NIKOLA).open("30673-02.html");

        quest.talk(MAESTRO_NIKOLA).atStep(VISIT_NIKOLA).run(talk -> {
            talk.progress().advanceTo(RETURN_TO_KUSTO);
            talk.open("30621-01.html");
        });
        quest.talk(MAESTRO_NIKOLA).atStep(RETURN_TO_KUSTO).open("30621-02.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.rewardAdena(player, 109427);
        if (player.getLevel() < MAX_LEVEL_FOR_EXP_SP) {
            quests.rewardExperience(player, 309467, 20614);
        }
        talk.progress().finish();
        talk.open("30512-08.html");
    }
}
