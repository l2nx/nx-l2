/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * A list of what comes into the world and leaves it together: the guards of a siege, the chests of an event. A crowd
 * is shown each of hundreds, so they take turns. Whoever has such a list has one of these for it.
 */
@SingleWriter
public final class InTurns {
    // Another one for each change, so that who has not come yet when the next change begins does not come any more.
    private Object change = new Object();
    private int stillToCome;

    /** Instead of whoever of an earlier list has not come yet. */
    public <T> void bring(Collection<T> list, Consumer<T> how) {
        WorldPartition.assertOwner();
        final Object own = new Object();
        change = own;
        stillToCome = list.size();
        for (T one : List.copyOf(list)) {
            MassWork.run(Kind.CROWD, () -> {
                if (change == own) {
                    stillToCome--;
                    how.accept(one);
                }
            });
        }
    }

    /** Whether some of the list have not come yet. */
    public boolean isBringing() {
        WorldPartition.assertOwner();
        return stillToCome > 0;
    }

    /** Nobody of an earlier list comes any more; who is sent away goes, whatever comes next. */
    public <T> void sendAway(Collection<T> list, Consumer<T> how) {
        WorldPartition.assertOwner();
        change = new Object();
        stillToCome = 0;
        for (T one : List.copyOf(list)) {
            MassWork.run(Kind.CROWD, () -> how.accept(one));
        }
    }

    /**
     * As {@link #sendAway(Collection, Consumer)}, those who stand by these spawns when their turn comes. Nobody comes
     * back by itself from now on.
     */
    public void sendAwaySpawned(Collection<Spawn> spawns, Consumer<Npc> how) {
        WorldPartition.assertOwner();
        // A killed one has no last spawn and waits to appear again.
        spawns.forEach(Spawn::stopRespawn);
        sendAway(spawns, spawn -> {
            if (spawn.getLastSpawn() != null) {
                how.accept(spawn.getLastSpawn());
            }
        });
    }
}
