/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p557.P557SkillTrees;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.ClanSkillsShown.ClanSkill;
import app.l2nx.highfive.skill.view.ClanSkillsShown.SquadSkill;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillToLearnShown.RequiredItem;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown.Offer;
import app.l2nx.protocol.game.p557.wire.SAcquireSkillDone;
import app.l2nx.protocol.game.p557.wire.SAcquireSkillInfo;
import app.l2nx.protocol.game.p557.wire.SExAcquirableSkillListByClass;
import app.l2nx.protocol.game.p557.wire.SExPledgeSkillList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SkillLearningMappersTest {
    private final SkillData skills = mock(SkillData.class);

    @Test
    void offers_shouldComeByTheLevelTheyAreTaughtFrom() {
        final Offer late = Offer.builder()
                .skillId(1)
                .level(3)
                .points(10)
                .characterLevel(40)
                .build();
        final Offer early =
                late.toBuilder().skillId(2).characterLevel(20).condition(1).build();

        assertThat(packet(new SkillsToLearnShown(SkillTreeKind.SUBPLEDGE, List.of(late, early))))
                .isEqualTo(new SExAcquirableSkillListByClass(
                        3,
                        true,
                        List.of(
                                SExAcquirableSkillListByClass.Offer.builder()
                                        .skillId(2)
                                        .level(3)
                                        .points(10)
                                        .characterLevel(20)
                                        .condition(1)
                                        .build(),
                                SExAcquirableSkillListByClass.Offer.builder()
                                        .skillId(1)
                                        .level(3)
                                        .points(10)
                                        .characterLevel(40)
                                        .build())));
    }

    @Test
    void skillToLearn_shouldNameItsPrice() {
        assertThat(packet(SkillToLearnShown.builder()
                        .kind(SkillTreeKind.CLASS)
                        .skillId(257)
                        .level(2)
                        .points(3_700)
                        .items(List.of(new RequiredItem(8, 3)))
                        .build()))
                .isEqualTo(SAcquireSkillInfo.builder()
                        .kind(0)
                        .skillId(257)
                        .level(2)
                        .points(3_700)
                        .items(List.of(new SAcquireSkillInfo.Item(8, 3)))
                        .build());
        assertThat(packet(SkillLearned.INSTANCE)).isEqualTo(new SAcquireSkillDone());
    }

    @Test
    void trees_shouldHaveTheNumbersOfThisClient() {
        assertThat(P557SkillTrees.numberOf(SkillTreeKind.FISHING)).isEqualTo(10);
        assertThat(SkillTreeKind.values())
                .allSatisfy(kind -> assertThat(P557SkillTrees.kindOf(P557SkillTrees.numberOf(kind)))
                        .isEqualTo(kind));
        assertThat(packet(new SkillsToLearnShown(SkillTreeKind.FISHING, List.of())))
                .isEqualTo(new SExAcquirableSkillListByClass(10, false, List.of()));
        assertThat(packet(SkillToLearnShown.builder()
                        .kind(SkillTreeKind.FISHING)
                        .items(List.of())
                        .build()))
                .isEqualTo(SAcquireSkillInfo.builder().kind(10).items(List.of()).build());
    }

    @Test
    void clanSkills_shouldSplitTheEnchantOffTheLevel() {
        when(skills.getMaxLevel(370)).thenReturn(3);

        assertThat(packet(new ClanSkillsShown(List.of(new ClanSkill(370, 102)), List.of(new SquadSkill(100, 611, 1)))))
                .isEqualTo(new SExPledgeSkillList(
                        List.of(new SExPledgeSkillList.Skill(370, 3, 1002)),
                        List.of(new SExPledgeSkillList.SubunitSkill(100, new SExPledgeSkillList.Skill(611, 1, 0)))));
    }

    private Object packet(ViewEvent event) {
        return Rows.packet(new SkillMappers(skills).rows(), event);
    }
}
