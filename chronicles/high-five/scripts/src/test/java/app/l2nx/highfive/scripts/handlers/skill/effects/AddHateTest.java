/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AddHateTest {
    private final Player caster = mock(Player.class);
    private final Attackable monster = mock(Attackable.class);

    /** The monster adds what it is given, so a negative number lowers the hate. */
    @ParameterizedTest(name = "a hate of {0}: {1}")
    @CsvSource({"500, -132", "100, -100"})
    void negativePower_shouldLowerTheHate_downToNone(long hate, long change) {
        cast(-132, hate);

        verify(monster).reduceHate(caster, change);
    }

    @Test
    void negativePower_shouldDoNothing_withoutHate() {
        cast(-132, 0);

        verify(monster, never()).reduceHate(any(), anyLong());
    }

    @Test
    void positivePower_shouldAddHate() {
        cast(500, 0);

        verify(monster).addDamageHate(caster, 0, 500);
    }

    private void cast(int power, long hate) {
        when(monster.isAttackable()).thenReturn(true);
        when(monster.asAttackable()).thenReturn(monster);
        when(monster.getHating(caster)).thenReturn(hate);

        new AddHate(new StatSet(Map.of("name", "AddHate")), new StatSet(Map.of("power", power)))
                .onStart(caster, monster, null);
    }
}
