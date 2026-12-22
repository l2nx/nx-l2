/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Map;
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

    // One character's rows. Bulk statements spare the characters in memory themselves and are not listed.
    private static final Map<Class<?>, Set<String>> ROW_WRITES = Map.of(
            CharacterRepository.class,
            Set.of(
                    "updateAccessLevel",
                    "updateKarmaAndPkKills",
                    "updatePositionByName",
                    "updateClanPrivileges",
                    "updatePledgeType",
                    "updatePowerGrade",
                    "updateApprenticeAndSponsor",
                    "removeFromClan",
                    "clearClanJoinPenaltyByName",
                    "clearClanCreatePenaltyByName"),
            CharacterVariableRepository.class,
            Set.of("upsert"),
            CharacterPremiumRepository.class,
            Set.of("upsert"),
            CharacterSkillSaveRepository.class,
            Set.of("deleteSkill"),
            CharacterShortcutRepository.class,
            Set.of("deleteAllByCharacterName"),
            ItemRepository.class,
            Set.of("deleteByOwner", "deleteOfOwnerExceptStaff", "deleteOfOwnerByItemIdExcept"));

    @ArchTest
    static final ArchRule rowsOfAnAbsentCharacterAreWrittenOnceItIsSettled = classes()
            .that(describe("write rows of one character", LoadedCharacterArchitectureTest::writesRowsOfACharacter))
            .and()
            .areNotAssignableTo(PlayerPersistenceManager.class)
            .and()
            .resideOutsideOfPackage("..repository..")
            .should()
            .callMethodWhere(describe(
                    "it is PlayerPersistenceManager.applyToCharacter",
                    call -> call.getTargetOwner().isEquivalentTo(PlayerPersistenceManager.class)
                            && call.getName().equals("applyToCharacter")))
            .because("a character that is loading or leaving is written from memory again, over a change of its rows");

    private static boolean writesRowsOfACharacter(JavaClass type) {
        return type.getAccessesFromSelf().stream()
                .anyMatch(access -> ROW_WRITES.entrySet().stream()
                        .anyMatch(writes -> access.getTargetOwner().isEquivalentTo(writes.getKey())
                                && writes.getValue().contains(access.getName())));
    }
}
