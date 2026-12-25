/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.WatermelonNinja;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WatermelonNinjaTest {
    private static final int CHRONO_CITHARA = 4_202;
    private static final int LONG_SWORD = 2;

    // The constructor registers the script with the engine; the mock runs the real handlers without it.
    private final WatermelonNinja script = mock(WatermelonNinja.class, CALLS_REAL_METHODS);
    private final Player attacker = mock(Player.class);
    private final Npc watermelon = mock(Npc.class);

    @ParameterizedTest
    @ValueSource(ints = {13274, 13276, 13277, 13278})
    void instrument_shouldOpenIt_andNeverLeaveItToOtherWeapons(int watermelonId) {
        try (MockedStatic<Health> health = mockStatic(Health.class)) {
            strike(watermelonId, CHRONO_CITHARA, 39, false);
            health.verify(() -> Health.setHp(watermelon, 9));
            verify(watermelon, never()).doDie(any());

            strike(watermelonId, CHRONO_CITHARA, 9, false);
            verify(watermelon).doDie(attacker);
            verify(watermelon, never()).setInvul(anyBoolean());
        }
    }

    @ParameterizedTest(name = "{0} by weapon {1}, by a servitor {2}")
    @CsvSource({"13274, 2, false", "13276, 2, false", "13278, 2, false", "13278, 4202, true"})
    void otherWeapon_shouldDoNothingToIt(int watermelonId, int weapon, boolean byServitor) {
        try (MockedStatic<Health> health = mockStatic(Health.class)) {
            strike(watermelonId, weapon, 1, byServitor);

            health.verify(() -> Health.setHp(any(), anyDouble()), never());
            verify(watermelon, never()).setInvul(anyBoolean());
            verify(watermelon, never()).doDie(any());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {13272, 13273})
    void anyWeapon_shouldOpenASmallOne(int watermelonId) {
        try (MockedStatic<Health> health = mockStatic(Health.class)) {
            strike(watermelonId, LONG_SWORD, 39, false);

            verify(watermelon).setInvul(false);
            health.verify(() -> Health.setHp(watermelon, 9));
        }
    }

    private void strike(int watermelonId, int weaponId, double hp, boolean byServitor) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(attacker.getActiveWeaponItem()).thenReturn(weapon);
        when(watermelon.getId()).thenReturn(watermelonId);
        when(watermelon.getCurrentHp()).thenReturn(hp);
        WorldLoopExtension.runInPass(() -> script.onAttack(watermelon, attacker, 1, byServitor));
    }
}
