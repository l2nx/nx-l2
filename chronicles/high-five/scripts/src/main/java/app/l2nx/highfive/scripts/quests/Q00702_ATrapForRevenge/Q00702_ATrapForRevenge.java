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
package app.l2nx.highfive.scripts.quests.Q00702_ATrapForRevenge;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * A Trap for Revenge (702)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00702_ATrapForRevenge implements Script {
    // NPC
    private static final int PLENOS = 32563;
    private static final int LEKON = 32557;
    private static final int TENIUS = 32555;

    // Items
    private static final int DRAKES_FLESH = 13877;
    private static final int ROTTEN_BLOOD = 13878;
    private static final int BAIT_FOR_DRAKES = 13879;
    private static final int VARIANT_DRAKE_WING_HORNS = 13880;
    private static final int EXTRACTED_RED_STAR_STONE = 14009;
    private static final int LEONARD = 9628;
    private static final int ADAMANTINE = 9629;
    private static final int ORICHALCUM = 9630;

    // Monsters
    private static final int DIUS = 25626;
    private static final int DRAK_UNDERLING = 25632;
    private static final Map<Integer, Double> CHANCES_OF_A_SECOND_FLESH = Map.of(
            22610, 0.485, // Mutated Drake Wing
            22611, 0.451, // Mutated Drake Wing
            22612, 0.413, // Drak
            22613, 0.440, // Drak
            25631, 0.485); // Drake Wing (Underling of Destruction)
    private static final double CHANCE_OF_THE_UNDERLING = 0.996;

    // Misc
    private static final int MIN_LEVEL = 78;
    private static final int FLESH_FOR_BLOOD = 100;
    private static final int STONES_FOR_A_BAIT = 100;
    private static final int FLESH_ADENA = 100;
    private static final int HORN_ADENA = 200_000;
    private static final int NO_LIMIT = 0;

    // The box of Tenius
    private static final int ADENA_OF_A_RICH_BOX = 125_000;
    private static final int ADENA_OF_A_POOR_BOX = 25_000;
    private static final int ADENA_ON_TOP = 49_917;
    /** By the first bound above a draw from a thousand. */
    private static final NavigableMap<Integer, List<Integer>> MATERIALS = new TreeMap<>(Map.of(
            210, List.of(),
            340, List.of(LEONARD),
            470, List.of(ADAMANTINE),
            600, List.of(ORICHALCUM),
            720, List.of(LEONARD, ADAMANTINE),
            840, List.of(ADAMANTINE, ORICHALCUM),
            960, List.of(LEONARD, ORICHALCUM),
            1000, List.of(LEONARD, ADAMANTINE, ORICHALCUM)));

    private static final int MEET_TENIUS = 1;
    private static final int HUNT = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 702).items(DRAKES_FLESH, ROTTEN_BLOOD, BAIT_FOR_DRAKES, VARIANT_DRAKE_WING_HORNS);

        quest.start(PLENOS)
                .requires(this::isReady, "32563-02.htm")
                .offer("32563-01.htm")
                .pages("32563-03.htm")
                .accept("32563-04.htm");
        registerPlenos(quest);
        registerTenius(quest);

        quest.talk(LEKON).atStep(MEET_TENIUS).open("32557-01.html");
        quest.talk(LEKON).atStep(HUNT).open("32557-02.html");
        quest.link(LEKON, "32557-03.html").atStep(HUNT).run(this::makeABait);

        CHANCES_OF_A_SECOND_FLESH.forEach((monster, chance) ->
                quest.kill(monster).atStep(HUNT).byRandomMember().run(kill -> collectFlesh(kill, chance)));
        quest.kill(DRAK_UNDERLING)
                .atStep(HUNT)
                .byRandomMember()
                .run(kill ->
                        items.collect(kill.player(), kill.npc(), DRAKES_FLESH, 1, NO_LIMIT, CHANCE_OF_THE_UNDERLING));
        quest.kill(DIUS).atStep(HUNT).byRandomMember().run(this::collectHorns);
    }

    private void registerPlenos(QuestRegistration quest) {
        quest.talk(PLENOS).atStep(MEET_TENIUS).open("32563-05.html");
        quest.talk(PLENOS).atStep(HUNT).open("32563-06.html");
        quest.link(PLENOS, "32563-07.html")
                .atStep(HUNT)
                .run(click -> click.open(items.has(click.player(), DRAKES_FLESH) ? "32563-08.html" : "32563-07.html"));
        quest.link(PLENOS, "32563-09.html").atStep(HUNT).run(this::sellFlesh);
        quest.link(PLENOS, "32563-10.html", "32563-13.html").atStep(HUNT).open();
        quest.link(PLENOS, "32563-11.html").atStep(HUNT).run(this::sellHorns);
        quest.link(PLENOS, "32563-14.html").atStep(HUNT).run(click -> quit(click, "32563-14.html"));
    }

    private void registerTenius(QuestRegistration quest) {
        quest.talk(TENIUS).atStep(MEET_TENIUS).open("32555-01.html");
        quest.link(TENIUS, "32555-02.html").atStep(MEET_TENIUS).open();
        quest.link(TENIUS, "32555-03.html").atStep(MEET_TENIUS).run(click -> {
            click.progress().advanceTo(HUNT);
            click.open("32555-03.html");
        });
        quest.talk(TENIUS).atStep(HUNT).open("32555-04.html");
        quest.link(TENIUS, "32555-05.html").atStep(HUNT).run(click -> quit(click, "32555-05.html"));
        quest.link(TENIUS, "32555-06.html")
                .atStep(HUNT)
                .run(click -> click.open(
                        items.count(click.player(), DRAKES_FLESH) < FLESH_FOR_BLOOD
                                ? "32555-06.html"
                                : "32555-07.html"));
        quest.link(TENIUS, "32555-08.html").atStep(HUNT).run(this::squeezeBlood);
        quest.link(TENIUS, "32555-09.html", "32555-12.html", "32555-13.html", "32555-14.html")
                .atStep(HUNT)
                .open();
        quest.link(TENIUS, "32555-10.html")
                .atStep(HUNT)
                .run(click -> click.open(
                        items.has(click.player(), VARIANT_DRAKE_WING_HORNS) ? "32555-11.html" : "32555-10.html"));
        quest.link(TENIUS, "32555-15.html").atStep(HUNT).run(this::openTheBox);
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private void collectFlesh(QuestKill kill, double chanceOfASecond) {
        final int count = ClockBridge.random().nextDouble() < chanceOfASecond ? 2 : 1;
        items.collect(kill.player(), kill.npc(), DRAKES_FLESH, count, NO_LIMIT);
    }

    private void collectHorns(QuestKill kill) {
        final int roll = ClockBridge.random().nextInt(1000);
        final int horns;
        if (roll < 708) {
            horns = 1 + ClockBridge.random().nextInt(2);
        } else if (roll < 978) {
            horns = 3 + ClockBridge.random().nextInt(3);
        } else if (roll < 994) {
            horns = 6 + ClockBridge.random().nextInt(4);
        } else if (roll < 998) {
            horns = 10 + ClockBridge.random().nextInt(4);
        } else {
            horns = 14 + ClockBridge.random().nextInt(5);
        }

        items.collect(kill.player(), kill.npc(), VARIANT_DRAKE_WING_HORNS, horns, NO_LIMIT);
    }

    private void sellFlesh(QuestClick click) {
        if (sellAll(click.player(), DRAKES_FLESH, FLESH_ADENA)) {
            click.open("32563-09.html");
        }
    }

    private void sellHorns(QuestClick click) {
        if (!items.has(click.player(), VARIANT_DRAKE_WING_HORNS)) {
            click.open("32563-11.html");
        } else if (sellAll(click.player(), VARIANT_DRAKE_WING_HORNS, HORN_ADENA)) {
            click.open("32563-12.html");
        }
    }

    /** Whoever cannot carry that much adena keeps the trophies and reads why. */
    private boolean sellAll(Player player, int trophy, long price) {
        final long count = items.count(player, trophy);
        return (count > 0)
                && items.exchange(player, Items.item(trophy, count), Items.adena(count * price))
                        .isDone();
    }

    private void quit(QuestClick click, String page) {
        click.progress().finishRepeatable();
        click.open(page);
    }

    private void makeABait(QuestClick click) {
        final Player player = click.player();
        final boolean hasBlood = items.has(player, ROTTEN_BLOOD);
        if (items.count(player, EXTRACTED_RED_STAR_STONE) < STONES_FOR_A_BAIT) {
            click.open(hasBlood ? "32557-04.html" : "32557-03.html");
            return;
        }
        if (!hasBlood) {
            click.open("32557-05.html");
            return;
        }

        items.take(player, ROTTEN_BLOOD, 1);
        items.take(player, EXTRACTED_RED_STAR_STONE, STONES_FOR_A_BAIT);
        items.give(player, BAIT_FOR_DRAKES, 1);
        click.open("32557-06.html");
    }

    private void squeezeBlood(QuestClick click) {
        if (items.take(click.player(), DRAKES_FLESH, FLESH_FOR_BLOOD)) {
            items.give(click.player(), ROTTEN_BLOOD, 1);
            click.open("32555-08.html");
        } else {
            click.open("32555-06.html");
        }
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, VARIANT_DRAKE_WING_HORNS, 1)) {
            click.open("32555-10.html");
            return;
        }

        final RandomGenerator random = ClockBridge.random();
        final boolean rich = random.nextBoolean();
        final List<Integer> materials =
                MATERIALS.higherEntry(random.nextInt(1000)).getValue();
        items.give(
                player,
                Inventory.ADENA_ID,
                (rich ? ADENA_OF_A_RICH_BOX : ADENA_OF_A_POOR_BOX) + random.nextInt(ADENA_ON_TOP));
        materials.forEach(material -> items.give(player, material, 1 + random.nextInt(3)));

        final boolean fullOfMaterials = materials.size() > 1;
        if (rich) {
            click.open(fullOfMaterials ? "32555-15.html" : "32555-16.html");
        } else {
            click.open(fullOfMaterials ? "32555-17.html" : "32555-18.html");
        }
    }
}
