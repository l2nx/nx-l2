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
package app.l2nx.highfive.scripts.quests.Q00642_APowerfulPrimevalCreature;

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
 * A Powerful Primeval Creature (642)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00642_APowerfulPrimevalCreature implements Script {
    // NPC
    private static final int DINN = 32105;

    // Items
    private static final int DINOSAUR_TISSUE = 8774;
    private static final int DINOSAUR_EGG = 8775;

    // Monsters
    private static final int ANCIENT_EGG = 18344;
    private static final Map<Integer, Double> CHANCES_OF_TISSUE = Map.of(
            22196, 0.309, // Velociraptor
            22197, 0.309, // Velociraptor
            22198, 0.309, // Velociraptor
            22199, 0.309, // Pterosaur
            22215, 0.988, // Tyrannosaurus
            22216, 0.988, // Tyrannosaurus
            22217, 0.988, // Tyrannosaurus
            22218, 0.309, // Velociraptor
            22223, 0.309); // Velociraptor

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int PRICE_OF_A_TISSUE = 5000;
    private static final int NO_LIMIT = 0;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 642).items(DINOSAUR_TISSUE, DINOSAUR_EGG);

        quest.start(DINN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32105-01.htm")
                .offer("32105-02.htm")
                .pages("32105-03.htm", "32105-04.htm", "32105-06.htm")
                .accept("32105-05.html");
        quest.talk(DINN).atAnyStep().run(this::showProgress);
        quest.link(DINN, "32105-09.html").atAnyStep().run(this::sellTissue);
        quest.link(DINN, "32105-10.html", "32105-11.html").atAnyStep().open();
        quest.link(DINN, "exit").atAnyStep().run(this::leave);

        quest.kill(ANCIENT_EGG).atAnyStep().byRandomMember().run(kill -> collect(kill, DINOSAUR_EGG, 1));
        CHANCES_OF_TISSUE.forEach((monster, chance) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, DINOSAUR_TISSUE, chance)));
    }

    private void collect(QuestKill kill, int item, double chance) {
        items.collect(kill.player(), kill.npc(), item, 1, NO_LIMIT, chance);
    }

    private void showProgress(QuestTalk talk) {
        final boolean found = items.has(talk.player(), DINOSAUR_TISSUE) || items.has(talk.player(), DINOSAUR_EGG);
        talk.open(found ? "32105-08.html" : "32105-07.html");
    }

    private void sellTissue(QuestClick click) {
        if (!items.has(click.player(), DINOSAUR_TISSUE)) {
            click.open("32105-14.html");
            return;
        }

        pay(click);
        items.takeAll(click.player(), DINOSAUR_TISSUE);
        click.open("32105-09.html");
    }

    private void leave(QuestClick click) {
        final boolean sold = items.has(click.player(), DINOSAUR_TISSUE);
        if (sold) {
            pay(click);
        }
        click.progress().finishRepeatable();
        click.open(sold ? "32105-12.html" : "32105-13.html");
    }

    private void pay(QuestClick click) {
        items.rewardAdena(click.player(), PRICE_OF_A_TISSUE * items.count(click.player(), DINOSAUR_TISSUE));
    }
}
