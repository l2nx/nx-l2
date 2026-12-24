/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.tribewar;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course the quests of the war of the two tribes take. */
@Component
@RequiredArgsConstructor
public class TribeWarCourse {
    private static final int MIN_LEVEL = 74;
    private static final int TROPHIES_OF_A_TRADE = 100;
    private static final int CURRENCY_OF_A_TRADE = 20;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, TribeWar war) {
        final QuestRegistration quest = quests.define(on, war.questId()).items(war.trophy());

        quest.start(war.npc())
                .requires(player -> player.getLevel() >= MIN_LEVEL, war.page("-02.htm"))
                .offer(war.page("-01.htm"))
                .accept(war.page("-03.htm"));
        quest.talk(war.npc()).atStep(HUNT).run(talk -> showProgress(talk, war));
        quest.link(war.npc(), war.page("-06.html")).atStep(HUNT).open();
        quest.link(war.npc(), war.page("-07.html")).atStep(HUNT).run(click -> trade(click, war));
        quest.link(war.npc(), war.page("-09.html")).atStep(HUNT).run(click -> quit(click, war));

        war.monsters()
                .forEach((monster, chance) ->
                        quest.kill(monster).atStep(HUNT).byRandomMember().run(kill -> collect(kill, war, chance)));
    }

    private void showProgress(QuestTalk talk, TribeWar war) {
        talk.open(war.page(items.has(talk.player(), war.trophy()) ? "-04.html" : "-05.html"));
    }

    private void collect(QuestKill kill, TribeWar war, double chance) {
        items.collect(kill.player(), kill.npc(), war.trophy(), 1, NO_LIMIT, chance);
    }

    private void trade(QuestClick click, TribeWar war) {
        if (!items.take(click.player(), war.trophy(), TROPHIES_OF_A_TRADE)) {
            click.open(war.page("-08.html"));
            return;
        }

        items.give(click.player(), war.currency(), CURRENCY_OF_A_TRADE);
        click.open(war.page("-07.html"));
    }

    private void quit(QuestClick click, TribeWar war) {
        click.progress().finishRepeatable();
        click.open(war.page("-09.html"));
    }
}
