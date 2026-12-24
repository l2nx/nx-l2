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
package app.l2nx.highfive.scripts.quests.Q00627_HeartInSearchOfPower;

import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Heart in Search of Power (627)
 * @author Citizen
 */
@RequiredArgsConstructor
public final class Q00627_HeartInSearchOfPower implements Script {
    // NPCs
    private static final int MYSTERIOUS_NECROMANCER = 31518;
    private static final int ENFEUX = 31519;

    // Items
    private static final int SEAL_OF_LIGHT = 7170;
    private static final int BEAD_OF_OBEDIENCE = 7171;
    private static final int GEM_OF_SAINTS = 7172;

    // Monsters
    private static final Map<Integer, Double> CHANCES_OF_A_BEAD = Map.ofEntries(
            Map.entry(21520, 0.661), // Eye of Splendor
            Map.entry(21523, 0.668), // Flash of Splendor
            Map.entry(21524, 0.714), // Blade of Splendor
            Map.entry(21525, 0.714), // Blade of Splendor
            Map.entry(21526, 0.796), // Wisdom of Splendor
            Map.entry(21529, 0.659), // Soul of Splendor
            Map.entry(21530, 0.704), // Victory of Splendor
            Map.entry(21531, 0.791), // Punishment of Splendor
            Map.entry(21532, 0.82), // Shout of Splendor
            Map.entry(21535, 0.827), // Signet of Splendor
            Map.entry(21536, 0.798), // Crown of Splendor
            Map.entry(21539, 0.875), // Wailing of Splendor
            Map.entry(21540, 0.875), // Wailing of Splendor
            Map.entry(21658, 0.791)); // Punishment of Splendor

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int BEADS = 300;

    // Rewards
    private static final int ENRIA = 4042;
    private static final int ASOFE = 4043;
    private static final int THONS = 4044;
    private static final int MOLD_HARDENER = 4041;
    private static final Reward ADENA_ONLY = Reward.builder().adena(100_000).build();
    /** By the link that chooses it. */
    private static final Map<String, Reward> INGREDIENTS = Map.of(
            "Asofes",
            Reward.builder().ingredient(Items.item(ASOFE, 13)).adena(6400).build(),
            "Thons",
            Reward.builder().ingredient(Items.item(THONS, 13)).adena(6400).build(),
            "Enrias",
            Reward.builder().ingredient(Items.item(ENRIA, 6)).adena(13_600).build(),
            "Mold_Hardener",
            Reward.builder()
                    .ingredient(Items.item(MOLD_HARDENER, 3))
                    .adena(17_200)
                    .build());

    private static final int COLLECT_BEADS = 1;
    private static final int BRING_BEADS = 2;
    private static final int FIND_ENFEUX = 3;
    private static final int BRING_THE_REMAINS = 4;

    /** @param ingredient {@code null} for a reward in adena alone */
    @Builder(toBuilder = true)
    private record Reward(ItemHolder ingredient, long adena) {}

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 627).items(SEAL_OF_LIGHT, BEAD_OF_OBEDIENCE, GEM_OF_SAINTS);

        quest.start(MYSTERIOUS_NECROMANCER)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31518-00.htm")
                .offer("31518-01.htm")
                .accept("31518-02.htm");
        quest.talk(MYSTERIOUS_NECROMANCER).atStep(COLLECT_BEADS).open("31518-03.html");
        quest.talk(MYSTERIOUS_NECROMANCER).atStep(BRING_BEADS).open("31518-04.html");
        quest.talk(MYSTERIOUS_NECROMANCER).atStep(FIND_ENFEUX).open("31518-07.html");
        quest.giveAgain(items, MYSTERIOUS_NECROMANCER, SEAL_OF_LIGHT, FIND_ENFEUX);
        quest.talk(MYSTERIOUS_NECROMANCER).atStep(BRING_THE_REMAINS).open("31518-08.html");
        quest.link(MYSTERIOUS_NECROMANCER, "31518-06.html").atStep(BRING_BEADS).run(this::makeTheSeal);
        quest.link(MYSTERIOUS_NECROMANCER, "31518-09.html")
                .atStep(BRING_THE_REMAINS)
                .open();
        quest.link(MYSTERIOUS_NECROMANCER, "Adena").atStep(BRING_THE_REMAINS).run(click -> reward(click, ADENA_ONLY));
        INGREDIENTS.forEach((link, reward) -> quest.link(MYSTERIOUS_NECROMANCER, link)
                .atStep(BRING_THE_REMAINS)
                .run(click -> reward(click, reward)));

        quest.talk(ENFEUX).atStep(FIND_ENFEUX).open("31519-01.html");
        quest.talk(ENFEUX).atStep(BRING_THE_REMAINS).open("31519-03.html");
        quest.giveAgain(items, ENFEUX, GEM_OF_SAINTS, BRING_THE_REMAINS);
        quest.link(ENFEUX, "31519-02.html").atStep(FIND_ENFEUX).run(this::insertTheSeal);

        CHANCES_OF_A_BEAD.forEach((monster, chance) -> quest.kill(monster)
                .atStep(COLLECT_BEADS, BRING_BEADS)
                .byRandomMember(player -> items.count(player, BEAD_OF_OBEDIENCE) < BEADS)
                .run(kill -> collect(kill, chance)));
    }

    private void collect(QuestKill kill, double chance) {
        if (items.collect(kill.player(), kill.npc(), BEAD_OF_OBEDIENCE, 1, BEADS, chance)) {
            kill.progress().advanceQuietlyTo(BRING_BEADS);
        }
    }

    private void makeTheSeal(QuestClick click) {
        if (items.count(click.player(), BEAD_OF_OBEDIENCE) < BEADS) {
            click.open("31518-05.html");
            return;
        }

        items.give(click.player(), SEAL_OF_LIGHT, 1);
        items.takeAll(click.player(), BEAD_OF_OBEDIENCE);
        click.progress().advanceQuietlyTo(FIND_ENFEUX);
        click.open("31518-06.html");
    }

    private void insertTheSeal(QuestClick click) {
        if (!items.has(click.player(), SEAL_OF_LIGHT)) {
            click.openNothingHere();
            return;
        }

        items.give(click.player(), GEM_OF_SAINTS, 1);
        items.takeAll(click.player(), SEAL_OF_LIGHT);
        click.progress().advanceQuietlyTo(BRING_THE_REMAINS);
        click.open("31519-02.html");
    }

    private void reward(QuestClick click, Reward reward) {
        if (!items.has(click.player(), GEM_OF_SAINTS)) {
            click.open("31518-11.html");
            return;
        }

        final ItemHolder ingredient = reward.ingredient();
        if (ingredient != null) {
            items.reward(click.player(), ingredient.getId(), ingredient.getCount());
        }
        items.rewardAdena(click.player(), reward.adena());
        click.progress().finishRepeatable();
        click.open("31518-10.html");
    }
}
