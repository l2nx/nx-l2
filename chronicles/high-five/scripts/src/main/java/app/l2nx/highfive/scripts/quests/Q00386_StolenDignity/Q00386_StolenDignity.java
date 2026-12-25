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
package app.l2nx.highfive.scripts.quests.Q00386_StolenDignity;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Bingo;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Stolen Dignity (386)
 * @author Zealar
 */
@RequiredArgsConstructor
public final class Q00386_StolenDignity implements Script {
    private static final int QUEST_ID = 386;

    // NPCs
    private static final int WAREHOUSE_KEEPER_ROMP = 30843;

    // Items
    /** Anybody may trade it, and it stays with who gives the quest up. */
    private static final int STOLEN_INFERNIUM_ORE = 6363;

    private static final int STAKE = 100;

    // Monsters
    /** With the chance of an ore. */
    private static final Map<Integer, Double> MONSTERS = Map.ofEntries(
            Map.entry(20670, 0.021), // Crimson Drake
            Map.entry(20671, 0.211), // Kadios
            Map.entry(20954, 0.184), // Hungry Corpse
            Map.entry(20956, 0.216), // Past Knight
            Map.entry(20958, 0.17), // Blade Death
            Map.entry(20959, 0.273), // Dark Guard
            Map.entry(20960, 0.149), // Bloody Ghost
            Map.entry(20963, 0.199), // Bloody Lord
            Map.entry(20967, 0.257), // Past Creature
            Map.entry(20969, 0.205), // Giant Shadow
            Map.entry(20970, 0.208), // Ancients Soldier
            Map.entry(20971, 0.299), // Ancients Warrior
            Map.entry(20974, 0.44), // Spite Soul Leader
            Map.entry(20975, 0.39), // Spite Soul Wizard
            Map.entry(21001, 0.214), // Wrecked Archer
            Map.entry(21003, 0.173), // Float Of Grave
            Map.entry(21005, 0.211), // Grave Predator
            Map.entry(21020, 0.478), // Fallen Orc Shaman
            Map.entry(21021, 0.234), // Sharp Talon Tiger
            Map.entry(21108, 0.245), // Glow Wisp
            Map.entry(21110, 0.26), // Marsh Predator
            Map.entry(21113, 0.37), // Hames Orc Sniper
            Map.entry(21114, 0.352), // Cursed Guardian
            Map.entry(21116, 0.487), // Hames Orc Chieftain
            Map.entry(21258, 0.487), // Fallen Orc Shaman, transformed
            Map.entry(21259, 0.487)); // Sharp Talon Tiger, transformed

    // Rewards
    /** Of A-grade weapons, each as likely as the next one. */
    private static final List<Integer> WEAPON_PARTS = List.of(
            5529, // Dragon Slayer Edge
            5532, // Meteor Shower Head
            5533, // Elysian Head
            5534, // Soul Bow Shaft
            5535, // Carnium Bow Shaft
            5536, // Bloody Orchid Head
            5537, // Soul Separator Head
            5538, // Dragon Grinder Edge
            5539, // Blood Tornado Edge
            5541, // Tallum Glaive Edge
            5542, // Halberd Edge
            5543, // Dasparion's Staff Head
            5544, // Worldtree's Branch Head
            5545, // Dark Legion's Edge Edge
            5546, // Sword Of Miracle Edge
            5547, // Elemental Sword Edge
            5548, // Tallum Blade Edge
            8331, // Infernal Master Blade
            8341, // Spiritual Eye Piece
            8342, // Dragon Flame Head Piece
            8349, // Doom Crusher Head
            8346, // Hammer Piece Of Destroyer
            8712, // Sirra's Blade Edge
            8713, // Sword Of Ipos Blade
            8714, // Barakiel Axe Piece
            8715, // Tuning Fork Of Behemoth Piece
            8716, // Naga Storm Piece
            8717, // Tiphon Spear Edge
            8718, // Shyid Bow Shaft
            8719, // Sobekk Hurricane Edge
            8720, // Tongue Of Themis Piece
            8721, // Hand Of Cabrio Head
            8722); // Daimon Crystal Fragment

    private static final int PARTS_FOR_THREE_LINES = 4;
    private static final int PARTS_FOR_NO_LINE = 10;

    // Misc
    private static final int MIN_LEVEL = 58;
    private static final int NO_LIMIT = 0;
    private static final int RECOVER_THE_ORE = 1;

    private final Quests quests;
    private final Items items;
    private final Bingo bingo = new Bingo(WAREHOUSE_KEEPER_ROMP, _ -> "30843-12.html", this::givePrize);

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID);

        quest.start(WAREHOUSE_KEEPER_ROMP)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30843-04.html")
                .offer("30843-01.htm")
                .link("5", _ -> "30843-03.html")
                .accept("QUEST_ACCEPTED", this::begin);
        quest.talk(WAREHOUSE_KEEPER_ROMP).atStep(RECOVER_THE_ORE).run(this::meetRomp);
        quest.link(WAREHOUSE_KEEPER_ROMP, "3").atStep(RECOVER_THE_ORE).run(click -> click.open("30843-09a.htm"));
        quest.link(WAREHOUSE_KEEPER_ROMP, "9").atStep(RECOVER_THE_ORE).run(click -> click.open("30843-09.html"));
        quest.link(WAREHOUSE_KEEPER_ROMP, "30843-07.html")
                .atStep(RECOVER_THE_ORE)
                .open();
        quest.link(WAREHOUSE_KEEPER_ROMP, "8").atStep(RECOVER_THE_ORE).run(this::play);
        quest.link(WAREHOUSE_KEEPER_ROMP, "6").atStep(RECOVER_THE_ORE).run(click -> {
            click.progress().drop();
            click.open("30843-08.html");
        });
        bingo.register(quest, RECOVER_THE_ORE);

        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(RECOVER_THE_ORE)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), STOLEN_INFERNIUM_ORE, 1, NO_LIMIT, chance)));
    }

    private void begin(QuestClick click) {
        // The question mark at the edge of the screen.
        click.player().tell(new TutorialMarkShown(QUEST_ID));
        quests.playMilestone(click.player());
        click.open("30843-05.htm");
    }

    private void meetRomp(QuestTalk talk) {
        if (bingo.isOpen(talk.progress())) {
            bingo.show(talk);
        } else {
            talk.open(items.count(talk.player(), STOLEN_INFERNIUM_ORE) < STAKE ? "30843-06.html" : "30843-07.html");
        }
    }

    private void play(QuestClick click) {
        if (bingo.isOpen(click.progress())) {
            bingo.show(click);
        } else if (items.take(click.player(), STOLEN_INFERNIUM_ORE, STAKE)) {
            bingo.begin(click);
        } else {
            click.open("30843-11.html");
        }
    }

    private void givePrize(QuestClick click, int lines) {
        final int part = WEAPON_PARTS.get(ClockBridge.random().nextInt(WEAPON_PARTS.size()));
        items.give(click.player(), part, lines == 0 ? PARTS_FOR_NO_LINE : PARTS_FOR_THREE_LINES);
    }
}
