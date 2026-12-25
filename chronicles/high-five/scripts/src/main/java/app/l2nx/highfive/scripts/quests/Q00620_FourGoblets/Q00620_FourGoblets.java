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
package app.l2nx.highfive.scripts.quests.Q00620_FourGoblets;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Four Goblets (620)
 * @author Adry_85
 * @since 2.6.0.0
 */
@RequiredArgsConstructor
public final class Q00620_FourGoblets implements Script {
    // NPCs
    private static final int NAMELESS_SPIRIT = 31453;
    /** Comes when a shadow of Halisha is dead. */
    private static final int GHOST_OF_WIGOTH_IN_THE_SEPULCHER = 31452;

    private static final int GHOST_OF_WIGOTH_IN_THE_TEMPLE = 31454;
    private static final int GHOST_CHAMBERLAIN_IN_THE_TEMPLE = 31919;
    private static final int GHOST_CHAMBERLAIN_AT_THE_WALL_OF_ARGOS = 31920;
    private static final int CONQUERORS_SEPULCHER_MANAGER = 31921;
    private static final int EMPERORS_SEPULCHER_MANAGER = 31922;
    private static final int GREAT_SAGES_SEPULCHER_MANAGER = 31923;
    private static final int JUDGES_SEPULCHER_MANAGER = 31924;

    // Items
    private static final int BROKEN_RELIC_PART = 7254;
    private static final int SEALED_BOX = 7255;
    private static final int GOBLET_OF_ALECTIA = 7256;
    private static final int GOBLET_OF_TISHAS = 7257;
    private static final int GOBLET_OF_MEKARA = 7258;
    private static final int GOBLET_OF_MORIGUL = 7259;
    private static final int CHAPEL_KEY = 7260;
    private static final int USED_GRAVE_PASS = 7261;
    /** Outlives the quest. */
    private static final int ANTIQUE_BROOCH = 7262;

    private static final int[] GOBLETS = {GOBLET_OF_ALECTIA, GOBLET_OF_TISHAS, GOBLET_OF_MEKARA, GOBLET_OF_MORIGUL};

    // Misc
    private static final int MIN_LEVEL = 74;
    private static final int RELICS_FOR_A_RECIPE = 1000;
    private static final int NO_LIMIT = 0;
    private static final int PERCENT_OF_SEALS_THE_CHAMBERLAIN_BREAKS = 50;
    private static final int PERCENT_OF_FIVE_BOXES = 50;

    private static final int COLLECT_THE_GOBLETS = 1;
    private static final int DESTROY_THE_SPIRITS = 2;

    /** 1 when the player has had a part in the death of a shadow of Halisha. */
    private static final QuestCounter SHADOW_SLAIN = QuestCounter.named("shadowSlain");

    /** 1 when Wigoth has spoken to the player in the temple since the last of these deaths. */
    private static final QuestCounter MET_AFTER_IT = QuestCounter.named("metAfterTheShadow");

    // Locations
    private static final Location SEPULCHER_ENTRANCE = new Location(170000, -88250, -2912);
    private static final Location OUT_OF_THE_SEPULCHER = new Location(169584, -91008, -2912);
    private static final Location FOURTH_SEPULCHER = new Location(178298, -84574, -7216);
    private static final Location IMPERIAL_TOMB_ENTRANCE = new Location(186942, -75602, -2834);

    private static final int[] RECIPES = {
        6881, // Recipe: Forgotten Blade (60%)
        6883, // Recipe: Basalt Battlehammer (60%)
        6885, // Recipe: Imperial Staff (60%)
        6887, // Recipe: Angel Slayer (60%)
        6891, // Recipe: Dragon Hunter Axe (60%)
        6893, // Recipe: Saint Spear (60%)
        6895, // Recipe: Demon Splinter (60%)
        6897, // Recipe: Heavens Divider (60%)
        6899, // Recipe: Arcana Mace (60%)
        7580, // Recipe: Draconic Bow (60%)
    };

    // Monsters
    private static final Map<Integer, Integer> GOBLETS_BY_SHADOW_OF_HALISHA = Map.of(
            25339, GOBLET_OF_ALECTIA,
            25342, GOBLET_OF_TISHAS,
            25346, GOBLET_OF_MEKARA,
            25349, GOBLET_OF_MORIGUL);

    private static final Map<Integer, Double> CHANCES_OF_A_BOX = Map.ofEntries(
            Map.entry(18141, 0.9), // r21_scarab_roombosss
            Map.entry(18142, 0.9), // r22_scarab_roombosss
            Map.entry(18143, 0.9), // r23_scarab_roombosss
            Map.entry(18144, 0.9), // r24_scarab_roombosss
            Map.entry(18145, 0.76), // r2_wizard_clanbuff
            Map.entry(18146, 0.78), // r2_warrior_longatk2
            Map.entry(18147, 0.73), // r2_wizard
            Map.entry(18148, 0.85), // r2_warrior
            Map.entry(18149, 0.75), // r2_bomb
            Map.entry(18230, 0.58)); // r5_bomb

    /** These always have a box; the percent is the chance of a second one. */
    private static final Map<Integer, Integer> PERCENTS_OF_TWO_BOXES = Map.ofEntries(
            Map.entry(18120, 51), // r11_roomboss_strong
            Map.entry(18121, 44), // r11_roomboss_weak
            Map.entry(18122, 10), // r11_roomboss_teleport
            Map.entry(18123, 51), // r12_roomboss_strong
            Map.entry(18124, 44), // r12_roomboss_weak
            Map.entry(18125, 10), // r12_roomboss_teleport
            Map.entry(18126, 51), // r13_roomboss_strong
            Map.entry(18127, 44), // r13_roomboss_weak
            Map.entry(18128, 10), // r13_roomboss_teleport
            Map.entry(18129, 51), // r14_roomboss_strong
            Map.entry(18130, 44), // r14_roomboss_weak
            Map.entry(18131, 10), // r14_roomboss_teleport
            Map.entry(18132, 54), // r1_beatle_healer
            Map.entry(18133, 42), // r1_scorpion_warrior
            Map.entry(18134, 7), // r1_warrior_longatk1_h
            Map.entry(18135, 42), // r1_warrior_longatk2
            Map.entry(18136, 42), // r1_warrior_selfbuff
            Map.entry(18137, 6), // r1_wizard_h
            Map.entry(18138, 41), // r1_wizard_clanbuff
            Map.entry(18139, 39), // r1_wizard_debuff
            Map.entry(18140, 41), // r1_wizard_selfbuff
            Map.entry(18166, 8), // r3_warrior
            Map.entry(18167, 7), // r3_warrior_longatk1_h
            Map.entry(18168, 10), // r3_warrior_longatk2
            Map.entry(18169, 6), // r3_warrior_selfbuff
            Map.entry(18170, 7), // r3_wizard_h
            Map.entry(18171, 11), // r3_wizard_clanbuff
            Map.entry(18172, 6), // r3_wizard_selfbuff
            Map.entry(18173, 17), // r41_roomboss_strong
            Map.entry(18174, 45), // r41_roomboss_weak
            Map.entry(18175, 10), // r41_roomboss_teleport
            Map.entry(18176, 17), // r42_roomboss_strong
            Map.entry(18177, 45), // r42_roomboss_weak
            Map.entry(18178, 10), // r42_roomboss_teleport
            Map.entry(18179, 17), // r43_roomboss_strong
            Map.entry(18180, 45), // r43_roomboss_weak
            Map.entry(18181, 10), // r43_roomboss_teleport
            Map.entry(18182, 17), // r44_roomboss_strong
            Map.entry(18183, 45), // r44_roomboss_weak
            Map.entry(18184, 10), // r44_roomboss_teleport
            Map.entry(18185, 46), // r4_healer_srddmagic
            Map.entry(18186, 47), // r4_hearler_srdebuff
            Map.entry(18187, 42), // r4_warrior
            Map.entry(18188, 7), // r4_warrior_longatk1_h
            Map.entry(18189, 42), // r4_warrior_longatk2
            Map.entry(18190, 42), // r4_warrior_selfbuff
            Map.entry(18191, 6), // r4_wizard_h
            Map.entry(18192, 41), // r4_wizard_clanbuff
            Map.entry(18193, 39), // r4_wizard_debuff
            Map.entry(18194, 41), // r4_wizard_selfbuff
            Map.entry(18195, 8), // r4_bomb
            Map.entry(18220, 47), // r5_healer1
            Map.entry(18221, 51), // r5_healer2
            Map.entry(18222, 43), // r5_warrior
            Map.entry(18223, 7), // r5_warrior_longatk1_h
            Map.entry(18224, 44), // r5_warrior_longatk2
            Map.entry(18225, 43), // r5_warrior_sbuff
            Map.entry(18226, 6), // r5_wizard_h
            Map.entry(18227, 82), // r5_wizard_clanbuff
            Map.entry(18229, 41)); // r5_wizard_slefbuff

    /** These have four boxes or five. */
    private static final int[] ARCHONS_OF_HALISHA = {18212, 18213, 18214, 18215, 18216, 18217, 18218, 18219};

    private final Quests quests;
    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 620)
                .items(
                        SEALED_BOX,
                        GOBLET_OF_ALECTIA,
                        GOBLET_OF_TISHAS,
                        GOBLET_OF_MEKARA,
                        GOBLET_OF_MORIGUL,
                        USED_GRAVE_PASS);

        registerTheSpirit(quest);
        registerWigoth(quest);
        registerTheMonsters(quest);

        quest.talk(GHOST_CHAMBERLAIN_IN_THE_TEMPLE).atAnyStep().open("31919-01.html");
        quest.link(GHOST_CHAMBERLAIN_IN_THE_TEMPLE, "31919-02.html").atAnyStep().run(this::breakTheSeal);
        quest.talk(CONQUERORS_SEPULCHER_MANAGER).atAnyStep().open("31921-01.html");
        quest.talk(EMPERORS_SEPULCHER_MANAGER).atAnyStep().open("31922-01.html");
        quest.talk(GREAT_SAGES_SEPULCHER_MANAGER).atAnyStep().open("31923-01.html");
        quest.talk(JUDGES_SEPULCHER_MANAGER).atAnyStep().open("31924-01.html");

        registerTheWayToTheTomb(on, GHOST_CHAMBERLAIN_IN_THE_TEMPLE, "31919-00.html");
        registerTheWayToTheTomb(on, GHOST_CHAMBERLAIN_AT_THE_WALL_OF_ARGOS, "31920-00.html");
    }

    private void registerTheSpirit(QuestRegistration quest) {
        quest.start(NAMELESS_SPIRIT)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31453-13.htm")
                .offer("31453-01.htm")
                .pages(
                        "31453-02.htm",
                        "31453-03.htm",
                        "31453-04.htm",
                        "31453-05.htm",
                        "31453-06.htm",
                        "31453-07.htm",
                        "31453-08.htm",
                        "31453-09.htm",
                        "31453-10.htm",
                        "31453-11.htm")
                .accept("31453-12.htm", this::begin);
        quest.talk(NAMELESS_SPIRIT)
                .atStep(COLLECT_THE_GOBLETS)
                .run(talk -> talk.open(hasAllGoblets(talk.player()) ? "31453-26.html" : "31453-14.html"));
        quest.link(NAMELESS_SPIRIT, "31453-27.html").atStep(COLLECT_THE_GOBLETS).open();
        quest.link(NAMELESS_SPIRIT, "31453-28.html").atStep(COLLECT_THE_GOBLETS).run(this::handOverTheGoblets);
        quest.talk(NAMELESS_SPIRIT).atStep(DESTROY_THE_SPIRITS).open("31453-29.html");
        quest.giveAgain(items, NAMELESS_SPIRIT, ANTIQUE_BROOCH, DESTROY_THE_SPIRITS);
        quest.link(
                        NAMELESS_SPIRIT,
                        "31453-16.html",
                        "31453-17.html",
                        "31453-18.html",
                        "31453-19.html",
                        "31453-20.html",
                        "31453-21.html",
                        "31453-22.html",
                        "31453-23.html",
                        "31453-24.html",
                        "31453-25.html")
                .atAnyStep()
                .open();
        quest.link(NAMELESS_SPIRIT, "31453-15.html").atAnyStep().run(this::stop);
    }

    private void registerWigoth(QuestRegistration quest) {
        quest.talk(GHOST_OF_WIGOTH_IN_THE_SEPULCHER)
                .atStep(COLLECT_THE_GOBLETS)
                .run(talk -> talk.open(
                        switch (countGoblets(talk.player())) {
                            case 4 -> "31452-01.html";
                            case 3 -> "31452-03.html";
                            default -> "31452-02.html";
                        }));
        quest.link(GHOST_OF_WIGOTH_IN_THE_SEPULCHER, "31452-04.html")
                .atStep(COLLECT_THE_GOBLETS)
                .open();
        quest.talk(GHOST_OF_WIGOTH_IN_THE_SEPULCHER).atStep(DESTROY_THE_SPIRITS).open("31452-05.html");
        quest.link(GHOST_OF_WIGOTH_IN_THE_SEPULCHER, "EXIT").atAnyStep().run(click -> {
            items.takeAll(click.player(), CHAPEL_KEY);
            movements.teleport(click.player(), OUT_OF_THE_SEPULCHER);
        });

        quest.talk(GHOST_OF_WIGOTH_IN_THE_TEMPLE).atAnyStep().run(this::meetInTheTemple);
        quest.link(GHOST_OF_WIGOTH_IN_THE_TEMPLE, "31454-02.html").atAnyStep().run(click -> {
            movements.teleport(click.player(), SEPULCHER_ENTRANCE);
            click.open("31454-02.html");
        });
        quest.link(GHOST_OF_WIGOTH_IN_THE_TEMPLE, "31454-04.html").atAnyStep().run(this::showTheRecipes);
        for (int recipe : RECIPES) {
            quest.link(GHOST_OF_WIGOTH_IN_THE_TEMPLE, String.valueOf(recipe))
                    .atAnyStep()
                    .run(click -> tradeRelicsFor(recipe, click));
        }
        quest.link(GHOST_OF_WIGOTH_IN_THE_TEMPLE, "31454-07.html").atAnyStep().run(this::openTheBox);
    }

    private void registerTheMonsters(QuestRegistration quest) {
        GOBLETS_BY_SHADOW_OF_HALISHA.forEach((shadow, goblet) ->
                quest.kill(shadow).atAnyStep().byEveryMember().run(kill -> slayTheShadow(kill, goblet)));
        CHANCES_OF_A_BOX.forEach((monster, chance) -> quest.kill(monster)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), SEALED_BOX, 1, NO_LIMIT, chance)));
        PERCENTS_OF_TWO_BOXES.forEach((monster, percent) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> findBoxes(kill, percent, 1)));
        quest.kill(ARCHONS_OF_HALISHA)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> findBoxes(kill, PERCENT_OF_FIVE_BOXES, 4));
    }

    /** Also for who is not on the quest: the brooch is theirs for good. */
    private void registerTheWayToTheTomb(ScriptRegistration on, int chamberlain, String refusalPage) {
        on.requirePage(refusalPage);
        on.npc(chamberlain)
                .link("TELEPORT_TO_4S", click -> sendToTheTomb(click, FOURTH_SEPULCHER, refusalPage))
                .link("TELEPORT_TO_IT", click -> sendToTheTomb(click, IMPERIAL_TOMB_ENTRANCE, refusalPage));
    }

    private void sendToTheTomb(Click click, Location place, String refusalPage) {
        final Player player = click.player();
        if (items.has(player, ANTIQUE_BROOCH) || items.take(player, USED_GRAVE_PASS, 1)) {
            movements.teleport(player, place);
        } else {
            click.open(refusalPage);
        }
    }

    private void begin(QuestClick click) {
        if (items.has(click.player(), ANTIQUE_BROOCH)) {
            click.progress().advanceQuietlyTo(DESTROY_THE_SPIRITS);
        }
        click.open("31453-12.htm");
    }

    private void handOverTheGoblets(QuestClick click) {
        final List<ItemHolder> goblets =
                Arrays.stream(GOBLETS).mapToObj(goblet -> Items.item(goblet, 1)).toList();
        switch (items.exchange(click.player(), goblets, List.of(Items.item(ANTIQUE_BROOCH, 1)))) {
            case DONE -> {
                click.progress().advanceTo(DESTROY_THE_SPIRITS);
                click.open("31453-28.html");
            }
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void stop(QuestClick click) {
        items.takeAll(click.player(), CHAPEL_KEY);
        click.progress().finishRepeatable();
        click.open("31453-15.html");
    }

    private void meetInTheTemple(QuestTalk talk) {
        final Player player = talk.player();
        final QuestProgress progress = talk.progress();
        if (!hasSlainAShadow(player, progress)) {
            talk.openNothingHere();
            return;
        }

        final boolean metAlready = progress.get(MET_AFTER_IT) == 1;
        progress.set(MET_AFTER_IT, 1);
        final boolean box = items.has(player, SEALED_BOX);
        final boolean relics = hasRelicsForARecipe(player);
        if (!metAlready && hasAllGoblets(player)) {
            if (box) {
                talk.open(relics ? "31454-10.html" : "31454-06.html");
            } else {
                talk.open(relics ? "31454-03.html" : "31454-01.html");
            }
        } else if (box) {
            talk.open(relics ? "31454-14.html" : "31454-13.html");
        } else if (relics) {
            talk.open("31454-12.html");
        } else {
            talk.open(metAlready ? "31454-15.html" : "31454-11.html");
        }
    }

    /** A goblet proves it too: nobody can get one from another player. */
    private boolean hasSlainAShadow(Player player, QuestProgress progress) {
        return (progress.get(SHADOW_SLAIN) == 1) || (countGoblets(player) > 0);
    }

    private void showTheRecipes(QuestClick click) {
        if (hasSlainAShadow(click.player(), click.progress()) && hasRelicsForARecipe(click.player())) {
            click.open("31454-04.html");
        } else {
            click.openNothingHere();
        }
    }

    private void tradeRelicsFor(int recipe, QuestClick click) {
        if (!hasSlainAShadow(click.player(), click.progress())) {
            click.openNothingHere();
            return;
        }

        switch (items.exchange(
                click.player(), Items.item(BROKEN_RELIC_PART, RELICS_FOR_A_RECIPE), Items.item(recipe, 1))) {
            case DONE -> click.open("31454-05.html");
            case NOT_ENOUGH -> click.openNothingHere();
            case REFUSED -> {}
        }
    }

    private void openTheBox(QuestClick click) {
        final Player player = click.player();
        if (hasSlainAShadow(player, click.progress()) && items.take(player, SEALED_BOX, 1)) {
            click.open(findTreasure(player) ? "31454-07.html" : "31454-08.html");
        } else {
            click.openNothingHere();
        }
    }

    private void breakTheSeal(QuestClick click) {
        final Player player = click.player();
        if (!items.take(player, SEALED_BOX, 1)) {
            click.open("31919-05.html");
        } else if (ClockBridge.random().nextInt(100) >= PERCENT_OF_SEALS_THE_CHAMBERLAIN_BREAKS) {
            click.open("31919-04.html");
        } else {
            click.open(findTreasure(player) ? "31919-02.html" : "31919-03.html");
        }
    }

    /**
     * Given into a full bag as well: a refusal after the draw would let the player try again until the best one comes.
     *
     * @return {@code false} when the box was empty
     */
    private boolean findTreasure(Player player) {
        final List<ItemHolder> treasure = SealedBox.drawTreasure();
        for (ItemHolder find : treasure) {
            if (find.getId() == Inventory.ADENA_ID) {
                items.rewardAdena(player, find.getCount());
            } else {
                items.give(player, find.getId(), find.getCount());
            }
        }
        return !treasure.isEmpty();
    }

    private void slayTheShadow(QuestKill kill, int goblet) {
        kill.progress().set(SHADOW_SLAIN, 1);
        kill.progress().set(MET_AFTER_IT, 0);
        if (kill.progress().isAtStep(COLLECT_THE_GOBLETS)) {
            items.collect(kill.player(), kill.npc(), goblet, 1, 1);
        }
    }

    /** @param percentOfOneMore the chance of one box more than {@code least} */
    private void findBoxes(QuestKill kill, int percentOfOneMore, int least) {
        final int count = ClockBridge.random().nextInt(100) < percentOfOneMore ? least + 1 : least;
        items.collect(kill.player(), kill.npc(), SEALED_BOX, count, NO_LIMIT);
    }

    private boolean hasAllGoblets(Player player) {
        return items.hasAll(player, GOBLETS);
    }

    private int countGoblets(Player player) {
        return (int) Arrays.stream(GOBLETS)
                .filter(goblet -> items.has(player, goblet))
                .count();
    }

    private boolean hasRelicsForARecipe(Player player) {
        return items.count(player, BROKEN_RELIC_PART) >= RELICS_FOR_A_RECIPE;
    }
}
