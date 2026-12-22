/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.ClanSkillsShown.ClanSkill;
import app.l2nx.highfive.skill.view.ClanSkillsShown.SquadSkill;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillToLearnShown.RequiredItem;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown.Offer;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SkillLearningMappersTest {
    private static final Offer OFFER = Offer.builder()
            .skillId(370)
            .level(2)
            .points(1500)
            .characterLevel(5)
            .condition(4)
            .build();

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldHaveTheLayoutOfTheClient(ViewEvent event, String expected) {
        assertThat(frame(event)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldHaveTheLayoutOfTheClient() {
        final String offer = "72010000" + "02000000" + "02000000" + "dc050000" + "04000000";
        return Stream.of(
                arguments(
                        new SkillsToLearnShown(SkillTreeKind.PLEDGE, List.of(OFFER)),
                        "90" + "02000000" + "01000000" + offer),
                arguments(
                        new SkillsToLearnShown(SkillTreeKind.SUBPLEDGE, List.of(OFFER)),
                        "90" + "03000000" + "01000000" + offer + "00000000"),
                arguments(
                        SkillToLearnShown.builder()
                                .kind(SkillTreeKind.PLEDGE)
                                .skillId(370)
                                .level(2)
                                .points(1500)
                                .items(List.of(new RequiredItem(8, 3)))
                                .build(),
                        "91" + "72010000" + "02000000" + "dc050000" + "02000000" + "01000000" + "63000000" + "08000000"
                                + "0300000000000000" + "32000000"),
                arguments(SkillLearned.INSTANCE, "94"),
                arguments(
                        new ClanSkillsShown(List.of(new ClanSkill(370, 2)), List.of(new SquadSkill(100, 611, 1))),
                        "fe" + "3a00" + "01000000" + "01000000" + "72010000" + "02000000" + "64000000" + "63020000"
                                + "01000000"),
                arguments(
                        StorageLimitsShown.builder()
                                .bag(1)
                                .warehouse(2)
                                .clanWarehouse(3)
                                .sellStore(4)
                                .buyStore(5)
                                .dwarvenRecipes(6)
                                .commonRecipes(7)
                                .bagFromSkills(8)
                                .questItems(9)
                                .build(),
                        "fe" + "2f00" + "01000000" + "02000000" + "03000000" + "04000000" + "05000000" + "06000000"
                                + "07000000" + "08000000" + "09000000"));
    }

    private static String frame(ViewEvent event) {
        final ByteBuf frame = new P267Mappers(
                        List.of(), List.of(new SkillMappers(), new InventoryMappers(mock(ItemData.class))))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
