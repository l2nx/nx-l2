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
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.Jinia;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import lombok.RequiredArgsConstructor;

/**
 * Jinia gives a frozen core against Freya to whoever has met Sirra again, and a black one to the others.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Jinia implements Script {
    private static final int JINIA = 32781;
    private static final int FROZEN_CORE = 15469;
    private static final int BLACK_FROZEN_CORE = 15470;
    private static final int MIN_LEVEL = 82;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(JINIA)
                .firstTalk(talk -> talk.open(pageFor(talk.player())))
                .pages(
                        "32781-05.html",
                        "32781-06.html",
                        "32781-07.html",
                        "32781-08.html",
                        "32781-10.html",
                        "32781-11.html")
                .link("check", this::giveACore);
    }

    private static String pageFor(Player player) {
        final QuestState reunion = reunionOf(player);
        if ((reunion == null) || (player.getLevel() < MIN_LEVEL)) {
            return "32781-02.html";
        }
        if (reunion.isCond(5) || reunion.isCond(6)) {
            return "32781-09.html";
        }
        return reunion.isCond(7) ? "32781-01.html" : "32781-02.html";
    }

    private static QuestState reunionOf(Player player) {
        return player.getQuestState(Q10286_ReunionWithSirra.class.getSimpleName());
    }

    private void giveACore(Click click) {
        final Player player = click.player();
        if (items.has(player, FROZEN_CORE) || items.has(player, BLACK_FROZEN_CORE)) {
            click.open("32781-03.html");
            return;
        }
        final QuestState reunion = reunionOf(player);
        items.give(player, (reunion != null) && reunion.isCompleted() ? FROZEN_CORE : BLACK_FROZEN_CORE, 1);
        click.open("32781-04.html");
    }
}
