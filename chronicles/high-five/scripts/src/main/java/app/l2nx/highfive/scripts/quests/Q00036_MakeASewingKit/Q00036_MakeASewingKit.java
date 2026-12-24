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
package app.l2nx.highfive.scripts.quests.Q00036_MakeASewingKit;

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
import lombok.RequiredArgsConstructor;

/**
 * Make a Sewing Kit (36)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00036_MakeASewingKit implements Script {
    // NPC
    private static final int FERRIS = 30847;

    // Monster
    private static final int ENCHANTED_IRON_GOLEM = 20566;

    // Items
    private static final int ARTISANS_FRAME = 1891;
    private static final int ORIHARUKON = 1893;
    private static final int SEWING_KIT = 7078;
    private static final int ENCHANTED_IRON = 7163;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int IRON_COUNT = 5;
    private static final int COUNT = 10;
    private static final double CHANCE = 0.5;

    private static final int COLLECT_IRON = 1;
    private static final int BRING_IRON = 2;
    private static final int BRING_MATERIALS = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 36).items(ENCHANTED_IRON);

        quest.start(FERRIS)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30847-02.html")
                .offer("30847-01.htm")
                .accept("30847-03.htm");
        quest.talk(FERRIS).atStep(COLLECT_IRON).open("30847-04.html");
        quest.talk(FERRIS).atStep(BRING_IRON).open("30847-05.html");
        quest.talk(FERRIS).atStep(BRING_MATERIALS).run(this::askForMaterials);
        quest.link(FERRIS, "30847-06.html").atStep(BRING_IRON).run(this::takeIron);
        quest.link(FERRIS, "30847-09.html").atStep(BRING_MATERIALS).run(this::makeKit);

        quest.kill(ENCHANTED_IRON_GOLEM).atStep(COLLECT_IRON).byRandomMember().run(this::collect);
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ENCHANTED_IRON, 1, IRON_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(BRING_IRON);
        }
    }

    private void askForMaterials(QuestTalk talk) {
        talk.open(hasMaterials(talk.player()) ? "30847-07.html" : "30847-08.html");
    }

    private void takeIron(QuestClick click) {
        if (items.count(click.player(), ENCHANTED_IRON) < IRON_COUNT) {
            click.openNothingHere();
            return;
        }

        items.takeAll(click.player(), ENCHANTED_IRON);
        click.progress().advanceTo(BRING_MATERIALS);
        click.open("30847-06.html");
    }

    private void makeKit(QuestClick click) {
        if (!items.take(click.player(), List.of(Items.item(ARTISANS_FRAME, COUNT), Items.item(ORIHARUKON, COUNT)))) {
            click.open("30847-10.html");
            return;
        }

        items.give(click.player(), SEWING_KIT, 1);
        click.progress().finish();
        click.open("30847-09.html");
    }

    private boolean hasMaterials(Player player) {
        return (items.count(player, ARTISANS_FRAME) >= COUNT) && (items.count(player, ORIHARUKON) >= COUNT);
    }
}
