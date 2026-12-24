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
package app.l2nx.highfive.scripts.quests.Q00179_IntoTheLargeCavern;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00178_IconicTrinity.Q00178_IconicTrinity;
import lombok.RequiredArgsConstructor;

/**
 * Into the Large Cavern (179)
 * @author Gnacik
 * @version 2010-10-15 Based on official server Naia
 */
@RequiredArgsConstructor
public final class Q00179_IntoTheLargeCavern implements Script {
    // NPCs
    private static final int KEKROPUS = 32138;
    private static final int MENACING_MACHINE = 32258;

    // Rewards
    private static final int[] LIGHT_ARMOR = {391, 413};
    private static final int EARRINGS = 847;
    private static final int RINGS = 890;
    private static final int NECKLACE = 910;

    // Misc
    private static final int MIN_LEVEL = 17;
    private static final int MAX_LEVEL = 21;

    private static final int GO_TO_N = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 179);

        quest.start(KEKROPUS)
                .requires(player -> player.getRace() == Race.KAMAEL, "32138-00b.html")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32138-00.html")
                .requires(this::isAwaitedByN, "32138-00c.html")
                .offer("32138-01.htm")
                .pages("32138-02.htm")
                .accept("32138-03.html");
        quest.talk(KEKROPUS).atStep(GO_TO_N).open("32138-03.html");
        quest.link(KEKROPUS, "32138-04.html").atStep(GO_TO_N).open();

        quest.talk(MENACING_MACHINE).atStep(GO_TO_N).open("32258-01.html");
        quest.link(
                        MENACING_MACHINE,
                        "32258-02.html",
                        "32258-03.html",
                        "32258-04.html",
                        "32258-05.html",
                        "32258-06.html",
                        "32258-07.html")
                .atStep(GO_TO_N)
                .open();
        quest.link(MENACING_MACHINE, "32258-08.html").atStep(GO_TO_N).run(this::giveArmor);
        quest.link(MENACING_MACHINE, "32258-09.html").atStep(GO_TO_N).run(this::giveJewels);
    }

    private boolean isAwaitedByN(Player player) {
        return quests.of(player, Q00178_IconicTrinity.class).isCompleted()
                && (player.getLevel() <= MAX_LEVEL)
                && (player.getPlayerClass().level() == 0);
    }

    private void giveArmor(QuestClick click) {
        for (int piece : LIGHT_ARMOR) {
            items.give(click.player(), piece, 1);
        }
        click.progress().finish();
        click.open("32258-08.html");
    }

    private void giveJewels(QuestClick click) {
        items.give(click.player(), EARRINGS, 2);
        items.give(click.player(), RINGS, 2);
        items.give(click.player(), NECKLACE, 1);
        click.progress().finish();
        click.open("32258-09.html");
    }
}
