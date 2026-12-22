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
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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
    private static final String TRANSACTION_TEMPLATE = "org.springframework.transaction.support.TransactionTemplate";
    private static final String PART_WRITER = "app.l2nx.engine.core.persistence.aggregate.PartWriter";
    private static final String STARTUP_PASS = "app.l2nx.engine.core.loop.StartupPass";

    /** Classes of the game package, or their methods as {@code Class#method}, that run off the loop by design. */
    static final Map<String, String> OFF_LOOP_BY_DESIGN = Map.of(
            "app.l2nx.highfive.character.CharacterLoader",
            "the read and the online and offline marks of a character load run only inside work handed to"
                    + " BackgroundQueries",
            "app.l2nx.highfive.login.LoginService#storeCommand",
            "called only inside the off-loop transaction of the game record the command belongs to",
            "app.l2nx.highfive.vitality.Recommendations#resetStored",
            "called only by the daily reset, in the startup pass and inside work handed to BackgroundQueries",
            "app.l2nx.highfive.security.SecondaryPasswords#exists",
            "read by the session lane while a login is accepted, before the world loop drains the session");

    private static final Pattern READ = Pattern.compile("find|exists|count");

    static final ArchRule MAIL_LOOP_SIDE_TOUCHES_NO_DATABASE = loopSideTouchesNoDatabase(MAIL_LOOP_SIDE);

    static final ArchRule AGGREGATES_TOUCH_NO_DATABASE = loopSideTouchesNoDatabase(List.of(
            "app.l2nx.engine.core.persistence.aggregate.Aggregate",
            "app.l2nx.engine.core.persistence.aggregate.MovableRows"));

    static final ArchRule CHARACTER_PART_FACTORIES_WRITE_ONLY_THROUGH_PART_WRITERS =
            partFactoriesWriteOnlyThroughPartWriters("app.l2nx.highfive.character");

    static final ArchRule NO_JDBC_ON_LOOP_THREADS = noJdbcOnLoopThreads("app.l2nx.highfive", OFF_LOOP_BY_DESIGN);

    private LoopSideJdbcRules() {}

    /**
     * Game code reaches the database only off the loop. A call in a lambda body or behind a method reference is taken for
     * work handed to the task executor: the rule cannot see which runner a lambda is handed to. A {@code @StartupPass}
     * method reads before the game port opens; a private method all of whose accessors are such places counts as one of
     * them. Database access classes themselves and the entries of {@code offLoopByDesign} (a class, or {@code
     * Class#method}) are not checked.
     */
    static ArchRule noJdbcOnLoopThreads(String gamePackage, Map<String, String> offLoopByDesign) {
        final DescribedPredicate<JavaClass> checked = DescribedPredicate.describe(
                "are game code in " + gamePackage + " outside the database access",
                type -> type.getPackageName().startsWith(gamePackage) && !isDatabaseAccess(type));
        final DescribedPredicate<JavaMethodCall> databaseCallOnTheLoop = DescribedPredicate.describe(
                "reach the database on the loop: outside a lambda body, a @StartupPass method and the off-loop code",
                call -> reachesTheDatabase(call)
                        && !call.isDeclaredInLambda()
                        && !offTheLoop(call.getOrigin(), offLoopByDesign, new HashSet<>()));
        return noClasses()
                .that(checked)
                .should()
                .callMethodWhere(databaseCallOnTheLoop)
                .because("a loop thread waiting for the database stalls every session of the loop")
                .allowEmptyShould(true);
    }

    private static boolean reachesTheDatabase(JavaMethodCall call) {
        final JavaClass owner = call.getTargetOwner();
        return DATABASE_ACCESS.test(owner)
                || owner.isAssignableTo(AGGREGATE_OPERATIONS)
                // Configuring a template touches no connection.
                || (owner.isAssignableTo(TRANSACTION_TEMPLATE) && call.getName().startsWith("execute"));
    }

    private static boolean offTheLoop(JavaCodeUnit unit, Map<String, String> offLoopByDesign, Set<JavaCodeUnit> seen) {
        if (unit.isAnnotatedWith(STARTUP_PASS)
                || offLoopByDesign.containsKey(unit.getOwner().getName() + "#" + unit.getName())
                || Stream.concat(Stream.of(unit.getOwner()), enclosing(unit.getOwner()))
                        .anyMatch(type -> offLoopByDesign.containsKey(type.getName()))) {
            return true;
        }
        // Only a private method has no caller the import cannot see, such as one through an overridden method.
        if (!unit.getModifiers().contains(JavaModifier.PRIVATE) || !seen.add(unit)) {
            return false;
        }
        final Set<? extends JavaAccess<?>> accesses = unit.getAccessesToSelf();
        return !accesses.isEmpty()
                && accesses.stream()
                        .allMatch(access -> access.isDeclaredInLambda()
                                || !(access instanceof JavaCall<?>)
                                || offTheLoop(access.getOrigin(), offLoopByDesign, seen));
    }

    private static boolean isDatabaseAccess(JavaClass type) {
        return Stream.concat(Stream.of(type), enclosing(type))
                .anyMatch(candidate -> DATABASE_ACCESS.test(candidate)
                        || candidate.getPackageName().contains(".repository")
                        || (!candidate.isInterface() && candidate.isAssignableTo(PART_WRITER)));
    }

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
