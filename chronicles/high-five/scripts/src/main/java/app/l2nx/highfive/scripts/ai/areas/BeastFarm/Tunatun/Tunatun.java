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
package app.l2nx.highfive.scripts.ai.areas.BeastFarm.Tunatun;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00020_BringUpWithLove.Q00020_BringUpWithLove;
import lombok.RequiredArgsConstructor;

/**
 * Tunatun, the herder of the beast farm, gives a whip to whoever may tame a beast.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Tunatun implements Script {
    private static final int TUNATUN = 31537;
    private static final int BEAST_HANDLERS_WHIP = 15473;
    private static final int MIN_LEVEL = 82;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TUNATUN)
                .firstTalk("31537.html")
                .pages("31537-04.html", "31537-05.html", "31537-06.html")
                .link("Whip", this::giveAWhip);
    }

    private void giveAWhip(Click click) {
        final Player player = click.player();
        if (items.has(player, BEAST_HANDLERS_WHIP)) {
            click.open("31537-01.html");
        } else if ((player.getLevel() < MIN_LEVEL)
                && !quests.of(player, Q00020_BringUpWithLove.class).isInTheLog()) {
            click.open("31537-02.html");
        } else {
            items.give(player, BEAST_HANDLERS_WHIP, 1);
            click.open("31537-03.html");
        }
    }
}
