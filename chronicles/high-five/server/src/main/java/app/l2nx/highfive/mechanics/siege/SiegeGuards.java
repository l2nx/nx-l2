/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.function.Consumer;

/** The guards of a residence come and go with its siege: hundreds of them, and a crowd is shown each. So they take turns. */
@SingleWriter
public final class SiegeGuards {
    // Another one for each siege, so that what still waits of a siege that has ended does nothing.
    private Object siege = new Object();

    public void bring(List<Spawn> guards, Consumer<Spawn> how) {
        WorldPartition.assertOwner();
        final Object own = new Object();
        siege = own;
        for (Spawn guard : guards) {
            MassWork.run(Kind.CROWD, () -> {
                if (siege == own) {
                    how.accept(guard);
                }
            });
        }
    }

    public void sendAway(List<Spawn> guards, Consumer<Npc> how) {
        WorldPartition.assertOwner();
        siege = new Object();
        for (Spawn guard : guards) {
            // A killed guard has no last spawn and waits to appear again.
            guard.stopRespawn();
            MassWork.run(Kind.CROWD, () -> {
                if (guard.getLastSpawn() != null) {
                    how.accept(guard.getLastSpawn());
                }
            });
        }
    }
}
