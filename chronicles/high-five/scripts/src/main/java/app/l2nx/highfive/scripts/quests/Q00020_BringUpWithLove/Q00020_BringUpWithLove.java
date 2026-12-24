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
package app.l2nx.highfive.scripts.quests.Q00020_BringUpWithLove;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Bring Up With Love (20)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00020_BringUpWithLove implements Script {
    // NPC
    private static final int TUNATUN = 31537;

    // Items
    private static final int WATER_CRYSTAL = 9553;
    private static final int INNOCENCE_JEWEL = 15533;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final double JEWEL_CHANCE = 0.05;

    private static final int RAISE_A_BEAST = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 20).items(INNOCENCE_JEWEL);

        quest.start(TUNATUN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31537-13.html")
                .offer("31537-01.htm")
                .pages(
                        "31537-02.htm",
                        "31537-03.htm",
                        "31537-04.htm",
                        "31537-05.htm",
                        "31537-06.htm",
                        "31537-07.htm",
                        "31537-08.htm",
                        "31537-09.htm",
                        "31537-10.htm",
                        "31537-12.htm")
                .accept("31537-11.html");
        quest.talk(TUNATUN).atStep(RAISE_A_BEAST).open("31537-14.html");
        quest.talk(TUNATUN)
                .atStep(RETURN)
                .run(talk -> talk.open(items.has(talk.player(), INNOCENCE_JEWEL) ? "31537-15.html" : "31537-14.html"));
        quest.link(TUNATUN, "31537-16.html").atStep(RETURN).run(this::reward);
    }

    private void reward(QuestClick click) {
        if (items.has(click.player(), INNOCENCE_JEWEL)) {
            items.give(click.player(), WATER_CRYSTAL, 1);
            click.progress().finish();
            click.open("31537-16.html");
        }
    }

    /** For the scripts of the Beast Farm, which call it when a beast is tamed and have no instance of this one. */
    public static void checkJewelOfInnocence(Player player) {
        findTheJewel(player, new Quests(), new Items());
    }

    static void findTheJewel(Player player, Quests quests, Items items) {
        final QuestProgress progress = quests.of(player, Q00020_BringUpWithLove.class);
        // Also at the next step: Tunatun sends who has lost the jewel back to the beasts.
        if (progress.isAtStep(RAISE_A_BEAST, RETURN)
                && !items.has(player, INNOCENCE_JEWEL)
                && ClockBridge.random().nextDouble() < JEWEL_CHANCE) {
            items.give(player, INNOCENCE_JEWEL, 1);
            progress.advanceTo(RETURN);
        }
    }
}
