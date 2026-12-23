/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Login;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.bot.intent.SelectServer;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.Entered;
import app.l2nx.load.bot.observation.ObjectGone;
import app.l2nx.load.bot.observation.ObjectMoved;
import app.l2nx.load.bot.observation.Observation;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.protocol.c621.GameFrames;
import app.l2nx.load.protocol.p267.P267Protocol;
import app.l2nx.protocol.game.p267.clientpackets.CAction;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** A High Five client for tests that play; its state may be read from any thread. */
public class GameClient implements SessionListener, GameFrames {
    private static final int REQUEST_DROP_ITEM = 0x17;

    private static final int SPAWN_ITEM = 0x05;
    private static final int ITEM_LIST = 0x11;
    private static final int DROP_ITEM = 0x16;
    private static final int INVENTORY_UPDATE = 0x21;

    private static final int REMOVED = 3;

    private final EventLoop loop;
    private final String account;
    private final String password;
    private final CreateCharacter newCharacter;
    private final int slot;
    private final CompletableFuture<Void> inGame = new CompletableFuture<>();
    private final CompletableFuture<Void> stopped = new CompletableFuture<>();
    private final Map<Integer, HeldItem> bag = new ConcurrentHashMap<>();
    private final Map<Integer, GroundItem> ground = new ConcurrentHashMap<>();
    private volatile Consumer<Consumer<ByteBuf>> sender;
    private volatile int objectId;
    private volatile Position position;
    /** What the server was told last, which can be another place than {@link #position}. */
    private volatile Position reported;

    private final OwnPackets aboutItself = new OwnPackets();
    private ClientSession session;

    /**
     * @param newCharacter a character to create first, {@code null} for none
     * @param slot of the character to play, in the order of their creation
     */
    public GameClient(EventLoop loop, String account, String password, CreateCharacter newCharacter, int slot) {
        this.loop = loop;
        this.account = account;
        this.password = password;
        this.newCharacter = newCharacter;
        this.slot = slot;
    }

    /**
     * {@code protocol} must fit the event loop of this client.
     *
     * @return completed once the character is in the world, exceptionally when it does not get there
     */
    public CompletableFuture<Void> enter(P267Protocol protocol) {
        loop.execute(() -> session = protocol.open(loop, this, this));
        return inGame;
    }

    public void leave() {
        send(new Logout());
    }

    /** Completes on disconnect, exceptionally on a failure or a refused intent. */
    public CompletableFuture<Void> stopped() {
        return stopped;
    }

    public void send(Intent intent) {
        loop.execute(() -> session.send(intent));
    }

    /** Sends the frame the argument writes, opcode first. */
    public void write(Consumer<ByteBuf> packet) {
        sender.accept(packet);
    }

    public void click(int targetObjectId) {
        final Position from = position;
        write(CAction.builder()
                .objectId(targetObjectId)
                .originX(from.x())
                .originY(from.y())
                .originZ(from.z())
                .actionId(CAction.LEFT_CLICK)
                .build()::encode);
    }

    public void drop(int itemObjectId, long count) {
        final Position at = position;
        write(out -> out.writeByte(REQUEST_DROP_ITEM)
                .writeIntLE(itemObjectId)
                .writeLongLE(count)
                .writeIntLE(at.x())
                .writeIntLE(at.y())
                .writeIntLE(at.z()));
    }

    public String account() {
        return account;
    }

    public int objectId() {
        return objectId;
    }

    public Position position() {
        return position;
    }

    /** For a failure: the place the test goes by, the one the server goes by, and what the server has said of it. */
    public String whereabouts() {
        return "at %s, reports %s, last told %s".formatted(position, reported, aboutItself);
    }

    /** By object id. */
    public Map<Integer, HeldItem> bag() {
        return Collections.unmodifiableMap(bag);
    }

    /** By object id. */
    public Map<Integer, GroundItem> ground() {
        return Collections.unmodifiableMap(ground);
    }

    /**
     * Called on the event loop.
     *
     * @param body without the opcode
     */
    protected void received(int opcode, ByteBuf body) {
        switch (opcode) {
            case SPAWN_ITEM -> {
                final GroundItem item = GroundItem.read(body);
                ground.put(item.objectId(), item);
            }
            case DROP_ITEM -> {
                body.skipBytes(Integer.BYTES);
                final GroundItem item = GroundItem.read(body);
                ground.put(item.objectId(), item);
            }
            case ITEM_LIST -> {
                body.skipBytes(Short.BYTES);
                replace(bag, body);
            }
            case INVENTORY_UPDATE -> update(bag, body);
            default -> {}
        }
    }

    protected static void replace(Map<Integer, HeldItem> items, ByteBuf body) {
        final Map<Integer, HeldItem> listed = new HashMap<>();
        for (int left = body.readUnsignedShortLE(); left > 0; left--) {
            final HeldItem item = HeldItem.read(body);
            listed.put(item.objectId(), item);
        }
        items.putAll(listed);
        items.keySet().retainAll(listed.keySet());
    }

    protected static void update(Map<Integer, HeldItem> items, ByteBuf body) {
        for (int left = body.readUnsignedShortLE(); left > 0; left--) {
            final boolean removed = body.readUnsignedShortLE() == REMOVED;
            final HeldItem item = HeldItem.read(body);
            if (removed) {
                items.remove(item.objectId());
            } else {
                items.put(item.objectId(), item);
            }
        }
    }

    @Override
    public final void opened(Consumer<Consumer<ByteBuf>> sender) {
        this.sender = sender;
    }

    @Override
    public final void received(ByteBuf frame) {
        final ByteBuf body = frame.slice();
        final int opcode = body.readUnsignedByte();
        aboutItself.received(objectId, opcode, body);
        received(opcode, body);
    }

    @Override
    public void stateChanged(LoadBotState state) {
        switch (state) {
            case LOGIN_AUTH -> session.send(new Login(account, password));
            case SERVER_LIST -> session.send(new SelectServer());
            case CHARACTER_SELECT -> session.send(newCharacter == null ? new SelectCharacter(slot) : newCharacter);
            case ENTERING -> session.send(new EnterWorld());
            case IN_GAME -> inGame.complete(null);
            case STOPPED -> {
                inGame.completeExceptionally(new IllegalStateException(account + " was disconnected"));
                stopped.complete(null);
            }
            default -> {}
        }
    }

    @Override
    public void acknowledged(IntentKind kind) {
        if (kind == IntentKind.CREATE_CHARACTER) {
            session.send(new SelectCharacter(slot));
        }
    }

    @Override
    public void acknowledged(IntentKind kind, Object correlation) {}

    @Override
    public void observed(Observation observation) {
        switch (observation) {
            case Entered entered -> {
                objectId = entered.selfObjectId();
                position = entered.position();
            }
            case ObjectMoved moved when moved.objectId() == objectId -> position = moved.position();
            case ObjectGone gone -> ground.remove(gone.objectId());
            default -> {}
        }
    }

    @Override
    public void placeReported(Position place) {
        reported = place;
    }

    @Override
    public void rejected(IntentKind kind) {
        failed(new IllegalStateException(account + " was refused " + kind));
    }

    @Override
    public void failed(Throwable cause) {
        inGame.completeExceptionally(cause);
        stopped.completeExceptionally(cause);
    }
}
