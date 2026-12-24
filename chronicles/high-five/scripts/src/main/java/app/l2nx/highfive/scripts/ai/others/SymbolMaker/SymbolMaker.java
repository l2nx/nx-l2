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
package app.l2nx.highfive.scripts.ai.others.SymbolMaker;

import app.l2nx.highfive.henna.HennaMerchant;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;

/**
 * The symbol makers draw and delete symbols.
 *
 * @author Adry_85
 */
public final class SymbolMaker implements Script {
    private static final int[] SYMBOL_MAKERS = {
        31046, // Marsden
        31047, // Kell
        31048, // McDermott
        31049, // Pepper
        31050, // Thora
        31051, // Keach
        31052, // Heid
        31053, // Kidder
        31264, // Olsun
        31308, // Achim
        31953, // Rankar
    };

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SYMBOL_MAKERS)
                .firstTalk("symbol_maker.htm")
                .pages("symbol_maker.htm", "symbol_maker-1.htm", "symbol_maker-2.htm", "symbol_maker-3.htm")
                .link("Draw", SymbolMaker::draw)
                .link("Remove", SymbolMaker::remove);
    }

    private static void draw(Click click) {
        NpcServices.open(click.player(), NpcService.HENNA_DRAW, click.npc());
        HennaMerchant.showOffers(click.player());
    }

    private static void remove(Click click) {
        NpcServices.open(click.player(), NpcService.HENNA_ERASE, click.npc());
        HennaMerchant.showDrawn(click.player());
    }
}
