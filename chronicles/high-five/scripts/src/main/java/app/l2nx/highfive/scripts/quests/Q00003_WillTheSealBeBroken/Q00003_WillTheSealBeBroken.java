/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.quests.Q00003_WillTheSealBeBroken;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Will the Seal be Broken? (3)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00003_WillTheSealBeBroken implements Script {
    // NPC
    private static final int TALLOTH = 30141;

    // Monsters
    private static final int OMEN_BEAST = 20031;
    private static final int TAINTED_ZOMBIE = 20041;
    private static final int STINK_ZOMBIE = 20046;
    private static final int LESSER_SUCCUBUS = 20048;
    private static final int LESSER_SUCCUBUS_TUREN = 20052;
    private static final int LESSER_SUCCUBUS_TILFO = 20057;

    // Items
    private static final int OMEN_BEAST_EYE = 1081;
    private static final int TAINT_STONE = 1082;
    private static final int SUCCUBUS_BLOOD = 1083;
    private static final int ENCHANT = 956;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    // Misc
    private static final int MIN_LEVEL = 16;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 3).items(OMEN_BEAST_EYE, TAINT_STONE, SUCCUBUS_BLOOD);

        quest.start(TALLOTH)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30141-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30141-01.html")
                .offer("30141-02.htm")
                .accept("30141-03.htm");
        quest.talk(TALLOTH).atStep(COLLECT).open("30141-04.html");
        quest.link(TALLOTH, "30141-05.html").atStep(COLLECT).open();
        quest.talk(TALLOTH).atStep(RETURN).run(this::reward);

        quest.kill(OMEN_BEAST).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, OMEN_BEAST_EYE));
        quest.kill(STINK_ZOMBIE, TAINTED_ZOMBIE)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> collect(kill, TAINT_STONE));
        quest.kill(LESSER_SUCCUBUS, LESSER_SUCCUBUS_TILFO, LESSER_SUCCUBUS_TUREN)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> collect(kill, SUCCUBUS_BLOOD));
    }

    private void collect(QuestKill kill, int item) {
        if (items.has(kill.player(), item)) {
            return;
        }

        items.giveQuestItem(kill.player(), item, 1);
        if (items.hasAll(kill.player(), OMEN_BEAST_EYE, TAINT_STONE, SUCCUBUS_BLOOD)) {
            kill.progress().advanceTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), ENCHANT, 1);
        talk.progress().finish();
        talk.open("30141-06.html");
    }
}
