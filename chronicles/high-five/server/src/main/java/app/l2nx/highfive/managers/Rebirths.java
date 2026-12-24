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
import app.l2nx.highfive.repository.character.model.CharacterRebirth;
import java.util.List;
import java.util.Optional;

/** How often a character was reborn and which skills they chose for it. */
public final class Rebirths {
    private static final ComponentKey<Rebirth> REBIRTH = ComponentKey.of(Rebirth.class);
    private static final Rebirth NONE = new Rebirth(0, List.of());

    private Rebirths() {}

    private record Rebirth(int count, List<Integer> skillIds) {
        private Rebirth {
            skillIds = List.copyOf(skillIds);
        }
    }

    public static void load(Player player, int count, List<Integer> skillIds) {
        put(player, new Rebirth(count, skillIds));
    }

    /** @return the row to store, empty while the character was never reborn and chose no skill */
    public static Optional<CharacterRebirth> row(Player player) {
        final Rebirth rebirth = REBIRTH.get(player);
        return rebirth == null
                ? Optional.empty()
                : Optional.of(CharacterRebirth.builder()
                        .characterId(player.getCharacterId())
                        .rebirthCount(rebirth.count())
                        .selectedSkillIds(rebirth.skillIds())
                        .build());
    }

    static int count(Player player) {
        return of(player).count();
    }

    static void setCount(Player player, int count) {
        put(player, new Rebirth(count, of(player).skillIds()));
    }

    static List<Integer> skillIds(Player player) {
        return of(player).skillIds();
    }

    static void setSkillIds(Player player, List<Integer> skillIds) {
        put(player, new Rebirth(of(player).count(), skillIds));
    }

    private static Rebirth of(Player player) {
        final Rebirth rebirth = REBIRTH.get(player);
        return rebirth == null ? NONE : rebirth;
    }

    private static void put(Player player, Rebirth rebirth) {
        if (rebirth.equals(NONE)) {
            REBIRTH.detach(player);
        } else {
            REBIRTH.attach(player, rebirth);
        }
    }
}
