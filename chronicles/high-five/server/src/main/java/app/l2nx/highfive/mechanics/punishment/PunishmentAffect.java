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
package app.l2nx.highfive.mechanics.punishment;

import app.l2nx.network.channel.guard.SourceAddress;
import java.util.UUID;

/**
 * @author UnAfraid
 */
public enum PunishmentAffect {
    ACCOUNT,
    CHARACTER,
    IP,
    HWID;

    /**
     * @param given the key in any form, as an administrator writes it
     * @throws IllegalArgumentException when it cannot be one of this affect, an account name for an account among them
     */
    public Object keyOf(Object given) {
        return switch (this) {
            case ACCOUNT -> given instanceof UUID accountId ? accountId : UUID.fromString(String.valueOf(given));
            case CHARACTER -> given instanceof Integer objectId ? objectId : Integer.valueOf(String.valueOf(given));
            case IP -> SourceAddress.key(String.valueOf(given));
            case HWID -> String.valueOf(given);
        };
    }

    public static PunishmentAffect getByName(String name) {
        for (PunishmentAffect type : values()) {
            if (type.name().equalsIgnoreCase(name)) {
                return type;
            }
        }

        return null;
    }
}
