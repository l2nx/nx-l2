/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.network.metrics.model.DropReason;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius
 */
@Slf4j
public abstract class ServerPacket implements LegacyPacket {
    private static final int SIZE_HINT = 64;
    // A broken packet fails for every recipient of a broadcast; one line a minute per type is enough to find it.
    private static final RateLimitedLog WRITE_ERRORS = RateLimitedLog.everyMinute();
    private static final int[] PAPERDOLL_ORDER = {
        Inventory.PAPERDOLL_UNDER,
        Inventory.PAPERDOLL_REAR,
        Inventory.PAPERDOLL_LEAR,
        Inventory.PAPERDOLL_NECK,
        Inventory.PAPERDOLL_RFINGER,
        Inventory.PAPERDOLL_LFINGER,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_LHAND,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_LEGS,
        Inventory.PAPERDOLL_FEET,
        Inventory.PAPERDOLL_CLOAK,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_HAIR,
        Inventory.PAPERDOLL_HAIR2,
        Inventory.PAPERDOLL_RBRACELET,
        Inventory.PAPERDOLL_LBRACELET,
        Inventory.PAPERDOLL_DECO1,
        Inventory.PAPERDOLL_DECO2,
        Inventory.PAPERDOLL_DECO3,
        Inventory.PAPERDOLL_DECO4,
        Inventory.PAPERDOLL_DECO5,
        Inventory.PAPERDOLL_DECO6,
        Inventory.PAPERDOLL_BELT
    };

    protected int[] getPaperdollOrder() {
        return PAPERDOLL_ORDER;
    }

    public static int[] paperdollOrder() {
        return PAPERDOLL_ORDER.clone();
    }

    private volatile boolean broadcast;
    private ByteBuf broadcastFrame;

    protected boolean receiverDependent() {
        return false;
    }

    /**
     * Serialized on the thread that sends it, the owner of the state it reads; {@code null} when nothing is to be sent.
     * A broadcast ({@link #sendTo}) serializes for its first recipient and hands every recipient {@link Frames#share}.
     */
    public ByteBuf serialize(GameClient client, ByteBufAllocator alloc) {
        if (!broadcast || receiverDependent()) {
            return frame(client, alloc);
        }
        synchronized (this) {
            // A sender that read the flag just before the broadcaster released must not cache a frame nobody frees.
            if (!broadcast) {
                return frame(client, alloc);
            }
            if (broadcastFrame == null) {
                broadcastFrame = frame(client, alloc);
                if (broadcastFrame == null) {
                    return null;
                }
            }
            return Frames.share(broadcastFrame);
        }
    }

    /** For a frame that is usually larger than the default buffer. */
    protected int sizeHint() {
        return SIZE_HINT;
    }

    private ByteBuf frame(GameClient client, ByteBufAllocator alloc) {
        return Frames.write(alloc, sizeHint(), frame -> write(client, new PacketWriter(frame)));
    }

    /**
     * The one way to send a packet to many: it is serialized once, unless it is {@link #receiverDependent}.
     *
     * @param receivers hands every receiver to the consumer it is given, such as {@code creature::forEachViewer}
     */
    public final <R extends WorldObject> void sendTo(Consumer<Consumer<R>> receivers) {
        broadcast = true;
        try {
            receivers.accept(receiver -> receiver.sendPacket(this));
        } finally {
            releaseBroadcast();
        }
    }

    /** {@link #sendTo} for the clients that have an object in view: {@code creature::forEachViewerPort}. */
    public final void sendToPorts(Consumer<Consumer<ClientPort>> ports) {
        broadcast = true;
        try {
            ports.accept(port -> port.legacy(this));
        } finally {
            releaseBroadcast();
        }
    }

    /** Whether the packet is being sent to many who all get the same frame. */
    public final boolean shared() {
        return broadcast && !receiverDependent();
    }

    /** {@link #sendTo} for a list, which may hold {@code null}. */
    public final void sendToAll(Iterable<? extends WorldObject> receivers) {
        sendTo(send -> {
            for (WorldObject receiver : receivers) {
                if (receiver != null) {
                    send.accept(receiver);
                }
            }
        });
    }

    private synchronized void releaseBroadcast() {
        broadcast = false;
        if (broadcastFrame != null) {
            broadcastFrame.release();
            broadcastFrame = null;
        }
    }

    private boolean write(GameClient client, PacketWriter writer) {
        if ((client == null) || client.isDetached() || (client.getConnectionState() == SessionState.DISCONNECTED)) {
            return false;
        }
        try {
            writeImpl(client, writer);
            return true;
        } catch (Exception e) {
            client.connection().metrics().dropped(DropReason.SERIALIZE_ERROR);
            if (WRITE_ERRORS.tryAcquire(getClass().getName())) {
                log.warn("Error writing packet {} to client {}: {}", this, client, e.getMessage(), e);
            }
            return false;
        }
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }

    protected abstract void writeImpl(GameClient client, PacketWriter buffer) throws Exception;
}
