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
package app.l2nx.highfive.scripts.quests.Q00455_WingsOfSand;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Wings of Sand (455)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00455_WingsOfSand implements Script {
    // NPCs
    private static final int[] SEPARATED_SOULS = {32864, 32865, 32866, 32867, 32868, 32869, 32870, 32891};

    // Monsters
    private static final int EMERALD_HORN = 25718;
    private static final int DUST_RIDER = 25719;
    private static final int BLEEDING_FLY = 25720;
    private static final int BLACK_DAGGER_WING = 25721;
    private static final int SHADOW_SUMMONER = 25722;
    private static final int SPIKE_SLASHER = 25723;
    private static final int MUSCLE_BOMBER = 25724;

    // Item
    private static final int LARGE_BABY_DRAGON = 17250;
    private static final List<Integer> ARMOR_PARTS = List.of(
            15660, 15661, 15662, 15663, 15664, 15665, 15666, 15667, 15668, 15669, 15670, 15671, 15672, 15673, 15674,
            15675, 15691);

    // Misc
    private static final int MIN_LEVEL = 80;
    private static final double CHANCE = 0.35;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;
    private static final int ONE_TROPHY = 2;
    private static final int TWO_TROPHIES = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 455).items(LARGE_BABY_DRAGON);

        for (int soul : SEPARATED_SOULS) {
            quest.start(soul)
                    .daily("32864-08.html")
                    .onlyFor(player -> player.getLevel() >= MIN_LEVEL)
                    .offer("32864-01.htm")
                    .pages("32864-02.htm", "32864-03.htm", "32864-04.htm")
                    .accept("32864-05.htm");
            quest.talk(soul).atStep(HUNT).open("32864-06.html");
            quest.talk(soul).atStep(ONE_TROPHY).run(talk -> reward(talk, 1));
            quest.talk(soul).atStep(TWO_TROPHIES).run(talk -> reward(talk, 2));
        }

        quest.kill(
                        EMERALD_HORN,
                        DUST_RIDER,
                        BLEEDING_FLY,
                        BLACK_DAGGER_WING,
                        SHADOW_SUMMONER,
                        SPIKE_SLASHER,
                        MUSCLE_BOMBER)
                .atStep(HUNT, ONE_TROPHY, TWO_TROPHIES)
                .byEveryMember()
                .run(this::takeATrophy);
    }

    private void takeATrophy(QuestKill kill) {
        if (!items.collect(kill.player(), kill.npc(), LARGE_BABY_DRAGON, 1, NO_LIMIT, CHANCE)) {
            return;
        }

        if (kill.progress().isAtStep(HUNT)) {
            kill.progress().advanceTo(ONE_TROPHY);
        } else if (kill.progress().isAtStep(ONE_TROPHY)) {
            kill.progress().advanceTo(TWO_TROPHIES);
        }
    }

    private void reward(QuestTalk talk, int draws) {
        final RandomGenerator random = ClockBridge.random();
        for (int i = 0; i < draws; i++) {
            final int kind = random.nextInt(1000);
            final int parts = random.nextInt(1, 3);
            if (kind < 50) {
                items.give(talk.player(), random.nextInt(15815, 15826), 1); // Weapon Recipes
            } else if (kind < 100) {
                items.give(talk.player(), random.nextInt(15792, 15809), parts); // Armor Recipes
            } else if (kind < 150) {
                items.give(talk.player(), random.nextInt(15809, 15812), parts); // Jewelry Recipes
            } else if (kind < 250) {
                items.give(talk.player(), ARMOR_PARTS.get(random.nextInt(ARMOR_PARTS.size())), parts); // Armor Parts
            } else if (kind < 500) {
                items.give(talk.player(), random.nextInt(15634, 15645), parts); // Weapon Parts
            } else if (kind < 750) {
                items.give(talk.player(), random.nextInt(15769, 15772), parts); // Jewelry Parts
            } else if (kind < 900) {
                items.give(talk.player(), random.nextInt(9552, 9558), 1); // Crystals
            } else if (kind < 970) {
                items.give(talk.player(), 6578, 1); // Blessed Scroll: Enchant Armor (S-Grade)
            } else {
                items.give(talk.player(), 6577, 1); // Blessed Scroll: Enchant Weapon (S-Grade)
            }
        }

        talk.progress().finish();
        talk.open("32864-07.html");
    }
}
