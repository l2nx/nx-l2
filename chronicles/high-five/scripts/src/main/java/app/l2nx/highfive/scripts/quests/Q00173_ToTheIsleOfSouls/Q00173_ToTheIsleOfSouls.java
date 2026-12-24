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
package app.l2nx.highfive.scripts.quests.Q00173_ToTheIsleOfSouls;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00172_NewHorizons.Q00172_NewHorizons;
import lombok.RequiredArgsConstructor;

/**
 * To the Isle of Souls (173)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00173_ToTheIsleOfSouls implements Script {
    // NPCs
    private static final int GALLADUCCI = 30097;
    private static final int GENTLER = 30094;

    // Items
    private static final int GALLADUCCIS_ORDER = 7563;
    private static final int MAGIC_SWORD_HILT = 7568;
    private static final int MARK_OF_TRAVELER = 7570;
    private static final int SCROLL_OF_ESCAPE_KAMAEL_VILLAGE = 9716;

    private static final int PICK_UP_THE_ORDER = 1;
    private static final int DELIVER_THE_ITEM = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 173).items(GALLADUCCIS_ORDER, MAGIC_SWORD_HILT);

        quest.start(GALLADUCCI)
                .requires(this::hasNewHorizonsBehind, "30097-02.htm")
                .offer("30097-01.htm")
                .accept("30097-03.htm", this::handOverTheOrder);
        quest.talk(GALLADUCCI).atStep(PICK_UP_THE_ORDER).open("30097-04.html");
        quest.talk(GALLADUCCI).atStep(DELIVER_THE_ITEM).open("30097-05.html");
        quest.talk(GENTLER).atStep(PICK_UP_THE_ORDER).open("30094-01.html");
        quest.talk(GENTLER).atStep(DELIVER_THE_ITEM).open("30094-03.html");

        quest.link(GENTLER, "30094-02.html").atStep(PICK_UP_THE_ORDER).run(this::handOverTheHilt);
        quest.link(GALLADUCCI, "30097-06.html").atStep(DELIVER_THE_ITEM).run(this::sendHome);
    }

    private boolean hasNewHorizonsBehind(Player player) {
        return quests.of(player, Q00172_NewHorizons.class).isCompleted()
                && (player.getRace() == Race.KAMAEL)
                && items.has(player, MARK_OF_TRAVELER);
    }

    private void handOverTheOrder(QuestClick click) {
        items.give(click.player(), GALLADUCCIS_ORDER, 1);
        click.open("30097-03.htm");
    }

    private void handOverTheHilt(QuestClick click) {
        click.progress().advanceTo(DELIVER_THE_ITEM);
        items.takeAll(click.player(), GALLADUCCIS_ORDER);
        items.give(click.player(), MAGIC_SWORD_HILT, 1);
        click.open("30094-02.html");
    }

    private void sendHome(QuestClick click) {
        items.give(click.player(), SCROLL_OF_ESCAPE_KAMAEL_VILLAGE, 1);
        items.take(click.player(), MARK_OF_TRAVELER, 1);
        click.progress().finish();
        click.open("30097-06.html");
    }
}
