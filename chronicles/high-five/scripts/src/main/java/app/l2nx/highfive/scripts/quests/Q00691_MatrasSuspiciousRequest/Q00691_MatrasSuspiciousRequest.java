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
package app.l2nx.highfive.scripts.quests.Q00691_MatrasSuspiciousRequest;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Matras' Suspicious Request (691)
 * @author GKR
 */
@RequiredArgsConstructor
public final class Q00691_MatrasSuspiciousRequest implements Script {
    // NPC
    private static final int MATRAS = 32245;

    // Items
    private static final int RED_STONE = 10372;
    private static final int DYNASTIC_ESSENCE_II = 10413;

    /** The chance of a stone, out of 1000. */
    private static final Map<Integer, Integer> MONSTERS = Map.of(
            22363, 890, // Body Destroyer
            22364, 261, // Soul Dominator
            22365, 560, // Labyrinth Watchman
            22366, 560, // Labyrinth Watchman
            22367, 190, // Labyrinth Mystic
            22368, 129, // Labyrinth Captain
            22369, 210, // Labyrinth Seer
            22370, 787, // Passageway Captain
            22371, 257, // Passageway Guards
            22372, 656); // Passageway Mystic

    // Misc
    private static final int MIN_LEVEL = 76;
    private static final int STONES_FOR_THE_ESSENCE = 744;
    private static final long ADENA_FOR_A_STONE = 10000;
    private static final int NO_LIMIT = 0;

    private static final int BRING_RED_STONES = 1;

    private static final QuestCounter SUBMITTED = QuestCounter.named("submitted_gems");

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 691);

        quest.start(MATRAS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32245-03.html")
                .offer("32245-01.htm")
                .pages("32245-02.htm")
                .accept("32245-04.htm");
        quest.talk(MATRAS).atStep(BRING_RED_STONES).run(this::greet);
        quest.link(MATRAS, "32245-08.html").atStep(BRING_RED_STONES).run(this::submit);
        quest.link(MATRAS, "take_reward").atStep(BRING_RED_STONES).run(this::takeEssence);
        quest.link(MATRAS, "32245-11.html").atStep(BRING_RED_STONES).open();
        quest.link(MATRAS, "32245-12.html").atStep(BRING_RED_STONES).run(click -> {
            items.rewardAdena(click.player(), click.progress().get(SUBMITTED) * ADENA_FOR_A_STONE);
            click.progress().finishRepeatable();
            click.open("32245-12.html");
        });

        MONSTERS.forEach((monster, chance) -> quest.kill(monster)
                .atStep(BRING_RED_STONES)
                .byRandomMember()
                .run(kill -> items.collect(kill.player(), kill.npc(), RED_STONE, 1, NO_LIMIT, chance / 1000.0)));
    }

    private void greet(QuestTalk talk) {
        if (items.has(talk.player(), RED_STONE)) {
            talk.open("32245-05.html");
        } else if (talk.progress().get(SUBMITTED) > 0) {
            talk.open("32245-07.html", submittedStones(talk.progress()));
        } else {
            talk.open("32245-06.html");
        }
    }

    private void submit(QuestClick click) {
        final int brought = (int) items.count(click.player(), RED_STONE);
        items.takeAll(click.player(), RED_STONE);
        click.progress().set(SUBMITTED, click.progress().get(SUBMITTED) + brought);
        click.open("32245-08.html", submittedStones(click.progress()));
    }

    private void takeEssence(QuestClick click) {
        final int submitted = click.progress().get(SUBMITTED);
        if (submitted < STONES_FOR_THE_ESSENCE) {
            click.open("32245-10.html", submittedStones(click.progress()));
            return;
        }

        click.progress().set(SUBMITTED, submitted - STONES_FOR_THE_ESSENCE);
        items.give(click.player(), DYNASTIC_ESSENCE_II, 1);
        click.open("32245-09.html");
    }

    private static Map<String, String> submittedStones(QuestProgress progress) {
        return Map.of("itemcount", String.valueOf(progress.get(SUBMITTED)));
    }
}
