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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * @author UnAfraid
 */
@SingleWriter
public class PunishmentHolder {
    private final Map<String, Map<PunishmentType, PunishmentTask>> holder = new HashMap<>();

    public void addPunishment(PunishmentTask task) {
        WorldPartition.assertOwner();
        holder.computeIfAbsent(String.valueOf(task.getKey()), _ -> new HashMap<>())
                .put(task.getType(), task);
    }

    public void remove(PunishmentTask task) {
        WorldPartition.assertOwner();
        holder.computeIfPresent(String.valueOf(task.getKey()), (_, punishments) -> {
            punishments.remove(task.getType(), task);
            return punishments.isEmpty() ? null : punishments;
        });
    }

    /**
     * @param key
     * @param type
     * @return {@code true} if Map contains the current key and type, {@code false} otherwise.
     */
    public boolean hasPunishment(String key, PunishmentType type) {
        WorldPartition.assertOwner();
        return getPunishment(key, type) != null;
    }

    /**
     * @param key
     * @param type
     * @return {@link PunishmentTask} by specified key and type if exists, null otherwise.
     */
    public PunishmentTask getPunishment(String key, PunishmentType type) {
        WorldPartition.assertOwner();
        return holder.getOrDefault(key, Collections.emptyMap()).get(type);
    }
}
