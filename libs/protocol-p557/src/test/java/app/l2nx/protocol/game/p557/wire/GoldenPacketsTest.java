/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Every row of {@code golden-packets.csv} is written byte for byte by its record and, where it is read, read back. */
class GoldenPacketsTest {
    private static final Map<String, List<String>> ROWS = load();

    @ParameterizedTest(name = "{0}")
    @MethodSource("goldens")
    void packet_shouldWriteItsFrameAndReadItsBody(
            String name, WirePacket packet, Function<ByteBuf, ? extends WirePacket> reader) {
        final List<String> row = ROWS.get(name);

        assertThat(written(packet)).isEqualTo(row.getFirst() + row.getLast());
        if (reader != null) {
            final ByteBuf body = body(row.getLast());
            assertThat(reader.apply(body)).isEqualTo(packet);
            assertThat(body.isReadable()).isFalse();
        }
    }

    @Test
    void rows_shouldAllHaveARecord() {
        assertThat(goldens().map(arguments -> arguments.get()[0])).containsExactlyInAnyOrderElementsOf(ROWS.keySet());
    }

    @Test
    void read_shouldFail_whenTheListCountExceedsTheBody() {
        final String head = ROWS.get("SCharacterSelectionInfo").getLast().substring(0, 32);

        assertThatThrownBy(() -> SCharacterSelectionInfo.read(body(head))).isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> SNewCharacterSuccess.read(body("ffffff7f"))).isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void decode_shouldFail_whenAClientPacketIsCutShort() {
        assertThatThrownBy(() -> CCharacterCreate.decode(body("41000000"))).isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> CCharacterDelete.decode(body("0200"))).isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> CExCheckCharName.decode(body("4100"))).isInstanceOf(PacketDecodeException.class);
    }

    static Stream<Arguments> goldens() {
        return Stream.of(
                golden("SCharacterSelectionInfo", characterList(), SCharacterSelectionInfo::read),
                golden("SCharacterSelected", selected(), SCharacterSelected::read),
                golden("SLoginResultSuccess", SLoginResult.SUCCESS, SLoginResult::read),
                golden("SLoginResultFailure", SLoginResult.SYSTEM_ERROR_LOGIN_LATER, SLoginResult::read),
                golden("SNewCharacterSuccess", templates(), SNewCharacterSuccess::read),
                golden("SCharacterCreateSuccess", SCharacterCreateSuccess.INSTANCE, null),
                golden(
                        "SCharacterCreateFail",
                        new SCharacterCreateFail(SCharacterCreateFail.NAME_ALREADY_EXISTS),
                        SCharacterCreateFail::read),
                golden("SCharacterDeleteSuccess", SCharacterDeleteSuccess.INSTANCE, null),
                golden(
                        "SCharacterDeleteFail",
                        new SCharacterDeleteFail(SCharacterDeleteFail.CLAN_LEADER),
                        SCharacterDeleteFail::read),
                golden("SRestartResponse", new SRestartResponse(true), SRestartResponse::read),
                golden("SExCheckCharName", new SExCheckCharName(SExCheckCharName.FREE), SExCheckCharName::read),
                golden("CNewCharacter", CNewCharacter.INSTANCE, null),
                golden(
                        "CCharacterCreate",
                        CCharacterCreate.builder()
                                .name("Alice")
                                .race(1)
                                .female(true)
                                .classId(18)
                                .hairStyle(2)
                                .hairColor(3)
                                .face(1)
                                .build(),
                        CCharacterCreate::decode),
                golden("CCharacterDelete", new CCharacterDelete(2), CCharacterDelete::decode),
                golden("CRestoreCharacter", new CRestoreCharacter(2), CRestoreCharacter::decode),
                golden("CExCharacterBack", CExCharacterBack.INSTANCE, null),
                golden("CRestart", CRestart.INSTANCE, null),
                golden("CExCheckCharName", new CExCheckCharName("Alice"), CExCheckCharName::decode),
                golden(
                        "CMoveToLocation",
                        CMoveToLocation.builder()
                                .targetX(-71300)
                                .targetY(258300)
                                .targetZ(-3100)
                                .originX(-71338)
                                .originY(258271)
                                .originZ(-3104)
                                .mouse(true)
                                .build(),
                        CMoveToLocation::decode),
                unconfirmed("CSay2", CSay2.builder().text("hi").build(), CSay2::decode),
                unconfirmed(
                        "CSay2Whisper",
                        CSay2.builder()
                                .text("hi")
                                .channel(CSay2.WHISPER)
                                .target("Bob")
                                .build(),
                        CSay2::decode),
                unconfirmed("CSnoopQuit", new CSnoopQuit(0x10000001), CSnoopQuit::decode),
                unconfirmed("CExRequestSentPost", new CExRequestSentPost(5), CExRequestSentPost::decode),
                unconfirmed("SPackageSendableListHeader", new SPackageSendableList.Header(7, 70, 1), null),
                unconfirmed(
                        "SExInzoneWaitingInfo",
                        new SExInzoneWaitingInfo(true, -1, List.of(new SExInzoneWaitingInfo.Lock(80, 90))),
                        null),
                unconfirmed("CLinkHtml", new CLinkHtml("a/b.htm"), CLinkHtml::decode),
                unconfirmed(
                        "CTutorialLinkHtml",
                        CTutorialLinkHtml.builder().window(1).link("close").build(),
                        CTutorialLinkHtml::decode),
                unconfirmed(
                        "CTutorialPassCmdToServer",
                        new CTutorialPassCmdToServer("Quest ClassMaster 1"),
                        CTutorialPassCmdToServer::decode),
                golden("SMyTargetSelected", new SMyTargetSelected(0x10000001, -9), SMyTargetSelected::read),
                golden(
                        "STargetSelected",
                        STargetSelected.builder()
                                .objectId(0x10000002)
                                .targetObjectId(0x10000001)
                                .x(-71332)
                                .y(258271)
                                .z(-3104)
                                .build(),
                        STargetSelected::read),
                golden(
                        "STargetUnselected",
                        STargetUnselected.builder()
                                .objectId(0x10000002)
                                .x(-71332)
                                .y(258271)
                                .z(-3104)
                                .build(),
                        STargetUnselected::read),
                golden(
                        "CCanNotMoveAnymore",
                        CCanNotMoveAnymore.builder()
                                .x(1)
                                .y(2)
                                .z(3)
                                .heading(16384)
                                .build(),
                        CCanNotMoveAnymore::decode),
                golden("CExSaveUiSetting", new CExSaveUiSetting(new byte[] {1, 2, 3}), CExSaveUiSetting::decode),
                golden(
                        "SExSendManorList",
                        new SExSendManorList(IntStream.rangeClosed(1, 9).boxed().toList()),
                        SExSendManorList::read),
                golden("SExUiSetting", new SExUiSetting(new byte[0]), SExUiSetting::read),
                golden(
                        "SExEnterWorld",
                        SExEnterWorld.builder()
                                .unixTime(1_700_000_000)
                                .zoneOffsetSeconds(3600)
                                .build(),
                        SExEnterWorld::read),
                golden("SDeleteObject", new SDeleteObject(0x10000002), SDeleteObject::read),
                golden(
                        "SStaticObjectInfo",
                        SStaticObjectInfo.builder()
                                .staticId(19210001)
                                .objectId(0x10000001)
                                .type(1)
                                .targetable(true)
                                .meshIndex(1)
                                .closed(true)
                                .hp(1_000)
                                .maxHp(1_000)
                                .build(),
                        SStaticObjectInfo::read),
                unconfirmed(
                        "SEventTrigger",
                        SEventTrigger.builder().emitter(17).on(true).build(),
                        SEventTrigger::read),
                unconfirmed(
                        "SExColosseumFenceInfo",
                        SExColosseumFenceInfo.builder()
                                .objectId(5)
                                .state(2)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .width(100)
                                .length(200)
                                .build(),
                        SExColosseumFenceInfo::read),
                golden(
                        "SRelationChanged",
                        SRelationChanged.builder()
                                .objectId(0x10000002)
                                .relation(0x10040)
                                .pvpFlag(1)
                                .build(),
                        SRelationChanged::read),
                golden("SSkillCoolTimeEmpty", new SSkillCoolTime(List.of()), SSkillCoolTime::read),
                unconfirmed(
                        "SSkillCoolTime",
                        new SSkillCoolTime(List.of(new SSkillCoolTime.Entry(3, 37, 300, 61))),
                        SSkillCoolTime::read),
                golden(
                        "SFlyToLocation",
                        new SFlyToLocation(0x10000002, 1, -2, 3, 4, 5, -6, 3, 900, 100, 333),
                        SFlyToLocation::read),
                golden(
                        "SSpawnItem",
                        SSpawnItem.builder()
                                .objectId(0x10000004)
                                .itemId(57)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .stackable(true)
                                .count(5_000_000_000L)
                                .build(),
                        SSpawnItem::read),
                golden(
                        "SDropItem",
                        SDropItem.builder()
                                .dropperId(0x10000002)
                                .objectId(0x10000004)
                                .itemId(2375)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .count(1)
                                .enchant(7)
                                .augmented(true)
                                .build(),
                        SDropItem::read),
                golden("SGetItem", new SGetItem(0x10000002, 0x10000004, 1, -2, 3), SGetItem::read),
                golden(
                        "SMoveToPawn",
                        SMoveToPawn.builder()
                                .objectId(0x10000002)
                                .targetObjectId(0x10000003)
                                .distance(40)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .targetX(7)
                                .targetY(-8)
                                .targetZ(9)
                                .build(),
                        SMoveToPawn::read),
                golden("SChangeMoveType", new SChangeMoveType(0x10000002, true), SChangeMoveType::read),
                golden(
                        "SSay2",
                        SSay2.builder()
                                .channel(10)
                                .speaker("Announcements")
                                .text("Welcome")
                                .build(),
                        null),
                golden(
                        "SSay2OfAClan",
                        SSay2.builder()
                                .speakerId(0x10000001)
                                .channel(4)
                                .speaker("Alice")
                                .text("hi")
                                .build(),
                        null),
                unconfirmed(
                        "SSay2Whisper",
                        whisper(SSay2.Whisper.builder()
                                .friend(true)
                                .sameClan(true)
                                .sameAlliance(true)
                                .level(40)
                                .build()),
                        null),
                unconfirmed(
                        "SSay2WhisperOfAGameMaster",
                        whisper(SSay2.Whisper.builder()
                                .gameMaster(true)
                                .level(80)
                                .build()),
                        null),
                unconfirmed(
                        "SNpcSay",
                        SNpcSay.builder()
                                .speakerId(5)
                                .channel(22)
                                .npcId(30001)
                                .text("Hi")
                                .build(),
                        null),
                unconfirmed(
                        "SNpcSayString",
                        SNpcSay.builder()
                                .speakerId(5)
                                .channel(22)
                                .npcId(30001)
                                .stringId(1300)
                                .parameters(List.of("Alice"))
                                .build(),
                        null),
                unconfirmed(
                        "SSnoop",
                        SSnoop.builder()
                                .snoopedId(5)
                                .snoopedName("Bob")
                                .channel(1)
                                .speaker("Alice")
                                .text("hi")
                                .build(),
                        null));
    }

    private static SSay2 whisper(SSay2.Whisper whisper) {
        return SSay2.builder()
                .speakerId(0x10000001)
                .channel(CSay2.WHISPER)
                .speaker("Alice")
                .text("hi")
                .whisper(whisper)
                .build();
    }

    private static Arguments golden(String name, WirePacket packet, Function<ByteBuf, ? extends WirePacket> reader) {
        return Arguments.of(name, packet, reader);
    }

    private static Arguments unconfirmed(
            String name, WirePacket packet, Function<ByteBuf, ? extends WirePacket> reader) {
        return golden(name + "NotConfirmedByAClient", packet, reader);
    }

    private static SCharacterSelectionInfo characterList() {
        // These characters wear items in the slots 1 to 7 and 9 to 14.
        final List<Integer> worn = IntStream.range(0, SCharacterSelectionInfo.PAPERDOLL_SLOTS)
                .mapToObj(slot -> (slot >= 1) && (slot <= 14) && (slot != 8) ? 1001 + slot : 0)
                .toList();
        final SCharacterSelectionInfo.Slot alice = SCharacterSelectionInfo.Slot.builder()
                .name("Alice")
                .objectId(0x10000001)
                .login("alice")
                .playOk1(7)
                .race(3)
                .baseClassId(44)
                .serverId(1)
                .x(-71338)
                .y(258271)
                .z(-3104)
                .currentHp(80.5)
                .currentMp(30.25)
                .sp(1234)
                .exp(836_000)
                .expPercent(0.25)
                .level(20)
                .paperdollItemIds(worn)
                .enchants(Collections.nCopies(SCharacterSelectionInfo.ENCHANTED_ARMOR, 0))
                .maxHp(120)
                .maxMp(60)
                .classId(44)
                .lastPlayed(true)
                .vitalityPoints(1)
                .available(true)
                .hairAccessoryShown(true)
                .lastAccessSeconds(1_700_000_000)
                .drawnHairColor(1)
                .build();
        return SCharacterSelectionInfo.builder()
                .maxCharacters(7)
                .creationBlocked(false)
                .slots(List.of(
                        alice,
                        alice.toBuilder()
                                .name("Bob")
                                .objectId(0x10000002)
                                .hairStyle(1)
                                .hairColor(3)
                                .face(1)
                                .lastPlayed(false)
                                .drawnHairColor(4)
                                .build()))
                .build();
    }

    private static SCharacterSelected selected() {
        return SCharacterSelected.builder()
                .name("Alice")
                .objectId(0x10000001)
                .playOk1(7)
                .race(3)
                .classId(44)
                .x(-71338)
                .y(258271)
                .z(-3104)
                .currentHp(80.5)
                .currentMp(30.25)
                .sp(1234)
                .exp(836_000)
                .level(20)
                .gameMinute(615)
                .build();
    }

    private static SNewCharacterSuccess templates() {
        return new SNewCharacterSuccess(List.of(SNewCharacterSuccess.Template.builder()
                .race(1)
                .classId(18)
                .strength(36)
                .dexterity(35)
                .constitution(36)
                .intelligence(23)
                .wit(14)
                .mentality(26)
                .build()));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }

    private static String written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return HexFormat.of().formatHex(out.array(), 0, out.readableBytes());
    }

    private static Map<String, List<String>> load() {
        try (var csv = GoldenPacketsTest.class.getResourceAsStream("golden-packets.csv")) {
            return new String(csv.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(",", -1))
                    .collect(Collectors.toMap(cells -> cells[0], cells -> List.of(cells[1], cells[2])));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
