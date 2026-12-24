/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The timers of scripts. Each belongs to somebody and ends with them. */
@Component
@RequiredArgsConstructor
public class Timers {
    private final ScriptGuard guard;

    /**
     * The timers end with the first of the owners that goes.
     *
     * @param owner an NPC until its decay, which is after its death, or a player until they leave the world
     */
    public TimerScope with(WorldObject owner, WorldObject... more) {
        WorldPartition.assertOwner();
        final List<Life> lives = new ArrayList<>();
        lives.add(Lives.of(owner));
        for (WorldObject other : more) {
            lives.add(Lives.of(other));
        }
        return new TimerScope(lives, guard);
    }

    /** The timers end with that life, as that of a reflection. */
    public TimerScope with(Life life) {
        WorldPartition.assertOwner();
        return new TimerScope(List.of(life), guard);
    }
}
