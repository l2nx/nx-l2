/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.areas.PrimevalIsle.ElrokiTeleporters;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Orahochin and Gariachin take players to and from the Elroki of Primeval Isle.
 *
 * @author Plim, Skache
 */
@RequiredArgsConstructor
public final class ElrokiTeleporters implements Script {
    private static final int ORAHOCHIN = 32111;
    private static final int GARIACHIN = 32112;
    private static final Location TO_THE_VILLAGE = new Location(5361, -2638, -3176);
    private static final Location OUT_OF_THE_VILLAGE = new Location(7327, -5501, -3232);

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ORAHOCHIN).firstTalk("32111.html").link("TELEPORT", click -> send(click, TO_THE_VILLAGE));
        on.npc(GARIACHIN).firstTalk("32112.html").link("TELEPORT", click -> send(click, OUT_OF_THE_VILLAGE));
    }

    private void send(Click click, Location place) {
        if (click.player().isInCombat()) {
            click.open(click.npc().getId() + "-no.html");
        } else {
            movements.teleport(click.player(), place);
        }
    }
}
