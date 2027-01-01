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
package app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness;

import app.l2nx.highfive.entity.actor.Npc;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/** One run of a party through the dungeon of a fortress. */
final class Rescue {
    static final int LAST_GUIDES = 2;

    /** The handles of all who have come. */
    private final List<Integer> npcs = new ArrayList<>();

    private int deadGuides;

    @Getter
    private boolean lost;

    void add(Npc npc) {
        npcs.add(npc.getObjectId());
    }

    List<Integer> npcs() {
        return List.copyOf(npcs);
    }

    void lose() {
        lost = true;
    }

    /** @return whether it was the last one */
    boolean guideDied() {
        deadGuides++;
        return deadGuides == LAST_GUIDES;
    }
}
