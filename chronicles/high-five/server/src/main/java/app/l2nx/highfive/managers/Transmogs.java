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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterTransmog;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.ArrayList;
import java.util.List;

/** The looks a character has unlocked for its items. */
public final class Transmogs {
    private static final ComponentKey<Unlocked> UNLOCKED = ComponentKey.of(Unlocked.class);

    private Transmogs() {}

    private record Unlocked(IntLinkedOpenHashSet itemTemplateIds) {}

    public static void load(Player player, List<Integer> itemTemplateIds) {
        if (!itemTemplateIds.isEmpty()) {
            UNLOCKED.attach(player, new Unlocked(new IntLinkedOpenHashSet(itemTemplateIds)));
        }
    }

    public static void unlock(Player player, int itemTemplateId) {
        final Unlocked unlocked = UNLOCKED.get(player);
        if (unlocked == null) {
            load(player, List.of(itemTemplateId));
        } else {
            unlocked.itemTemplateIds().add(itemTemplateId);
        }
    }

    /** @return read-only, live unless empty: those the character came with, then the new ones in unlock order */
    public static IntSet of(Player player) {
        final Unlocked unlocked = UNLOCKED.get(player);
        return unlocked == null ? IntSets.EMPTY_SET : IntSets.unmodifiable(unlocked.itemTemplateIds());
    }

    public static List<CharacterTransmog> rowsOf(Player player) {
        final Unlocked unlocked = UNLOCKED.get(player);
        if (unlocked == null) {
            return List.of();
        }
        final List<CharacterTransmog> rows =
                new ArrayList<>(unlocked.itemTemplateIds().size());
        unlocked.itemTemplateIds()
                .forEach((int itemTemplateId) -> rows.add(
                        new CharacterTransmog(new CharacterTransmog.Key(player.getCharacterId(), itemTemplateId))));
        return rows;
    }
}
