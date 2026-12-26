/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Disabled;

final class TestCodeRules {
    static final ArchRule NO_DISABLED_TESTS = CompositeArchRule.of(
                    noClasses().should().beAnnotatedWith(Disabled.class))
            .and(noMethods().should().beAnnotatedWith(Disabled.class))
            .because("a test that is switched off checks nothing: repair it or delete it");

    static final ArchRule NO_SLEEP = noClasses()
            .should()
            .accessTargetWhere(
                    DescribedPredicate.describe("Thread.sleep(..) or TimeUnit.sleep(..)", TestCodeRules::isSleep))
            .because(
                    "a slow machine needs longer and every other one waits for nothing: wait for the condition with a time"
                            + " limit, move the clock in a test of game time");

    private TestCodeRules() {}

    private static boolean isSleep(JavaAccess<?> access) {
        final JavaClass owner = access.getTargetOwner();
        return access.getName().equals("sleep")
                && (owner.isAssignableTo(Thread.class) || owner.isEquivalentTo(TimeUnit.class));
    }
}
