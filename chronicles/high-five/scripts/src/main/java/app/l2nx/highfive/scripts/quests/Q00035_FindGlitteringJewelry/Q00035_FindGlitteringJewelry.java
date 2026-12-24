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
package app.l2nx.highfive.scripts.quests.Q00035_FindGlitteringJewelry;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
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
 * Find Glittering Jewelry (35)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00035_FindGlitteringJewelry implements Script {
    // NPCs
    private static final int ELLIE = 30091;
    private static final int FELTON = 30879;

    // Monster
    private static final int ALLIGATOR = 20135;

    // Items
    private static final int SILVER_NUGGET = 1873;
    private static final int ORIHARUKON = 1893;
    private static final int THONS = 4044;
    private static final int JEWEL_BOX = 7077;
    private static final int ROUGH_JEWEL = 7162;

    // Misc
    private static final int MIN_LEVEL = 60;
    private static final int JEWEL_COUNT = 10;
    private static final double CHANCE = 0.5;
    private static final List<ItemHolder> MATERIALS =
            List.of(Items.item(ORIHARUKON, 5), Items.item(SILVER_NUGGET, 500), Items.item(THONS, 150));

    private static final int MEET_FELTON = 1;
    private static final int COLLECT = 2;
    private static final int BRING_THE_JEWELS = 3;
    private static final int BRING_THE_MATERIALS = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 35).items(ROUGH_JEWEL);

        quest.start(ELLIE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30091-02.html")
                .offer("30091-01.htm")
                .accept("30091-03.htm");
        quest.talk(ELLIE).atStep(MEET_FELTON).open("30091-04.html");
        quest.talk(ELLIE).atStep(BRING_THE_JEWELS).run(this::askForTheJewels);
        quest.talk(ELLIE).atStep(BRING_THE_MATERIALS).run(this::askForTheMaterials);
        quest.talk(FELTON).atStep(MEET_FELTON).open("30879-01.html");
        quest.talk(FELTON).atStep(COLLECT).open("30879-03.html");

        quest.link(FELTON, "30879-02.html").atStep(MEET_FELTON).run(this::sendHunting);
        quest.link(ELLIE, "30091-07.html").atStep(BRING_THE_JEWELS).run(this::takeTheJewels);
        quest.link(ELLIE, "30091-11.html").atStep(BRING_THE_MATERIALS).run(this::reward);

        // Ellie sends who has too few jewels back, so the hunt goes on until they are handed over.
        quest.kill(ALLIGATOR)
                .atStep(COLLECT, BRING_THE_JEWELS)
                .byRandomMember(this::needsJewels)
                .run(this::collect);
    }

    private void sendHunting(QuestClick click) {
        click.progress().advanceTo(COLLECT);
        click.open("30879-02.html");
    }

    private void collect(QuestKill kill) {
        if (items.collect(kill.player(), kill.npc(), ROUGH_JEWEL, 1, JEWEL_COUNT, CHANCE)) {
            kill.progress().advanceQuietlyTo(BRING_THE_JEWELS);
        }
    }

    private boolean needsJewels(Player player) {
        return items.count(player, ROUGH_JEWEL) < JEWEL_COUNT;
    }

    private void askForTheJewels(QuestTalk talk) {
        talk.open(needsJewels(talk.player()) ? "30091-05.html" : "30091-06.html");
    }

    private void takeTheJewels(QuestClick click) {
        if (needsJewels(click.player())) {
            click.open("30091-08.html");
            return;
        }

        items.takeAll(click.player(), ROUGH_JEWEL);
        click.progress().advanceTo(BRING_THE_MATERIALS);
        click.open("30091-07.html");
    }

    private void askForTheMaterials(QuestTalk talk) {
        talk.open(hasMaterials(talk.player()) ? "30091-09.html" : "30091-10.html");
    }

    private boolean hasMaterials(Player player) {
        return MATERIALS.stream().allMatch(part -> items.count(player, part.getId()) >= part.getCount());
    }

    private void reward(QuestClick click) {
        if (!items.take(click.player(), MATERIALS)) {
            click.open("30091-12.html");
            return;
        }

        items.give(click.player(), JEWEL_BOX, 1);
        click.progress().finish();
        click.open("30091-11.html");
    }
}
