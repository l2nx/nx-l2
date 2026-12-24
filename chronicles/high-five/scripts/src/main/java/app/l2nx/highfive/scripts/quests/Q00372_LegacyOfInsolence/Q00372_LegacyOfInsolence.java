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
package app.l2nx.highfive.scripts.quests.Q00372_LegacyOfInsolence;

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
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Legacy Of Insolence (372)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00372_LegacyOfInsolence implements Script {
    // NPCs
    private static final int TRADER_HOLLY = 30839;
    private static final int WAREHOUSE_KEEPER_WALDERAL = 30844;
    private static final int MAGISTER_DESMOND = 30855;
    private static final int ANTIQUE_DEALER_PATRIN = 30929;
    private static final int CLAUDIA_ATHEBALDT = 31001;

    // Items
    private static final int ANCIENT_RED_PAPYRUS = 5966;
    private static final int ANCIENT_BLUE_PAPYRUS = 5967;
    private static final int ANCIENT_BLACK_PAPYRUS = 5968;
    private static final int ANCIENT_WHITE_PAPYRUS = 5969;
    private static final List<Integer> REVELATION_OF_THE_SEALS = ids(5972, 5978);
    private static final List<Integer> ANCIENT_EPIC = ids(5979, 5983);
    private static final List<Integer> IMPERIAL_GENEALOGY = ids(5984, 5988);
    /** One for each floor of the Tower of Insolence, the first to the thirteenth. */
    private static final List<Integer> TOWER_BLUEPRINTS = ids(5989, 6001);

    // Rewards: boots, gloves, helmet
    private static final ArmorSet DARK_CRYSTAL = ArmorSet.builder()
            .designs(List.of(5496, 5508, 5525))
            .recipes(List.of(5368, 5392, 5426))
            .build();
    private static final ArmorSet TALLUM = ArmorSet.builder()
            .designs(List.of(5497, 5509, 5526))
            .recipes(List.of(5370, 5394, 5428))
            .build();
    private static final ArmorSet NIGHTMARE = ArmorSet.builder()
            .designs(List.of(5502, 5514, 5527))
            .recipes(List.of(5380, 5404, 5430))
            .build();
    private static final ArmorSet MAJESTIC = ArmorSet.builder()
            .designs(List.of(5503, 5515, 5528))
            .recipes(List.of(5382, 5406, 5432))
            .build();
    private static final int ADENA_INSTEAD = 4000;

    // Monsters
    private static final int HALLATES_INSPECTOR = 20825;

    // Misc
    private static final int MIN_LEVEL = 59;
    private static final int NO_LIMIT = 0;

    private static final int STUDY = 2;

    private final Quests quests;
    private final Items items;

    /** Three parts of one armor, as designs and as recipes. */
    @Builder(toBuilder = true)
    private record ArmorSet(List<Integer> designs, List<Integer> recipes) {}

    /**
     * What one link of Walderal pays for the blueprints.
     *
     * @param bounds the upper bounds, of 100, of the draw for: each design, all designs, each recipe, all recipes
     */
    @Builder(toBuilder = true)
    private record Appraisal(String link, ArmorSet set, List<Integer> bounds) {}

    /**
     * What a collector pays for a full set of scrolls.
     *
     * @param bounds the upper bounds, of 100, of the draw for each design and all of them; above the last it is adena
     */
    @Builder(toBuilder = true)
    private record Collector(
            int npc, List<Integer> scrolls, ArmorSet set, List<Integer> bounds, String paidPage, String missingPage) {}

    @Override
    public void register(ScriptRegistration on) {
        // The quest has no quest items: papyri and scrolls stay with the player.
        final QuestRegistration quest = quests.define(on, 372);

        quest.start(WAREHOUSE_KEEPER_WALDERAL)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30844-01.htm")
                .offer("30844-02.htm")
                .pages("30844-03.htm")
                .accept("30844-04.htm");
        quest.talk(WAREHOUSE_KEEPER_WALDERAL).atAnyStep().open("30844-05.html");
        quest.link(WAREHOUSE_KEEPER_WALDERAL, "30844-05.html", "30844-05a.html", "30844-08.html", "30844-11.html")
                .atAnyStep()
                .open();
        quest.link(WAREHOUSE_KEEPER_WALDERAL, "30844-05b.html").atAnyStep().run(this::study);
        quest.link(WAREHOUSE_KEEPER_WALDERAL, "30844-07.html").atAnyStep().run(this::lookAtTheBlueprints);
        quest.link(WAREHOUSE_KEEPER_WALDERAL, "30844-09.html").atAnyStep().run(this::quit);
        for (Appraisal appraisal : appraisals()) {
            quest.link(WAREHOUSE_KEEPER_WALDERAL, appraisal.link())
                    .atAnyStep()
                    .run(click -> appraise(click, appraisal));
        }
        for (Collector collector : collectors()) {
            quest.talk(collector.npc()).atAnyStep().run(talk -> trade(talk, collector));
        }

        hunt(quest, 20817, ANCIENT_RED_PAPYRUS, 0.302);
        hunt(quest, 20821, ANCIENT_RED_PAPYRUS, 0.41);
        hunt(quest, 20829, ANCIENT_BLUE_PAPYRUS, 0.451);
        hunt(quest, 21062, ANCIENT_WHITE_PAPYRUS, 0.29);
        hunt(quest, 21069, ANCIENT_BLACK_PAPYRUS, 0.28);
        quest.kill(HALLATES_INSPECTOR)
                .atAnyStep()
                .byRandomMember()
                .run(kill -> collect(kill, ANCIENT_RED_PAPYRUS, 0.447));
    }

    private static List<Appraisal> appraisals() {
        final List<Integer> generous = List.of(10, 20, 30, 40, 51, 62, 79, 100);
        final List<Integer> scarce = List.of(17, 34, 49, 58, 70, 82, 92, 100);
        return List.of(
                Appraisal.builder()
                        .link("30844-07a.html")
                        .set(DARK_CRYSTAL)
                        .bounds(generous)
                        .build(),
                Appraisal.builder()
                        .link("30844-07b.html")
                        .set(TALLUM)
                        .bounds(generous)
                        .build(),
                Appraisal.builder()
                        .link("30844-07c.html")
                        .set(NIGHTMARE)
                        .bounds(scarce)
                        .build(),
                Appraisal.builder()
                        .link("30844-07d.html")
                        .set(MAJESTIC)
                        .bounds(scarce)
                        .build());
    }

    private static List<Collector> collectors() {
        final List<Integer> ofFive = List.of(30, 60, 80, 90);
        final List<Integer> ofSeven = List.of(31, 62, 75, 83);
        return List.of(
                Collector.builder()
                        .npc(TRADER_HOLLY)
                        .scrolls(IMPERIAL_GENEALOGY)
                        .set(DARK_CRYSTAL)
                        .bounds(ofFive)
                        .paidPage("30839-02.html")
                        .missingPage("30839-01.html")
                        .build(),
                Collector.builder()
                        .npc(ANTIQUE_DEALER_PATRIN)
                        .scrolls(ANCIENT_EPIC)
                        .set(TALLUM)
                        .bounds(ofFive)
                        .paidPage("30929-02.html")
                        .missingPage("30929-01.html")
                        .build(),
                Collector.builder()
                        .npc(MAGISTER_DESMOND)
                        .scrolls(REVELATION_OF_THE_SEALS)
                        .set(MAJESTIC)
                        .bounds(ofSeven)
                        .paidPage("30855-02.html")
                        .missingPage("30855-01.html")
                        .build(),
                Collector.builder()
                        .npc(CLAUDIA_ATHEBALDT)
                        .scrolls(REVELATION_OF_THE_SEALS)
                        .set(NIGHTMARE)
                        .bounds(ofSeven)
                        .paidPage("31001-02.html")
                        .missingPage("31001-01.html")
                        .build());
    }

    private static List<Integer> ids(int first, int last) {
        return IntStream.rangeClosed(first, last).boxed().toList();
    }

    private void hunt(QuestRegistration quest, int monster, int papyrus, double chance) {
        quest.kill(monster).atAnyStep().byRandomMemberWithKillerLots(1).run(kill -> collect(kill, papyrus, chance));
    }

    private void collect(QuestKill kill, int papyrus, double chance) {
        items.collect(kill.player(), kill.npc(), papyrus, 1, NO_LIMIT, chance);
    }

    private void study(QuestClick click) {
        click.progress().advanceQuietlyTo(STUDY);
        click.open("30844-05b.html");
    }

    private void quit(QuestClick click) {
        click.progress().finishRepeatable();
        click.open("30844-09.html");
    }

    private void lookAtTheBlueprints(QuestClick click) {
        click.open(hasOneOfEach(click.player(), TOWER_BLUEPRINTS) ? "30844-07.html" : "30844-06.html");
    }

    private void appraise(QuestClick click, Appraisal appraisal) {
        final Player player = click.player();
        if (!takeOneOfEach(player, TOWER_BLUEPRINTS)) {
            click.open("30844-07e.html");
            return;
        }

        give(player, appraisal.set(), outcome(appraisal.bounds()));
        click.open(appraisal.link());
    }

    private void trade(QuestTalk talk, Collector collector) {
        final Player player = talk.player();
        if (!takeOneOfEach(player, collector.scrolls())) {
            talk.open(collector.missingPage());
            return;
        }

        final int outcome = outcome(collector.bounds());
        if (outcome < collector.bounds().size()) {
            give(player, collector.set(), outcome);
        } else {
            items.rewardAdena(player, ADENA_INSTEAD);
        }
        talk.open(collector.paidPage());
    }

    private boolean hasOneOfEach(Player player, List<Integer> itemIds) {
        return itemIds.stream().allMatch(itemId -> items.has(player, itemId));
    }

    private boolean takeOneOfEach(Player player, List<Integer> itemIds) {
        // Asked first: a refused take tells the player so.
        return hasOneOfEach(player, itemIds)
                && items.take(
                        player,
                        itemIds.stream().map(itemId -> Items.item(itemId, 1)).toList());
    }

    /** @return the place of the first bound above the draw, the number of bounds when there is none */
    private static int outcome(List<Integer> bounds) {
        final int draw = ClockBridge.random().nextInt(100);
        int outcome = 0;
        while ((outcome < bounds.size()) && (draw >= bounds.get(outcome))) {
            outcome++;
        }
        return outcome;
    }

    /** Outcomes 0 to 3 are the designs, 4 to 7 the recipes; the fourth of each is all three. */
    private void give(Player player, ArmorSet set, int outcome) {
        final List<Integer> kind = outcome < 4 ? set.designs() : set.recipes();
        final int part = outcome % 4;
        final List<Integer> given = part < kind.size() ? List.of(kind.get(part)) : kind;
        given.forEach(itemId -> items.give(player, itemId, 1));
    }
}
