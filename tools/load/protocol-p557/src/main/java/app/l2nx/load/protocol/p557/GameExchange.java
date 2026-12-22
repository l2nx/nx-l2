/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p557;

import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.protocol.c621.GameFrames;
import app.l2nx.load.protocol.c621.GameLink;
import app.l2nx.load.protocol.c621.GameTicket;
import app.l2nx.load.protocol.c621.ReadClock;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.bootstrap.L2Pipeline;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.PipelineNames;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p557.GameXorKeys;
import app.l2nx.protocol.game.p557.clientpackets.CCharacterSelect;
import app.l2nx.protocol.game.p557.clientpackets.CEnterWorld;
import app.l2nx.protocol.game.p557.clientpackets.CExLoadUiSetting;
import app.l2nx.protocol.game.p557.clientpackets.CExReqManorList;
import app.l2nx.protocol.game.p557.clientpackets.CLogin;
import app.l2nx.protocol.game.p557.clientpackets.CNetPing;
import app.l2nx.protocol.game.p557.clientpackets.CVersion;
import app.l2nx.protocol.game.p557.serverpackets.GameServerOpcode;
import app.l2nx.protocol.game.p557.serverpackets.SNetPing;
import app.l2nx.protocol.game.p557.serverpackets.SVersionCheck;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateFail;
import app.l2nx.protocol.game.p557.wire.SCharacterSelected;
import app.l2nx.protocol.game.p557.wire.SCharacterSelectionInfo;
import app.l2nx.protocol.game.p557.wire.SLoginResult;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * The game connection of one load bot up to the entry into the world. A listener call may close the session synchronously,
 * so {@link #detached} is checked after every one. A frame the phase does not wait for is skipped by its opcode.
 */
@Slf4j
final class GameExchange extends ChannelInboundHandlerAdapter implements GameLink {
    private static final int PROTOCOL_VERSION = 557;
    private static final int PAYLOAD_HINT = 128;
    private static final byte[] NONE = new byte[0];
    private static final byte[] NO_HWID = new byte[CLogin.HWID_BYTES];
    private static final byte[] NO_ROUTE = new byte[CEnterWorld.TRACERT_BYTES];
    private static final byte[] NO_UNKNOWN = new byte[CEnterWorld.UNKNOWN5_BYTES];
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private static final int LOGIN_RESULT = 0x0A;
    private static final int CHARACTER_CREATE_SUCCESS = 0x0F;
    private static final int CHARACTER_CREATE_FAIL = 0x10;
    private static final int EXTENDED = 0xFE;
    private static final int UI_SETTING = 0x71;
    private static final int ENTERED = 0x1CA;

    private final GameFrameCipher cipher = GameFrameCipher.client();
    private final GameTicket ticket;
    private final SessionListener listener;
    private final GameFrames frames;
    private final ReadClock readClock;
    private Channel channel;
    private Phase phase = Phase.CONNECTING;
    private int characters;
    private boolean detached;

    GameExchange(GameTicket ticket, SessionListener listener, GameFrames frames) {
        this.ticket = ticket;
        this.listener = listener;
        this.frames = frames;
        readClock = new ReadClock(System::nanoTime);
    }

    @Override
    public void install(Channel channel) {
        this.channel = channel;
        channel.pipeline().addLast(ReadClock.NAME, readClock);
        L2Pipeline.installCodec(channel.pipeline(), cipher, Frames.MAX_LENGTH, Connections.metrics(channel));
        channel.pipeline().addLast(PipelineNames.SESSION, this);
    }

    @Override
    public void send(Intent intent) {
        if (detached) {
            return;
        }
        switch (intent) {
            case CreateCharacter character when phase == Phase.CHARACTERS -> create(character);
            case SelectCharacter select when phase == Phase.CHARACTERS -> select(select);
            case EnterWorld enter when phase == Phase.SELECTED -> requestKeyMapping();
            default ->
                fail(new IllegalStateException(
                        "Protocol " + P557Protocol.ID + " cannot send " + intent.kind() + " in game phase " + phase));
        }
    }

    @Override
    public void connectFailed(Throwable cause) {
        fail(cause);
    }

    @Override
    public void close() {
        detached = true;
        phase = Phase.DONE;
        if (channel != null) {
            channel.close();
        }
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        if (!detached) {
            phase = Phase.AWAIT_KEY;
            write(CVersion.builder().version(PROTOCOL_VERSION).aacBlock(NONE).build()::encode);
        }
        ctx.fireChannelActive();
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (!detached) {
            detached = true;
            phase = Phase.DONE;
            listener.stateChanged(LoadBotState.STOPPED);
        }
        ctx.fireChannelInactive();
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (!(msg instanceof ByteBuf frame)) {
            ctx.fireChannelRead(msg);
            return;
        }
        try {
            if (!detached) {
                read(frame);
                listener.frameHandled(readClock.nanosSinceRead());
            }
        } finally {
            frame.release();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        fail(cause);
    }

    private void read(ByteBuf frame) {
        frames.received(frame);
        final int start = frame.readerIndex();
        try {
            handle(frame.readUnsignedByte(), frame);
        } catch (PacketDecodeException e) {
            log.warn(
                    "A game server frame from {} did not decode ({}): {}",
                    channel.remoteAddress(),
                    e.getMessage(),
                    ByteBufUtil.hexDump(frame, start, frame.writerIndex() - start));
            fail(e);
        }
    }

    private void handle(int opcode, ByteBuf body) {
        if (opcode == GameServerOpcode.NET_PING.opcode()) {
            write(CNetPing.builder().token(SNetPing.read(body).token()).build()::encode);
            return;
        }
        switch (phase) {
            case AWAIT_KEY -> {
                if (opcode == GameServerOpcode.VERSION_CHECK.opcode()) {
                    key(SVersionCheck.read(body));
                }
            }
            case AWAIT_CHARACTERS -> {
                if (opcode == LOGIN_RESULT) {
                    loginResult(SLoginResult.read(body));
                } else if (opcode == GameServerOpcode.CHARACTER_SELECTION_INFO.opcode()) {
                    listed(SCharacterSelectionInfo.read(body));
                }
            }
            case AWAIT_CREATED -> {
                if (opcode == CHARACTER_CREATE_SUCCESS) {
                    created();
                } else if (opcode == CHARACTER_CREATE_FAIL) {
                    refused(SCharacterCreateFail.read(body));
                }
            }
            case AWAIT_SELECTED -> {
                if (opcode == GameServerOpcode.CHARACTER_SELECTED.opcode()) {
                    selected(SCharacterSelected.read(body));
                }
            }
            case AWAIT_KEY_MAPPING -> {
                if (isExtended(opcode, body, UI_SETTING)) {
                    enterWorld();
                }
            }
            case AWAIT_WORLD -> {
                if (isExtended(opcode, body, ENTERED)) {
                    entered();
                }
            }
            default -> {}
        }
    }

    private static boolean isExtended(int opcode, ByteBuf body, int extended) {
        return (opcode == EXTENDED) && (body.readUnsignedShortLE() == extended);
    }

    private void key(SVersionCheck packet) {
        if (!packet.accepted()) {
            fail(new IllegalStateException("The game server refused protocol version " + PROTOCOL_VERSION));
            return;
        }
        cipher.setKey(GameXorKeys.fromSent(packet.key()));
        phase = Phase.AWAIT_CHARACTERS;
        write(CLogin.builder()
                .login(ticket.account())
                .playOk2(ticket.playOk2())
                .playOk1(ticket.playOk1())
                .loginOk1(ticket.loginOk1())
                .loginOk2(ticket.loginOk2())
                .extension(NONE)
                .hwid(NO_HWID)
                .build()::encode);
    }

    private void loginResult(SLoginResult result) {
        if (!result.success()) {
            fail(new IllegalStateException("The game server refused the session: " + result));
        }
    }

    private void listed(SCharacterSelectionInfo list) {
        characters = list.slots().size();
        phase = Phase.CHARACTERS;
        frames.opened(this::write);
        listener.stateChanged(LoadBotState.CHARACTER_SELECT);
    }

    private void create(CreateCharacter character) {
        phase = Phase.AWAIT_CREATED;
        write(CCharacterCreate.builder()
                .name(character.name())
                .race(character.race())
                .classId(character.classId())
                .build()::write);
    }

    /** The server answers with this packet alone: the client's list is not sent again. */
    private void created() {
        characters++;
        phase = Phase.CHARACTERS;
        listener.acknowledged(IntentKind.CREATE_CHARACTER);
    }

    private void refused(SCharacterCreateFail refusal) {
        if (RATE.tryAcquire(refusal.toString())) {
            log.warn("The game server refused {} with {}", IntentKind.CREATE_CHARACTER, refusal);
        }
        phase = Phase.DONE;
        listener.rejected(IntentKind.CREATE_CHARACTER);
        if (!detached) {
            channel.close();
        }
    }

    private void select(SelectCharacter intent) {
        // The server ignores a slot it does not have: the load bot would wait out the lifecycle timeout for nothing.
        if (intent.slot() >= characters) {
            fail(new IllegalStateException("The account " + ticket.account() + " has " + characters
                    + " characters, no slot " + intent.slot() + ": is the database seeded?"));
            return;
        }
        phase = Phase.AWAIT_SELECTED;
        write(new CCharacterSelect(intent.slot())::encode);
    }

    private void selected(SCharacterSelected packet) {
        log.debug("Load bot {} selected the character {}", ticket.account(), packet.name());
        phase = Phase.SELECTED;
        listener.acknowledged(IntentKind.SELECT_CHARACTER);
        if (!detached) {
            listener.stateChanged(LoadBotState.ENTERING);
        }
    }

    /** What the client asks for before it enters; it waits for the key mapping only. */
    private void requestKeyMapping() {
        phase = Phase.AWAIT_KEY_MAPPING;
        write(CExReqManorList.INSTANCE::encode);
        write(CExLoadUiSetting.INSTANCE::encode);
    }

    private void enterWorld() {
        phase = Phase.AWAIT_WORLD;
        write(CEnterWorld.builder().tracert(NO_ROUTE).unknown5(NO_UNKNOWN).build()::encode);
    }

    // TODO: IN_GAME comes with the character's own state (#28).
    private void entered() {
        phase = Phase.ENTERED;
        listener.acknowledged(IntentKind.ENTER_WORLD);
    }

    private void fail(Throwable cause) {
        if (detached) {
            return;
        }
        close();
        listener.failed(cause);
    }

    private void write(Consumer<ByteBuf> packet) {
        final ByteBuf frame = Frames.allocate(channel.alloc(), PAYLOAD_HINT);
        packet.accept(frame);
        channel.writeAndFlush(frame, channel.voidPromise());
    }

    private enum Phase {
        CONNECTING,
        AWAIT_KEY,
        AWAIT_CHARACTERS,
        CHARACTERS,
        AWAIT_CREATED,
        AWAIT_SELECTED,
        SELECTED,
        AWAIT_KEY_MAPPING,
        AWAIT_WORLD,
        ENTERED,
        DONE
    }
}
