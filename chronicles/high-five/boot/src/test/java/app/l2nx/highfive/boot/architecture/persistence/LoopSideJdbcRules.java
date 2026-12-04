/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.annotatedWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import java.util.stream.Stream;

// TODO: generalize to all game code once E4 moves JDBC off the loop (#69), next to dropping JdbcOnLoopListener.
final class LoopSideJdbcRules {
    static final List<String> MAIL_LOOP_SIDE =
            List.of("app.l2nx.engine.mail.MailItems", "app.l2nx.engine.mail.MailParticipants");

    static final DescribedPredicate<JavaClass> DATABASE_ACCESS = simpleNameEndingWith("Repository")
            .or(annotatedWith("org.springframework.stereotype.Repository"))
            .or(assignableTo("org.springframework.jdbc.core.simple.JdbcClient"))
            .or(assignableTo("org.springframework.jdbc.core.JdbcOperations"))
            .or(assignableTo("org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations"))
            .or(assignableTo("javax.sql.DataSource"))
            .as("are repositories, JdbcClient, JdbcTemplate or a DataSource");

    static final ArchRule MAIL_LOOP_SIDE_TOUCHES_NO_DATABASE = loopSideTouchesNoDatabase(MAIL_LOOP_SIDE);

    private LoopSideJdbcRules() {}

    /** Checks direct dependencies only: legacy item code reaches the database through call chains this rule cannot follow. */
    static ArchRule loopSideTouchesNoDatabase(List<String> loopSideInterfaces) {
        final DescribedPredicate<JavaClass> loopSide = DescribedPredicate.describe(
                "implement " + String.join(", ", loopSideInterfaces) + " or are nested in an implementation",
                type -> Stream.concat(Stream.of(type), enclosing(type))
                        .anyMatch(candidate -> implementsAny(candidate, loopSideInterfaces)));
        return noClasses()
                .that(loopSide)
                .should()
                .dependOnClassesThat(DATABASE_ACCESS)
                .allowEmptyShould(false);
    }

    private static boolean implementsAny(JavaClass type, List<String> interfaces) {
        return !type.isInterface() && interfaces.stream().anyMatch(type::isAssignableTo);
    }

    private static Stream<JavaClass> enclosing(JavaClass type) {
        return type.getEnclosingClass().stream().flatMap(outer -> Stream.concat(Stream.of(outer), enclosing(outer)));
    }
}
