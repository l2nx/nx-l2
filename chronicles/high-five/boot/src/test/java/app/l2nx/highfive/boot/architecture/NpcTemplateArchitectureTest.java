/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess.AccessType;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import java.util.List;

/** What the datapack says of an NPC and nobody asks for looks like a rule of the game and is none. */
@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class NpcTemplateArchitectureTest {
    /** The list may only become shorter. */
    private static final List<String> READ_BY_NOBODY = List.of(
            "chestId", "collisionHeightGrown", "hasSummoner", "noSleepMode", "passableDoor", "raidPoints", "unique");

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
