/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.view.MountChanged;
import app.l2nx.highfive.character.view.TitleChanged;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import app.l2nx.highfive.replication.view.NpcStateChanged;
import app.l2nx.highfive.skill.view.HpRecoveryShown;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * One event in the bytes of either client. Those of High Five are what its packets were before they became events; for the
 * other one the fields are taken to be the same, and no real client has confirmed it.
 */
class BothClientsTest {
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
}
