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
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

// TODO: generalize to all game code once E4 moves JDBC off the loop (#69), next to dropping JdbcOnLoopListener.
final class LoopSideJdbcRules {
    static final List<String> MAIL_LOOP_SIDE =
            List.of("app.l2nx.engine.mail.MailItems", "app.l2nx.engine.mail.MailParticipants");

    private static final DescribedPredicate<JavaClass> JDBC_TYPES = assignableTo(
                    "org.springframework.jdbc.core.simple.JdbcClient")
            .or(assignableTo("org.springframework.jdbc.core.JdbcOperations"))
            .or(assignableTo("org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations"))
            .or(assignableTo("javax.sql.DataSource"))
            .as("are JdbcClient, JdbcTemplate or a DataSource");

    static final DescribedPredicate<JavaClass> DATABASE_ACCESS = simpleNameEndingWith("Repository")
            .or(annotatedWith("org.springframework.stereotype.Repository"))
            .or(JDBC_TYPES)
            .as("are repositories, JdbcClient, JdbcTemplate or a DataSource");

    private static final String AGGREGATE_PART = "app.l2nx.engine.core.persistence.aggregate.AggregatePart";
    private static final String AGGREGATE_OPERATIONS = "org.springframework.data.jdbc.core.JdbcAggregateOperations";
    private static final Pattern READ = Pattern.compile("find|exists|count");

    static final ArchRule MAIL_LOOP_SIDE_TOUCHES_NO_DATABASE = loopSideTouchesNoDatabase(MAIL_LOOP_SIDE);

    static final ArchRule AGGREGATES_TOUCH_NO_DATABASE = loopSideTouchesNoDatabase(List.of(
            "app.l2nx.engine.core.persistence.aggregate.Aggregate",
            "app.l2nx.engine.core.persistence.aggregate.MovableRows"));

    static final ArchRule CHARACTER_PART_FACTORIES_WRITE_ONLY_THROUGH_PART_WRITERS =
            partFactoriesWriteOnlyThroughPartWriters("app.l2nx.highfive.character");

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

    /**
     * A factory of aggregate parts reads through repositories (the part readers) and hands writes to the part's
     * {@code PartWriter}; JDBC types and a repository write in it would reach the database outside the save.
     */
    static ArchRule partFactoriesWriteOnlyThroughPartWriters(String packageName) {
        final DescribedPredicate<JavaClass> partFactories = DescribedPredicate.describe(
                "build aggregate parts in " + packageName,
                type -> type.getPackageName().startsWith(packageName)
                        && type.getConstructorCallsFromSelf().stream()
                                .anyMatch(
                                        call -> call.getTargetOwner().getName().equals(AGGREGATE_PART)));
        final DescribedPredicate<JavaMethodCall> databaseWrite = DescribedPredicate.describe(
                "write through a repository or JdbcAggregateOperations",
                call -> (DATABASE_ACCESS.test(call.getTargetOwner())
                                || call.getTargetOwner().isAssignableTo(AGGREGATE_OPERATIONS))
                        && !READ.matcher(call.getName()).lookingAt());
        return CompositeArchRule.of(noClasses()
                        .that(partFactories)
                        .should()
                        .dependOnClassesThat(JDBC_TYPES)
                        .allowEmptyShould(false))
                .and(noClasses()
                        .that(partFactories)
                        .should()
                        .callMethodWhere(databaseWrite)
                        .allowEmptyShould(false));
    }

    private static boolean implementsAny(JavaClass type, List<String> interfaces) {
        return !type.isInterface() && interfaces.stream().anyMatch(type::isAssignableTo);
    }

    private static Stream<JavaClass> enclosing(JavaClass type) {
        return type.getEnclosingClass().stream().flatMap(outer -> Stream.concat(Stream.of(outer), enclosing(outer)));
    }
}
