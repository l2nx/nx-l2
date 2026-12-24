/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.others.TownPets;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The pets of the towns run about their places.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class TownPets implements Script {
    private static final int[] PETS = {
        31202, // Maximus
        31203, // Moon Dancer
        31204, // Georgio
        31205, // Katz
        31206, // Ten Ten
        31207, // Sardinia
        31208, // La Grange
        31209, // Misty Rain
        31266, // Kaiser
        31593, // Dorothy
        31758, // Rafi
        31955, // Ruby
    };

    private static final Duration UNTIL_THE_NEXT_WALK = Duration.ofSeconds(5);
    /** While nobody is around. */
    private static final Duration UNTIL_THE_NEXT_LOOK = Duration.ofSeconds(15);
    /** Along each axis, from the spawn point. */
    private static final int FARTHEST = 50;
    /** A way that is not longer is not walked. */
    private static final int SHORTEST_WALK = 20;

    private final Timers timers;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PETS).spawn(this::begin);
    }

    private void begin(Npc npc) {
        movements.run(npc);
        wanderAfter(npc, UNTIL_THE_NEXT_WALK);
    }

    private void wanderAfter(Npc npc, Duration delay) {
        timers.with(npc).after(delay, () -> wander(npc));
    }

    private void wander(Npc npc) {
        if (!npc.getWorldRegion().isActive()) {
            wanderAfter(npc, UNTIL_THE_NEXT_LOOK);
            return;
        }
        final Spawn spawn = npc.getSpawn();
        final int x = spawn.getX() + offset();
        final int y = spawn.getY() + offset();
        final Location place = movements.reachable(npc, x, y);
        if (npc.calculateDistance3D(place) > SHORTEST_WALK) {
            movements.moveTo(npc, place);
        }
        wanderAfter(npc, UNTIL_THE_NEXT_WALK);
    }

    private static int offset() {
        return ClockBridge.random().nextInt(-FARTHEST, FARTHEST + 1);
    }
}
