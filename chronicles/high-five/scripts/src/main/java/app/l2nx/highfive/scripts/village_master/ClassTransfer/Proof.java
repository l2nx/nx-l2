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

import app.l2nx.highfive.script.Script;
import java.util.Arrays;
import java.util.List;

/**
 * What a player has to show for a transfer; the items are handed over.
 *
 * @param quest {@code null} when the items are the proof. The Kamaels ask for the quest, whatever has become of its item
 */
record Proof(Class<? extends Script> quest, List<Integer> itemIds) {
    static Proof of(int... itemIds) {
        return new Proof(null, Arrays.stream(itemIds).boxed().toList());
    }

    static Proof ofQuest(Class<? extends Script> quest, int itemId) {
        return new Proof(quest, List.of(itemId));
    }
}
