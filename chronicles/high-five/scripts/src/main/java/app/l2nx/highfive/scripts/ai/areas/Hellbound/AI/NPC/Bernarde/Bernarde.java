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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Bernarde;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.shape.Shapes;
import lombok.RequiredArgsConstructor;

/**
 * Bernarde, a native of Hellbound, trusts whoever looks like one: holy water for badges, and the treasure of the natives back.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Bernarde implements Script {
    private static final int BERNARDE = 32300;
    private static final int LOOKS_OF_A_NATIVE = 101;
    private static final int HOLY_WATER = 9673;
    private static final int DARIONS_BADGE = 9674;
    private static final int PRICE = 5;
    private static final int NATIVE_TREASURE = 9684;
    private static final int TRUST_FOR_A_TREASURE = 1_000;

    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BERNARDE)
                .firstTalk(this::greet)
                .pages("32300-02a.htm")
                .link("HolyWater", this::sellHolyWater)
                .link("Treasure", this::takeTheTreasure)
                .link("rumors", click -> click.open("32300-" + hellbound.level() + "r.htm"));
    }

    private void greet(Talk talk) {
        final int level = hellbound.level();
        if (!looksLikeANative(talk.player())) {
            talk.open(level < 2 ? "32300-01.htm" : "32300-03.htm");
            return;
        }
        talk.open(
                switch (level) {
                    case 0, 1 -> "32300-01a.htm";
                    case 2 -> "32300-02.htm";
                    case 3 -> "32300-01c.htm";
                    case 4 -> "32300-01d.htm";
                    default -> "32300-01f.htm";
                });
    }

    private static boolean looksLikeANative(Player player) {
        return Shapes.isTransformed(player) && (Shapes.of(player).getId() == LOOKS_OF_A_NATIVE);
    }

    private void sellHolyWater(Click click) {
        final Exchanged outcome = hellbound.level() == 2
                ? items.exchange(click.player(), Items.item(DARIONS_BADGE, PRICE), Items.item(HOLY_WATER, 1))
                : Exchanged.NOT_ENOUGH;
        if (outcome != Exchanged.REFUSED) {
            click.open(outcome.isDone() ? "32300-02b.htm" : "32300-02c.htm");
        }
    }

    private void takeTheTreasure(Click click) {
        final long treasures = items.count(click.player(), NATIVE_TREASURE);
        if ((hellbound.level() != 3) || (treasures == 0)) {
            click.open("32300-02e.htm");
            return;
        }
        items.takeAll(click.player(), NATIVE_TREASURE);
        hellbound.addTrust(treasures * TRUST_FOR_A_TREASURE);
        click.open("32300-02d.htm");
    }
}
