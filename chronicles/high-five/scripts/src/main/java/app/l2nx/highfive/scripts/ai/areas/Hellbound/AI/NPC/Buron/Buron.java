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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Buron;

import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Buron makes armour of the natives for badges of Darion.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Buron implements Script {
    private static final int BURON = 32345;
    private static final int HELMET = 9669;
    private static final int TUNIC = 9670;
    private static final int PANTS = 9671;
    private static final int DARIONS_BADGE = 9674;
    private static final int PRICE = 10;
    private static final int MIN_LEVEL = 2;

    private final Items items;
    private final Hellbound hellbound;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BURON)
                .firstTalk(talk -> talk.open(greeting()))
                .link("32345-01.htm", click -> click.open(greeting()))
                .link("32345-02.htm", click -> click.open(greeting()))
                .link("Rumor", click -> click.open("32345-" + hellbound.level() + "r.htm"))
                .link("Helmet", click -> make(click, HELMET))
                .link("Tunic", click -> make(click, TUNIC))
                .link("Pants", click -> make(click, PANTS));
    }

    private String greeting() {
        return switch (hellbound.level()) {
            case 1 -> "32345-01.htm";
            case 2, 3, 4 -> "32345-02.htm";
            default -> "32345-01a.htm";
        };
    }

    private void make(Click click, int item) {
        if (hellbound.level() < MIN_LEVEL) {
            click.open("32345-lowlvl.htm");
        } else if (items.exchange(click.player(), Items.item(DARIONS_BADGE, PRICE), Items.item(item, 1))
                == Exchanged.NOT_ENOUGH) {
            click.open("32345-noitems.htm");
        }
    }
}
