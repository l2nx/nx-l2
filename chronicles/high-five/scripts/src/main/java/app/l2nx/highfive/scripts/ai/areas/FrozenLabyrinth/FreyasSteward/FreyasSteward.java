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
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.FreyasSteward;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Freya's steward opens the way into the frozen labyrinth.
 *
 * @author Adry_85, Skache
 */
@RequiredArgsConstructor
public final class FreyasSteward implements Script {
    private static final int FREYAS_STEWARD = 32029;
    private static final Location INSIDE = new Location(103045, -124361, -2768);
    private static final int MIN_LEVEL = 82;

    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(FREYAS_STEWARD).firstTalk("32029.html").link("ENTER", this::enter);
    }

    private void enter(Click click) {
        if (click.player().getLevel() >= MIN_LEVEL) {
            movements.teleport(click.player(), INSIDE);
        } else {
            click.open("32029-1.html");
        }
    }
}
