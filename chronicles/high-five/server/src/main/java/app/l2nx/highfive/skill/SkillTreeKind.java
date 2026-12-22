/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.skill;

import org.jspecify.annotations.Nullable;

/**
 * The kinds of skill trees, each with trainers of its own.
 * @author Zoey76
 */
public enum SkillTreeKind {
    CLASS,
    FISHING,
    PLEDGE,
    SUBPLEDGE,
    TRANSFORM,
    TRANSFER,
    SUBCLASS,
    COLLECT;

    /** @return {@code null} for a number the High Five client has no tree for */
    public static @Nullable SkillTreeKind findByNumber(int number) {
        return (number >= 0) && (number < values().length) ? values()[number] : null;
    }

    /** The number the High Five client knows the tree by. */
    public int number() {
        return ordinal();
    }
}
