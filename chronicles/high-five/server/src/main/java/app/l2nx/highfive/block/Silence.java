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
package app.l2nx.highfive.block;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/** Who keeps it refuses every whisper, but where the server allows it, takes the answers of those they have written to. */
public final class Silence {
    private static final ComponentKey<Kept> KEPT = ComponentKey.of(Kept.class);

    private Silence() {}

    private record Kept(IntSet mayAnswer) {}

    /** Whoever might answer before may not any more. */
    public static void keep(Player player, boolean silence) {
        if (silence) {
            KEPT.attach(player, new Kept(new IntOpenHashSet()));
        } else {
            KEPT.detach(player);
        }
        player.showStatusIcons();
    }

    public static boolean isKeptBy(Player player) {
        return KEPT.get(player) != null;
    }

    public static boolean refuses(Player player, Player speaker) {
        final Kept kept = KEPT.get(player);
        return (kept != null)
                && !(GameSettings.SILENCE.get().admitsAnswers()
                        && kept.mayAnswer().contains(speaker.getObjectId()));
    }

    public static void hasWritten(Player player, Player receiver) {
        final Kept kept = KEPT.get(player);
        if (GameSettings.SILENCE.get().admitsAnswers() && (kept != null)) {
            kept.mayAnswer().add(receiver.getObjectId());
        }
    }
}
