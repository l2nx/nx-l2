/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * For one kind of trophy.
 *
 * @param prey the monsters of the world that have it
 * @param leader {@code null} when nobody comes to the aid of the prey
 */
@Builder(toBuilder = true)
record Hunt(
        int trophy, int needed, List<Prey> prey, @Nullable Leader leader) {
    Hunt {
        prey = prey == null ? List.of() : prey;
    }

    /**
     * @param trophies from one of them
     * @param percentOfOneMore how often it has one more than that
     */
    @Builder(toBuilder = true)
    record Prey(int monster, int trophies, int percentOfOneMore, double chance) {
        static Prey of(int monster, double chance) {
            return builder().monster(monster).trophies(1).chance(chance).build();
        }
    }

    /**
     * A monster that has the trophy for certain and comes only when one of its followers dies.
     *
     * @param trophies as many as it has
     * @param percent of the deaths that bring it
     */
    @Builder(toBuilder = true)
    record Leader(int monster, int trophies, int percent, Set<Integer> followers) {}

    Optional<Prey> preyOf(int monster) {
        return prey.stream().filter(kind -> kind.monster() == monster).findFirst();
    }

    boolean isLedBy(int monster) {
        return (leader != null) && (leader.monster() == monster);
    }

    boolean isBroughtOnBy(int monster) {
        return (leader != null) && leader.followers().contains(monster);
    }
}
