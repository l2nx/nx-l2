/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00039_RedEyedInvaders;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Red-eyed Invaders (39)
 * @author Janiko
 */
@RequiredArgsConstructor
public final class Q00039_RedEyedInvaders implements Script {
    // NPCs
    private static final int CAPTAIN_BATHIA = 30332;
    private static final int GUARD_BABENCO = 30334;

    // Monsters
    private static final int MALE_LIZARDMAN = 20919;
    private static final int MALE_LIZARDMAN_SCOUT = 20920;
    private static final int MALE_LIZARDMAN_GUARD = 20921;
    private static final int GIANT_ARANE = 20925;
    private static final Set<Integer> CARRY_ONE_OR_THE_OTHER = Set.of(MALE_LIZARDMAN_SCOUT, MALE_LIZARDMAN_GUARD);

    // Items
    private static final int LIZ_NECKLACE_A = 7178;
    private static final int LIZ_NECKLACE_B = 7179;
    private static final int LIZ_PERFUME = 7180;
    private static final int LIZ_GEM = 7181;

    // Rewards
    private static final int GREEN_HIGH_LURE = 6521;
    private static final int BABYDUCK_ROD = 6529;
    private static final int FISHING_SHOT_NONE = 6535;

    // Misc
    private static final int MIN_LEVEL = 20;
    private static final int NECKLACES_OF_A_KIND = 100;
    private static final int CLUES_OF_A_KIND = 30;

    private static final int MEET_BATHIA = 1;
    private static final int COLLECT_THE_NECKLACES = 2;
    private static final int BRING_THE_NECKLACES = 3;
    private static final int COLLECT_THE_CLUES = 4;
    private static final int BRING_THE_CLUES = 5;

    private static final List<ItemHolder> ALL_NECKLACES =
            List.of(Items.item(LIZ_NECKLACE_A, NECKLACES_OF_A_KIND), Items.item(LIZ_NECKLACE_B, NECKLACES_OF_A_KIND));

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 39).items(LIZ_NECKLACE_A, LIZ_NECKLACE_B, LIZ_PERFUME, LIZ_GEM);

        quest.start(GUARD_BABENCO)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30334-02.htm")
                .offer("30334-01.htm")
                .accept("30334-03.htm");
        quest.talk(GUARD_BABENCO).atStep(MEET_BATHIA).open("30334-04.html");

        quest.talk(CAPTAIN_BATHIA).atStep(MEET_BATHIA).open("30332-01.html");
        quest.link(CAPTAIN_BATHIA, "30332-02.html").atStep(MEET_BATHIA).run(click -> {
            click.progress().advanceTo(COLLECT_THE_NECKLACES);
            click.open("30332-02.html");
        });
        quest.talk(CAPTAIN_BATHIA).atStep(COLLECT_THE_NECKLACES).open("30332-03.html");
        quest.talk(CAPTAIN_BATHIA).atStep(BRING_THE_NECKLACES).open("30332-04.html");
        quest.link(CAPTAIN_BATHIA, "30332-05.html").atStep(BRING_THE_NECKLACES).run(this::handOverTheNecklaces);
        quest.talk(CAPTAIN_BATHIA).atStep(COLLECT_THE_CLUES).open("30332-07.html");
        quest.talk(CAPTAIN_BATHIA).atStep(BRING_THE_CLUES).open("30332-08.html");
        quest.link(CAPTAIN_BATHIA, "30332-09.html").atStep(BRING_THE_CLUES).run(this::reward);

        registerNecklace(quest, MALE_LIZARDMAN, LIZ_NECKLACE_A, 0.5);
        registerNecklace(quest, MALE_LIZARDMAN_SCOUT, LIZ_NECKLACE_A, 0.5);
        registerNecklace(quest, MALE_LIZARDMAN_GUARD, LIZ_NECKLACE_B, 0.5);
        registerClue(quest, MALE_LIZARDMAN_SCOUT, LIZ_PERFUME, 0.25);
        registerClue(quest, MALE_LIZARDMAN_GUARD, LIZ_PERFUME, 0.3);
        registerClue(quest, GIANT_ARANE, LIZ_GEM, 0.3);
    }

    // Also at the step after the hunt: who has lost some since then is sent back for them.
    private void registerNecklace(QuestRegistration quest, int monster, int necklace, double chance) {
        quest.kill(monster)
                .atStep(COLLECT_THE_NECKLACES, BRING_THE_NECKLACES)
                .byRandomMember(member -> isAtStep(member, COLLECT_THE_NECKLACES) || !hasAllNecklaces(member))
                .run(kill -> collectNecklace(kill, necklace, chance));
    }

    private void registerClue(QuestRegistration quest, int monster, int clue, double chance) {
        quest.kill(monster)
                .atStep(COLLECT_THE_CLUES, BRING_THE_CLUES)
                .byRandomMember(member -> isAtStep(member, COLLECT_THE_CLUES) || !hasAllClues(member))
                .run(kill -> collectClue(kill, clue, chance));
    }

    /** A scout and a guard carry a necklace or a clue, each in half of the cases. */
    private static boolean carriesTheOther(QuestKill kill) {
        return CARRY_ONE_OR_THE_OTHER.contains(kill.npc().getId())
                && ClockBridge.random().nextBoolean();
    }

    private void collectNecklace(QuestKill kill, int necklace, double chance) {
        if (!carriesTheOther(kill)
                && items.collect(kill.player(), kill.npc(), necklace, 1, NECKLACES_OF_A_KIND, chance)
                && hasAllNecklaces(kill.player())) {
            kill.progress().advanceQuietlyTo(BRING_THE_NECKLACES);
        }
    }

    private void collectClue(QuestKill kill, int clue, double chance) {
        if (!carriesTheOther(kill)
                && items.collect(kill.player(), kill.npc(), clue, 1, CLUES_OF_A_KIND, chance)
                && hasAllClues(kill.player())) {
            kill.progress().advanceQuietlyTo(BRING_THE_CLUES);
        }
    }

    private void handOverTheNecklaces(QuestClick click) {
        if (!items.take(click.player(), ALL_NECKLACES)) {
            click.open("30332-06.html");
            return;
        }

        click.progress().advanceTo(COLLECT_THE_CLUES);
        click.open("30332-05.html");
    }

    private void reward(QuestClick click) {
        final Player player = click.player();
        if (!hasAllClues(player)) {
            click.open("30332-10.html");
            return;
        }

        items.reward(player, GREEN_HIGH_LURE, 60);
        items.reward(player, BABYDUCK_ROD, 1);
        items.reward(player, FISHING_SHOT_NONE, 500);
        quests.rewardExperience(player, 62366, 2783);
        click.progress().finish();
        click.open("30332-09.html");
    }

    private boolean isAtStep(Player player, int step) {
        return quests.of(player, getClass()).isAtStep(step);
    }

    private boolean hasAllNecklaces(Player player) {
        return (items.count(player, LIZ_NECKLACE_A) >= NECKLACES_OF_A_KIND)
                && (items.count(player, LIZ_NECKLACE_B) >= NECKLACES_OF_A_KIND);
    }

    private boolean hasAllClues(Player player) {
        return (items.count(player, LIZ_PERFUME) >= CLUES_OF_A_KIND)
                && (items.count(player, LIZ_GEM) >= CLUES_OF_A_KIND);
    }
}
