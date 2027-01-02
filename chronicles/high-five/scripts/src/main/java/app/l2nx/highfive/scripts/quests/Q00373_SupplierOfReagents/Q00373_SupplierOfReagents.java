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
package app.l2nx.highfive.scripts.quests.Q00373_SupplierOfReagents;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00235_MimirsElixir.Q00235_MimirsElixir;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Supplier of Reagents (373)
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00373_SupplierOfReagents implements Script {
    // NPCs
    private static final int WESLEY = 30166;
    private static final int ALCHEMIST_MIXING_URN = 31149;

    // Monsters
    private static final int HALLATE_MAID = 20822;
    private static final int HALLATE_GUARDIAN = 21061;
    private static final int HAMES_ORC_SHAMAN = 21115;
    private static final int LAVA_WYRM = 21111;
    private static final int CRENDION = 20813;
    private static final int PLATINUM_TRIBE_SHAMAN = 20828;
    private static final int PLATINUM_GUARDIAN_SHAMAN = 21066;

    // Items
    private static final int REAGENT_POUCH1 = 6007;
    private static final int REAGENT_POUCH2 = 6008;
    private static final int REAGENT_POUCH3 = 6009;
    private static final int REAGENT_BOX = 6010;
    private static final int WYRM_BLOOD = 6011;
    private static final int LAVA_STONE = 6012;
    private static final int MOONSTONE_SHARD = 6013;
    private static final int ROTTEN_BONE = 6014;
    private static final int DEMONS_BLOOD = 6015;
    private static final int INFERNIUM_ORE = 6016;
    private static final int BLOOD_ROOT = 6017;
    private static final int VOLCANIC_ASH = 6018;
    private static final int QUICKSILVER = 6019;
    private static final int SULFUR = 6020;
    private static final int DRACOPLASM = 6021;
    private static final int MAGMA_DUST = 6022;
    private static final int MOON_DUST = 6023;
    private static final int NECROPLASM = 6024;
    private static final int DEMONPLASM = 6025;
    private static final int INFERNO_DUST = 6026;
    private static final int DRACONIC_ESSENCE = 6027;
    private static final int FIRE_ESSENCE = 6028;
    private static final int LUNARGENT = 6029;
    private static final int MIDNIGHT_OIL = 6030;
    private static final int DEMONIC_ESSENCE = 6031;
    private static final int ABYSS_OIL = 6032;
    private static final int HELLFIRE_OIL = 6033;
    private static final int NIGHTMARE_OIL = 6034;
    private static final int PURE_SILVER = 6320;
    private static final int MIXING_MANUAL = 6317;
    private static final int WESLEYS_MIXING_STONE = 5904;

    // Misc
    private static final int MIN_LEVEL = 57;
    private static final int NO_LIMIT = 0;
    private static final String POURED_IN = "SkillSound5.liquid_mix_01";

    private static final int SUPPLY_REAGENTS = 1;

    /** What lies in the urn: the place in {@link Ingredient} and {@link Catalyst} from 1 on, 0 for nothing. */
    private static final QuestCounter INGREDIENT = QuestCounter.named("ingredient");

    private static final QuestCounter CATALYST = QuestCounter.named("catalyst");

    /** As many reagents come out of the urn; 0 while it is cold, or when the ingredients have melted. */
    private static final QuestCounter YIELD = QuestCounter.named("yield");

    private static final int YIELD_OF_SALAMANDER = 1;
    private static final int YIELD_OF_IFRIT = 3;
    private static final int YIELD_OF_PHOENIX = 5;

    /** One roll of a thousand chooses among those of a monster, by the first bound above it. */
    private static final Map<Integer, List<Find>> FINDS = Map.of(
            HALLATE_GUARDIAN, List.of(find(766, DEMONS_BLOOD, 3), find(876, MOONSTONE_SHARD, 1)),
            HALLATE_MAID, List.of(find(450, REAGENT_POUCH1, 1), find(650, VOLCANIC_ASH, 1)),
            HAMES_ORC_SHAMAN, List.of(find(616, REAGENT_POUCH3, 1)),
            LAVA_WYRM, List.of(find(666, WYRM_BLOOD, 1), find(989, LAVA_STONE, 1)),
            CRENDION, List.of(find(618, ROTTEN_BONE, 1), find(1000, QUICKSILVER, 1)),
            PLATINUM_GUARDIAN_SHAMAN, List.of(find(444, REAGENT_BOX, 1)),
            PLATINUM_TRIBE_SHAMAN, List.of(find(658, REAGENT_POUCH2, 1), find(1000, QUICKSILVER, 2)));

    private final Quests quests;
    private final Items items;

    @Builder(toBuilder = true)
    private record Find(int below, int item, int count) {}

    private static Find find(int below, int item, int count) {
        return Find.builder().below(below).item(item).count(count).build();
    }

    private enum Ingredient {
        TEN_WYRM_BLOOD("31149-03.html", WYRM_BLOOD, 10),
        TEN_LAVA_STONES("31149-04.html", LAVA_STONE, 10),
        TEN_MOONSTONE_SHARDS("31149-05.html", MOONSTONE_SHARD, 10),
        TEN_ROTTEN_BONES("31149-06.html", ROTTEN_BONE, 10),
        TEN_DEMONS_BLOOD("31149-07.html", DEMONS_BLOOD, 10),
        TEN_INFERNIUM_ORES("31149-08.html", INFERNIUM_ORE, 10),
        TEN_DRACOPLASM("31149-09.html", DRACOPLASM, 10),
        TEN_MAGMA_DUST("31149-10.html", MAGMA_DUST, 10),
        TEN_MOON_DUST("31149-11.html", MOON_DUST, 10),
        TEN_NECROPLASM("31149-12.html", NECROPLASM, 10),
        TEN_DEMONPLASM("31149-13.html", DEMONPLASM, 10),
        TEN_INFERNO_DUST("31149-14.html", INFERNO_DUST, 10),
        ONE_FIRE_ESSENCE("31149-15.html", FIRE_ESSENCE, 1),
        ONE_LUNARGENT("31149-16.html", LUNARGENT, 1);

        private final String page;
        private final int item;
        private final int count;

        Ingredient(String page, int item, int count) {
            this.page = page;
            this.item = item;
            this.count = count;
        }
    }

    /** One of it is enough. */
    private enum Catalyst {
        OF_BLOOD_ROOT("31149-19.html", BLOOD_ROOT),
        OF_VOLCANIC_ASH("31149-20.html", VOLCANIC_ASH),
        OF_QUICKSILVER("31149-21.html", QUICKSILVER),
        OF_SULFUR("31149-22.html", SULFUR),
        OF_DEMONIC_ESSENCE("31149-23.html", DEMONIC_ESSENCE),
        OF_MIDNIGHT_OIL("31149-24.html", MIDNIGHT_OIL);

        private final String page;
        private final int item;

        Catalyst(String page, int item) {
            this.page = page;
            this.item = item;
        }
    }

    private enum Formula {
        FOR_DRACOPLASM(Ingredient.TEN_WYRM_BLOOD, Catalyst.OF_BLOOD_ROOT, DRACOPLASM, "31149-30.html"),
        FOR_MAGMA_DUST(Ingredient.TEN_LAVA_STONES, Catalyst.OF_VOLCANIC_ASH, MAGMA_DUST, "31149-31.html"),
        FOR_MOON_DUST(Ingredient.TEN_MOONSTONE_SHARDS, Catalyst.OF_VOLCANIC_ASH, MOON_DUST, "31149-32.html"),
        FOR_NECROPLASM(Ingredient.TEN_ROTTEN_BONES, Catalyst.OF_BLOOD_ROOT, NECROPLASM, "31149-33.html"),
        FOR_DEMONPLASM(Ingredient.TEN_DEMONS_BLOOD, Catalyst.OF_BLOOD_ROOT, DEMONPLASM, "31149-34.html"),
        FOR_INFERNO_DUST(Ingredient.TEN_INFERNIUM_ORES, Catalyst.OF_VOLCANIC_ASH, INFERNO_DUST, "31149-35.html"),
        FOR_DRACONIC_ESSENCE(Ingredient.TEN_DRACOPLASM, Catalyst.OF_QUICKSILVER, DRACONIC_ESSENCE, "31149-36.html"),
        FOR_FIRE_ESSENCE(Ingredient.TEN_MAGMA_DUST, Catalyst.OF_SULFUR, FIRE_ESSENCE, "31149-37.html"),
        FOR_LUNARGENT(Ingredient.TEN_MOON_DUST, Catalyst.OF_QUICKSILVER, LUNARGENT, "31149-38.html"),
        FOR_MIDNIGHT_OIL(Ingredient.TEN_NECROPLASM, Catalyst.OF_QUICKSILVER, MIDNIGHT_OIL, "31149-39.html"),
        FOR_DEMONIC_ESSENCE(Ingredient.TEN_DEMONPLASM, Catalyst.OF_SULFUR, DEMONIC_ESSENCE, "31149-40.html"),
        FOR_ABYSS_OIL(Ingredient.TEN_INFERNO_DUST, Catalyst.OF_SULFUR, ABYSS_OIL, "31149-41.html"),
        FOR_HELLFIRE_OIL(Ingredient.ONE_FIRE_ESSENCE, Catalyst.OF_DEMONIC_ESSENCE, HELLFIRE_OIL, "31149-42.html"),
        FOR_NIGHTMARE_OIL(Ingredient.ONE_LUNARGENT, Catalyst.OF_MIDNIGHT_OIL, NIGHTMARE_OIL, "31149-43.html"),
        /** Only for Mimir's Elixir, one for each player. */
        FOR_PURE_SILVER(Ingredient.ONE_LUNARGENT, Catalyst.OF_QUICKSILVER, PURE_SILVER, "31149-46.html");

        private final Ingredient ingredient;
        private final Catalyst catalyst;
        private final int reagent;
        private final String page;

        Formula(Ingredient ingredient, Catalyst catalyst, int reagent, String page) {
            this.ingredient = ingredient;
            this.catalyst = catalyst;
            this.reagent = reagent;
            this.page = page;
        }

        /** @return {@code null} for a mixture nothing comes of */
        static Formula of(Ingredient ingredient, Catalyst catalyst) {
            return Arrays.stream(values())
                    .filter(formula -> (formula.ingredient == ingredient) && (formula.catalyst == catalyst))
                    .findFirst()
                    .orElse(null);
        }
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 373).items(WESLEYS_MIXING_STONE, MIXING_MANUAL);

        quest.start(WESLEY)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30166-01.html")
                .offer("30166-02.htm")
                .pages("30166-03.htm")
                .accept("30166-04.html", this::begin);
        quest.talk(WESLEY).atStep(SUPPLY_REAGENTS).open("30166-05.html");
        quest.link(WESLEY, "30166-04a.html", "30166-04b.html", "30166-04c.html", "30166-04d.html", "30166-06.html")
                .atStep(SUPPLY_REAGENTS)
                .open();
        quest.link(WESLEY, "30166-07.html").atStep(SUPPLY_REAGENTS).run(click -> {
            click.progress().finishRepeatable();
            click.open("30166-07.html");
        });

        registerTheUrn(quest);
        FINDS.forEach((monster, finds) ->
                quest.kill(monster).atStep(SUPPLY_REAGENTS).byRandomMember().run(kill -> search(kill, finds)));
    }

    private void registerTheUrn(QuestRegistration quest) {
        quest.talk(ALCHEMIST_MIXING_URN).atStep(SUPPLY_REAGENTS).open("31149-01.html");
        quest.link(ALCHEMIST_MIXING_URN, "31149-02.html")
                .atStep(SUPPLY_REAGENTS)
                .run(click -> {
                    empty(click.progress());
                    click.open("31149-02.html");
                });
        for (Ingredient ingredient : Ingredient.values()) {
            quest.link(ALCHEMIST_MIXING_URN, ingredient.page)
                    .atStep(SUPPLY_REAGENTS)
                    .run(click -> putIn(click, ingredient));
        }
        quest.link(ALCHEMIST_MIXING_URN, "31149-18.html")
                .atStep(SUPPLY_REAGENTS)
                .open();
        for (Catalyst catalyst : Catalyst.values()) {
            quest.link(ALCHEMIST_MIXING_URN, catalyst.page)
                    .atStep(SUPPLY_REAGENTS)
                    .run(click -> putIn(click, catalyst));
        }
        quest.link(ALCHEMIST_MIXING_URN, "31149-26.html")
                .atStep(SUPPLY_REAGENTS)
                .run(click -> click.open(
                        formulaOf(click.progress()) == Formula.FOR_PURE_SILVER ? "31149-26a.html" : "31149-26.html"));
        heat(quest, "31149-27.html", 100, YIELD_OF_SALAMANDER);
        heat(quest, "31149-28a.html", 33, YIELD_OF_IFRIT);
        heat(quest, "31149-29a.html", 20, YIELD_OF_PHOENIX);
        quest.link(ALCHEMIST_MIXING_URN, "mixitems").atStep(SUPPLY_REAGENTS).run(this::mix);
    }

    /** The higher the temperature the more comes out, and the likelier the ingredients melt. */
    private void heat(QuestRegistration quest, String page, int percent, int amount) {
        quest.link(ALCHEMIST_MIXING_URN, page).atStep(SUPPLY_REAGENTS).run(click -> {
            click.progress().set(YIELD, ClockBridge.random().nextInt(100) < percent ? amount : 0);
            click.open(page);
        });
    }

    private void begin(QuestClick click) {
        items.give(click.player(), WESLEYS_MIXING_STONE, 1);
        items.give(click.player(), MIXING_MANUAL, 1);
        click.open("30166-04.html");
    }

    private static void empty(QuestProgress urn) {
        urn.set(INGREDIENT, 0);
        urn.set(CATALYST, 0);
        urn.set(YIELD, 0);
    }

    private void putIn(QuestClick click, Ingredient ingredient) {
        if (items.count(click.player(), ingredient.item) < ingredient.count) {
            click.open("31149-17.html");
            return;
        }

        empty(click.progress());
        click.progress().set(INGREDIENT, ingredient.ordinal() + 1);
        play(click.player(), POURED_IN);
        click.open(ingredient.page);
    }

    private void putIn(QuestClick click, Catalyst catalyst) {
        final Player player = click.player();
        final Ingredient ingredient = ingredientIn(click.progress());
        if (ingredient == null) {
            click.open("31149-17.html");
        } else if (items.has(player, catalyst.item)) {
            click.progress().set(CATALYST, catalyst.ordinal() + 1);
            play(player, POURED_IN);
            click.open(catalyst.page);
        } else {
            // Without a catalyst what is in the urn is lost.
            items.take(player, ingredient.item, ingredient.count);
            empty(click.progress());
            click.open("31149-25.html");
        }
    }

    private void mix(QuestClick click) {
        final Player player = click.player();
        final QuestProgress urn = click.progress();
        final Ingredient ingredient = ingredientIn(urn);
        final Catalyst catalyst = catalystIn(urn);
        final Formula formula = formulaOf(urn);
        final int amount = urn.get(YIELD);
        empty(urn);
        if ((ingredient == null)
                || (catalyst == null)
                || ((formula == Formula.FOR_PURE_SILVER) && !needsPureSilver(player))
                || !items.take(
                        player, List.of(Items.item(ingredient.item, ingredient.count), Items.item(catalyst.item, 1)))) {
            fail(click, "31149-44.html");
        } else if (formula == null) {
            fail(click, "31149-44.html");
        } else if (amount == 0) {
            fail(click, "31149-45.html");
        } else {
            items.give(player, formula.reagent, formula == Formula.FOR_PURE_SILVER ? 1 : amount);
            play(player, "SkillSound5.liquid_success_01");
            click.open(formula.page);
        }
    }

    private static void fail(QuestClick click, String page) {
        play(click.player(), "SkillSound5.liquid_fail_01");
        click.open(page);
    }

    private boolean needsPureSilver(Player player) {
        return quests.of(player, Q00235_MimirsElixir.class).isStarted() && !items.has(player, PURE_SILVER);
    }

    private static Ingredient ingredientIn(QuestProgress urn) {
        final int place = urn.get(INGREDIENT);
        return place == 0 ? null : Ingredient.values()[place - 1];
    }

    private static Catalyst catalystIn(QuestProgress urn) {
        final int place = urn.get(CATALYST);
        return place == 0 ? null : Catalyst.values()[place - 1];
    }

    private static Formula formulaOf(QuestProgress urn) {
        return Formula.of(ingredientIn(urn), catalystIn(urn));
    }

    private static void play(Player player, String sound) {
        player.tell(new SoundPlayed(sound));
    }

    private void search(QuestKill kill, List<Find> finds) {
        final int roll = ClockBridge.random().nextInt(1000);
        finds.stream()
                .filter(find -> roll < find.below())
                .findFirst()
                .ifPresent(find -> items.collect(kill.player(), kill.npc(), find.item(), find.count(), NO_LIMIT));
    }
}
