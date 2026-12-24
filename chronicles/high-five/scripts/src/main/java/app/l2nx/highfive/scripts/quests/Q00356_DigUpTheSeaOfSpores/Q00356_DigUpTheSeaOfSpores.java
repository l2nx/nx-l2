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
package app.l2nx.highfive.scripts.quests.Q00356_DigUpTheSeaOfSpores;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Dig Up the Sea of Spores! (356)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00356_DigUpTheSeaOfSpores implements Script {
    // NPC
    private static final int GAUEN = 30717;

    // Items
    private static final int CARNIVORE_SPORE = 5865;
    private static final int HERBIVOROUS_SPORE = 5866;

    // Monsters
    private static final int ROTTING_TREE = 20558;
    private static final int SPORE_ZOMBIE = 20562;

    // Misc
    private static final int MIN_LEVEL = 43;
    private static final int SPORES = 50;

    private static final int COLLECT = 1;
    private static final int ONE_POUCH_FULL = 2;
    private static final int BOTH_POUCHES_FULL = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 356).items(HERBIVOROUS_SPORE, CARNIVORE_SPORE);

        quest.start(GAUEN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30717-06.htm")
                .offer("30717-01.htm")
                .pages("30717-02.htm", "30717-03.htm", "30717-04.htm")
                .accept("30717-05.htm");
        quest.talk(GAUEN).atAnyStep().run(this::askForPouches);
        quest.link(GAUEN, "30717-10.html", "30717-18.html").atAnyStep().open();
        quest.link(GAUEN, "30717-09.html").atAnyStep().run(this::handOverOnePouch);
        quest.link(GAUEN, "30717-11.html").atAnyStep().run(click -> {
            click.progress().finishRepeatable();
            click.open("30717-11.html");
        });
        quest.link(GAUEN, "30717-14.html").atAnyStep().run(this::rewardExperience);
        quest.link(GAUEN, "FINISH").atAnyStep().run(this::rewardAdena);

        quest.kill(ROTTING_TREE)
                .atAnyStep()
                .byKiller()
                .run(kill -> collect(kill, HERBIVOROUS_SPORE, CARNIVORE_SPORE, 0.73));
        quest.kill(SPORE_ZOMBIE)
                .atAnyStep()
                .byKiller()
                .run(kill -> collect(kill, CARNIVORE_SPORE, HERBIVOROUS_SPORE, 0.94));
    }

    private void collect(QuestKill kill, int spore, int otherSpore, double chance) {
        if (items.collect(kill.player(), kill.npc(), spore, 1, SPORES, chance)) {
            kill.progress().advanceQuietlyTo(isFull(kill.player(), otherSpore) ? BOTH_POUCHES_FULL : ONE_POUCH_FULL);
        }
    }

    private void askForPouches(QuestTalk talk) {
        final boolean herbivorous = isFull(talk.player(), HERBIVOROUS_SPORE);
        final boolean carnivore = isFull(talk.player(), CARNIVORE_SPORE);
        if (herbivorous && carnivore) {
            talk.open("30717-13.html");
        } else if (carnivore) {
            talk.open("30717-12.html");
        } else {
            talk.open(herbivorous ? "30717-08.html" : "30717-07.html");
        }
    }

    private void handOverOnePouch(QuestClick click) {
        if (isFull(click.player(), CARNIVORE_SPORE) || isFull(click.player(), HERBIVOROUS_SPORE)) {
            quests.rewardExperience(click.player(), 31850, 0);
            items.takeAll(click.player(), CARNIVORE_SPORE, HERBIVOROUS_SPORE);
            click.progress().advanceQuietlyTo(COLLECT);
            click.open("30717-09.html");
        }
    }

    private void rewardExperience(QuestClick click) {
        if (hasBothPouches(click.player())) {
            quests.rewardExperience(click.player(), 45500, 2600);
            click.progress().finishRepeatable();
            click.open("30717-14.html");
        }
    }

    private void rewardAdena(QuestClick click) {
        if (!hasBothPouches(click.player())) {
            return;
        }

        final int roll = ClockBridge.random().nextInt(100);
        if (roll < 20) {
            finishWithAdena(click, 44000, "30717-15.html");
        } else if (roll < 70) {
            finishWithAdena(click, 20950, "30717-16.html");
        } else {
            finishWithAdena(click, 10400, "30717-17.html");
        }
    }

    private void finishWithAdena(QuestClick click, int adena, String page) {
        items.rewardAdena(click.player(), adena);
        click.progress().finishRepeatable();
        click.open(page);
    }

    private boolean hasBothPouches(Player player) {
        return isFull(player, CARNIVORE_SPORE) && isFull(player, HERBIVOROUS_SPORE);
    }

    private boolean isFull(Player player, int spore) {
        return items.count(player, spore) >= SPORES;
    }
}
