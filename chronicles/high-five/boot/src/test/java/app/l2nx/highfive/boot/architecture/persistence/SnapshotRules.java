/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The writer reads a {@link Snapshot} while the world loop goes on, so nothing in it may change any more. */
final class SnapshotRules {
    // Of a collection only the interface: that nobody changes the one behind it, the test of each snapshot shows.
    private static final Set<Class<?>> VALUES = Set.of(
            Boolean.class,
            Byte.class,
            Short.class,
            Integer.class,
            Long.class,
            Float.class,
            Double.class,
            String.class,
            UUID.class,
            Instant.class,
            List.class,
            Set.class,
            Map.class);

    static final ArchRule SNAPSHOTS_HOLD_VALUES_ONLY = classes()
            .that()
            .implement(Snapshot.class)
            .should(holdOnlyValuesThatNeverChange())
            .because("its rows are built off the world loop while the game changes what they were taken from");

    private SnapshotRules() {}

    private static ArchCondition<JavaClass> holdOnlyValuesThatNeverChange() {
        return new ArchCondition<>("hold only values that never change, all the way down") {
            @Override
            public void check(JavaClass snapshot, ConditionEvents events) {
                check(snapshot, snapshot, new HashSet<>(), events);
            }

            private void check(JavaClass snapshot, JavaClass holder, Set<JavaClass> seen, ConditionEvents events) {
                if (!seen.add(holder)) {
                    return;
                }
                for (JavaField field : holder.getAllFields()) {
                    if (field.getModifiers().contains(JavaModifier.STATIC)) {
                        continue;
                    }
                    if (!field.getModifiers().contains(JavaModifier.FINAL)) {
                        events.add(SimpleConditionEvent.violated(snapshot, field.getFullName() + " is not final"));
                    }
                    if (field.getRawType().isArray()) {
                        events.add(SimpleConditionEvent.violated(snapshot, field.getFullName() + " is an array"));
                    }
                    for (JavaClass type : field.getType().getAllInvolvedRawTypes()) {
                        if (isValue(type)) {
                            continue;
                        }
                        // What was not imported has no fields to look at.
                        if (type.isInterface()
                                || !type.isFullyImported()
                                || type.getPackageName().startsWith("java.")) {
                            events.add(SimpleConditionEvent.violated(
                                    snapshot, field.getFullName() + " may change: " + type.getName()));
                        } else {
                            check(snapshot, type, seen, events);
                        }
                    }
                }
            }
        };
    }

    private static boolean isValue(JavaClass type) {
        return type.isPrimitive() || type.isEnum() || VALUES.stream().anyMatch(type::isEquivalentTo);
    }
}
