/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.StoredServitors;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharSummonTableTest {
    private static final int OWNER = 268_480_001;
    private static final long SAVED_AT = 9_000_000_000L;

    @Nested
    class ToStoredEffect {
        @Test
        void toStoredEffect_shouldReadTheAnchorsAgainstThePetSaveTime() {
            final Optional<StoredEffect> actual = WorldLoopExtension.callInPass(
                    () -> CharSummonTable.toStoredEffect(row(SAVED_AT + 52_700L, SAVED_AT - 7_300L), SAVED_AT, OWNER));

            assertThat(actual)
                    .contains(StoredEffect.builder()
                            .remainingMillis(52_700L)
                            .tickPhaseMillis(7_300)
                            .build());
        }

        @Test
        void toStoredEffect_shouldHaveNoRemaining_whenEffectHasNoDuration() {
            final Optional<StoredEffect> actual = WorldLoopExtension.callInPass(
                    () -> CharSummonTable.toStoredEffect(row(null, SAVED_AT - 4_000L), SAVED_AT, OWNER));

            assertThat(actual)
                    .contains(StoredEffect.builder().tickPhaseMillis(4_000).build());
        }

        @ParameterizedTest(name = "endsAt=savedAt{0}, tickOrigin=savedAt{1}")
        @CsvSource({"+0, +0", "-1, +0", "+1000, +1"})
        void toStoredEffect_shouldSkipRow_whenItBreaksTheInvariants(long endsAfterSave, long tickOriginAfterSave) {
            final Optional<StoredEffect> actual = WorldLoopExtension.callInPass(() -> CharSummonTable.toStoredEffect(
                    row(SAVED_AT + endsAfterSave, SAVED_AT + tickOriginAfterSave), SAVED_AT, OWNER));

            assertThat(actual).isEmpty();
        }
    }

    @Nested
    class SaveSummon {
        private final Player owner = mock(Player.class);
        private final CharSummonTable table =
                new CharSummonTable(mock(PetRepository.class), mock(CharacterSummonRepository.class));

        @ParameterizedTest(name = "servitor {0}, then servitor {1}")
        @CsvSource({"1128, 1129", "1129, 1129"})
        void saveSummon_shouldStoreTheLastServitorAlone(int before, int last) {
            when(owner.getObjectId()).thenReturn(OWNER);
            final Servitor first = servitor(before, 900);
            final Servitor second = servitor(last, 300);

            final List<CharacterSummon> actual = WorldLoopExtension.callInPass(() -> {
                table.saveSummon(first);
                table.saveSummon(second);
                return StoredServitors.rowsOf(owner);
            });

            assertThat(actual)
                    .extracting(row -> row.id().summonSkillId(), CharacterSummon::currentHp)
                    .containsExactly(tuple(last, 300));
        }

        @Test
        void petThatReturns_shouldLeaveNoServitorToReturnInItsPlace() {
            when(owner.getObjectId()).thenReturn(OWNER);
            final Servitor missed = servitor(1128, 900);

            WorldLoopExtension.runInPass(() -> {
                table.saveSummon(missed);
                table.setPetRestored(owner, 7, true);

                assertThat(table.hasPet(OWNER)).isTrue();
                assertThat(table.hasServitor(OWNER)).isFalse();
                assertThat(StoredServitors.rowsOf(owner)).isEmpty();
            });
        }

        /** It is not sent away with its owner, whose leaving tells it alone that it returns. */
        @Test
        void deadPet_shouldReturnToWhoLeavesIt_andNoServitorInItsPlace() {
            when(owner.getObjectId()).thenReturn(OWNER);
            final Servitor missed = servitor(1128, 900);
            final Pet dead = mock(Pet.class);
            doCallRealMethod().when(dead).setRestoreSummon(anyBoolean());
            when(dead.isDead()).thenReturn(true);
            when(dead.getOwner()).thenReturn(owner);
            when(dead.getControlObjectId()).thenReturn(7);

            WorldLoopExtension.runInPass(() -> {
                table.saveSummon(missed);
                dead.setRestoreSummon(true);

                assertThat(table.hasPet(OWNER)).isTrue();
                assertThat(table.hasServitor(OWNER)).isFalse();
            });
        }

        private Servitor servitor(int summonSkillId, double hp) {
            final Servitor servitor = mock(Servitor.class);
            when(servitor.getOwner()).thenReturn(owner);
            when(servitor.getReferenceSkill()).thenReturn(summonSkillId);
            when(servitor.getLifeTimeRemaining()).thenReturn(60_000);
            when(servitor.getCurrentHp()).thenReturn(hp);
            return servitor;
        }
    }

    private static PetSkillSave row(Long endsAt, long tickOrigin) {
        return PetSkillSave.builder()
                .skillId(1204)
                .skillLevel(2)
                .endsAtGameMs(endsAt)
                .tickOriginGameMs(tickOrigin)
                .build();
    }
}
