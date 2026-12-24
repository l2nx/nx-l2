/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.quests.Q00695_DefendTheHallOfSuffering;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.scripts.quests.HallOfSufferingQuest;

public class Q00695_DefendTheHallOfSuffering extends HallOfSufferingQuest {
    private static final SeedOfInfinity SEED_OF_INFINITY = new SeedOfInfinity();

    private static final int TEPIOS = 32603;
    private static final int TEPIOS2 = 32530;
    private static final int TEMPLATE_ID = 116;

    public Q00695_DefendTheHallOfSuffering() {
        super(695);
        addStartNpc(TEPIOS);
        addTalkId(TEPIOS);
        addTalkId(TEPIOS2);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final String htmltext = event;
        final QuestState qs = player.getQuestState(getName());
        if (qs == null) {
            return htmltext;
        }

        if (event.equals("32603-02.html")) {
            qs.startQuest();
        }

        return htmltext;
    }

    @Override
    public String onTalk(Npc npc, Player player) {
        final QuestState qs = getQuestState(player, true);
        String htmltext = getNoQuestMsg(player);
        switch (qs.getState()) {
            case State.CREATED: {
                if ((player.getLevel() >= 75) && (player.getLevel() <= 82)) {
                    if (SEED_OF_INFINITY.stage() == 4) {
                        htmltext = "32603-01.htm";
                    } else {
                        htmltext = "32603-04.html";
                    }
                } else {
                    htmltext = "32603-00.html";
                    qs.exitQuest(true);
                }
                break;
            }
            case State.STARTED: {
                switch (npc.getId()) {
                    case TEPIOS: {
                        htmltext = "32603-01a.html";
                        break;
                    }
                    case TEPIOS2: {
                        htmltext = talkAtTheEnd(npc, player, TEMPLATE_ID);
                        break;
                    }
                }
                break;
            }
        }

        return htmltext;
    }
}
