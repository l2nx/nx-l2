/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import java.util.Collection;

/** Subclasses for the player of a test, without the tables of experience behind them. Called on the world loop. */
public final class HeldClasses {
    private HeldClasses() {}

    public static void give(Player player, Collection<CharacterSubclass> rows) {
        for (CharacterSubclass row : rows) {
            PlayerClasses.put(
                    player,
                    new Subclass(
                            row.classId(),
                            row.exp(),
                            (int) row.sp(),
                            (byte) row.level(),
                            row.id().classIndex()));
        }
    }
}
