/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.BitSet;
import java.util.function.Consumer;

/** Who of the very many viewers of one player sees it whole, and who has its current appearance. */
@SingleWriter
public final class Crowd {
    // Both by the number of a viewer.
    private final BitSet viewers = new BitSet();
    private final BitSet upToDate = new BitSet();
    private Viewers whole = new Viewers();

    Crowd(Viewers all) {
        // Until now everybody got everything.
        all.forEach(this::add);
    }

    void add(Player viewer) {
        final int number = viewer.clientView().number();
        viewers.set(number);
        upToDate.set(number);
    }

    void remove(Player viewer) {
        final int number = viewer.clientView().number();
        viewers.clear(number);
        upToDate.clear(number);
        whole.remove(viewer, viewer.clientView().lane());
    }

    public boolean isSeenBy(Player viewer) {
        WorldPartition.assertOwner();
        return viewers.get(viewer.clientView().number());
    }

    /** @param chosen viewers only, each once */
    public void showWholeTo(Iterable<Player> chosen) {
        WorldPartition.assertOwner();
        whole = new Viewers();
        for (Player viewer : chosen) {
            whole.add(viewer, viewer.clientView().lane());
        }
    }

    public void forEachWholePort(Consumer<ClientPort> action) {
        WorldPartition.assertOwner();
        whole.forEachPort(action);
    }

    /** The appearance has changed, and those who see the player whole are being told. */
    public void appearanceSentToWhole() {
        WorldPartition.assertOwner();
        upToDate.clear();
        whole.forEach(viewer -> upToDate.set(viewer.clientView().number()));
    }

    /** @return whether the viewer still has to be told; from now on it counts as told */
    public boolean catchUp(Player viewer) {
        WorldPartition.assertOwner();
        final int number = viewer.clientView().number();
        final boolean behind = !upToDate.get(number);
        upToDate.set(number);
        return behind;
    }
}
