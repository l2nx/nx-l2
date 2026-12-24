/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.observation;

import app.l2nx.load.bot.model.Position;
import lombok.Builder;

/**
 * @param loadBot the index of the load bot this character belongs to, by its name; {@code null} for anybody else, such as
 *     a player watching the run
 * @param dead a repeated sighting never revives an object: {@link Revived} does
 */
@Builder(toBuilder = true)
public record ObjectSeen(int objectId, Kind kind, Position position, Integer loadBot, boolean dead)
        implements Observation {
    public enum Kind {
        CHARACTER,
        NPC,
        MONSTER
    }
}
