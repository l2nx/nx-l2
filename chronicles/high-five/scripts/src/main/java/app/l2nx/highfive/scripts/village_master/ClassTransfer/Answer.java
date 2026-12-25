/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.Arrays;
import java.util.function.Predicate;

/** A page for some classes. Of several in a list the first that fits is shown. */
record Answer(Predicate<PlayerClass> to, int page) {
    /** Shown by all masters alike, so it has no number of its own. */
    static final int NO_MORE_TRANSFERS = 0;

    static Answer only(PlayerClass playerClass, int page) {
        return new Answer(asked -> asked == playerClass, page);
    }

    /** These classes and all that come of them. */
    static Answer lines(int page, PlayerClass... beginnings) {
        return new Answer(asked -> Arrays.stream(beginnings).anyMatch(asked::equalsOrChildOf), page);
    }

    /** @param transfers the character has behind it, or more */
    static Answer after(int transfers, int page) {
        return new Answer(asked -> asked.level() >= transfers, page);
    }

    Answer butOnlyIn(PlayerClass... beginnings) {
        return new Answer(to.and(lines(page, beginnings).to), page);
    }

    static Answer others(int page) {
        return new Answer(_ -> true, page);
    }
}
