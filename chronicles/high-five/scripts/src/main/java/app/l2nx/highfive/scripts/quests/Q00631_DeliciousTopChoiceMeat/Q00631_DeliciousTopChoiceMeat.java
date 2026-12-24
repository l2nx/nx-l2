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
package app.l2nx.highfive.scripts.quests.Q00631_DeliciousTopChoiceMeat;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Delicious Top Choice Meat (631)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00631_DeliciousTopChoiceMeat implements Script {
    // NPC
    private static final int TUNATUN = 31537;

    // Items
    private static final int TOP_QUALITY_MEAT = 7546;
    private static final int PRIME_MEAT = 15534;

    // Misc
    private static final int MIN_LEVEL = 82;
    private static final int PRIME_MEAT_COUNT = 120;

    // Rewards
    private static final int[] RECIPES = {
        10373, // Recipe - Icarus Sawsword (60%)
        10374, // Recipe - Icarus Disperser (60%)
        10375, // Recipe - Icarus Spirit (60%)
        10376, // Recipe - Icarus Heavy Arms (60%)
        10377, // Recipe - Icarus Trident (60%)
        10378, // Recipe - Icarus Hammer (60%)
        10379, // Recipe - Icarus Hand (60%)
        10380, // Recipe - Icarus Hall (60%)
        10381, // Recipe - Icarus Spitter (60%)
    };
    private static final int[] PIECES = {
        10397, // Icarus Sawsword Piece
        10398, // Icarus Disperser Piece
        10399, // Icarus Spirit Piece
        10400, // Icarus Heavy Arms Piece
        10401, // Icarus Trident Piece
        10402, // Icarus Hammer Piece
        10403, // Icarus Hand Piece
        10404, // Icarus Hall Piece
        10405, // Icarus Spitter Piece
    };
    private static final int GOLDEN_SPICE_CRATE = 15482;
    private static final int CRYSTAL_SPICE_COMPRESSED_PACK = 15483;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_MEAT = Map.of(
            18878, 0.172, // Full Grown Kookaburra
            18879, 0.334, // Full Grown Kookaburra
            18885, 0.172, // Full Grown Cougar
            18886, 0.334, // Full Grown Cougar
            18892, 0.182, // Full Grown Buffalo
            18893, 0.349, // Full Grown Buffalo
            18899, 0.182, // Full Grown Grendel
            18900, 0.349); // Full Grown Grendel

    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 631).items(TOP_QUALITY_MEAT, PRIME_MEAT);

        quest.start(TUNATUN)
                .offer("31537-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "31537-03.html")
                .accept("quest_accept", click -> click.open("31537-02.html"));
        quest.talk(TUNATUN).atStep(COLLECT).run(this::askForMore);
        quest.talk(TUNATUN).atStep(RETURN).run(this::askForTheMeat);
        quest.link(TUNATUN, "31537-06.html").atStep(RETURN).run(this::reward);

        CHANCES_OF_MEAT.forEach((monster, chance) ->
                quest.kill(monster).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), PRIME_MEAT, 1, PRIME_MEAT_COUNT, chance)) {
            kill.progress().advanceQuietlyTo(RETURN);
        }
    }

    private void askForMore(QuestTalk talk) {
        if (hasTheMeat(talk)) {
            talk.openNothingHere();
        } else {
            talk.open("31537-04.html");
        }
    }

    private void askForTheMeat(QuestTalk talk) {
        if (hasTheMeat(talk)) {
            talk.open("31537-05.html");
        } else {
            talk.openNothingHere();
        }
    }

    private boolean hasTheMeat(QuestTalk talk) {
        return items.count(talk.player(), PRIME_MEAT) >= PRIME_MEAT_COUNT;
    }

    private void reward(QuestClick click) {
        if (items.count(click.player(), PRIME_MEAT) < PRIME_MEAT_COUNT) {
            return;
        }

        switch (random(10)) {
            case 0 -> give(click, pick(RECIPES), 1);
            case 1 -> give(click, pick(PIECES), 1);
            case 2 -> give(click, pick(PIECES), 2);
            case 3 -> give(click, pick(PIECES), 3);
            case 4 -> give(click, pick(PIECES), random(5) + 2);
            case 5 -> give(click, pick(PIECES), random(7) + 2);
            case 6 -> give(click, GOLDEN_SPICE_CRATE, 1);
            case 7 -> give(click, GOLDEN_SPICE_CRATE, 2);
            case 8 -> give(click, CRYSTAL_SPICE_COMPRESSED_PACK, 1);
            default -> give(click, CRYSTAL_SPICE_COMPRESSED_PACK, 2);
        }
        click.progress().finishRepeatable();
        click.open("31537-06.html");
    }

    private void give(QuestClick click, int itemId, int count) {
        items.reward(click.player(), itemId, count);
    }

    private static int pick(int[] itemIds) {
        return itemIds[random(itemIds.length)];
    }

    private static int random(int bound) {
        return ClockBridge.random().nextInt(bound);
    }
}
