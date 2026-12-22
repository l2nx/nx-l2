/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.entity.actor.Player;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Set;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class LoadedCharacterArchitectureTest {
    private static final Set<String> CREATORS = Set.of("load", "create", "<init>");

    @ArchTest
    static final ArchRule playersComeFromTheLoader = noClasses()
            .that()
            .doNotBelongToAnyOf(CharacterLoader.class, Player.class)
            .and()
            .doNotHaveFullyQualifiedName("app.l2nx.highfive.character.command.CreateCharacterHandler")
            .should()
            .accessTargetWhere(DescribedPredicate.<JavaAccess<?>>describe(
                    "the target creates a player",
                    access -> access.getTargetOwner().isEquivalentTo(Player.class)
                            && CREATORS.contains(access.getName())))
            .because("CharacterLoader registers every player in LoadedCharacters, where a selection and a value"
                    + " transaction look for a character in memory");
}
