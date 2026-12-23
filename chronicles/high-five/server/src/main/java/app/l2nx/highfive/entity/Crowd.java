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
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.trade.PrivateStores;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import java.util.BitSet;
import java.util.function.Consumer;

/** Who of the very many viewers of one player sees it whole, and who has its current appearance. */
@SingleWriter
public final class Crowd {
    // Each by the number of a viewer.
    private final BitSet viewers = new BitSet();
    private final BitSet upToDate = new BitSet();
    private final BitSet seesWhole = new BitSet();
    // Whom the player or its summon has attacked, with the game time of the last attack.
    private final Reference2LongOpenHashMap<Player> victims = new Reference2LongOpenHashMap<>();
    private final Viewers all;
    // Null until the first choice: everybody.
    private Viewers whole;
    // Null for a summon, and while everybody has yet to get an appearance that waits.
    private Shape shape;

    /** What every viewer has to know at once, or the player would look like somebody else. */
    private record Shape(int transformationId, int mountNpcId, PrivateStoreType store) {
        private static Shape of(Player player) {
            return new Shape(player.getTransformationDisplayId(), player.getMountNpcId(), PrivateStores.kindOf(player));
        }
    }

    Crowd(Viewers all, WorldObject shown) {
        this.all = all;
        shape = shown instanceof Player player
                        && player.changedState(ReplicationLane.VIEWERS).isEmpty()
                ? Shape.of(player)
                : null;
        // Until now everybody got everything.
        all.forEach(this::add);
    }

    void collectViewers(BitSet numbers) {
        numbers.or(viewers);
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
        seesWhole.clear(number);
        victims.removeLong(viewer);
        if (whole != null) {
            whole.remove(viewer, viewer.clientView().lane());
        }
    }

    void takeOut(Parting parting, Player owner) {
        final BitSet gone = parting.numbersWithout(owner);
        viewers.andNot(gone);
        upToDate.andNot(gone);
        seesWhole.andNot(gone);
        victims.keySet().removeIf(victim -> victim != owner && parting.includes(victim));
        if (whole != null) {
            whole.takeOut(parting, owner);
        }
    }

    public boolean isSeenBy(Player viewer) {
        WorldPartition.assertOwner();
        final int number = viewer.clientView().number();
        return number >= 0 && viewers.get(number);
    }

    /** @param chosen viewers only, each once */
    public void choose(Iterable<Player> chosen) {
        WorldPartition.assertOwner();
        final BitSet next = new BitSet(viewers.length());
        for (Player viewer : chosen) {
            next.set(viewer.clientView().number());
        }
        // A crowd that stands still keeps its groups, and the port each has made for its broadcasts.
        if (whole != null && next.equals(seesWhole)) {
            return;
        }
        whole = Viewers.of(chosen);
        seesWhole.clear();
        seesWhole.or(next);
    }

    /**
     * At once and until the next choice; nothing happens for somebody who does not have the player in view.
     *
     * @return whether the viewer still has to be sent the current appearance
     */
    public boolean showWholeTo(Player viewer) {
        WorldPartition.assertOwner();
        if (!isFar(viewer)) {
            return false;
        }
        whole.add(viewer, viewer.clientView().lane());
        seesWhole.set(viewer.clientView().number());
        return catchUp(viewer);
    }

    /** Has the player in view, but does not see it whole. */
    public boolean isFar(Player viewer) {
        WorldPartition.assertOwner();
        return whole != null
                && isSeenBy(viewer)
                && !seesWhole.get(viewer.clientView().number());
    }

    public void attacked(Player victim, long now) {
        WorldPartition.assertOwner();
        if (isSeenBy(victim)) {
            victims.put(victim, now);
        }
    }

    /** Forgets the older ones. */
    public void forEachVictimSince(long time, Consumer<Player> action) {
        WorldPartition.assertOwner();
        victims.values().removeIf(attackedAt -> attackedAt < time);
        victims.keySet().forEach(action);
    }

    public void forEachWholePort(Consumer<ClientPort> action) {
        WorldPartition.assertOwner();
        (whole == null ? all : whole).forEachPort(action);
    }

    /** @return whether everybody has to get the appearance that goes out now; they count as told */
    public boolean changeShape(Player shown) {
        WorldPartition.assertOwner();
        final Shape last = shape;
        shape = Shape.of(shown);
        if (shape.equals(last)) {
            return false;
        }
        appearanceSentToAll();
        return true;
    }

    void appearanceSentToAll() {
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

    public boolean isBehind(Player viewer) {
        WorldPartition.assertOwner();
        return !upToDate.get(viewer.clientView().number());
    }

    /** @return whether the viewer still has to be told; from now on it counts as told */
    public boolean catchUp(Player viewer) {
        WorldPartition.assertOwner();
        final boolean behind = isBehind(viewer);
        upToDate.set(viewer.clientView().number());
        return behind;
    }
}
