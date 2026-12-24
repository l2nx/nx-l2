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
package app.l2nx.highfive.scripts.quests.Q00155_FindSirWindawood;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Find Sir Windawood (155)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00155_FindSirWindawood implements Script {
    // NPCs
    private static final int ABELLOS = 30042;
    private static final int SIR_COLLIN_WINDAWOOD = 30311;

    // Items
    private static final int OFFICIAL_LETTER = 1019;
    private static final int HASTE_POTION = 734;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int FIND_SIR_WINDAWOOD = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 155).items(OFFICIAL_LETTER);

        quest.start(ABELLOS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30042-01.htm")
                .offer("30042-02.htm")
                .accept("30042-03.htm", this::handOverTheLetter);
        quest.talk(ABELLOS).atStep(FIND_SIR_WINDAWOOD).open("30042-04.html");

        quest.talk(SIR_COLLIN_WINDAWOOD).atStep(FIND_SIR_WINDAWOOD).run(this::deliver);
    }

    private void handOverTheLetter(QuestClick click) {
        items.give(click.player(), OFFICIAL_LETTER, 1);
        click.open("30042-03.htm");
    }

    private void deliver(QuestTalk talk) {
        if (!items.has(talk.player(), OFFICIAL_LETTER)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), HASTE_POTION, 1);
        talk.progress().finish();
        talk.open("30311-01.html");
    }
}
