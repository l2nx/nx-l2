/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.CastleBlacksmith;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * The blacksmiths of the castles exchange the products of the manor for the lords of their castle.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class CastleBlacksmith implements Script {
    private static final int[] BLACKSMITHS = {
        35098, // Gludio
        35140, // Dion
        35182, // Giran
        35224, // Oren
        35272, // Aden
        35314, // Innadril
        35361, // Goddard
        35507, // Rune
        35553, // Schuttgart
    };

    /** The lists follow each other in the order of the blacksmiths. */
    private static final int FIRST_LIST = 350980001;

    private static final String NOT_FOR_YOU = "no.html";

    private final Multisells multisells;

    @Override
    public void register(ScriptRegistration on) {
        IntStream.range(0, BLACKSMITHS.length)
                .forEach(index -> registerBlacksmith(on, BLACKSMITHS[index], FIRST_LIST + (index % 8)));
    }

    private void registerBlacksmith(ScriptRegistration on, int blacksmith, int list) {
        final String manufacture = blacksmith + "-02.html";
        on.npc(blacksmith)
                .firstTalk(this::welcome)
                .link(manufacture, click -> openForTheAdmitted(click, manufacture))
                .link("multisell " + list, click -> exchange(click, list));
    }

    private void welcome(Talk talk) {
        talk.open(admits(talk.player(), talk.npc()) ? talk.npc().getId() + "-01.html" : NOT_FOR_YOU);
    }

    private void openForTheAdmitted(Click click, String page) {
        if (admits(click.player(), click.npc())) {
            click.open(page);
        }
    }

    private void exchange(Click click, int list) {
        if (!multisells.open(click.npc(), click.player(), list, false, ShopTerms.CASTLE_BLACKSMITH)) {
            click.open(NOT_FOR_YOU);
        }
    }

    private static boolean admits(Player player, Npc npc) {
        return ShopTerms.CASTLE_BLACKSMITH.admit(player, npc);
    }
}
