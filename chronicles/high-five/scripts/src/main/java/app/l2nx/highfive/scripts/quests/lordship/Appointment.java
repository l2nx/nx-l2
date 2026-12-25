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
package app.l2nx.highfive.scripts.quests.lordship;

import lombok.Builder;

/**
 * How a lord names the member of the clan who acts for them: that one comes to the chamberlain while the lord stands by.
 *
 * @param chooseStep of the lord, who is asked for a confidant
 * @param waitStep of the lord, once there is one
 * @param question to a member while the lord stands by
 * @param lordAbsent to a member while the lord does not
 * @param accepted the page and the link of the yes
 * @param underway to the confidant later on, {@code null} when the chamberlain has nothing more for them
 */
@Builder(toBuilder = true)
public record Appointment(
        Class<?> quest,
        int castleId,
        int chamberlain,
        int chooseStep,
        int waitStep,
        String question,
        String lordAbsent,
        String accepted,
        String underway) {}
