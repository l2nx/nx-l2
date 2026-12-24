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
package app.l2nx.highfive.scripts.quests.Q00102_SeaOfSporesFever;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Sea of Spores Fever (102)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00102_SeaOfSporesFever implements Script {
    // NPCs
    private static final int COBENDELL = 30156;
    private static final int BERROS = 30217;
    private static final int VELTRESS = 30219;
    private static final int RAYEN = 30221;
    private static final int ALBERIUS = 30284;
    private static final int GARTRANDELL = 30285;

    // Monsters
    private static final int DRYAD = 20013;
    private static final int DRYAD_ELDER = 20019;

    // Items
    private static final int SWORD_OF_SENTINEL = 743;
    private static final int STAFF_OF_SENTINEL = 744;
    private static final int ALBERIUS_LIST = 746;
    private static final int ALBERIUS_LETTER = 964;
    private static final int EVERGREEN_AMULET = 965;
    private static final int DRYADS_TEAR = 966;
    private static final int LESSER_HEALING_POTION = 1060;
    private static final int COBENDELLS_MEDICINE1 = 1130;
    private static final int COBENDELLS_MEDICINE2 = 1131;
    private static final int COBENDELLS_MEDICINE3 = 1132;
    private static final int COBENDELLS_MEDICINE4 = 1133;
    private static final int COBENDELLS_MEDICINE5 = 1134;
    private static final int SOULSHOT_NO_GRADE = 1835;
    private static final int SPIRITSHOT_NO_GRADE = 2509;
    private static final int[] ECHO_CRYSTALS = {
        4412, // Theme of Battle
        4413, // Theme of Love
        4414, // Theme of Solitude
        4415, // Theme of Feast
        4416 // Theme of Celebration
    };

    // Misc
    private static final int MIN_LEVEL = 12;
    private static final int TEARS = 10;
    private static final Map<Integer, Integer> MEDICINES_OF_THE_SENTINELS = Map.of(
            BERROS, COBENDELLS_MEDICINE2,
            VELTRESS, COBENDELLS_MEDICINE3,
            RAYEN, COBENDELLS_MEDICINE4,
            GARTRANDELL, COBENDELLS_MEDICINE5);

    private static final Map<Integer, QuestCounter> CURED = Map.of(
            BERROS, QuestCounter.named("berrosCured"),
            VELTRESS, QuestCounter.named("veltressCured"),
            RAYEN, QuestCounter.named("rayenCured"),
            GARTRANDELL, QuestCounter.named("gartrandellCured"));

    private static final int MEET_COBENDELL = 1;
    private static final int COLLECT_THE_TEARS = 2;
    private static final int BRING_THE_TEARS = 3;
    private static final int BRING_THE_MEDICINE = 4;
    private static final int VISIT_THE_SENTINELS = 5;
    private static final int RETURN = 6;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 102)
                .items(
                        ALBERIUS_LIST,
                        ALBERIUS_LETTER,
                        EVERGREEN_AMULET,
                        DRYADS_TEAR,
                        COBENDELLS_MEDICINE1,
                        COBENDELLS_MEDICINE2,
                        COBENDELLS_MEDICINE3,
                        COBENDELLS_MEDICINE4,
                        COBENDELLS_MEDICINE5);

        quest.start(ALBERIUS)
                .requires(player -> player.getRace() == Race.ELF, "30284-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30284-08.htm")
                .offer("30284-07.htm")
                .accept("30284-02.htm", this::begin);
        quest.talk(ALBERIUS).atStep(MEET_COBENDELL).open("30284-03.html");
        quest.talk(ALBERIUS).atStep(COLLECT_THE_TEARS).open("30284-09.html");
        quest.talk(ALBERIUS).atStep(BRING_THE_MEDICINE).run(this::takeTheList);
        quest.talk(ALBERIUS).atStep(VISIT_THE_SENTINELS).open("30284-05.html");
        quest.talk(ALBERIUS).atStep(RETURN).run(this::reward);

        quest.talk(COBENDELL).atStep(MEET_COBENDELL).run(this::takeTheAmulet);
        quest.talk(COBENDELL).atStep(COLLECT_THE_TEARS).open("30156-04.html");
        quest.talk(COBENDELL).atStep(BRING_THE_TEARS).run(this::takeTheMedicine);
        quest.talk(COBENDELL).atStep(BRING_THE_MEDICINE).open("30156-06.html");
        quest.talk(COBENDELL).atStep(VISIT_THE_SENTINELS).open("30156-07.html");

        MEDICINES_OF_THE_SENTINELS.forEach((sentinel, medicine) -> {
            final QuestCounter cured = CURED.get(sentinel);
            quest.talk(sentinel).atStep(VISIT_THE_SENTINELS).run(talk -> deliver(talk, medicine, cured));
            quest.giveAgain(items, COBENDELL, medicine, progress -> progress.get(cured) == 0, VISIT_THE_SENTINELS);
        });

        quest.kill(DRYAD, DRYAD_ELDER)
                .atStep(COLLECT_THE_TEARS, BRING_THE_TEARS)
                .byKiller()
                .run(this::collect);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), ALBERIUS_LETTER, 1);
        click.open("30284-02.htm");
    }

    private void takeTheAmulet(QuestTalk talk) {
        items.takeAll(talk.player(), ALBERIUS_LETTER);
        items.give(talk.player(), EVERGREEN_AMULET, 1);
        talk.progress().advanceTo(COLLECT_THE_TEARS);
        talk.open("30156-03.html");
    }

    private void collect(QuestKill kill) {
        // Also at the next step: who has lost tears since then collects them again.
        if (items.collect(kill.player(), kill.npc(), DRYADS_TEAR, 1, TEARS, 0.3)) {
            kill.progress().advanceQuietlyTo(BRING_THE_TEARS);
        }
    }

    private void takeTheMedicine(QuestTalk talk) {
        final Player player = talk.player();
        if (items.count(player, DRYADS_TEAR) < TEARS) {
            talk.open("30156-04.html");
            return;
        }

        items.takeAll(player, EVERGREEN_AMULET, DRYADS_TEAR);
        items.give(player, COBENDELLS_MEDICINE1, 1);
        items.give(player, COBENDELLS_MEDICINE2, 1);
        items.give(player, COBENDELLS_MEDICINE3, 1);
        items.give(player, COBENDELLS_MEDICINE4, 1);
        items.give(player, COBENDELLS_MEDICINE5, 1);
        talk.progress().advanceTo(BRING_THE_MEDICINE);
        talk.open("30156-05.html");
    }

    private void takeTheList(QuestTalk talk) {
        items.takeAll(talk.player(), COBENDELLS_MEDICINE1);
        items.give(talk.player(), ALBERIUS_LIST, 1);
        talk.progress().advanceQuietlyTo(VISIT_THE_SENTINELS);
        talk.open("30284-04.html");
    }

    private void deliver(QuestTalk talk, int medicine, QuestCounter cured) {
        final Player player = talk.player();
        if (!items.take(player, medicine, 1)) {
            talk.openNothingHere();
            return;
        }

        talk.progress().set(cured, 1);
        if (CURED.values().stream().allMatch(sentinel -> talk.progress().get(sentinel) > 0)) {
            talk.progress().advanceQuietlyTo(RETURN);
        }
        talk.open(talk.npc().getId() + "-01.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        items.give(player, LESSER_HEALING_POTION, 100);
        for (int crystal : ECHO_CRYSTALS) {
            items.give(player, crystal, 10);
        }
        if (player.isMageClass()) {
            items.give(player, STAFF_OF_SENTINEL, 1);
            items.give(player, SPIRITSHOT_NO_GRADE, 500);
        } else {
            items.give(player, SWORD_OF_SENTINEL, 1);
            items.give(player, SOULSHOT_NO_GRADE, 500);
        }
        quests.rewardExperience(player, 30202, 1339);
        items.rewardAdena(player, 6331);
        talk.progress().finish();
        talk.open("30284-06.html");
    }
}
