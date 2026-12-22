/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p557;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.protocol.c621.GameFrames;
import app.l2nx.load.protocol.c621.GameTicket;
import app.l2nx.load.protocol.c621.RecordingListener;
import app.l2nx.network.bootstrap.L2Pipeline;
import app.l2nx.network.channel.Connections;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import app.l2nx.protocol.game.p557.GameXorKeys;
import app.l2nx.protocol.game.p557.clientpackets.CCharacterSelect;
import app.l2nx.protocol.game.p557.clientpackets.CEnterWorld;
import app.l2nx.protocol.game.p557.clientpackets.CLogin;
import app.l2nx.protocol.game.p557.clientpackets.CNetPing;
import app.l2nx.protocol.game.p557.clientpackets.CVersion;
import app.l2nx.protocol.game.p557.clientpackets.GameClientExOpcode;
import app.l2nx.protocol.game.p557.serverpackets.SNetPing;
import app.l2nx.protocol.game.p557.serverpackets.SVersionCheck;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateFail;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateSuccess;
import app.l2nx.protocol.game.p557.wire.SCharacterSelected;
import app.l2nx.protocol.game.p557.wire.SCharacterSelectionInfo;
import app.l2nx.protocol.game.p557.wire.SExEnterWorld;
import app.l2nx.protocol.game.p557.wire.SExSendManorList;
import app.l2nx.protocol.game.p557.wire.SExUiSetting;
import app.l2nx.protocol.game.p557.wire.SLoginResult;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GameExchangeTest {
    private static final byte[] KEY = {1, 2, 3, 4, 5, 6, 7, 8};
    private static final GameTicket TICKET = GameTicket.builder()
            .account("load7")
            .gameServer(new InetSocketAddress(InetAddress.getLoopbackAddress(), 7777))
            .loginOk1(0x11)
            .loginOk2(0x22)
            .playOk1(0x33)
            .playOk2(0x44)
            .build();

    private final RecordingListener listener = new RecordingListener();
    private final GameExchange exchange = new GameExchange(TICKET, listener, GameFrames.NONE);
    private final GameFrameCipher serverCipher = GameFrameCipher.server();
    private final EmbeddedChannel server = new EmbeddedChannel();
    private final EmbeddedChannel client = new EmbeddedChannel();

    GameExchangeTest() {
        L2Pipeline.installCodec(server.pipeline(), serverCipher, Frames.MAX_LENGTH, Connections.metrics(server));
        exchange.install(client);
        client.pipeline().fireChannelActive();
    }

    @AfterEach
    void tearDown() {
        client.finishAndReleaseAll();
        server.finishAndReleaseAll();
    }

    @Test
    void login_shouldFollowTheVersion_andTheListShouldReportCharacterSelect() {
        received(body -> assertThat(CVersion.decode(body).version()).isEqualTo(557));
        key();

        received(body -> {
            final CLogin login = CLogin.decode(body);
            assertThat(login.login()).isEqualTo("load7");
            assertThat(login.playOk1()).isEqualTo(0x33);
            assertThat(login.playOk2()).isEqualTo(0x44);
            assertThat(login.loginOk1()).isEqualTo(0x11);
        });
        deliver(SLoginResult.SUCCESS::write);
        assertThat(listener.events()).isEmpty();
        deliver(list(1)::write);
        assertThat(listener.events()).containsExactly("state CHARACTER_SELECT");
    }

    @Test
    void key_shouldFail_whenTheVersionIsRefused() {
        deliver(SVersionCheck.REFUSED::write);

        assertFailed("refused protocol version");
    }

    @Test
    void login_shouldFail_whenTheGameServerRefusesTheSession() {
        key();

        deliver(SLoginResult.SYSTEM_ERROR_LOGIN_LATER::write);

        assertFailed("refused the session");
    }

    @Test
    void create_shouldTakeTheSlotWithoutANewList_andSelectShouldReportEntering() {
        lobby(0);

        exchange.send(
                CreateCharacter.builder().name("load7").race(0).classId(10).build());
        received(body -> assertThat(CCharacterCreate.decode(body).name()).isEqualTo("load7"));
        deliver(SCharacterCreateSuccess.INSTANCE::write);
        exchange.send(new SelectCharacter(0));
        received(body -> assertThat(CCharacterSelect.decode(body).slot()).isZero());
        deliver(SCharacterSelected.builder().name("load7").build()::write);

        assertThat(listener.events())
                .containsExactly(
                        "state CHARACTER_SELECT", "ack CREATE_CHARACTER", "ack SELECT_CHARACTER", "state ENTERING");
    }

    @Test
    void create_shouldRejectAndStop_whenTheServerRefuses() {
        lobby(0);
        exchange.send(CreateCharacter.builder().name("load7").build());

        deliver(new SCharacterCreateFail(SCharacterCreateFail.NAME_ALREADY_EXISTS)::write);

        assertThat(listener.events()).endsWith("reject CREATE_CHARACTER", "state STOPPED");
        assertThat(client.isOpen()).isFalse();
    }

    @Test
    void select_shouldFail_whenTheAccountHasNoCharacterInTheSlot() {
        lobby(1);

        exchange.send(new SelectCharacter(1));

        assertFailed("is the database seeded?");
    }

    @Test
    void enter_shouldWaitForTheKeyMapping_thenAcknowledgeTheEntry() {
        lobby(1);
        exchange.send(new SelectCharacter(0));
        skipSent();
        deliver(SCharacterSelected.builder().name("load7").build()::write);

        exchange.send(new EnterWorld());
        received(body ->
                assertThat(body.readUnsignedShortLE()).isEqualTo(GameClientExOpcode.EX_REQ_MANOR_LIST.opcode()));
        received(body ->
                assertThat(body.readUnsignedShortLE()).isEqualTo(GameClientExOpcode.EX_LOAD_UI_SETTING.opcode()));
        deliver(new SExSendManorList(List.of(1))::write);
        assertThat(client.<ByteBuf>readOutbound()).isNull();
        deliver(new SExUiSetting(new byte[0])::write);
        received(body -> assertThat(CEnterWorld.decode(body).tracert()).hasSize(CEnterWorld.TRACERT_BYTES));
        assertThat(listener.events()).doesNotContain("ack ENTER_WORLD");
        deliver(SExEnterWorld.builder().unixTime(1).build()::write);

        assertThat(listener.events()).endsWith("state ENTERING", "ack ENTER_WORLD");
        assertThat(listener.failures()).isEmpty();
    }

    @Test
    void send_shouldFail_whenTheProtocolCannotCarryTheIntent() {
        lobby(1);

        exchange.send(new Logout());

        assertFailed("cannot send LOGOUT");
    }

    @Test
    void ping_shouldBeAnsweredWithItsToken_andAnotherFrameSkipped() {
        lobby(1);

        deliver(out -> out.writeByte(0x32).writeIntLE(5));
        deliver(new SNetPing(42)::write);

        received(body -> assertThat(CNetPing.decode(body).token()).isEqualTo(42));
        assertThat(listener.failures()).isEmpty();
    }

    private void lobby(int characters) {
        key();
        skipSent();
        deliver(list(characters)::write);
    }

    /** The key packet itself travels in clear: the cipher turns on behind the first frame. */
    private void key() {
        skipSent();
        serverCipher.setKey(GameXorKeys.fromSent(KEY));
        deliver(SVersionCheck.builder().key(KEY).encrypted(true).serverId(1).build()::write);
    }

    /** Reads what the load bot sent and drops it: a frame left out would put the rolling key out of step. */
    private void skipSent() {
        ByteBuf sent = client.readOutbound();
        while (sent != null) {
            server.writeInbound(sent);
            server.<ByteBuf>readInbound().release();
            sent = client.readOutbound();
        }
    }

    private static SCharacterSelectionInfo list(int characters) {
        return SCharacterSelectionInfo.builder()
                .maxCharacters(7)
                .creationBlocked(false)
                .slots(Collections.nCopies(
                        characters,
                        SCharacterSelectionInfo.Slot.builder()
                                .name("load7")
                                .login("load7")
                                .paperdollItemIds(Collections.nCopies(SCharacterSelectionInfo.PAPERDOLL_SLOTS, 0))
                                .enchants(Collections.nCopies(SCharacterSelectionInfo.ENCHANTED_ARMOR, 0))
                                .build()))
                .build();
    }

    private void deliver(Consumer<ByteBuf> packet) {
        final ByteBuf frame = Frames.allocate(server.alloc(), 64);
        packet.accept(frame);
        server.writeOutbound(frame);
        client.writeInbound((Object) server.readOutbound());
    }

    /** The next packet the load bot sent, after its opcode. */
    private void received(Consumer<ByteBuf> check) {
        final ByteBuf sent = client.readOutbound();
        assertThat(sent).isNotNull();
        server.writeInbound(sent);
        final ByteBuf body = server.readInbound();
        try {
            check.accept(body.skipBytes(1));
        } finally {
            body.release();
        }
    }

    private void assertFailed(String message) {
        assertThat(listener.failures())
                .singleElement()
                .satisfies(cause -> assertThat(cause).hasMessageContaining(message));
        assertThat(client.isOpen()).isFalse();
    }
}
