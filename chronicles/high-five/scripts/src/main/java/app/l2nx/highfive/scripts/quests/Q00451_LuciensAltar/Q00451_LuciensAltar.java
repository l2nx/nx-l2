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
package app.l2nx.highfive.scripts.quests.Q00451_LuciensAltar;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Lucien's Altar (451)<br>
 * Original Jython script by Bloodshed.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00451_LuciensAltar implements Script {
    // NPCs
    private static final int DAICHIR = 30537;
    private static final int[] ALTARS = {32706, 32707, 32708, 32709, 32710};

    // Items
    private static final int REPLENISHED_BEAD = 14877;
    private static final int DISCHARGED_BEAD = 14878;

    // Misc
    private static final int MIN_LEVEL = 80;

    private static final int RECHARGE = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 451).items(REPLENISHED_BEAD, DISCHARGED_BEAD);

        quest.start(DAICHIR)
                .daily("30537-03.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30537-02.htm")
                .offer("30537-01.htm")
                .pages("30537-04.htm")
                .accept("30537-05.htm", this::begin);
        quest.talk(DAICHIR)
                .atStep(RECHARGE)
                .run(talk -> talk.open(items.has(talk.player(), DISCHARGED_BEAD) ? "30537-10.html" : "30537-09.html"));
        quest.talk(DAICHIR).atStep(RETURN).run(this::reward);

        for (int altar : ALTARS) {
            final QuestCounter visits = QuestCounter.named(Integer.toString(altar));
            quest.talk(altar).atStep(RECHARGE).run(talk -> recharge(talk, visits));
        }
    }

    private void begin(QuestClick click) {
        items.give(click.player(), REPLENISHED_BEAD, ALTARS.length);
        click.open("30537-05.htm");
    }

    private void recharge(QuestTalk talk, QuestCounter visits) {
        if (talk.progress().get(visits) > 0) {
            talk.open("findother.html");
            return;
        }

        if (items.take(talk.player(), REPLENISHED_BEAD, 1)) {
            talk.progress().set(visits, 1);
            items.giveQuestItem(talk.player(), DISCHARGED_BEAD, 1);
            if (items.count(talk.player(), DISCHARGED_BEAD) >= ALTARS.length) {
                talk.progress().advanceTo(RETURN);
            }
            talk.open("recharge.html");
        }
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 255380); // Tauti reward: 13 773 960 exp, 16 232 820 sp, 742 800 Adena
        talk.progress().finish();
        talk.open("30537-08.html");
    }
}
