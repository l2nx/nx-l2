/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.SoftAssertions.assertSoftly;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import java.lang.reflect.Member;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/**
 * Counts every declared field and method: static, private and Lombok-generated ones too, without constructors, nested
 * classes and what only the compiler adds. After a class shrinks, lower its limits to the sizes this test reports.
 */
class EntityFacadeSizeTest {
    private static final int PLAYER_FIELDS = 281;
    private static final int PLAYER_METHODS = 847;
    private static final int CREATURE_FIELDS = 63;
    // Raised once, by replaceStatFuncs: it goes with the calculators when `Stats` comes (stats.md).
    private static final int CREATURE_METHODS = 370;
    private static final String REMEDY =
            "never raise the limit: new state goes into a component of its slice, new logic into its system";

    @Test
    void player_shouldNotGrow(TestReporter reporter) {
        assertNotLarger(Player.class, PLAYER_FIELDS, PLAYER_METHODS, reporter);
    }

    @Test
    void creature_shouldNotGrow(TestReporter reporter) {
        assertNotLarger(Creature.class, CREATURE_FIELDS, CREATURE_METHODS, reporter);
    }

    private static void assertNotLarger(Class<?> facade, int maxFields, int maxMethods, TestReporter reporter) {
        final int fields = count(facade.getDeclaredFields());
        final int methods = count(facade.getDeclaredMethods());
        reporter.publishEntry(facade.getSimpleName(), "%d fields, %d methods".formatted(fields, methods));

        assertSoftly(softly -> {
            softly.assertThat(fields)
                    .as("fields of %s; %s", facade.getSimpleName(), REMEDY)
                    .isLessThanOrEqualTo(maxFields);
            softly.assertThat(methods)
                    .as("methods of %s; %s", facade.getSimpleName(), REMEDY)
                    .isLessThanOrEqualTo(maxMethods);
        });
    }

    private static int count(Member[] members) {
        return (int)
                Arrays.stream(members).filter(member -> !member.isSynthetic()).count();
    }
}
