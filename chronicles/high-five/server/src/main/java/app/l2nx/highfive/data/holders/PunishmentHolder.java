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
package app.l2nx.highfive.data.holders;

import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author UnAfraid
 */
public class PunishmentHolder {
    private final Map<String, Map<PunishmentType, PunishmentTask>> holder = new ConcurrentHashMap<>();

    /**
     * Stores the punishment task in the Map.
     * @param task
     */
    public void addPunishment(PunishmentTask task) {
        if (!task.isExpired()) {
            holder.computeIfAbsent(String.valueOf(task.getKey()), _ -> new ConcurrentHashMap<>())
                    .put(task.getType(), task);
        }
    }

    /**
     * Removes previously stopped task from the Map.
     * @param lift as for {@link PunishmentTask#stopPunishment}
     */
    public void stopPunishment(PunishmentTask task, LoginCommand lift) {
        final String key = String.valueOf(task.getKey());
        final Map<PunishmentType, PunishmentTask> punishments = holder.get(key);
        if (punishments != null) {
            task.stopPunishment(lift);
            punishments.remove(task.getType());
            if (punishments.isEmpty()) {
                holder.remove(key);
            }
        }
    }

    /**
     * @param key
     * @param type
     * @return {@code true} if Map contains the current key and type, {@code false} otherwise.
     */
    public boolean hasPunishment(String key, PunishmentType type) {
        return getPunishment(key, type) != null;
    }

    /**
     * @param key
     * @param type
     * @return {@link PunishmentTask} by specified key and type if exists, null otherwise.
     */
    public PunishmentTask getPunishment(String key, PunishmentType type) {
        return holder.getOrDefault(key, Collections.emptyMap()).get(type);
    }
}
