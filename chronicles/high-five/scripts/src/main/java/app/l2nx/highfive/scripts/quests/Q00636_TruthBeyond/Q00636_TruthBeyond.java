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
package app.l2nx.highfive.scripts.quests.Q00636_TruthBeyond;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ZoneVisit;
import lombok.RequiredArgsConstructor;

/**
 * The Truth Beyond the Gate (636)<br>
 * Original Jython script by Polo, BiTi and DrLecter.
 * @author DS
 */
@RequiredArgsConstructor
public final class Q00636_TruthBeyond implements Script {
    // NPCs
    private static final int ELIYAH = 31329;
    private static final int FLAURON = 32010;

    // Items
    private static final int VISITOR_MARK = 8064;
    private static final int FADED_MARK = 8065;
    private static final int PAGAN_MARK = 8067;

    // Misc
    private static final int TEMPLE_ENTRANCE = 30100;
    private static final int MIN_LEVEL = 73;

    private static final int GO_TO_FLAURON = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 636);

        quest.start(ELIYAH)
                .requires(player -> !hasMark(player), "31329-mark.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31329-01.htm")
                .offer("31329-02.htm")
                .pages("31329-03.htm")
                .accept("31329-04.htm");
        quest.talk(ELIYAH).atStep(GO_TO_FLAURON).run(this::remind);
        quest.talk(FLAURON).atStep(GO_TO_FLAURON).open("32010-01.htm");
        quest.link(FLAURON, "32010-02.htm").atStep(GO_TO_FLAURON).run(this::invite);

        // The mark fades also for who has finished the quest, as everybody with a mark has.
        on.zone(TEMPLE_ENTRANCE).enter(this::fadeTheMark);
    }

    private boolean hasMark(Player player) {
        return items.has(player, VISITOR_MARK) || items.has(player, FADED_MARK) || items.has(player, PAGAN_MARK);
    }

    private void remind(QuestTalk talk) {
        if (hasMark(talk.player())) {
            talk.progress().drop();
            talk.open("31329-mark.htm");
        } else {
            talk.open("31329-05.htm");
        }
    }

    private void invite(QuestClick click) {
        items.give(click.player(), VISITOR_MARK, 1);
        click.progress().finishRepeatable();
        click.open("32010-02.htm");
    }

    private void fadeTheMark(ZoneVisit visit) {
        if (visit.creature() instanceof Player player && items.take(player, VISITOR_MARK, 1)) {
            items.give(player, FADED_MARK, 1);
        }
    }
}
