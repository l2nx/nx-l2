/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.component;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.boot.architecture.layout.SliceLayoutRules;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.BackgroundTasks;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnitAccess;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Component;

/** A class is a component when a static {@link ComponentKey} field names it. */
final class ComponentRules {
    private static final String SLICE_SUBPACKAGE = "\\.(" + String.join("|", SliceLayoutRules.SUBPACKAGES) + ")$";

    static final ArchRule COMPONENTS_ARE_PLAIN_STATE = fields().that()
            .haveRawType(ComponentKey.class)
            .and()
            .areStatic()
            .should(nameAFinalClassWithoutGameKnowledge())
            .because("a component is the state of one concern; what the game does with it belongs to its system");

    static final ArchRule ONLY_THE_OWNER_CHANGES_A_COMPONENT = fields().that()
            .haveRawType(ComponentKey.class)
            .and()
            .areStatic()
            .should(nameAComponentChangedInItsOwnPackageTree())
            .because("other code reads a component through its view interface and changes it through its slice");

    private ComponentRules() {}

    private static ArchCondition<JavaField> nameAFinalClassWithoutGameKnowledge() {
        return new ArchCondition<>("name a final class that knows no world object, bean, packet, script or timer") {
            @Override
            public void check(JavaField key, ConditionEvents events) {
                final JavaClass component = componentOf(key);
                if (!component.getModifiers().contains(JavaModifier.FINAL)) {
                    events.add(SimpleConditionEvent.violated(component, component.getName() + " is not final"));
                }
                for (Dependency dependency : component.getDirectDependenciesFromSelf()) {
                    if (isGameKnowledge(dependency.getTargetClass())) {
                        events.add(SimpleConditionEvent.violated(component, dependency.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean isGameKnowledge(JavaClass type) {
        return type.isAssignableTo(WorldObject.class)
                || type.isAssignableTo(Quest.class)
                || type.isAssignableTo(Loop.class)
                || type.isMetaAnnotatedWith(Component.class)
                || type.isAssignableTo(BackgroundTasks.class)
                || type.isAssignableTo(Repository.class)
                || type.getPackageName().matches(".*\\.(network|system)(\\..*)?");
    }

    private static ArchCondition<JavaField> nameAComponentChangedInItsOwnPackageTree() {
        return new ArchCondition<>("name a component whose methods outside its views only its own slice calls") {
            @Override
            public void check(JavaField key, ConditionEvents events) {
                final JavaClass component = componentOf(key);
                final String owner = sliceOf(component);
                for (JavaAccess<?> access : component.getAccessesToSelf()) {
                    if (!sliceOf(access.getOriginOwner()).equals(owner) && !isInAView(component, access)) {
                        events.add(SimpleConditionEvent.violated(access, access.getDescription()));
                    }
                }
            }
        };
    }

    private static boolean isInAView(JavaClass component, JavaAccess<?> access) {
        return access instanceof JavaCodeUnitAccess<?> call
                && component.getAllRawInterfaces().stream()
                        .anyMatch(view -> view.tryGetMethod(
                                        call.getName(),
                                        call.getTarget().getRawParameterTypes().stream()
                                                .map(JavaClass::getName)
                                                .toArray(String[]::new))
                                .isPresent());
    }

    private static String sliceOf(JavaClass type) {
        return type.getPackageName().replaceFirst(SLICE_SUBPACKAGE, "");
    }

    private static JavaClass componentOf(JavaField key) {
        if (key.getType() instanceof JavaParameterizedType type) {
            return type.getActualTypeArguments().getFirst().toErasure();
        }
        throw new IllegalArgumentException(key.getFullName() + " names no component type");
    }
}
