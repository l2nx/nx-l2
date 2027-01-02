/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.SocialClass;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown.Offer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SKILL_LEARNING")
class SkillLearningTest {
    private static final int SKILL_ID = 257;

    private final Player player = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final Npc trainer = mock(Npc.class);
    private final NpcTemplate template = mock(NpcTemplate.class);
    private final SkillLearn learn = mock(SkillLearn.class);
    private final SkillTreeData trees = mock(SkillTreeData.class);
    private final SkillData skills = mock(SkillData.class);
    private final QuestsDone quests = mock(QuestsDone.class);
    private final SkillLearning learning = new SkillLearning(skills, quests);
    private final ChangedSetting<SkillLearningSettings> configured =
            ChangedSetting.of(GameSettings.SKILL_LEARNING, "transformations-without-quest=false");
    private MockedStatic<NpcServices> services;
    private MockedStatic<SkillTreeData> treeBridge;

    @BeforeEach
    void leadAClanAtATrainer() {
        services = mockStatic(NpcServices.class);
        services.when(() -> NpcServices.admits(any(), any())).thenReturn(true);
        services.when(() -> NpcServices.npcOf(any(), any())).thenReturn(trainer);
        treeBridge = mockStatic(SkillTreeData.class);
        treeBridge.when(SkillTreeData::getInstance).thenReturn(trees);
        when(trainer.getTemplate()).thenReturn(template);
        when(template.canTeach(PlayerClass.DUELIST)).thenReturn(true);
        when(player.getPlayerClass()).thenReturn(PlayerClass.DUELIST);
        when(player.isClanLeader()).thenReturn(true);
        when(player.getClan()).thenReturn(clan);
        when(clan.getCastleId()).thenReturn(1);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        when(learn.getSkillId()).thenReturn(SKILL_ID);
        when(learn.getSkillLevel()).thenReturn(2);
        when(learn.getGetLevel()).thenReturn(20);
        when(learn.getLevelUpSp()).thenReturn(3_700);
        when(learn.getCalculatedLevelUpSp(PlayerClass.DUELIST, PlayerClass.DUELIST))
                .thenReturn(7_400);
        when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(8, 1)));
        when(learn.getSocialClass()).thenReturn(SocialClass.KNIGHT);
    }

    @AfterEach
    void restore() {
        treeBridge.close();
        services.close();
        configured.close();
    }

    private Npc trainerOf(SkillTreeKind kind) {
        return WorldLoopExtension.callInPass(() -> learning.trainerOf(player, kind));
    }

    private void show(SkillTreeKind kind) {
        WorldLoopExtension.runInPass(() -> learning.show(player, kind));
    }

    private LearnPrice price(SkillTreeKind kind) {
        return WorldLoopExtension.callInPass(() -> LearnPrice.of(player, kind, learn));
    }

    @Nested
    class Trainer {
        @Test
        void trainerOf_shouldAnswer_whenNoNpcServesThePlayer() {
            services.when(() -> NpcServices.admits(any(), any())).thenReturn(false);

            assertThat(trainerOf(SkillTreeKind.CLASS)).isNull();

            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @Test
        void trainerOf_shouldAskWhetherTheTrainerTeachesTheClassNow() {
            assertThat(trainerOf(SkillTreeKind.CLASS)).isSameAs(trainer);

            WorldLoopExtension.runInPass(() -> learning.openClass(player, PlayerClass.ARCHMAGE, trainer));

            assertThat(trainerOf(SkillTreeKind.CLASS)).isNull();
            verify(player).tell(ActionCancelled.INSTANCE);
        }

        @ParameterizedTest
        @EnumSource(names = {"PLEDGE", "SUBPLEDGE"})
        void trainerOf_shouldTeachTheClan_onlyForItsLeader(SkillTreeKind kind) {
            assertThat(trainerOf(kind)).isSameAs(trainer);

            when(player.isClanLeader()).thenReturn(false);

            assertRefused(kind, MessageKey.ONLY_THE_CLAN_LEADER_IS_ENABLED);
        }

        @Test
        void trainerOf_shouldTeachSquads_onlyWithACastleOrAFort() {
            when(clan.getCastleId()).thenReturn(0);
            when(clan.getFortId()).thenReturn(101);
            assertThat(trainerOf(SkillTreeKind.SUBPLEDGE)).isSameAs(trainer);

            when(clan.getFortId()).thenReturn(0);

            assertRefused(SkillTreeKind.SUBPLEDGE, MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        }

        @ParameterizedTest
        @EnumSource(names = {"TRANSFORM", "SUBCLASS"})
        void trainerOf_shouldTeachNeitherTransformationsNorCertificateSkills_beforeTheQuest(SkillTreeKind kind) {
            assertRefused(kind, MessageKey.YOU_HAVE_NOT_COMPLETED_THE_NECESSARY_QUEST_FOR_SKILL_ACQUISITION);
        }

        @Test
        void trainerOf_shouldTeachTransformations_afterTheQuest() {
            when(quests.isCompleted(player, "Q00136_MoreThanMeetsTheEye")).thenReturn(true);

            assertThat(trainerOf(SkillTreeKind.TRANSFORM)).isSameAs(trainer);
        }

        @Test
        void trainerOf_shouldTeachNoCertificateSkill_inASubclass() {
            WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));

            assertRefused(
                    SkillTreeKind.SUBCLASS,
                    MessageKey
                            .THIS_SKILL_CANNOT_BE_LEARNED_WHILE_IN_THE_SUB_CLASS_STATE_PLEASE_TRY_AGAIN_AFTER_CHANGING_TO_THE_MAIN_CLASS);
        }

        private void assertRefused(SkillTreeKind kind, MessageKey reason) {
            assertThat(trainerOf(kind)).isNull();
            verify(player).tell(MessageShown.of(reason));
            verify(player).tell(ActionCancelled.INSTANCE);
        }
    }

    @Nested
    class Offered {
        @Test
        void offered_shouldBeOnlyWhatATrainerOffersNow() {
            when(trees.getSkillLearn(any(), anyInt(), anyInt(), any())).thenReturn(learn);

            assertThat(learning.offered(player, SkillTreeKind.CLASS, SKILL_ID, 2))
                    .isNull();

            when(trees.findOffered(SkillTreeKind.CLASS, SKILL_ID, 2, player)).thenReturn(learn);

            assertThat(learning.offered(player, SkillTreeKind.CLASS, SKILL_ID, 2))
                    .isSameAs(learn);
        }
    }

    @Nested
    class Transfer {
        @Test
        void transferSkills_shouldBeNone_forAClassWithoutATree() {
            when(trees.getTransferSkillTree(PlayerClass.HIEROPHANT)).thenReturn(null);

            assertThat(learning.transferSkills(PlayerClass.HIEROPHANT)).isEmpty();
        }
    }

    @Nested
    class Price {
        @ParameterizedTest
        @EnumSource(SkillTreeKind.class)
        void show_shouldNameThePriceThatIsPaid(SkillTreeKind kind) {
            when(trees.getOffered(kind, player)).thenReturn(List.of(learn));

            show(kind);

            final int expected = kind == SkillTreeKind.CLASS ? 7_400 : 3_700;
            assertThat(price(kind).points()).isEqualTo(expected);
            verify(player)
                    .tell(new SkillsToLearnShown(
                            kind,
                            List.of(Offer.builder()
                                    .skillId(SKILL_ID)
                                    .level(2)
                                    .points(expected)
                                    .characterLevel(20)
                                    .condition(conditionOf(kind))
                                    .build())));
        }

        private static int conditionOf(SkillTreeKind kind) {
            return switch (kind) {
                case PLEDGE -> SocialClass.KNIGHT.ordinal();
                case FISHING, COLLECT -> 1;
                case CLASS, SUBPLEDGE, TRANSFORM, TRANSFER, SUBCLASS -> 0;
            };
        }

        @Test
        void of_shouldAskForNoItems_whenTheServerNeedsNone() {
            configured.to("clan-needs-items=false", "divine-inspiration-needs-book=false");

            assertThat(price(SkillTreeKind.PLEDGE).items()).isEmpty();
            assertThat(price(SkillTreeKind.CLASS).items()).hasSize(1);

            when(learn.getSkillId()).thenReturn(CommonSkill.DIVINE_INSPIRATION.getId());

            assertThat(price(SkillTreeKind.CLASS).items()).isEmpty();
        }
    }

    @Nested
    class NothingToLearn {
        @ParameterizedTest(name = "clan level {0}: come back at {1}")
        @CsvSource({"0, 5", "4, 5", "5, 6", "7, 8"})
        void show_shouldTellTheClanWhenThereIsMore(int level, int expected) {
            when(clan.getLevel()).thenReturn(level);

            show(SkillTreeKind.PLEDGE);

            verify(player).tell(comeBackAt(expected));
        }

        @Test
        void show_shouldTellThePlayerWhenThereIsMore() {
            when(trees.getCompleteClassSkillTree(PlayerClass.DUELIST)).thenReturn(Map.of(1, learn));
            when(trees.getMinLevelForNewSkill(any(), any())).thenReturn(77);

            show(SkillTreeKind.CLASS);

            verify(player).tell(comeBackAt(77));
        }

        @ParameterizedTest
        @EnumSource(names = {"SUBPLEDGE", "TRANSFER", "SUBCLASS"})
        void show_shouldSayThereIsNothingElse(SkillTreeKind kind) {
            show(kind);

            verify(player).tell(MessageKey.THERE_ARE_NO_OTHER_SKILLS_TO_LEARN);
        }

        private static MessageShown comeBackAt(int level) {
            return MessageShown.builder(
                            MessageKey
                                    .YOU_DO_NOT_HAVE_ANY_FURTHER_SKILLS_TO_LEARN_COME_BACK_WHEN_YOU_HAVE_REACHED_LEVEL_S1)
                    .number(level)
                    .build();
        }
    }
}
