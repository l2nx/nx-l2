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
package app.l2nx.highfive.scripts.quests.Q00632_NecromancersRequest;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Necromancer's Request (632)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00632_NecromancersRequest implements Script {
    // NPC
    private static final int MYSTERIOUS_WIZARD = 31522;

    // Items
    private static final int VAMPIRES_HEART = 7542;
    private static final int ZOMBIES_BRAIN = 7543;

    // Misc
    private static final int MIN_LEVEL = 63;
    private static final int REQUIRED_ITEM_COUNT = 200;
    private static final int ADENA_REWARD = 120000;
    private static final int NO_LIMIT = 0;

    // Monsters
    private static final Map<Integer, Double> BRAIN_MONSTERS = Map.ofEntries(
            Map.entry(21547, 0.565), // Corrupted Knight
            Map.entry(21548, 0.484), // Resurrected Knight
            Map.entry(21549, 0.585), // Corrupted Guard
            Map.entry(21550, 0.597), // Corrupted Guard
            Map.entry(21551, 0.673), // Resurrected Guard
            Map.entry(21552, 0.637), // Resurrected Guard
            Map.entry(21555, 0.575), // Slaughter Executioner
            Map.entry(21556, 0.560), // Slaughter Executioner
            Map.entry(21562, 0.631), // Guillotine's Ghost
            Map.entry(21571, 0.758), // Ghost of Rebellion Soldier
            Map.entry(21576, 0.647), // Ghost of Guillotine
            Map.entry(21577, 0.625), // Ghost of Guillotine
            Map.entry(21579, 0.766)); // Ghost of Rebellion Leader

    private static final Map<Integer, Double> HEART_MONSTERS = Map.ofEntries(
            Map.entry(21568, 0.452), // Devil Bat
            Map.entry(21569, 0.484), // Devil Bat
            Map.entry(21573, 0.499), // Atrox
            Map.entry(21582, 0.522), // Vampire Soldier
            Map.entry(21585, 0.413), // Vampire Magician
            Map.entry(21586, 0.496), // Vampire Adept
            Map.entry(21587, 0.519), // Vampire Warrior
            Map.entry(21588, 0.428), // Vampire Wizard
            Map.entry(21589, 0.439), // Vampire Wizard
            Map.entry(21590, 0.428), // Vampire Magister
            Map.entry(21591, 0.502), // Vampire Magister
            Map.entry(21592, 0.370), // Vampire Magister
            Map.entry(21593, 0.592), // Vampire Warlord
            Map.entry(21594, 0.554), // Vampire Warlord
            Map.entry(21595, 0.392)); // Vampire Warlord

    private static final int HUNT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 632).items(VAMPIRES_HEART, ZOMBIES_BRAIN);

        quest.start(MYSTERIOUS_WIZARD)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31522-103.htm")
                .offer("31522-101.htm")
                .accept("31522-104.htm");
        quest.talk(MYSTERIOUS_WIZARD).atStep(HUNT, RETURN).run(this::talk);
        quest.link(MYSTERIOUS_WIZARD, "31522-201.html").atAnyStep().open();
        quest.link(MYSTERIOUS_WIZARD, "31522-202.html").atAnyStep().run(click -> {
            if (items.count(click.player(), VAMPIRES_HEART) < REQUIRED_ITEM_COUNT) {
                click.open("31522-203.html");
                return;
            }

            items.rewardAdena(click.player(), ADENA_REWARD);
            items.takeAll(click.player(), VAMPIRES_HEART);
            click.open("31522-202.html");
        });
        quest.link(MYSTERIOUS_WIZARD, "31522-204.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("31522-204.html");
        });

        BRAIN_MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), ZOMBIES_BRAIN, 1, NO_LIMIT, chance)));
        HEART_MONSTERS.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collectHeart(kill, chance)));
    }

    private void talk(QuestTalk talk) {
        final boolean enough = items.count(talk.player(), VAMPIRES_HEART) >= REQUIRED_ITEM_COUNT;
        talk.open(enough ? "31522-105.html" : "31522-106.html");
    }

    private void collectHeart(QuestKill kill, double chance) {
        items.collect(kill.player(), kill.npc(), VAMPIRES_HEART, 1, NO_LIMIT, chance);
        if (items.count(kill.player(), VAMPIRES_HEART) >= REQUIRED_ITEM_COUNT) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }
}
