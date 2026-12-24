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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Budenka;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import lombok.RequiredArgsConstructor;

/**
 * Budenka of the caravan talks to whoever has no certificate of it yet.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class Budenka implements Script {
    private static final int BUDENKA = 32294;
    private static final int STANDARD_CERTIFICATE = 9851;
    private static final int PREMIUM_CERTIFICATE = 9852;

    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BUDENKA)
                .firstTalk(this::greet)
                .pages("Budenka-02.html", "Budenka-03.html", "Budenka-04.html", "Budenka-05.html");
    }

    private void greet(Talk talk) {
        if (!items.has(talk.player(), STANDARD_CERTIFICATE)) {
            talk.open("Budenka-01.html");
        } else {
            talk.open(items.has(talk.player(), PREMIUM_CERTIFICATE) ? "Budenka-06.html" : "Budenka-07.html");
        }
    }
}
