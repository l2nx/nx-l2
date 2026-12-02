/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557;

import static app.l2nx.codec.test.GoldenBytes.bytes;
import static app.l2nx.codec.test.GoldenBytes.pattern;
import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.protocol.game.p557.clientpackets.Appearing;
import app.l2nx.protocol.game.p557.clientpackets.AuthLogin;
import app.l2nx.protocol.game.p557.clientpackets.CharacterSelect;
import app.l2nx.protocol.game.p557.clientpackets.EnterWorld;
import app.l2nx.protocol.game.p557.clientpackets.ExAutoPlaySetting;
import app.l2nx.protocol.game.p557.clientpackets.GameClientPacket;
import app.l2nx.protocol.game.p557.clientpackets.Logout;
import app.l2nx.protocol.game.p557.clientpackets.ProtocolVersion;
import app.l2nx.protocol.game.p557.clientpackets.RequestRestartPoint;
import app.l2nx.protocol.game.p557.serverpackets.CharSelected;
import app.l2nx.protocol.game.p557.serverpackets.CharSelectionInfo;
import app.l2nx.protocol.game.p557.serverpackets.Die;
import app.l2nx.protocol.game.p557.serverpackets.ExCharInfo;
import app.l2nx.protocol.game.p557.serverpackets.ExItemScore;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p557.serverpackets.KeyPacket;
import app.l2nx.protocol.game.p557.serverpackets.LogOutOk;
import app.l2nx.protocol.game.p557.serverpackets.NetPing;
import app.l2nx.protocol.game.p557.serverpackets.PledgeInfo;
import app.l2nx.protocol.game.p557.serverpackets.Revive;
import app.l2nx.protocol.game.p557.serverpackets.ServerClose;
import app.l2nx.protocol.game.p557.serverpackets.ServerCloseSocket;
import app.l2nx.protocol.game.p557.serverpackets.StatusUpdate;
import app.l2nx.protocol.game.p557.serverpackets.TeleportToLocation;
import app.l2nx.protocol.game.p557.serverpackets.UserInfo;
import io.netty.buffer.ByteBuf;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * One row of {@code golden-packets.csv} per packet: the opcode and body bytes of its frame and, under the same name,
 * the record they must read to and be written from.
 */
class GoldenPacketsTest {
    private enum Direction {
        SERVER,
        CLIENT
    }

    private record Golden(Object packet, Function<ByteBuf, ?> reader) {}

    private record Row(String name, Direction direction, String opcode, String body) {}

    @ParameterizedTest(name = "{0} ({1})")
    @MethodSource("rows")
    void packet_shouldReadFromItsBodyAndWriteItsFrame(
            String name, Direction direction, String opcode, String body, Golden golden) {
        assertThat(read(body, golden.reader())).isEqualTo(golden.packet());
        assertThat(written(writer(direction, golden.packet()))).isEqualTo(opcode + body);
    }

    private static Consumer<ByteBuf> writer(Direction direction, Object packet) {
        return switch (direction) {
            case SERVER -> ((GameServerPacket) packet)::write;
            case CLIENT -> ((GameClientPacket) packet)::encode;
        };
    }

    static Stream<Arguments> rows() {
        final Map<String, Golden> goldens = goldens();
        final List<Arguments> arguments = new ArrayList<>();
        for (Row row : load()) {
            final Golden golden = goldens.remove(row.direction() + " " + row.name());
            if (golden == null) {
                throw new IllegalStateException("No record for the row " + row);
            }
            arguments.add(Arguments.of(row.name(), row.direction(), row.opcode(), row.body(), golden));
        }
        if (!goldens.isEmpty()) {
            throw new IllegalStateException("No row for the records " + goldens.keySet());
        }
        return arguments.stream();
    }

    private static List<Row> load() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                GoldenPacketsTest.class.getResourceAsStream("golden-packets.csv"), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(",", -1))
                    .map(cells -> new Row(cells[0], Direction.valueOf(cells[1]), cells[2], cells[3]))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Golden> goldens() {
        final Map<String, Golden> goldens = new HashMap<>();
        server(goldens, "CharSelected", CHAR_SELECTED, CharSelected::read);
        server(goldens, "CharSelectionInfo", CHAR_SELECTION_INFO, CharSelectionInfo::read);
        server(goldens, "Die", DIE, Die::read);
        server(goldens, "ExCharInfo", EX_CHAR_INFO, ExCharInfo::read);
        server(goldens, "ExItemScore", EX_ITEM_SCORE, ExItemScore::read);
        server(goldens, "KeyPacket", KEY, KeyPacket::read);
        server(goldens, "KeyPacketRefused", KeyPacket.REFUSED, KeyPacket::read);
        server(goldens, "LogOutOk", LogOutOk.INSTANCE, LogOutOk::read);
        server(goldens, "NetPing", new NetPing(0x1234), NetPing::read);
        server(goldens, "PledgeInfo", PLEDGE_INFO, PledgeInfo::read);
        server(goldens, "Revive", new Revive(0x10000001), Revive::read);
        server(goldens, "ServerClose", ServerClose.INSTANCE, ServerClose::read);
        server(goldens, "ServerCloseSocket", ServerCloseSocket.INSTANCE, ServerCloseSocket::read);
        server(goldens, "StatusUpdate", STATUS_UPDATE, StatusUpdate::read);
        server(goldens, "TeleportToLocation", TELEPORT, TeleportToLocation::read);
        server(goldens, "UserInfo", USER_INFO, UserInfo::read);
        server(goldens, "UserInfoPartial", USER_INFO_PARTIAL, UserInfo::read);

        client(goldens, "Appearing", Appearing.INSTANCE, Appearing::decode);
        client(goldens, "AuthLogin", AUTH_LOGIN, AuthLogin::decode);
        client(goldens, "CharacterSelect", new CharacterSelect(2), CharacterSelect::decode);
        client(goldens, "EnterWorld", EnterWorld.INSTANCE, EnterWorld::decode);
        client(goldens, "ExAutoPlaySetting", AUTO_PLAY, ExAutoPlaySetting::decode);
        client(goldens, "Logout", Logout.INSTANCE, Logout::decode);
        client(
                goldens,
                "NetPing",
                new app.l2nx.protocol.game.p557.clientpackets.NetPing(0x1234),
                app.l2nx.protocol.game.p557.clientpackets.NetPing::decode);
        client(goldens, "ProtocolVersion", new ProtocolVersion(557), ProtocolVersion::decode);
        client(
                goldens,
                "RequestRestartPoint",
                new RequestRestartPoint(RequestRestartPoint.TOWN),
                RequestRestartPoint::decode);
        return goldens;
    }

    private static void server(
            Map<String, Golden> goldens, String name, GameServerPacket packet, Function<ByteBuf, ?> reader) {
        goldens.put(Direction.SERVER + " " + name, new Golden(packet, reader));
    }

    private static void client(
            Map<String, Golden> goldens, String name, GameClientPacket packet, Function<ByteBuf, ?> reader) {
        goldens.put(Direction.CLIENT + " " + name, new Golden(packet, reader));
    }

    private static final CharSelected CHAR_SELECTED = CharSelected.builder()
            .name("Alice")
            .objectId(0x10000001)
            .title("Hunter")
            .playOk1(7)
            .clanId(0)
            .sex(1)
            .race(5)
            .classId(193)
            .x(-71338)
            .y(258271)
            .z(-3104)
            .currentHp(80.5)
            .currentMp(30.25)
            .sp(1234L)
            .exp(836_000L)
            .level(20)
            .build();

    private static final CharSelectionInfo CHAR_SELECTION_INFO = CharSelectionInfo.builder()
            .maxCharacters(7)
            .creationBlocked(false)
            .slots(List.of(slot("Alice", 0x10000001, true), slot("Bob", 0x10000002, false)))
            .build();

    private static final Die DIE = Die.builder()
            .objectId(0x10000001)
            .restartPoints(Die.TOWN | Die.IN_PLACE)
            .sweepable(true)
            .featherDelay(60)
            .hideAnimation(false)
            .build();

    private static final ExCharInfo EX_CHAR_INFO = ExCharInfo.builder()
            .objectId(0x10000002)
            .race(5)
            .sex(1)
            .rootClassId(192)
            .pvpFlag(1)
            .reputation(-120)
            .title("Hunter")
            .clanId(0x10000010)
            .allianceId(0x10000020)
            .classId(193)
            .x(-71338)
            .y(258271)
            .z(-3104)
            .vehicleId(0)
            .name("Bob")
            .dead(true)
            .build();

    private static final ExItemScore EX_ITEM_SCORE = ExItemScore.builder()
            .gearScore(15000)
            .equipment(9000)
            .relics(2000)
            .relicCollection(1500)
            .adenLab(1000)
            .ensoul(1000)
            .bless(500)
            .build();

    private static final KeyPacket KEY = KeyPacket.builder()
            .key(bytes("0102030405060708"))
            .encrypted(true)
            .serverId(3)
            .build();

    private static final PledgeInfo PLEDGE_INFO = PledgeInfo.builder()
            .serverId(2)
            .clanId(0x10000010)
            .clanName("Knights")
            .allianceName("Order")
            .build();

    private static final StatusUpdate STATUS_UPDATE = StatusUpdate.builder()
            .objectId(0x10000001)
            .casterId(0x10000002)
            .visible(true)
            .attributes(List.of(
                    new StatusUpdate.Attribute(StatusUpdate.CUR_HP, 5_000_000_000L),
                    new StatusUpdate.Attribute(StatusUpdate.MAX_HP, 6_000_000_000L),
                    new StatusUpdate.Attribute(StatusUpdate.CUR_CP, 700)))
            .build();

    private static final TeleportToLocation TELEPORT = TeleportToLocation.builder()
            .objectId(0x10000001)
            .x(-71338)
            .y(258271)
            .z(-3104)
            .heading(16384)
            .build();

    private static final UserInfo.CurrentPoints CURRENT_POINTS = UserInfo.CurrentPoints.builder()
            .hp(1000)
            .mp(500)
            .cp(700)
            .sp(1234L)
            .exp(836_000L)
            .expPercent(0.25)
            .build();

    private static final UserInfo USER_INFO = UserInfo.builder()
            .objectId(0x10000001)
            .relation(0)
            .basicInfo(UserInfo.BasicInfo.builder()
                    .name("Alice")
                    .gm(false)
                    .race(5)
                    .sex(1)
                    .rootClassId(192)
                    .classId(193)
                    .level(20)
                    .build())
            .maxPoints(UserInfo.MaxPoints.builder()
                    .maxHp(1200)
                    .maxMp(600)
                    .maxCp(800)
                    .build())
            .currentPoints(CURRENT_POINTS)
            .position(UserInfo.Position.builder()
                    .x(-71338)
                    .y(258271)
                    .z(-3104)
                    .vehicleId(0)
                    .build())
            .clan(UserInfo.Clan.builder()
                    .title("Hunter")
                    .clanId(0x10000010)
                    .allianceId(0x10000020)
                    .build())
            .social(UserInfo.Social.builder()
                    .pvpFlag(1)
                    .reputation(-120)
                    .noblesse(true)
                    .hero(true)
                    .pkKills(1)
                    .pvpKills(2)
                    .build())
            .vitalityFame(
                    UserInfo.VitalityFame.builder().vitality(140_000).fame(500).build())
            .inventoryLimit(125)
            .build();

    private static final UserInfo USER_INFO_PARTIAL = UserInfo.builder()
            .objectId(0x10000001)
            .currentPoints(CURRENT_POINTS)
            .build();

    private static final AuthLogin AUTH_LOGIN = AuthLogin.builder()
            .login("alice")
            .playOk2(2)
            .playOk1(1)
            .loginOk1(3)
            .loginOk2(4)
            .language(1)
            .hwid(pattern(AuthLogin.HWID_BYTES, 3))
            .build();

    private static final ExAutoPlaySetting AUTO_PLAY = ExAutoPlaySetting.builder()
            .options(0x0F)
            .active(true)
            .pickUp(false)
            .nextTargetMode(2)
            .shortRange(true)
            .potionPercent(60)
            .petPotionPercent(30)
            .respectfulHunting(true)
            .macroIndex(-1)
            .build();

    private static CharSelectionInfo.Slot slot(String name, int objectId, boolean hero) {
        final List<Integer> paperdoll = new ArrayList<>(Collections.nCopies(CharSelectionInfo.PAPERDOLL_SLOTS, 0));
        paperdoll.set(5, 2369);
        paperdoll.set(6, 1146);
        return CharSelectionInfo.Slot.builder()
                .name(name)
                .objectId(objectId)
                .login("alice")
                .playOk1(7)
                .clanId(0)
                .sex(1)
                .race(5)
                .baseClassId(192)
                .serverId(2)
                .x(-71338)
                .y(258271)
                .z(-3104)
                .currentHp(80.5)
                .currentMp(30.25)
                .sp(1234L)
                .exp(836_000L)
                .expPercent(0.25)
                .level(20)
                .reputation(-120)
                .pkKills(1)
                .pvpKills(2)
                .paperdollItemIds(paperdoll)
                .hairStyle(1)
                .hairColor(2)
                .face(0)
                .maxHp(120.0)
                .maxMp(60.0)
                .deleteSeconds(0)
                .classId(193)
                .lastPlayed(hero)
                .available(true)
                .noblesse(true)
                .hero(hero)
                .build();
    }
}
