/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.appearance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerAppearanceTest {
    private final Player owner = mock(Player.class);

    private PlayerAppearance appearance() {
        when(owner.getName()).thenReturn("Owner");
        when(owner.getTitle()).thenReturn("Title");
        return WorldLoopExtension.callInPass(() -> {
            final PlayerAppearance appearance = new PlayerAppearance((byte) 1, (byte) 2, (byte) 3, true);
            appearance.setOwner(owner);
            return appearance;
        });
    }

    @Nested
    class VisibleName {
        @Test
        void getVisibleName_shouldFallBackToTheRealNameAndTitle_whenNoneIsSet() {
            final PlayerAppearance appearance = appearance();

            final List<String> actual = WorldLoopExtension.callInPass(
                    () -> List.of(appearance.getVisibleName(), appearance.getVisibleTitle()));

            assertThat(actual).containsExactly("Owner", "Title");
        }

        @Test
        void getVisibleName_shouldAnswerTheVisibleNameAndTitle_whenSet() {
            final PlayerAppearance appearance = appearance();

            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                appearance.setVisibleName("Disguise");
                appearance.setVisibleTitle("Hidden");
                return List.of(appearance.getVisibleName(), appearance.getVisibleTitle());
            });

            assertThat(actual).containsExactly("Disguise", "Hidden");
        }
    }

    @Nested
    class Colors {
        @Test
        void setNameColor_shouldPackRedGreenBlueLowByteFirst() {
            final PlayerAppearance appearance = appearance();

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                appearance.setNameColor(0x11, 0x22, 0x33);
                appearance.setTitleColor(0x44, 0x55, 0x66);
                return List.of(appearance.getNameColor(), appearance.getTitleColor());
            });

            assertThat(actual).containsExactly(0x332211, 0x665544);
        }

        @Test
        void setNameColor_shouldKeepTheColor_whenTheValueIsNone() {
            final PlayerAppearance appearance = appearance();

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                appearance.setNameColor(-1);
                appearance.setTitleColor(-1);
                appearance.setTitleColor(0x1000000);
                return List.of(appearance.getNameColor(), appearance.getTitleColor());
            });

            assertThat(actual).containsExactly(0xFFFFFF, PlayerAppearance.DEFAULT_TITLE_COLOR);
        }
    }
}
