/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.slf4j.Logger;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Extended by each server's {@code boot} module, the only one that sees every module of the server on one classpath.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class JavaConventionsTest {

    private JavaClasses classes;

    @BeforeAll
    void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("app.l2nx");
    }

    @Test
    void noJavaUtilLogging() {
        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAPackage("java.util.logging..")
                .check(classes);
    }

    @Test
    void loggersArePrivateStaticFinalAndNamedByRole() {
        fields().that()
                .haveRawType(Logger.class)
                .should()
                .bePrivate()
                .andShould()
                .beStatic()
                .andShould()
                .beFinal()
                .andShould()
                .haveNameMatching("log|[A-Z0-9_]+_LOG")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void lombokBuildersBelongToRecords() {
        classes()
                .that(declareLombokBuilder())
                .should(beRecords())
                .allowEmptyShould(true)
                .check(classes);
    }

    /** Under a Turkish locale an {@code i} becomes another letter: names of enums, files and commands are not found. */
    @Test
    void caseChangesNameTheirLocale() {
        noClasses()
                .should()
                .callMethod(String.class, "toLowerCase")
                .orShould()
                .callMethod(String.class, "toUpperCase")
                .check(classes);
    }

    /** Without it the start takes every setting of the class for a misspelt one: the module lacks the processor. */
    @Test
    void settingsAreDescribedInTheirJar() throws IOException {
        final StringBuilder described = new StringBuilder();
        for (URL metadata : Collections.list(
                getClass().getClassLoader().getResources("META-INF/spring-configuration-metadata.json"))) {
            try (InputStream json = metadata.openStream()) {
                described.append(new String(json.readAllBytes(), StandardCharsets.UTF_8));
            }
        }

        assertThat(classes.stream()
                        .filter(type -> type.isAnnotatedWith(ConfigurationProperties.class))
                        .map(JavaClass::getName))
                .isNotEmpty()
                .allSatisfy(type -> assertThat(described).contains('"' + type + '"'));
    }

    /** Else two equal objects are in one hash set. */
    @Test
    void equalsComesWithHashCode() {
        classes().that(declare("equals", Object.class)).should(haveHashCode()).check(classes);
    }

    private static DescribedPredicate<JavaClass> declare(String method, Class<?>... parameters) {
        return DescribedPredicate.describe(
                "declare " + method,
                type -> type.tryGetMethod(method, parameters).isPresent());
    }

    private static ArchCondition<JavaClass> haveHashCode() {
        return new ArchCondition<>("declare hashCode") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                final boolean declared = type.tryGetMethod("hashCode").isPresent();
                events.add(new SimpleConditionEvent(
                        type, declared, type.getName() + (declared ? " declares" : " does not declare") + " hashCode"));
            }
        };
    }

    private static DescribedPredicate<JavaClass> declareLombokBuilder() {
        return DescribedPredicate.describe(
                "declare a Lombok builder",
                c -> c.getMethods().stream()
                        .anyMatch(m -> m.getName().equals("builder")
                                && m.getModifiers().contains(JavaModifier.STATIC)
                                && m.getRawReturnType()
                                        .getEnclosingClass()
                                        .map(c::equals)
                                        .orElse(false)
                                && m.getRawReturnType().getMethods().stream()
                                        .anyMatch(b -> b.isAnnotatedWith("lombok.Generated"))));
    }

    private static ArchCondition<JavaClass> beRecords() {
        return new ArchCondition<>("be records") {
            @Override
            public void check(JavaClass c, ConditionEvents events) {
                boolean record = c.reflect().isRecord();
                events.add(
                        new SimpleConditionEvent(c, record, c.getName() + (record ? " is" : " is not") + " a record"));
            }
        };
    }
}
