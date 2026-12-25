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
package app.l2nx.highfive.scripts.quests.Q00166_MassOfDarkness;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Mass of Darkness (166)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00166_MassOfDarkness implements Script {
    // NPCs
    private static final int UNDRIAS = 30130;
    private static final int IRIA = 30135;
    private static final int DORANKUS = 30139;
    private static final int TRUDY = 30143;

    // Items
    private static final int UNDRIAS_LETTER = 1088;
    private static final int CEREMONIAL_DAGGER = 1089;
    private static final int DREVIANT_WINE = 1090;
    private static final int GARMIELS_SCRIPTURE = 1091;

    // Misc
    private static final Map<Integer, Integer> NPC_ITEMS =
            Map.of(IRIA, CEREMONIAL_DAGGER, DORANKUS, DREVIANT_WINE, TRUDY, GARMIELS_SCRIPTURE);
    private static final int MIN_LEVEL = 2;
    private static final int GUIDE_ERRAND = 1;

    private static final int GATHER_THE_ITEMS = 1;
    private static final int BRING_THE_ITEMS = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 166).items(UNDRIAS_LETTER, CEREMONIAL_DAGGER, DREVIANT_WINE, GARMIELS_SCRIPTURE);

        quest.start(UNDRIAS)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30130-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30130-01.htm")
                .offer("30130-02.htm")
                .accept("30130-03.htm", this::begin);
        quest.talk(UNDRIAS).atStep(GATHER_THE_ITEMS, BRING_THE_ITEMS).run(this::takeTheItems);
        quest.giveAgain(items, UNDRIAS, UNDRIAS_LETTER, GATHER_THE_ITEMS, BRING_THE_ITEMS);

        NPC_ITEMS.forEach((npc, item) -> {
            quest.talk(npc).atStep(GATHER_THE_ITEMS, BRING_THE_ITEMS).run(talk -> handOver(talk, npc, item));
            quest.giveAgain(items, npc, item, BRING_THE_ITEMS);
        });
    }

    private void begin(QuestClick click) {
        items.give(click.player(), UNDRIAS_LETTER, 1);
        click.open("30130-03.htm");
    }

    private void handOver(QuestTalk talk, int npc, int item) {
        final Player player = talk.player();
        if (!talk.progress().isAtStep(GATHER_THE_ITEMS) || items.has(player, item)) {
            talk.open(npc + "-02.html");
            return;
        }

        items.give(player, item, 1);
        if (items.hasAll(player, CEREMONIAL_DAGGER, DREVIANT_WINE, GARMIELS_SCRIPTURE)) {
            talk.progress().advanceTo(BRING_THE_ITEMS);
        }
        talk.open(npc + "-01.html");
    }

    private void takeTheItems(QuestTalk talk) {
        final Player player = talk.player();
        if (!talk.progress().isAtStep(BRING_THE_ITEMS)
                || !items.hasAll(player, UNDRIAS_LETTER, CEREMONIAL_DAGGER, DREVIANT_WINE, GARMIELS_SCRIPTURE)) {
            talk.open("30130-04.html");
            return;
        }

        quests.rewardExperience(player, 5672, 466);
        items.rewardAdena(player, 2966);
        talk.progress().finish();
        NewbieGuide.finishErrand(player, GUIDE_ERRAND, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE);
        talk.open("30130-05.html");
    }
}
