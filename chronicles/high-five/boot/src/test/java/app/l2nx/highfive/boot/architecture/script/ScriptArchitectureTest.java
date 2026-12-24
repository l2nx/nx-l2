/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.script;

import static com.tngtech.archunit.library.freeze.FreezingArchRule.freeze;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "app.l2nx.highfive", importOptions = ImportOption.DoNotIncludeTests.class)
class ScriptArchitectureTest {
    @ArchTest
    static final ArchRule staticFields = ScriptRules.STATIC_FIELDS_ARE_CONSTANTS;

    /** The frozen ones only shrink: a repaired script leaves the list. */
    @ArchTest
    static final ArchRule noChangingState = freeze(ScriptRules.SCRIPTS_KEEP_NO_CHANGING_STATE);

    @ArchTest
    static final ArchRule noChangingObjects = freeze(ScriptRules.OBJECTS_OF_A_SCRIPT_KEEP_NO_CHANGING_STATE);

    @ArchTest
    static final ArchRule noNewScriptOfTheOldApi = freeze(ScriptRules.NO_NEW_SCRIPT_OF_THE_OLD_API);

    @ArchTest
    static final ArchRule noPackets = ScriptRules.SCRIPTS_SEND_NO_PACKETS;

    @ArchTest
    static final ArchRule onlyRead = ScriptRules.SCRIPTS_ONLY_READ_GAME_STATE;

    @ArchTest
    static final ArchRule services = ScriptRules.SCRIPTS_TAKE_SERVICES;

    @ArchTest
    static void callsWithoutAService_shouldLeaveTheList_whenNobodyMakesThem(JavaClasses classes) {
        assertThat(ScriptRules.callsToGlobalState(classes))
                .containsExactlyInAnyOrderElementsOf(ScriptRules.CALLS_WITHOUT_A_SERVICE);
    }

    @ArchTest
    static void takingAndGiving_shouldLeaveTheList_whenItBecomesAnExchange(JavaClasses classes) {
        assertThat(ScriptRules.scriptsThatTakeAndGive(classes))
                .containsExactlyInAnyOrderElementsOf(ScriptRules.TAKE_AND_GIVE_BY_THEMSELVES);
    }

    @ArchTest
    static final ArchRule storedValues = ScriptRules.STORED_VALUES_ARE_CONSTANTS;

    @ArchTest
    static final ArchRule stateByHandle = ScriptRules.STATE_REFERS_BY_HANDLE;

    @ArchTest
    static final ArchRule damage = ScriptRules.DAMAGE_IS_DONE_BY_A_DAMAGE_EFFECT;

    @ArchTest
    static void whoOfAPartyGetsAnItem_shouldBeDrawnInOnePlace(JavaClasses classes) {
        assertThat(ScriptRules.questMethodsWithAPartyAndARoll(classes))
                .containsExactlyInAnyOrderElementsOf(ScriptRules.QUEST_METHODS_WITH_A_PARTY_AND_A_ROLL);
    }
}
