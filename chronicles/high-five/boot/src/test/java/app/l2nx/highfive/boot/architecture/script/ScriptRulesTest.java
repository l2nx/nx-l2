/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.boot.architecture.script.fixture.ScriptFixtures;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScriptRulesTest {
    private static boolean hasViolation(ArchRule rule, Class<?>... classes) {
        return rule.evaluate(new ClassFileImporter().importClasses(classes)).hasViolation();
    }

    @Test
    void rules_shouldPass_whenTheScriptReadsAndKeepsItsOwnState() {
        assertThat(hasViolation(ScriptRules.STATIC_FIELDS_ARE_CONSTANTS, ScriptFixtures.Allowed.class))
                .isFalse();
        assertThat(hasViolation(ScriptRules.SCRIPTS_SEND_NO_PACKETS, ScriptFixtures.Allowed.class))
                .isFalse();
        assertThat(hasViolation(ScriptRules.SCRIPTS_ONLY_READ_GAME_STATE, ScriptFixtures.Allowed.class))
                .isFalse();
    }

    @Test
    void staticFields_shouldFail_whenAStaticFieldIsNotFinal() {
        assertThat(hasViolation(ScriptRules.STATIC_FIELDS_ARE_CONSTANTS, ScriptFixtures.KeepsStaticState.class))
                .isTrue();
    }

    @Test
    void changingState_shouldFail_whenAScriptRemembersAFightOrItsVisitors() {
        assertThat(hasViolation(ScriptRules.SCRIPTS_KEEP_NO_CHANGING_STATE, ScriptFixtures.KeepsAFight.class))
                .isTrue();
        assertThat(hasViolation(ScriptRules.SCRIPTS_KEEP_NO_CHANGING_STATE, ScriptFixtures.CountsVisitors.class))
                .isTrue();
        assertThat(hasViolation(ScriptRules.SCRIPTS_KEEP_NO_CHANGING_STATE, ScriptFixtures.KnowsItsPlaces.class))
                .isFalse();
    }

    @Test
    void changingObjects_shouldFail_whenAScriptHoldsARoomThatRemembers() {
        assertThat(hasViolation(
                        ScriptRules.OBJECTS_OF_A_SCRIPT_KEEP_NO_CHANGING_STATE,
                        ScriptFixtures.HoldsRooms.class,
                        ScriptFixtures.HoldsRooms.Room.class))
                .isTrue();
        assertThat(hasViolation(
                        ScriptRules.OBJECTS_OF_A_SCRIPT_KEEP_NO_CHANGING_STATE,
                        ScriptFixtures.KeepsARoomForEachNpc.class,
                        ScriptFixtures.KeepsARoomForEachNpc.Room.class))
                .isFalse();
        assertThat(hasViolation(
                        ScriptRules.OBJECTS_OF_A_SCRIPT_KEEP_NO_CHANGING_STATE,
                        ScriptFixtures.HasABattleInEachSiege.class,
                        ScriptFixtures.HasABattleInEachSiege.Battle.class))
                .isFalse();
    }

    @Test
    void services_shouldFail_whenAScriptReachesGlobalStateItself() {
        assertThat(hasViolation(ScriptRules.SCRIPTS_TAKE_SERVICES, ScriptFixtures.ReachesTheWorld.class))
                .isTrue();
        assertThat(hasViolation(ScriptRules.SCRIPTS_TAKE_SERVICES, ScriptFixtures.ReadsTheClock.class))
                .isFalse();
    }

    @Test
    void storedValues_shouldFail_whenAScriptMakesUpTheNameAsItGoes() {
        assertThat(hasViolation(ScriptRules.STORED_VALUES_ARE_CONSTANTS, ScriptFixtures.NamesItsValue.class))
                .isFalse();
        assertThat(hasViolation(ScriptRules.STORED_VALUES_ARE_CONSTANTS, ScriptFixtures.MakesUpANameAsItGoes.class))
                .isTrue();
    }

    @Test
    void stateByHandle_shouldFail_whenAStateHoldsAPlayer() {
        assertThat(hasViolation(ScriptRules.STATE_REFERS_BY_HANDLE, ScriptFixtures.KeepsAPlayer.State.class))
                .isTrue();
        assertThat(hasViolation(ScriptRules.STATE_REFERS_BY_HANDLE, ScriptFixtures.KeepsAHandle.State.class))
                .isFalse();
    }

    @Test
    void noPackets_shouldFail_whenAScriptKnowsTheNetwork() {
        assertThat(hasViolation(ScriptRules.SCRIPTS_SEND_NO_PACKETS, ScriptFixtures.KnowsTheNetwork.class))
                .isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            classes = {
                ScriptFixtures.ChangesAPlayer.class,
                ScriptFixtures.ChangesAPlayerByReference.class,
                ScriptFixtures.TakesTheInventory.class,
                ScriptFixtures.HidesInANestedClass.Helper.class
            })
    void onlyRead_shouldFail_whenAScriptCanChangeAPlayer(Class<?> script) {
        assertThat(hasViolation(ScriptRules.SCRIPTS_ONLY_READ_GAME_STATE, script))
                .isTrue();
    }
}
