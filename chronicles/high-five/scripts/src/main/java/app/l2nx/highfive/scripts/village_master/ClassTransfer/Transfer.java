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
import java.util.stream.IntStream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * One step to the next class.
 *
 * @param tooLow the number of the page for who has the proof and not the level; the next three likewise
 */
record Transfer(
        PlayerClass from, PlayerClass to, Proof proof, int tooLow, int tooLowWithoutProof, int withoutProof, int done) {
    /** What the first and the second transfer ask for and give. */
    @Getter
    @RequiredArgsConstructor
    enum Rank {
        FIRST(20, 8869),
        SECOND(40, 8870);

        private final int level;

        /** Exchanged for a shadow weapon of the grade of the new class. */
        private final int coupon;
    }

    Rank rank() {
        return to.level() == 1 ? Rank.FIRST : Rank.SECOND;
    }

    IntStream pages() {
        return IntStream.of(tooLow, tooLowWithoutProof, withoutProof, done);
    }
}
