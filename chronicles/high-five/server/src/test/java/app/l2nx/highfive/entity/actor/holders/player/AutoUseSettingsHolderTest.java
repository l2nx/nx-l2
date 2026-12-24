/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoUseSettingsHolderTest {

    @Nested
    class Snapshots {
        @Test
        void getAutoBuffs_shouldBeReadOnly() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final IntList actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoBuff(1204);
                return settings.getAutoBuffs();
            });

            assertThatThrownBy(() -> actual.add(1)).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getAutoSupplyItems_shouldKeepItsEntries_whenAnItemIsRemoved() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final IntList actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoSupplyItem(1539);
                final IntList snapshot = settings.getAutoSupplyItems();
                settings.removeAutoSupplyItem(1539);
                return snapshot;
            });

            assertThat(actual.toIntArray()).containsExactly(1539);
        }
    }

    @Nested
    class Order {
        @Test
        void collectAutoSupplyItems_shouldKeepInsertionOrder() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final IntList actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoSupplyItem(5592);
                settings.addAutoSupplyItem(1539);
                settings.addAutoSupplyItem(728);
                final IntList collected = new IntArrayList();
                settings.collectAutoSupplyItems(collected);
                return collected;
            });

            assertThat(actual.toIntArray()).containsExactly(5592, 1539, 728);
        }

        @Test
        void getNextSkillId_shouldRotateInInsertionOrder() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final IntList actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoSkill(56);
                settings.addAutoSkill(19);
                final IntList picks = new IntArrayList();
                for (int i = 0; i < 3; i++) {
                    picks.add(settings.getNextSkillId());
                    settings.incrementSkillOrder();
                }
                return picks;
            });

            assertThat(actual.toIntArray()).containsExactly(56, 19, 56);
        }
    }

    @Nested
    class Skills {
        @Test
        void getNextSkillId_shouldAnswerMinValue_whenNoSkillIsSet() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final int actual = WorldLoopExtension.callInPass(settings::getNextSkillId);

            assertThat(actual).isEqualTo(Integer.MIN_VALUE);
        }

        @Test
        void removeAutoSkill_shouldRemoveByValue_whenTheIdIsAlsoAnIndex() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final IntList actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoSkill(1);
                settings.addAutoSkill(0);
                settings.removeAutoSkill(0);
                return settings.getAutoSkills();
            });

            assertThat(actual.toIntArray()).containsExactly(1);
        }

        @Test
        void isAutoSkill_shouldNotAnswerForABuff() {
            final AutoUseSettingsHolder settings = new AutoUseSettingsHolder();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                settings.addAutoBuff(1204);
                return settings.isAutoSkill(1204);
            });

            assertThat(actual).isFalse();
        }
    }
}
