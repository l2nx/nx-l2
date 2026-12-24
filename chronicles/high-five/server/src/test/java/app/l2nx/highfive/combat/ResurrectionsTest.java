/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ResurrectionsTest {
    private final Player player = WorldTestObjects.player(1);
    private final Player healer = WorldTestObjects.player(2);
    private final Summon pet = mock(Summon.class);

    @BeforeEach
    void aDeadPlayerWithADeadPet() {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Healer");
        when(healer.getAppearance()).thenReturn(appearance);
        when(player.isDead()).thenReturn(true);
        when(player.hasPet()).thenReturn(true);
        when(player.getSummon()).thenReturn(pet);
        when(pet.isDead()).thenReturn(true);
    }

    @Test
    void offer_shouldRaiseThePlayer_onlyAfterAYes() {
        offer(false);
        verify(player, never()).doRevive(anyDouble());

        answer(1, true);
        answer(1, true);

        verify(player).doRevive(100);
    }

    @Test
    void offer_shouldRaiseThePet_whenItIsForThePet() {
        offer(true);

        answer(1, true);

        verify(pet).doRevive(100);
        verify(player, never()).doRevive(anyDouble());
    }

    @Test
    void offer_shouldKeepTheLossOfExperience_whenTheSkillGivesNoneBack() {
        WorldLoopExtension.runInPass(() -> Resurrections.offer(player, healer, false, 0));

        answer(1, true);

        verify(player).doRevive();
    }

    @Test
    void offer_shouldBeOpenAgain_afterANo() {
        offer(false);
        answer(1, false);

        offer(false);
        answer(2, true);

        verify(player).doRevive(100);
        verify(healer, never()).tell(any(MessageKey.class));
    }

    @Test
    void offer_shouldTellTheSecondHealer_whileAnotherOneIsOpen() {
        offer(false);

        offer(false);
        offer(true);

        verify(healer).tell(MessageKey.RESURRECTION_HAS_ALREADY_BEEN_PROPOSED);
        verify(healer).tell(MessageKey.A_PET_CANNOT_BE_RESURRECTED_WHILE_IT_S_OWNER_IS_IN_THE_PROCESS_OF_RESURRECTING);
    }

    @Test
    void offer_shouldBePossibleAgain_whenTheWindowOfTheCharmHasClosed() {
        WorldLoopExtension.runInPass(() -> Resurrections.takeCharm(player));
        offer(false);
        WorldLoopExtension.passAfter(Duration.ofSeconds(66));
        WorldLoopExtension.runInPass(() -> Resurrections.spendCharm(player));

        offer(false);
        answer(1, true);
        verify(player, never()).doRevive(anyDouble());
        answer(2, true);

        verify(player).doRevive(100);
        verify(healer, never()).tell(any(MessageKey.class));
    }

    @Test
    void offer_shouldBePossibleForThePlayer_whenThePetOfAnEarlierOneIsGone() {
        offer(true);
        when(player.hasPet()).thenReturn(false);

        offer(false);
        answer(2, true);

        verify(player).doRevive(100);
    }

    @Test
    void withdraw_shouldMakeAnAnswerWorthNothing() {
        offer(false);

        WorldLoopExtension.runInPass(() -> Resurrections.withdraw(player));
        answer(1, true);

        verify(player, never()).doRevive(anyDouble());
        assertThat(WorldLoopExtension.callInPass(() -> Resurrections.isOffered(player)))
                .isFalse();
    }

    @Test
    void answer_shouldRaiseNobody_whenThePlayerIsAliveAlready() {
        offer(false);
        when(player.isDead()).thenReturn(false);

        answer(1, true);

        verify(player, never()).doRevive(anyDouble());
    }

    private void offer(boolean forThePet) {
        WorldLoopExtension.runInPass(() -> Resurrections.offer(player, healer, forThePet, 100));
    }

    private void answer(int number, boolean yes) {
        WorldLoopExtension.runInPass(() -> Questions.answer(player, number, yes));
    }
}
