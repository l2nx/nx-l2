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
package app.l2nx.highfive.scripts.ai.others.PolymorphingAngel;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Where one of these angels dies, it comes back in its other shape.
 */
@RequiredArgsConstructor
public final class PolymorphingAngel implements Script {
    private static final Map<Integer, Integer> OTHER_SHAPES =
            Map.of(20830, 20859, 21067, 21068, 21062, 21063, 20831, 20860, 21070, 21071);

    private final Movements movements;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        OTHER_SHAPES.forEach((angel, otherShape) -> on.npc(angel).kill(kill -> {
            final Npc dead = kill.npc();
            movements.run(spawns.spawn(otherShape, dead.getLocation(), dead.getInstanceId()));
        }));
    }
}
