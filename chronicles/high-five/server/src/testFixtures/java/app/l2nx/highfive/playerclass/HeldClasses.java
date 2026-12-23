/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.Collection;

/** Subclasses for the player of a test, without the tables of experience behind them. Called on the world loop. */
public final class HeldClasses {
    private HeldClasses() {}

    public static void give(Player player, Collection<CharacterSubclass> rows) {
        for (CharacterSubclass row : rows) {
            final Subclass subclass = mock(Subclass.class);
            when(subclass.getClassIndex()).thenReturn(row.id().classIndex());
            when(subclass.getId()).thenReturn(row.classId());
            when(subclass.getExp()).thenReturn(row.exp());
            when(subclass.getSp()).thenReturn(row.sp());
            when(subclass.getLevel()).thenReturn((byte) row.level());
            PlayerClasses.put(player, subclass);
        }
    }
}
