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
package app.l2nx.highfive.scripts.quests.Q00365_DevilsLegacy;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Devil's Legacy (365)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00365_DevilsLegacy implements Script {
    // NPCs
    private static final int COLLOB = 30092;
    private static final int RANDOLF = 30095;

    // Item
    private static final int PIRATES_TREASURE_CHEST = 5873;

    // Rewards
    private static final int ENCHANT_WEAPON_C = 951;
    private static final int ENCHANT_ARMOR_C = 952;
    private static final int ENCHANT_WEAPON_D = 955;
    private static final int ENCHANT_ARMOR_D = 956;
    private static final int THREAD = 1868;
    private static final int ANIMAL_BONE = 1872;
    private static final int COKES = 1879;
    private static final int STEEL = 1880;
    private static final int COARSE_BONE_POWDER = 1881;
    private static final int LEATHER = 1882;
    private static final int CORD = 1884;

    // Misc
    private static final int MIN_LEVEL = 39;
    private static final int KEY_PRICE = 600;
    private static final int NO_LIMIT = 0;

    // Skill
    private static final SkillHolder POISON = new SkillHolder(4035, 2);

    // Mobs
    private static final Map<Integer, Double> CHANCES = Map.of(
            20836, 0.47, // pirates_zombie
            20845, 0.40, // pirates_zombie_captain
            21629, 0.40, // pirates_zombie_captain_1
            21630, 0.40); // pirates_zombie_captain_2

    private static final int COLLECT = 1;

    /** Collob opens no more chests for who has received the curse. */
    private static final QuestCounter CURSED = QuestCounter.named("cursed");

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 365).items(PIRATES_TREASURE_CHEST);

        quest.start(RANDOLF)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30095-03.html")
                .offer("30095-01.htm")
                .accept("30095-02.htm");
        quest.talk(RANDOLF).atStep(COLLECT).run(this::buyChests);
        quest.talk(COLLOB)
                .atStep(COLLECT)
                .run(talk -> talk.open(talk.progress().get(CURSED) > 0 ? "30092-07.html" : "30092-01.html"));
        quest.link(RANDOLF, "30095-05.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30095-05.html");
        });
        quest.link(RANDOLF, "30095-06.html").atAnyStep().open();
        quest.link(COLLOB, "REWARD").atAnyStep().run(this::openChest);

        CHANCES.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), PIRATES_TREASURE_CHEST, 1, NO_LIMIT, chance)));
    }

    private void buyChests(QuestTalk talk) {
        final long chests = items.count(talk.player(), PIRATES_TREASURE_CHEST);
        if (chests == 0) {
            talk.open("30095-07.html");
            return;
        }

        items.rewardAdena(talk.player(), (chests * 400) + 19800);
        items.takeAll(talk.player(), PIRATES_TREASURE_CHEST);
        talk.open("30095-04.html");
    }

    private void openChest(QuestClick click) {
        if (click.progress().get(CURSED) > 0) {
            click.open("30092-04.html");
        } else if (!items.has(click.player(), PIRATES_TREASURE_CHEST)) {
            click.open("30092-02.html");
        } else if (click.player().getAdena() < KEY_PRICE) {
            click.open("30092-03.html");
        } else if (ClockBridge.random().nextInt(100) < 80) {
            pay(click, plainContent());
            click.open("30092-05.html");
        } else {
            final int content = cursedContent();
            casting.cast(click.npc(), click.player(), POISON);
            Health.setMp(click.npc(), click.npc().getMaxMp());
            click.progress().set(CURSED, 1);
            pay(click, content);
            click.open("30092-06.html");
        }
    }

    private void pay(QuestClick click, int content) {
        items.take(
                click.player(),
                List.of(Items.item(PIRATES_TREASURE_CHEST, 1), Items.item(Inventory.ADENA_ID, KEY_PRICE)));
        items.reward(click.player(), content, 1);
    }

    private static int plainContent() {
        final int roll = ClockBridge.random().nextInt(100);
        if (roll < 1) {
            return ENCHANT_WEAPON_D;
        } else if (roll < 4) {
            return ENCHANT_ARMOR_D;
        } else if (roll < 36) {
            return THREAD;
        } else if (roll < 68) {
            return CORD;
        }
        return ANIMAL_BONE;
    }

    private static int cursedContent() {
        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < 10) {
            return ENCHANT_WEAPON_C;
        } else if (roll < 40) {
            return ENCHANT_ARMOR_C;
        } else if (roll < 60) {
            return ENCHANT_WEAPON_D;
        } else if (roll < 260) {
            return ENCHANT_ARMOR_D;
        } else if (roll < 445) {
            return COKES;
        } else if (roll < 630) {
            return STEEL;
        } else if (roll < 815) {
            return LEATHER;
        }
        return COARSE_BONE_POWDER;
    }
}
