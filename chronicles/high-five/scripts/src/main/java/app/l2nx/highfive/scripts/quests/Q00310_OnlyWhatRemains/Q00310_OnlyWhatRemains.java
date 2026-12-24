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
package app.l2nx.highfive.scripts.quests.Q00310_OnlyWhatRemains;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00240_ImTheOnlyOneYouCanTrust.Q00240_ImTheOnlyOneYouCanTrust;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Only What Remains (310)<br>
 * Original Jython script by Gnacik
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00310_OnlyWhatRemains implements Script {
    // NPC
    private static final int KINTAIJIN = 32640;

    // Items
    private static final int GROW_ACCELERATOR = 14832;
    private static final int MULTI_COLORED_JEWEL = 14835;
    private static final int DIRTY_BEAD = 14880;

    // Chances in a thousand, by the monster
    private static final Map<Integer, Integer> MONSTERS = Map.ofEntries(
            Map.entry(22617, 646),
            Map.entry(22618, 646),
            Map.entry(22619, 646),
            Map.entry(22620, 666),
            Map.entry(22621, 630),
            Map.entry(22622, 940),
            Map.entry(22623, 622),
            Map.entry(22624, 630),
            Map.entry(22625, 678),
            Map.entry(22626, 940),
            Map.entry(22627, 646),
            Map.entry(22628, 646),
            Map.entry(22629, 646),
            Map.entry(22630, 638),
            Map.entry(22631, 880),
            Map.entry(22632, 722),
            Map.entry(22633, 638));

    // Misc
    private static final int MIN_LEVEL = 81;
    private static final int PRICE = 500;
    private static final int NO_LIMIT = 0;

    private static final int COLLECT = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 310).items(DIRTY_BEAD);

        quest.start(KINTAIJIN)
                .requires(this::mayStart, "32640-00.htm")
                .offer("32640-01.htm")
                .pages("32640-02.htm", "32640-03.htm")
                .accept("32640-04.htm");
        quest.talk(KINTAIJIN).atAnyStep().run(this::trade);
        quest.link(KINTAIJIN, "32640-05.html", "32640-06.html", "32640-07.html")
                .atAnyStep()
                .open();
        quest.link(KINTAIJIN, "32640-quit.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("32640-quit.html");
        });

        MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private boolean mayStart(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q00240_ImTheOnlyOneYouCanTrust.class).isCompleted();
    }

    private void collect(QuestKill kill, int chance) {
        items.collect(kill.player(), kill.npc(), DIRTY_BEAD, 1, NO_LIMIT, chance / 1000.0);
    }

    private void trade(QuestTalk talk) {
        if (!items.has(talk.player(), DIRTY_BEAD)) {
            talk.open("32640-08.html");
            return;
        }
        if (!items.take(talk.player(), DIRTY_BEAD, PRICE)) {
            talk.open("32640-09.html");
            return;
        }

        items.give(talk.player(), GROW_ACCELERATOR, 1);
        items.give(talk.player(), MULTI_COLORED_JEWEL, 1);
        talk.open("32640-10.html");
    }
}
