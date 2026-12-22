/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.BitSet;
import java.util.function.Consumer;

/** Who of the very many viewers of one player sees it whole, and who has its current appearance. */
@SingleWriter
public final class Crowd {
    // Both by the number of a viewer.
    private final BitSet viewers = new BitSet();
    private final BitSet upToDate = new BitSet();
    private final Viewers all;
    // Null until the first choice: everybody.
    private Viewers whole;
    // Null until the first appearance sent in the crowd.
    private Shape shape;

    /** What every viewer has to know at once, or the player would look like somebody else. */
    private record Shape(int transformationId, int mountNpcId, PrivateStoreType store) {
        private static Shape of(Player player) {
            return new Shape(player.getTransformationDisplayId(), player.getMountNpcId(), PrivateStores.kindOf(player));
        }
    }

    Crowd(Viewers all) {
        this.all = all;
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
        if (whole != null) {
            whole.remove(viewer, viewer.clientView().lane());
        }
    }

    public boolean isSeenBy(Player viewer) {
        WorldPartition.assertOwner();
        final int number = viewer.clientView().number();
        return number >= 0 && viewers.get(number);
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
        (whole == null ? all : whole).forEachPort(action);
    }

    /** @return whether everybody has to get the appearance that goes out now, not only those who see the player whole */
    public boolean changeShape(Player shown) {
        WorldPartition.assertOwner();
        final Shape last = shape;
        shape = Shape.of(shown);
        return !shape.equals(last);
    }

    public void appearanceSentToAll() {
        WorldPartition.assertOwner();
        upToDate.or(viewers);
    }

    /** The appearance has changed, and those who see the player whole are being told. */
    public void appearanceSentToWhole() {
        WorldPartition.assertOwner();
        if (whole == null) {
            return;
        }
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
