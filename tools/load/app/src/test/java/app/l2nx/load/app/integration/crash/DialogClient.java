/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.HeldItem;
import app.l2nx.load.app.integration.crash.model.Told;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * A client that does one deed after another in the dialogs of NPCs, link by link as a player does, and remembers what it
 * was told it has after each. All methods are called on the event loop.
 *
 * @param <S> what it has
 */
abstract class DialogClient<S> extends TownClient {
    private static final int PAGE = 0x19;
    private static final int SYSTEM_MESSAGE = 0x62;
    /** A link of a script does not name the NPC. */
    private static final String OF_A_SCRIPT = "Script ";

    private static final int PAUSE_MS = 150;
    private static final long PATIENCE_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final List<Told<S>> told = new ArrayList<>();
    /** Of the deed, each to be followed once the page that has it is there. */
    private final Deque<String> links = new ArrayDeque<>();

    private S has;
    /** What it has once the server agrees, {@code null} while nothing is asked for. */
    private S asked;

    private int npc;
    private boolean busy;
    private long since;
    private String page = "";
    private Integer message;

    DialogClient(EventLoop loop, String name) {
        super(loop, name, null, 0);
    }

    void begin(S stored) {
        tell(stored);
        turnLater(this::turn, PAUSE_MS);
    }

    S has() {
        return has;
    }

    List<Told<S>> told() {
        return List.copyOf(told);
    }

    /** What may be stored already although the server did not say so any more. */
    List<S> asked() {
        return asked == null ? List.of() : List.of(asked);
    }

    /** Whether nothing is left to do. */
    boolean isIdle() {
        return !busy && !hasMoreToDo();
    }

    protected abstract boolean hasMoreToDo();

    /** Nothing is being done: {@link #talk} begins the next deed, if there is one. */
    protected abstract void beginTheNext();

    /** The links are followed, and nothing has been asked for yet. Called again and again until {@link #ask} or {@link #done}. */
    protected abstract void atTheLastPage();

    /** Not offered on this page. Called again and again until it is. */
    protected void missing(String link) {}

    /** It has asked for something, and no message has answered yet. Called again and again. */
    protected void waitsForAnAnswer() {}

    /** @return whether this number is an answer to what it has asked for */
    protected boolean isAnAnswer(int number) {
        return false;
    }

    /** @param number of the message */
    protected void answered(int number) {
        done();
    }

    /** What a failure tells of the deed. */
    protected abstract String deed();

    protected final void talk(int toNpc, List<String> toFollow) {
        busy = true;
        npc = toNpc;
        links.clear();
        links.addAll(toFollow);
        page = "";
        message = null;
        since = System.nanoTime();
        clickNpc(npc);
        clickNpc(npc);
    }

    protected final String page() {
        return page;
    }

    protected final boolean isOffered(String link) {
        return page.contains((link.startsWith(OF_A_SCRIPT) ? link : "_" + link) + "\"");
    }

    /** Follows a link to a page. */
    protected final void open(String link) {
        page = "";
        send(link);
    }

    /** Follows a link that has the server do something: it answers with a message, or as {@link #atTheLastPage} finds out. */
    protected final void ask(String link, S after) {
        asked = after;
        send(link);
    }

    /** The same with a packet of its own. */
    protected final void askWith(Runnable packet, S after) {
        asked = after;
        packet.run();
    }

    protected final long adena() {
        return count(SeededItems.ADENA);
    }

    protected final long count(int templateId) {
        return bag().values().stream()
                .filter(item -> item.templateId() == templateId)
                .mapToLong(HeldItem::count)
                .sum();
    }

    /** The server has agreed. */
    protected final void agreed() {
        tell(asked);
        done();
    }

    protected final void done() {
        asked = null;
        busy = false;
    }

    protected final void tell(S state) {
        has = state;
        told.add(new Told<>(state, System.nanoTime()));
    }

    private void send(String link) {
        if (link.startsWith(OF_A_SCRIPT)) {
            followScript(link);
        } else {
            follow(npc, link);
        }
    }

    private void turn() {
        if (stopped().isDone()) {
            return;
        }
        if (!busy) {
            beginTheNext();
        } else if (message != null) {
            final int number = message;
            message = null;
            answered(number);
        } else if (asked != null) {
            waitsForAnAnswer();
        } else if (links.isEmpty() && !page.isEmpty()) {
            atTheLastPage();
        } else if (!links.isEmpty() && isOffered(links.getFirst())) {
            open(links.removeFirst());
        } else if (!links.isEmpty() && !page.isEmpty()) {
            missing(links.getFirst());
        }
        if (busy && System.nanoTime() - since > PATIENCE_NANOS) {
            throw new IllegalStateException(
                    "%s does not get on with %s, has %s, asks for %s, still to follow %s after the page %s"
                            .formatted(account(), deed(), has, asked, links, page));
        }
        turnLater(this::turn, PAUSE_MS);
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == PAGE) {
            own.skipBytes(Integer.BYTES); // the NPC
            page = Wire.readString(own);
        } else if (opcode == SYSTEM_MESSAGE) {
            final int number = own.readIntLE();
            if (isAnAnswer(number)) {
                message = number;
            }
        }
    }
}
