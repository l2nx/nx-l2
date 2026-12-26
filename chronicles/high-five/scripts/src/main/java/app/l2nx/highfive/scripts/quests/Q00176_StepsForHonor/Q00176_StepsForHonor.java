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
package app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.territory.TerritoryWars;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Steps for Honor (176)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00176_StepsForHonor implements Script {
    // NPC
    private static final int RAPIDUS = 36479;

    // Item
    private static final int CLOAK = 14603;

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int SLAY_9 = 1;
    private static final int SLAIN_9 = 2;
    private static final int SLAY_18 = 3;
    private static final int SLAIN_18 = 4;
    private static final int SLAY_27 = 5;
    private static final int SLAIN_27 = 6;
    private static final int SLAY_36 = 7;
    private static final int SLAIN_36 = 8;

    private final Quests quests;
    private final Items items;
    private final TerritoryWars wars;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 176);

        quest.start(RAPIDUS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "36479-02.html")
                .offer("36479-03.html")
                .accept("36479-04.html");
        talk(quest, SLAY_9, talk -> talk.open("36479-06.html"));
        talk(quest, SLAIN_9, talk -> setTask(talk, SLAY_18, "36479-07.html"));
        talk(quest, SLAY_18, talk -> talk.open("36479-08.html"));
        talk(quest, SLAIN_18, talk -> setTask(talk, SLAY_27, "36479-09.html"));
        talk(quest, SLAY_27, talk -> talk.open("36479-10.html"));
        talk(quest, SLAIN_27, talk -> setTask(talk, SLAY_36, "36479-11.html"));
        talk(quest, SLAY_36, talk -> talk.open("36479-12.html"));
        talk(quest, SLAIN_36, this::reward);
        quest.talkAfterwards(RAPIDUS).open("36479-01.html");
    }

    private void talk(QuestRegistration quest, int step, Consumer<QuestTalk> inPeace) {
        quest.talk(RAPIDUS).atStep(step).run(talk -> {
            if (wars.isOn()) {
                talk.open("36479-05.html");
            } else {
                inPeace.accept(talk);
            }
        });
    }

    private static void setTask(QuestTalk talk, int step, String page) {
        talk.progress().advanceTo(step);
        talk.open(page);
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), CLOAK, 1);
        talk.progress().finish();
        talk.open("36479-13.html");
    }
}
