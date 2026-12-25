/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.ValueTransactions;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx", importOptions = ImportOption.DoNotIncludeTests.class)
class ValueTransactionArchitectureTest {
    @ArchTest
    static final ArchRule valueTransactionsStartInTheSubmitter = noClasses()
            .that()
            .doNotBelongToAnyOf(ValueTransactionSubmitter.class)
            .should()
            .accessTargetWhere(isMethod(ValueTransactions.class, "submit"))
            .because("only the submitter first saves and holds the characters whose rows a transaction writes");

    // The listed classes write rows that no memory holds, or hold them until their own row is stored. OfflineRows is
    // the one
    // place for a statement over the rows of everybody: its mark is of no aggregate, and it spares whoever is loaded.
    @ArchTest
    static final ArchRule gameCodeTakesNoMarkOfItsOwn = noClasses()
            .that()
            .resideOutsideOfPackage("app.l2nx.engine.core.persistence..")
            .and()
            .haveNameNotMatching(".*\\.(CoupleManager|AnnouncementsTable|ClanDissolution|DailyResetManager"
                    + "|OfflineRows|PlayerPersistenceManager|PrimeShopManager|TransmogManager)")
            .should()
            .accessTargetWhere(isMethod(InFlightAggregates.class, "tryBegin"))
            .because("a mark alone does not save what the character changed before; AggregateHolds does");

    // A method reference counts as well as a call.
    private static DescribedPredicate<JavaAccess<?>> isMethod(Class<?> owner, String name) {
        return DescribedPredicate.describe(
                "the target is " + owner.getSimpleName() + "." + name,
                access -> access.getTargetOwner().isAssignableTo(owner)
                        && access.getName().equals(name));
    }
}
