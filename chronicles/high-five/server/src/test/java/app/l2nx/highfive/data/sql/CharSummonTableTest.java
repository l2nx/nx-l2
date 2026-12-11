/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.pet.model.PetSkillSave;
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

    private static PetSkillSave row(Long endsAt, long tickOrigin) {
        return PetSkillSave.builder()
                .skillId(1204)
                .skillLevel(2)
                .endsAtGameMs(endsAt)
                .tickOriginGameMs(tickOrigin)
                .build();
    }
}
