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
package app.l2nx.highfive.scripts.quests.Q00641_AttackSailren;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00126_TheNameOfEvil2.Q00126_TheNameOfEvil2;
import lombok.RequiredArgsConstructor;

/**
 * Attack Sailren! (641)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00641_AttackSailren implements Script {
    // NPC
    private static final int SHILENS_STONE_STATUE = 32109;

    // Items
    private static final int GAZKH_FRAGMENT = 8782;
    private static final int GAZKH = 8784;

    // Monsters
    private static final int[] MONSTERS = {
        22196, // Velociraptor
        22197, // Velociraptor
        22198, // Velociraptor
        22218, // Velociraptor
        22223, // Velociraptor
        22199, // Pterosaur
    };

    // Misc
    private static final int MIN_LEVEL = 77;
    private static final int REQUIRED_FRAGMENTS = 30;

    private static final int HUNT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 641).items(GAZKH_FRAGMENT);

        quest.start(SHILENS_STONE_STATUE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32109-0.htm")
                .requires(
                        player -> quests.of(player, Q00126_TheNameOfEvil2.class).isCompleted(), "32109-0b.htm")
                .offer("32109-0a.htm")
                .pages("32109-0c.htm")
                .accept("32109-1.html");
        quest.talk(SHILENS_STONE_STATUE).atStep(HUNT).open("32109-1a.html");
        quest.talk(SHILENS_STONE_STATUE).atStep(RETURN).open("32109-2.html");
        quest.link(SHILENS_STONE_STATUE, "32109-2a.html").atStep(HUNT, RETURN).run(this::reforge);

        quest.kill(MONSTERS).atStep(HUNT).byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), GAZKH_FRAGMENT, 1, REQUIRED_FRAGMENTS)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void reforge(QuestClick click) {
        if (items.count(click.player(), GAZKH_FRAGMENT) >= REQUIRED_FRAGMENTS) {
            items.give(click.player(), GAZKH, 1);
            click.progress().finishRepeatable();
        }
        click.open("32109-2a.html");
    }
}
