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
package app.l2nx.highfive.skill.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.ClanTeaching;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillLearningSettings;
import app.l2nx.highfive.skill.SkillTaught;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.skill.model.TakenCertificates;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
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
class LearnSkillHandlerTest {
    private static final int SKILL_ID = 370;
    private static final int BOOK_ID = 8;
    private static final int POINTS = 100;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 20, 1_000);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);
    private final Npc trainer = mock(Npc.class);
    private final Clan clan = mock(Clan.class);
    private final ClanTeaching teaching = mock(ClanTeaching.class);
    private final Skill skill = mock(Skill.class);
    private final SkillLearn learn = mock(SkillLearn.class);
    private final SkillLearning learning = mock(SkillLearning.class);
    private final SkillData skills = mock(SkillData.class);
    private final LearnSkillHandler handler = new LearnSkillHandler(learning, skills, teaching);
    private final ChangedSetting<SkillLearningSettings> learningSettings =
            ChangedSetting.of(GameSettings.SKILL_LEARNING, "clan-needs-items=true");

    @BeforeEach
    void faceATrainer() {
        final GameClient client = mock(GameClient.class);
        when(player.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(floodProtectors.admits(PacketLimit.PLAYER_ACTION)).thenReturn(true);
        when(player.getLevel()).thenReturn(76);
        when(player.getSp()).thenReturn((long) POINTS);
        when(player.getClan()).thenReturn(clan);
        when(clan.getReputationScore()).thenReturn(POINTS);
        WorldLoopExtension.runInPass(() -> {
            LearnedSkills.load(player, Map.of());
            items.hold(player.getInventory(), items.template(BOOK_ID), 1);
        });

        when(skill.getId()).thenReturn(SKILL_ID);
        when(skill.getLevel()).thenReturn(1);
        when(skills.getSkill(SKILL_ID, 1)).thenReturn(skill);
        when(learn.getSkillId()).thenReturn(SKILL_ID);
        when(learn.getSkillLevel()).thenReturn(1);
        when(learn.getLevelUpSp()).thenReturn(POINTS);
        when(learn.getCalculatedLevelUpSp(any(), any())).thenReturn(POINTS);
        when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(BOOK_ID, 1)));
        when(learn.getPreReqSkills()).thenReturn(Set.of());
        when(learning.trainerOf(eq(player), any())).thenReturn(trainer);
        when(learning.offered(eq(player), any(), eq(SKILL_ID), eq(1))).thenReturn(learn);
    }

    private boolean isKnown() {
        return WorldLoopExtension.callInPass(() -> Skills.known(player, SKILL_ID)) != null;
    }

    @AfterEach
    void tearDown() {
        learningSettings.close();
        items.close();
    }

    @Nested
    class OfThePlayer {
        @Test
        void handle_shouldTakeThePriceAndTeach_inOneMove() {
            final List<String> actual = new ArrayList<>();
            noteTheBookTaken(actual);
            doAnswer(_ -> actual.add(
                            "sp taken, moving " + WorldPartition.writeBehind().isMoving()))
                    .when(player)
                    .setSp(0);
            doAnswer(_ -> actual.add("skill learned, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(player)
                    .tell(SkillLearned.INSTANCE);

            learn(SkillTreeKind.CLASS, null);

            assertThat(actual)
                    .containsExactly("items taken, moving true", "sp taken, moving true", "skill learned, moving true");
            assertThat(isKnown()).isTrue();
            verify(learning).show(player, SkillTreeKind.CLASS);
        }

        @Test
        void handle_shouldTakeNothing_whenTheSpAreShort() {
            when(player.getSp()).thenReturn(POINTS - 1L);

            learn(SkillTreeKind.CLASS, null);

            assertRefused(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SP_TO_LEARN_THIS_SKILL);
            verify(learning).show(player, SkillTreeKind.CLASS);
        }

        @Test
        void handle_shouldTakeNoSp_whenTheBookIsMissing() {
            when(learn.getRequiredItems()).thenReturn(Set.of(new ItemHolder(BOOK_ID, 2)));

            learn(SkillTreeKind.CLASS, null);

            assertRefused(MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
        }

        /** Some scripts used to do it for their trainers, and one did not. */
        @ParameterizedTest
        @EnumSource(names = {"CLASS", "FISHING", "COLLECT", "TRANSFORM", "TRANSFER"})
        void handle_shouldShowTheListAgain(SkillTreeKind kind) {
            learn(kind, null);

            assertThat(isKnown()).isTrue();
            verify(learning).show(player, kind);
        }

        /** The client takes the SP in the window from the state it has then. */
        @Test
        void handle_shouldSendTheStateAheadOfTheList() {
            final List<String> actual = new ArrayList<>();
            doAnswer(_ -> actual.add("list")).when(learning).show(player, SkillTreeKind.CLASS);

            try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
                replication.when(() -> Replication.sendOwnState(player)).thenAnswer(_ -> actual.add("state"));
                learn(SkillTreeKind.CLASS, null);
            }

            assertThat(actual).containsExactly("state", "list");
        }

        @Test
        void handle_shouldPublishThatTheSkillIsTaught() {
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                learn(SkillTreeKind.CLASS, null);

                events.verify(() -> DomainEvents.publish(new SkillTaught(player, skill)));
            }
        }

        @Test
        void handle_shouldKeepTheSkill_whenItCannotBeTold() {
            doThrow(new IllegalStateException("no mapper")).when(player).tell(SkillLearned.INSTANCE);

            assertThatThrownBy(() -> learn(SkillTreeKind.CLASS, null)).hasStackTraceContaining("no mapper");

            verify(player).setSp(0);
            assertThat(isKnown()).isTrue();
        }

        @ParameterizedTest
        @CsvSource({
            "617, YOU_MUST_LEARN_THE_ONYX_BEAST_SKILL_BEFORE_YOU_CAN_ACQUIRE_FURTHER_SKILLS",
            "257, YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL"
        })
        void handle_shouldTakeNothing_whenAnEarlierSkillIsMissing(int neededSkill, MessageKey reason) {
            when(learn.getPreReqSkills()).thenReturn(Set.of(new SkillHolder(neededSkill, 1)));

            learn(SkillTreeKind.TRANSFORM, null);

            assertRefused(reason);
        }

        @Test
        void handle_shouldTakeNothing_whenThePlayerIsTooYoung() {
            when(learn.getGetLevel()).thenReturn(77);

            learn(SkillTreeKind.CLASS, null);

            assertRefused(MessageKey.YOU_DO_NOT_MEET_THE_SKILL_LEVEL_REQUIREMENTS);
        }
    }

    @Nested
    class Refusal {
        @ParameterizedTest
        @EnumSource(SkillTreeKind.class)
        void handle_shouldTakeNothing_whenNobodyTeachesThePlayerNow(SkillTreeKind kind) {
            when(learning.trainerOf(player, kind)).thenReturn(null);
            when(teaching.isNext(clan, 0, skill)).thenReturn(true);

            learn(kind, subunitOf(kind));

            assertNothingTaken();
        }

        @ParameterizedTest
        @EnumSource(SkillTreeKind.class)
        void handle_shouldTakeNothingAndAnswer_whenTheSkillIsNotOfferedNow(SkillTreeKind kind) {
            when(learning.offered(player, kind, SKILL_ID, 1)).thenReturn(null);

            learn(kind, subunitOf(kind));

            assertRefused(MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
        }

        @Test
        void handle_shouldTakeNothing_whenThePlayerIsTransformed() {
            WorldLoopExtension.runInPass(() -> Shapes.set(player, mock(Transform.class)));

            learn(SkillTreeKind.CLASS, null);

            verify(player).tell(ActionCancelled.INSTANCE);
            assertNothingTaken();
        }

        @Test
        void handle_shouldAnswer_whenThePlayerAsksTooFast() {
            when(floodProtectors.admits(PacketLimit.PLAYER_ACTION)).thenReturn(false);

            learn(SkillTreeKind.CLASS, null);

            verify(player).tell(ActionCancelled.INSTANCE);
            assertNothingTaken();
        }

        private Integer subunitOf(SkillTreeKind kind) {
            return kind == SkillTreeKind.SUBPLEDGE ? 0 : null;
        }
    }

    @Nested
    class OfTheClan {
        @Test
        void handle_shouldTakeItemsAndReputationAndTeachTheClan_inOneMove() {
            final List<String> actual = new ArrayList<>();
            noteTheBookTaken(actual);
            doAnswer(_ -> actual.add("reputation taken, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(clan)
                    .takeReputationScore(POINTS);
            doAnswer(_ -> actual.add("skill learned, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(teaching)
                    .teach(clan, null, skill);

            learn(SkillTreeKind.PLEDGE, null);

            assertThat(actual)
                    .containsExactly(
                            "items taken, moving true", "reputation taken, moving true", "skill learned, moving true");
            verify(learning).show(player, SkillTreeKind.PLEDGE);
        }

        @Test
        void handle_shouldTakeNothing_whenTheReputationIsShort() {
            when(clan.getReputationScore()).thenReturn(POINTS - 1);

            learn(SkillTreeKind.PLEDGE, null);

            assertRefused(
                    MessageKey
                            .THE_ATTEMPT_TO_ACQUIRE_THE_SKILL_HAS_FAILED_BECAUSE_OF_AN_INSUFFICIENT_CLAN_REPUTATION_SCORE);
        }

        /** The leader has the squad skills of the main clan, and another subunit may still need the same one. */
        @Test
        void handle_shouldTeachASubunit_whatTheLeaderAlreadyKnows() {
            when(player.getSkillLevel(SKILL_ID)).thenReturn(1);
            when(teaching.isNext(clan, 100, skill)).thenReturn(true);

            learn(SkillTreeKind.SUBPLEDGE, 100);

            verify(teaching).teach(clan, 100, skill);
            verify(learning).show(player, SkillTreeKind.SUBPLEDGE);
        }

        @Test
        void handle_shouldTakeNothing_whenTheSubunitHasTheSkillOrIsNone() {
            learn(SkillTreeKind.SUBPLEDGE, 100);

            assertRefused(MessageKey.THIS_SQUAD_SKILL_HAS_ALREADY_BEEN_ACQUIRED);
        }
    }

    @Nested
    class OfACertificate {
        private static final Certificate CERTIFICATE = new Certificate(65, 1);

        private final UUID bookId = UUID.randomUUID();
        private MockedStatic<IdManager> ids;

        @BeforeEach
        void holdACertificate() {
            final int book = WorldLoopExtension.callInPass(
                    () -> player.getInventory().getItemByItemId(BOOK_ID).getObjectId());
            final IdManager manager = mock(IdManager.class);
            when(manager.findHandle(bookId)).thenReturn(OptionalInt.of(book));
            ids = mockStatic(IdManager.class);
            ids.when(IdManager::getInstance).thenReturn(manager);
            when(learn.getLevelUpSp()).thenReturn(0);
        }

        @AfterEach
        void restore() {
            ids.close();
        }

        @Test
        void handle_shouldTeachTheSkillOfTheBook_andNoteItInItsPlace() {
            hold(new CertificateProof.Book(bookId));
            final List<CertificateProof> noted = new ArrayList<>();
            doAnswer(_ -> noted.add(Certificates.of(player).get(CERTIFICATE)))
                    .when(player)
                    .tell(SkillLearned.INSTANCE);

            learn(SkillTreeKind.SUBCLASS, null);

            assertThat(noted)
                    .as("noted before anything is told")
                    .containsExactly(new CertificateProof.Taught(SKILL_ID));
            assertThat(isKnown()).isTrue();
            verify(learning).show(player, SkillTreeKind.SUBCLASS);
        }

        @Test
        void handle_shouldTakeNothing_whenTheCertificateIsUsed() {
            hold(new CertificateProof.Taught(641));

            learn(SkillTreeKind.SUBCLASS, null);

            assertRefused(MessageKey.YOU_DO_NOT_HAVE_THE_NECESSARY_MATERIALS_OR_PREREQUISITES_TO_LEARN_THIS_SKILL);
        }

        private void hold(CertificateProof proof) {
            WorldLoopExtension.runInPass(
                    () -> TakenCertificates.KEY.attach(player, TakenCertificates.NONE.with(CERTIFICATE, proof)));
        }
    }

    private void learn(SkillTreeKind kind, Integer subunit) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, new LearnSkill(kind, SKILL_ID, 1, subunit)));
    }

    private void noteTheBookTaken(List<String> notes) {
        final PlayerInventory bag = spy(player.getInventory());
        when(player.getInventory()).thenReturn(bag);
        doAnswer(call -> {
                    notes.add("items taken, moving "
                            + WorldPartition.writeBehind().isMoving());
                    return call.callRealMethod();
                })
                .when(bag)
                .destroyItem(any(), any(Item.class), eq(1L), eq(player), eq(trainer));
    }

    private void assertRefused(MessageKey reason) {
        verify(player).tell(reason);
        verify(player).tell(ActionCancelled.INSTANCE);
        assertNothingTaken();
    }

    private void assertNothingTaken() {
        assertThat(WorldLoopExtension.<Long>callInPass(
                        () -> player.getInventory().getInventoryItemCount(BOOK_ID, -1)))
                .isEqualTo(1);
        verify(player, never()).setSp(anyLong());
        assertThat(isKnown()).isFalse();
        verify(clan, never()).takeReputationScore(anyInt());
        verify(teaching, never()).teach(any(), any(), any());
    }
}
