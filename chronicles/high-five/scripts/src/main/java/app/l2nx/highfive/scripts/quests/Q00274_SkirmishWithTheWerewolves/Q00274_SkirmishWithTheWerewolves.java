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
package app.l2nx.highfive.scripts.quests.Q00274_SkirmishWithTheWerewolves;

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
 * Skirmish with the Werewolves (274)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00274_SkirmishWithTheWerewolves implements Script {
    // NPC
    private static final int BRUKURSE = 30569;

    // Monsters
    private static final int MARAKU_WEREWOLF = 20363;
    private static final int MARAKU_WEREWOLF_CHIEFTAIN = 20364;

    // Items
    private static final int WEREWOLF_HEAD = 1477;
    private static final int WEREWOLF_TOTEM = 1501;
    private static final int NECKLACE_OF_COURAGE = 1506;
    private static final int NECKLACE_OF_VALOR = 1507;

    // Misc
    private static final int MIN_LEVEL = 9;
    private static final int REQUIRED_HEADS = 40;
    private static final double CHANCE_OF_A_TOTEM = 0.06;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 274).items(WEREWOLF_HEAD, WEREWOLF_TOTEM);

        quest.start(BRUKURSE)
                .requires(
                        player -> items.has(player, NECKLACE_OF_VALOR) || items.has(player, NECKLACE_OF_COURAGE),
                        "30569-08.html")
                .requires(player -> player.getRace() == Race.ORC, "30569-01.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30569-02.html")
                .offer("30569-03.htm")
                .accept("30569-04.htm");
        quest.talk(BRUKURSE).atStep(COLLECT).open("30569-05.html");
        quest.talk(BRUKURSE).atStep(RETURN).run(this::reward);

        quest.kill(MARAKU_WEREWOLF, MARAKU_WEREWOLF_CHIEFTAIN)
                .atStep(COLLECT)
                .byKiller()
                .run(this::collect);
    }

    private void collect(QuestKill kill) {
        final boolean enough = items.collect(kill.player(), kill.npc(), WEREWOLF_HEAD, 1, REQUIRED_HEADS);
        // Without a sound of its own: a kill is heard once.
        items.collect(kill.player(), kill.npc(), WEREWOLF_TOTEM, 1, 1, NO_LIMIT, CHANCE_OF_A_TOTEM, false);
        if (enough) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        final long heads = items.count(talk.player(), WEREWOLF_HEAD);
        if (heads < REQUIRED_HEADS) {
            talk.openNothingHere();
            return;
        }

        final long totems = items.count(talk.player(), WEREWOLF_TOTEM);
        items.rewardAdena(talk.player(), (heads * 30) + (totems * 600) + 2300);
        talk.progress().finishRepeatable();
        talk.open(totems > 0 ? "30569-07.html" : "30569-06.html");
    }
}
