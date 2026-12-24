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
package app.l2nx.highfive.scripts.quests.Q00172_NewHorizons;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * New Horizons (172)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00172_NewHorizons implements Script {
    // NPCs
    private static final int ZENYA = 32140;
    private static final int RAGARA = 32163;

    // Items
    private static final int SCROLL_OF_ESCAPE_GIRAN = 7559;
    private static final int MARK_OF_TRAVELER = 7570;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int ADVICE_OF_ZENYA = 1;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 172);

        quest.start(ZENYA)
                .requires(player -> player.getRace() == Race.KAMAEL, "32140-03.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "32140-02.htm")
                .offer("32140-01.htm")
                .accept("32140-04.htm");
        quest.talk(ZENYA).atStep(ADVICE_OF_ZENYA).open("32140-05.html");
        quest.talk(RAGARA).atStep(ADVICE_OF_ZENYA).open("32163-01.html");
        quest.link(RAGARA, "32163-02.html").atStep(ADVICE_OF_ZENYA).run(this::sendToGiran);
    }

    private void sendToGiran(QuestClick click) {
        items.give(click.player(), SCROLL_OF_ESCAPE_GIRAN, 1);
        items.give(click.player(), MARK_OF_TRAVELER, 1);
        click.progress().finish();
        click.open("32163-02.html");
    }
}
