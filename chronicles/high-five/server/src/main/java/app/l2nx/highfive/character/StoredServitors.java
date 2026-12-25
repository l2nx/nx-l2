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
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** How the servitors of a player were when they left the game with them, by the skill that calls them. */
public final class StoredServitors {
    private static final ComponentKey<Stored> STORED = ComponentKey.of(Stored.class);

    private StoredServitors() {}

    private record Stored(Map<Integer, CharacterSummon> servitors) {}

    public static void load(Player player, List<CharacterSummon> servitors) {
        servitors.forEach(servitor -> keep(player, servitor));
    }

    public static void keep(Player player, CharacterSummon servitor) {
        Stored stored = STORED.get(player);
        if (stored == null) {
            stored = new Stored(new HashMap<>());
            STORED.attach(player, stored);
        }
        stored.servitors().put(servitor.id().summonSkillId(), servitor);
    }

    /** @return {@code null} when none is stored */
    public static @Nullable CharacterSummon find(Player player, int summonSkillId) {
        final Stored stored = STORED.get(player);
        return stored == null ? null : stored.servitors().get(summonSkillId);
    }

    public static void forget(Player player) {
        STORED.detach(player);
    }

    public static List<CharacterSummon> rowsOf(Player player) {
        final Stored stored = STORED.get(player);
        return stored == null ? List.of() : List.copyOf(stored.servitors().values());
    }
}
