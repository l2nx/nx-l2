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
import app.l2nx.protocol.game.p557.clientpackets.ExBrVipProductListReq;
import app.l2nx.protocol.game.p557.clientpackets.ExRequestClassChangeVerifying;
import app.l2nx.protocol.game.p557.clientpackets.ExSendSelectedQuestZoneID;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed2F5;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed312;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed319;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed329;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed32D;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed32F;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed331;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed333;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed335;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed337;
import app.l2nx.protocol.game.p557.clientpackets.ExUnnamed348;
import app.l2nx.protocol.game.p557.clientpackets.GameClientPacket;
import app.l2nx.protocol.game.p557.clientpackets.GameGuardReply;
import app.l2nx.protocol.game.p557.clientpackets.Logout;
import app.l2nx.protocol.game.p557.clientpackets.ProtocolVersion;
import app.l2nx.protocol.game.p557.clientpackets.RequestAdenLabBossInfo;
import app.l2nx.protocol.game.p557.clientpackets.RequestAdenLabTranscendentProbability;
import app.l2nx.protocol.game.p557.clientpackets.RequestAutoSoulShot;
import app.l2nx.protocol.game.p557.clientpackets.RequestBRVersion;
import app.l2nx.protocol.game.p557.clientpackets.RequestCreateSlotProbList;
import app.l2nx.protocol.game.p557.clientpackets.RequestExTeleportUI;
import app.l2nx.protocol.game.p557.clientpackets.RequestHardWareInfo;
import app.l2nx.protocol.game.p557.clientpackets.RequestKeyMapping;
import app.l2nx.protocol.game.p557.clientpackets.RequestManorList;
import app.l2nx.protocol.game.p557.clientpackets.RequestPledgeCrest;
import app.l2nx.protocol.game.p557.clientpackets.RequestPledgeInfo;
import app.l2nx.protocol.game.p557.clientpackets.RequestPostItemFee;
import app.l2nx.protocol.game.p557.clientpackets.RequestRestartPoint;
import app.l2nx.protocol.game.p557.clientpackets.RequestSkillCoolTime;
import app.l2nx.protocol.game.p557.clientpackets.RequestUserBanInfo;
import app.l2nx.protocol.game.p557.clientpackets.RequestVipLuckGameInfo;
import app.l2nx.protocol.game.p557.serverpackets.Attack;
import app.l2nx.protocol.game.p557.serverpackets.CharSelected;
import app.l2nx.protocol.game.p557.serverpackets.CharSelectionInfo;
import app.l2nx.protocol.game.p557.serverpackets.Die;
import app.l2nx.protocol.game.p557.serverpackets.ExAutoSoulShot;
import app.l2nx.protocol.game.p557.serverpackets.ExCharInfo;
import app.l2nx.protocol.game.p557.serverpackets.ExItemScore;
import app.l2nx.protocol.game.p557.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p557.serverpackets.KeyPacket;
import app.l2nx.protocol.game.p557.serverpackets.LogOutOk;
import app.l2nx.protocol.game.p557.serverpackets.MagicSkillLaunched;
import app.l2nx.protocol.game.p557.serverpackets.NetPing;
import app.l2nx.protocol.game.p557.serverpackets.NpcInfo;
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
        server(goldens, "Attack", ATTACK, Attack::read);
        server(goldens, "AttackTwoHitsFromMobiusLayout", ATTACK_TWO_HITS, Attack::read);
        server(goldens, "CharSelected", CHAR_SELECTED, CharSelected::read);
        server(goldens, "CharSelectionInfo", CHAR_SELECTION_INFO, CharSelectionInfo::read);
        server(goldens, "Die", DIE, Die::read);
        server(
                goldens,
                "ExAutoSoulShot",
                ExAutoSoulShot.builder().itemId(91930).state(3).type(1).build(),
                ExAutoSoulShot::read);
        server(goldens, "ExCharInfo", EX_CHAR_INFO, ExCharInfo::read);
        server(goldens, "ExItemScore", EX_ITEM_SCORE, ExItemScore::read);
        server(goldens, "KeyPacket", KEY, KeyPacket::read);
        server(goldens, "KeyPacketRefused", KeyPacket.REFUSED, KeyPacket::read);
        server(goldens, "LogOutOk", LogOutOk.INSTANCE, LogOutOk::read);
        server(goldens, "MagicSkillLaunched", MAGIC_SKILL_LAUNCHED, MagicSkillLaunched::read);
        server(goldens, "NetPing", new NetPing(0x1234), NetPing::read);
        server(goldens, "NpcInfo", NPC_INFO, NpcInfo::read);
        server(goldens, "NpcInfoEmptyName", NPC_INFO_EMPTY_NAME, NpcInfo::read);
        server(goldens, "NpcInfoEquippedWithTitle", NPC_INFO_EQUIPPED_WITH_TITLE, NpcInfo::read);
        server(goldens, "NpcInfoEveryComponentFromMobiusLayout", NPC_INFO_EVERY_COMPONENT, NpcInfo::read);
        server(goldens, "NpcInfoSummonInClan", NPC_INFO_SUMMON_IN_CLAN, NpcInfo::read);
        server(goldens, "NpcInfoWithoutVisualState", NPC_INFO_WITHOUT_VISUAL_STATE, NpcInfo::read);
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
        client(goldens, "EnterWorld", ENTER_WORLD, EnterWorld::decode);
        client(goldens, "ExAutoPlaySetting", AUTO_PLAY, ExAutoPlaySetting::decode);
        client(goldens, "ExBrVipProductListReq", ExBrVipProductListReq.INSTANCE, ExBrVipProductListReq::decode);
        client(
                goldens,
                "ExRequestClassChangeVerifying",
                new ExRequestClassChangeVerifying(193),
                ExRequestClassChangeVerifying::decode);
        client(
                goldens,
                "ExSendSelectedQuestZoneID",
                new ExSendSelectedQuestZoneID(-1),
                ExSendSelectedQuestZoneID::decode);
        client(goldens, "ExUnnamed2F5", new ExUnnamed2F5(7), ExUnnamed2F5::decode);
        client(goldens, "ExUnnamed312", ExUnnamed312.INSTANCE, ExUnnamed312::decode);
        client(goldens, "ExUnnamed319", ExUnnamed319.INSTANCE, ExUnnamed319::decode);
        client(goldens, "ExUnnamed329", ExUnnamed329.INSTANCE, ExUnnamed329::decode);
        client(goldens, "ExUnnamed32D", ExUnnamed32D.INSTANCE, ExUnnamed32D::decode);
        client(goldens, "ExUnnamed32F", ExUnnamed32F.INSTANCE, ExUnnamed32F::decode);
        client(goldens, "ExUnnamed331", new ExUnnamed331(1), ExUnnamed331::decode);
        client(
                goldens,
                "ExUnnamed333",
                ExUnnamed333.builder().unknown1(4).unknown2(5).build(),
                ExUnnamed333::decode);
        client(goldens, "ExUnnamed335", new ExUnnamed335(2), ExUnnamed335::decode);
        client(goldens, "ExUnnamed337", new ExUnnamed337(3), ExUnnamed337::decode);
        client(goldens, "ExUnnamed348", ExUnnamed348.INSTANCE, ExUnnamed348::decode);
        client(
                goldens,
                "GameGuardReply",
                new GameGuardReply(pattern(GameGuardReply.REPLY_BYTES, 21)),
                GameGuardReply::decode);
        client(goldens, "Logout", Logout.INSTANCE, Logout::decode);
        client(
                goldens,
                "NetPing",
                app.l2nx.protocol.game.p557.clientpackets.NetPing.builder()
                        .token(0x1234)
                        .unknown1(7)
                        .unknown2(9)
                        .build(),
                app.l2nx.protocol.game.p557.clientpackets.NetPing::decode);
        client(goldens, "ProtocolVersion", PROTOCOL_VERSION, ProtocolVersion::decode);
        client(
                goldens,
                "ProtocolVersionOnly",
                ProtocolVersion.builder().version(557).aacBlock(new byte[0]).build(),
                ProtocolVersion::decode);
        client(goldens, "RequestAdenLabBossInfo", new RequestAdenLabBossInfo(1), RequestAdenLabBossInfo::decode);
        client(
                goldens,
                "RequestAdenLabTranscendentProbability",
                new RequestAdenLabTranscendentProbability(2),
                RequestAdenLabTranscendentProbability::decode);
        client(
                goldens,
                "RequestAutoSoulShot",
                RequestAutoSoulShot.builder().itemId(5789).enable(true).type(2).build(),
                RequestAutoSoulShot::decode);
        client(goldens, "RequestBRVersion", new RequestBRVersion(3), RequestBRVersion::decode);
        client(
                goldens,
                "RequestCreateSlotProbList",
                new RequestCreateSlotProbList(3),
                RequestCreateSlotProbList::decode);
        client(goldens, "RequestExTeleportUI", RequestExTeleportUI.INSTANCE, RequestExTeleportUI::decode);
        client(goldens, "RequestHardWareInfo", HARDWARE_INFO, RequestHardWareInfo::decode);
        client(goldens, "RequestKeyMapping", RequestKeyMapping.INSTANCE, RequestKeyMapping::decode);
        client(goldens, "RequestManorList", RequestManorList.INSTANCE, RequestManorList::decode);
        client(
                goldens,
                "RequestPledgeCrest",
                RequestPledgeCrest.builder().clanId(0x10000010).crestId(0x2001).build(),
                RequestPledgeCrest::decode);
        client(goldens, "RequestPledgeInfo", new RequestPledgeInfo(0x10000010), RequestPledgeInfo::decode);
        client(goldens, "RequestPostItemFee", new RequestPostItemFee(List.of()), RequestPostItemFee::decode);
        client(
                goldens,
                "RequestPostItemFeeItems",
                new RequestPostItemFee(List.of(
                        new RequestPostItemFee.Item(0x10000100, 1L),
                        new RequestPostItemFee.Item(0x10000101, 5_000_000_000L))),
                RequestPostItemFee::decode);
        client(
                goldens,
                "RequestRestartPoint",
                new RequestRestartPoint(RequestRestartPoint.TOWN),
                RequestRestartPoint::decode);
        client(goldens, "RequestSkillCoolTime", RequestSkillCoolTime.INSTANCE, RequestSkillCoolTime::decode);
        client(goldens, "RequestUserBanInfo", new RequestUserBanInfo(12345), RequestUserBanInfo::decode);
        client(goldens, "RequestVipLuckGameInfo", RequestVipLuckGameInfo.INSTANCE, RequestVipLuckGameInfo::decode);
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

    private static final Attack ATTACK = Attack.builder()
            .attackerId(0x10000101)
            .soulshotVisualSubstitute(0)
            .hits(List.of(Attack.Hit.builder()
                    .targetId(0x10000002)
                    .damage(0)
                    .flags(Attack.Hit.MISSED)
                    .grade(1)
                    .build()))
            .x(67369)
            .y(110211)
            .z(-3710)
            .targetX(67440)
            .targetY(110215)
            .targetZ(-3710)
            .build();

    private static final Attack ATTACK_TWO_HITS = Attack.builder()
            .attackerId(0x10000101)
            .soulshotVisualSubstitute(1)
            .hits(List.of(
                    Attack.Hit.builder()
                            .targetId(0x10000002)
                            .damage(120)
                            .flags(Attack.Hit.SHOT_USED)
                            .grade(2)
                            .build(),
                    Attack.Hit.builder()
                            .targetId(0x10000003)
                            .damage(95)
                            .flags(Attack.Hit.CRITICAL | Attack.Hit.SHOT_USED)
                            .grade(2)
                            .build()))
            .x(-71338)
            .y(258271)
            .z(-3104)
            .targetX(-71300)
            .targetY(258300)
            .targetZ(-3104)
            .build();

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

    private static final MagicSkillLaunched MAGIC_SKILL_LAUNCHED = MagicSkillLaunched.builder()
            .castingType(0)
            .objectId(0x10000101)
            .skillId(4072)
            .skillLevel(6)
            .targetIds(List.of(0x10000001, 0x10000101))
            .build();

    private static final NpcInfo NPC_INFO = NpcInfo.builder()
            .objectId(0x10000101)
            .spawnAnimation(0)
            .mask(0xEDBC1CF008L)
            .attackable(true)
            .relations(0L)
            .npcId(20050)
            .position(NpcInfo.Position.builder().x(-54304).y(116288).z(-3136).build())
            .heading(23963)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(333)
                    .castSpeed(330)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(1.0f)
                    .attackSpeed(1.21f)
                    .build())
            .alive(true)
            .running(false)
            .petEvolutionId(0)
            .currentHp(1265L)
            .currentMp(234)
            .maxHp(1265L)
            .maxMp(234)
            .visualState(4)
            .showName(true)
            .abnormalVisualEffects(List.of())
            .build();

    private static final NpcInfo NPC_INFO_EQUIPPED_WITH_TITLE = NpcInfo.builder()
            .objectId(0x10000102)
            .spawnAnimation(0)
            .mask(0xEDFC1CF208L)
            .attackable(false)
            .relations(0L)
            .title("Начальник Стражи")
            .npcId(30332)
            .position(NpcInfo.Position.builder().x(-14368).y(121225).z(-2968).build())
            .heading(15672)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(333)
                    .castSpeed(330)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(1.0f)
                    .attackSpeed(1.21f)
                    .build())
            .equipment(NpcInfo.Equipment.builder()
                    .rightHandId(129)
                    .armorId(0)
                    .leftHandId(102)
                    .build())
            .alive(true)
            .running(false)
            .petEvolutionId(0)
            .currentHp(4229L)
            .currentMp(28731)
            .maxHp(4229L)
            .maxMp(28731)
            .visualState(4)
            .showName(true)
            .abnormalVisualEffects(List.of())
            .build();

    private static final NpcInfo NPC_INFO_SUMMON_IN_CLAN = NpcInfo.builder()
            .objectId(0x10000103)
            .spawnAnimation(0)
            .mask(0xEDFC1CF278L)
            .attackable(false)
            .relations(0L)
            .title("Spectre")
            .npcId(16128)
            .position(NpcInfo.Position.builder().x(148946).y(21121).z(-2054).build())
            .heading(9942)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(972)
                    .castSpeed(961)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(1.4777777f)
                    .attackSpeed(3.5236666f)
                    .build())
            .equipment(NpcInfo.Equipment.builder()
                    .rightHandId(687012)
                    .armorId(0)
                    .leftHandId(0)
                    .build())
            .alive(true)
            .running(true)
            .petEvolutionId(16128)
            .currentHp(16496L)
            .currentMp(5452)
            .maxHp(16496L)
            .maxMp(5515)
            .pvpFlag(0)
            .reputation(0)
            .clan(NpcInfo.Clan.builder()
                    .clanId(0x10000010)
                    .crestId(8193)
                    .largeCrestId(0)
                    .allianceId(0)
                    .allianceCrestId(0)
                    .build())
            .visualState(4)
            .showName(true)
            .abnormalVisualEffects(List.of(440))
            .build();

    private static final NpcInfo NPC_INFO_WITHOUT_VISUAL_STATE = NpcInfo.builder()
            .objectId(0x10000104)
            .spawnAnimation(0)
            .mask(0xEDBC1CF268L)
            .attackable(false)
            .relations(0L)
            .title("Alice")
            .npcId(15608)
            .position(NpcInfo.Position.builder().x(147535).y(22713).z(-1976).build())
            .heading(2683)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(434)
                    .castSpeed(400)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(0.954023f)
                    .attackSpeed(1.4666667f)
                    .build())
            .alive(true)
            .running(true)
            .petEvolutionId(0)
            .currentHp(7363L)
            .currentMp(3874)
            .maxHp(7363L)
            .maxMp(3874)
            .pvpFlag(0)
            .reputation(0)
            .visualState(0)
            .abnormalVisualEffects(List.of())
            .build();

    private static final NpcInfo NPC_INFO_EMPTY_NAME = NpcInfo.builder()
            .objectId(0x10000105)
            .spawnAnimation(0)
            .mask(0xFDBC1CF008L)
            .attackable(false)
            .relations(0L)
            .npcId(18551)
            .position(NpcInfo.Position.builder().x(133693).y(7460).z(-4320).build())
            .heading(59450)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(333)
                    .castSpeed(330)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(1.0f)
                    .attackSpeed(1.21f)
                    .build())
            .alive(true)
            .running(false)
            .petEvolutionId(0)
            .currentHp(4800L)
            .currentMp(2873)
            .maxHp(4800L)
            .maxMp(2873)
            .visualState(4)
            .showName(true)
            .abnormalVisualEffects(List.of())
            .build();

    private static final NpcInfo NPC_INFO_EVERY_COMPONENT = NpcInfo.builder()
            .objectId(0x10000106)
            .spawnAnimation(2)
            .mask(0xFFFFFFFFF8L)
            .attackable(true)
            .relations(0x0102030405060708L)
            .title("Guard")
            .npcId(20050)
            .position(NpcInfo.Position.builder().x(-71338).y(258271).z(-3104).build())
            .heading(16384)
            .vehicleId(0x10000201)
            .attackCastSpeed(NpcInfo.AttackCastSpeed.builder()
                    .attackSpeed(333)
                    .castSpeed(330)
                    .build())
            .speedMultipliers(NpcInfo.SpeedMultipliers.builder()
                    .movement(1.0f)
                    .attackSpeed(1.25f)
                    .build())
            .equipment(NpcInfo.Equipment.builder()
                    .rightHandId(158)
                    .armorId(0)
                    .leftHandId(18)
                    .build())
            .alive(true)
            .running(true)
            .swimOrFly(2)
            .team(1)
            .enchantEffect(3)
            .flying(1)
            .cloneObjectId(0x10000202)
            .petEvolutionId(4)
            .displayEffect(5)
            .transformationId(6)
            .currentHp(5000000000L)
            .currentMp(700)
            .maxHp(6000000000L)
            .maxMp(800)
            .summoned(2)
            .followInfo(NpcInfo.FollowInfo.builder().unknown1(7).unknown2(8).build())
            .name("Grunt")
            .nameNpcStringId(1000001)
            .titleNpcStringId(1000002)
            .pvpFlag(1)
            .reputation(-120)
            .clan(NpcInfo.Clan.builder()
                    .clanId(0x10000010)
                    .crestId(8193)
                    .largeCrestId(8194)
                    .allianceId(0x10000020)
                    .allianceCrestId(8195)
                    .build())
            .visualState(7)
            .showName(true)
            .abnormalVisualEffects(List.of(440, 7))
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
            .extension(pattern(AuthLogin.MAX_EXTENSION, 90))
            .hwid(pattern(AuthLogin.HWID_BYTES, 3))
            .build();

    private static final ProtocolVersion PROTOCOL_VERSION = ProtocolVersion.builder()
            .version(557)
            .unknown1(0)
            .playOk2(2)
            .aacBlock(pattern(ProtocolVersion.AAC_BLOCK_BYTES, 5))
            .build();

    private static final EnterWorld ENTER_WORLD = EnterWorld.builder()
            .tracert(pattern(EnterWorld.TRACERT_BYTES, 11))
            .unknown1(1)
            .unknown2(2)
            .unknown3(3)
            .unknown4(4)
            .unknown5(pattern(EnterWorld.UNKNOWN5_BYTES, 17))
            .unknown6(6)
            .build();

    private static final RequestHardWareInfo HARDWARE_INFO = RequestHardWareInfo.builder()
            .macAddress("SYNTHETIC-ID-0001")
            .windowsPlatformId(2)
            .windowsMajorVersion(10)
            .windowsMinorVersion(0)
            .windowsBuildNumber(19045)
            .directxVersion(12)
            .directxRevision(1)
            .cpuName("Synthetic CPU 8-Core Model")
            .cpuSpeed(3000)
            .cpuCoreCount(8)
            .unknown1(1)
            .unknown2(2)
            .unknown3(3)
            .unknown4(4)
            .unknown5(5)
            .unknown6(6)
            .unknown7(7)
            .unknown8(8)
            .vgaName("Synthetic GPU 4000 Graphics")
            .vgaDriverVersion("10.2.3.4567")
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
