/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess.AccessType;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.List;
import java.util.Set;

/** What the datapack says of an NPC and nobody asks for looks like a rule of the game and is none. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class NpcTemplateArchitectureTest {
    /** The list may only become shorter. */
    private static final List<String> READ_BY_NOBODY = List.of("collisionHeightGrown", "passableDoor", "unique");

    @ArchTest
    static void everyField_shouldBeReadBySomebody(JavaClasses classes) {
        final JavaClass template = classes.get(NpcTemplate.class);

        assertThat(template.getFields().stream()
                        .filter(field -> !field.getModifiers().contains(JavaModifier.STATIC))
                        .filter(field -> !isRead(field, template))
                        .map(JavaField::getName)
                        .sorted()
                        .toList())
                .isEqualTo(READ_BY_NOBODY);
    }

    /** The world finds an NPC by the number of its template, and has to forget it under the same one. */
    @ArchTest
    static void numberOfAnNpc_shouldNeverChange(JavaClasses classes) {
        assertThat(classes.get(Npc.class).getAllSubclasses().stream()
                        .flatMap(type -> type.getMethods().stream())
                        .filter(method -> method.getRawParameterTypes().isEmpty())
                        .filter(method -> Set.of("getId", "getTemplate").contains(method.getName()))
                        .map(JavaMethod::getFullName))
                .as("give an NPC another number")
                .isEmpty();
        assertThat(
                        classes
                                .get(Creature.class)
                                .getMethod("setTemplate", CreatureTemplate.class)
                                .getCallsOfSelf()
                                .stream()
                                .map(JavaAccess::getOriginOwner)
                                .map(JavaClass::getSimpleName))
                .as("change the template of a creature")
                .containsOnly("Player");
    }

    private static boolean isRead(JavaField field, JavaClass template) {
        return field.getAccessesToSelf().stream()
                .filter(access -> access.getAccessType() == AccessType.GET)
                .map(JavaAccess::getOrigin)
                .anyMatch(reader -> isCalledFromOutside(reader, template));
    }

    private static boolean isCalledFromOutside(JavaCodeUnit reader, JavaClass template) {
        return !reader.isConstructor()
                && !reader.getName().equals("set")
                && reader.getAccessesToSelf().stream()
                        .anyMatch(call -> !call.getOriginOwner().equals(template));
    }
}
