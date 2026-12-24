/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.pet;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** The agathion that floats beside a player. */
public final class Agathions {
    private static final int NONE = 0;
    private static final ComponentKey<Agathion> AGATHION = ComponentKey.of(Agathion.class);

    private Agathions() {}

    private record Agathion(int npcTemplateId) {}

    /** The state alone: who sees the player is told by the caller. */
    public static void call(Player player, int npcTemplateId) {
        AGATHION.attach(player, new Agathion(npcTemplateId));
    }

    public static void dismiss(Player player) {
        AGATHION.detach(player);
    }

    /** @return the NPC template, 0 for none */
    public static int of(Player player) {
        final Agathion agathion = AGATHION.get(player);
        return agathion == null ? NONE : agathion.npcTemplateId();
    }
}
