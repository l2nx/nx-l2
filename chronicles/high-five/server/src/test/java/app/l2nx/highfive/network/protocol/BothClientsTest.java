/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.view.DiceRolled;
import app.l2nx.highfive.character.view.MountChanged;
import app.l2nx.highfive.character.view.TitleChanged;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.inventory.command.CrystallizeItem;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.view.CalculatorShown;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.highfive.pet.command.NamePet;
import app.l2nx.highfive.pet.view.ServitorTimeShown;
import app.l2nx.highfive.pet.view.SummonWindowShown;
import app.l2nx.highfive.quest.command.PressTutorialMark;
import app.l2nx.highfive.quest.command.ReportTutorialEvent;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.shop.command.TryOnItems;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.shop.view.TryOnOffersShown;
import app.l2nx.highfive.skill.view.HpRecoveryShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * One event in the bytes of either client. Those of High Five are what its packets were before they became events; for the
 * other one the fields are taken to be the same, and no real client has confirmed it.
 */
class BothClientsTest {
    private static final GameProtocolAdapter P267 = new P267Adapter(new P267Mappers(List.of()));
    private static final GameProtocolAdapter P557 = new P557Adapter(new P557Mappers(List.of()));
    private static final int PLAYER = 0x10000001;

    private static Arguments row(String name, ViewEvent event, String p267, String p557) {
        return Arguments.of(name, event, p267, p557);
    }

    private static MountChanged mount(MountType type, int npcId) {
        return MountChanged.builder()
                .handle(PLAYER)
                .mount(type)
                .npcId(npcId)
                .x(1)
                .y(-2)
                .z(3)
                .build();
    }

    static Stream<Arguments> events() {
        return Stream.of(
                row(
                        "a title",
                        new TitleChanged(PLAYER, "Ai"),
                        "cc 01000010 4100 6900 0000",
                        "cc 01000010 4100 6900 0000"),
                row("no title", new TitleChanged(PLAYER, null), "cc 01000010 0000", "cc 01000010 0000"),
                row(
                        "mounts a strider",
                        mount(MountType.STRIDER, 12_526),
                        "8c 01000010 01000000 01000000 2e730f00 01000000 feffffff 03000000",
                        "8c 01000010 01000000 01000000 2e730f00 01000000 feffffff 03000000"),
                row(
                        "on foot again",
                        mount(MountType.NONE, 0),
                        "8c 01000010 00000000 00000000 40420f00 01000000 feffffff 03000000",
                        "8c 01000010 00000000 00000000 40420f00 01000000 feffffff 03000000"),
                row(
                        "the state of an NPC",
                        new NpcStateChanged(PLAYER, 100),
                        "fe be00 01000010 64000000",
                        "fe c200 01000010 64000000"),
                row("what the tutorial waits for", new TutorialEventsAwaited(1), "a8 01000000", "a8 01000000"),
                row(
                        "a dice",
                        DiceRolled.builder()
                                .handle(PLAYER)
                                .itemTemplateId(4_625)
                                .number(6)
                                .x(1)
                                .y(-2)
                                .z(3)
                                .build(),
                        "da 01000010 11120000 06000000 01000000 feffffff 03000000",
                        "da 01000010 11120000 06000000 01000000 feffffff 03000000"),
                row("a calculator", new CalculatorShown(4_393), "e2 29110000", "e2 29110000"),
                row(
                        "what may be tried on",
                        TryOnOffersShown.builder()
                                .listId(3_000_100)
                                .adena(1_000)
                                .price(10)
                                .itemTemplateIds(List.of(68))
                                .build(),
                        "f5 c0130000 e803000000000000 24c72d00 0100 44000000 0000 8000 0a00000000000000",
                        "f5 c0130000 e803000000000000 24c72d00 0100 44000000 0000 8000 0a00000000000000"),
                row(
                        "a sword tried on",
                        new TriedOnShown(Map.of(Inventory.PAPERDOLL_RHAND, 68)),
                        "f6 19000000" + " 00000000".repeat(7) + " 44000000" + " 00000000".repeat(6) + " 44000000"
                                + " 00000000".repeat(4),
                        "f6 19000000" + " 00000000".repeat(7) + " 44000000" + " 00000000".repeat(6) + " 44000000"
                                + " 00000000".repeat(4)),
                row("the window of a servitor", new SummonWindowShown(false), "b1 01000000", "b1 01000000"),
                row("the window of a pet", new SummonWindowShown(true), "b1 02000000", "b1 02000000"),
                row(
                        "the time of a servitor",
                        new ServitorTimeShown(1_200_000, 600_000),
                        "d1 804f1200 c0270900",
                        "d1 804f1200 c0270900"),
                row(
                        "a potion gives HP back",
                        HpRecoveryShown.builder()
                                .seconds(15)
                                .interval(3)
                                .power(24)
                                .build(),
                        "fe 0100 01000000 0f000000 03000000 0000000000003840",
                        "fe 0100 01000000 0f000000 03000000 0000000000003840"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("events")
    void frames_shouldBeThoseOfEachClient(String name, ViewEvent event, String p267, String p557) {
        assertThat(P267Frames.of(event)).isEqualTo(p267.replace(" ", ""));
        assertThat(P557Frames.of(event)).isEqualTo(p557.replace(" ", ""));
    }

    static Stream<Arguments> commands() {
        return Stream.of(
                Arguments.of(new NamePet("Ai"), "93 4100 6900 0000", "93 4100 6900 0000"),
                Arguments.of(
                        new TryOnItems(5, List.of(68, 69)),
                        "c7 c0130000 05000000 02000000 44000000 45000000",
                        "c7 c0130000 05000000 02000000 44000000 45000000"),
                Arguments.of(new PressTutorialMark(7), "87 07000000", "87 07000000"),
                Arguments.of(new ReportTutorialEvent(2), "88 02000000", "88 02000000"),
                Arguments.of(
                        new CrystallizeItem(5, 1), "2f 05000000 0100000000000000", "2f 05000000 0100000000000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commands")
    void decode_shouldGiveTheCommand_fromThePacketOfEachClient(Command command, String p267, String p557) {
        assertThat(decoded(P267, p267)).isEqualTo(command);
        assertThat(decoded(P557, p557)).isEqualTo(command);
    }

    private static Object decoded(GameProtocolAdapter adapter, String packet) {
        final ByteBuf frame = Unpooled.wrappedBuffer(HexFormat.of().parseHex(packet.replace(" ", "")));
        return adapter.lookup(frame).decoder().decode(frame, null);
    }
}
