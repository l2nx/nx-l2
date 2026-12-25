/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import org.springframework.stereotype.Component;

@Component
public class CharacterSaves {
    /**
     * Before its turn: for what a crash of the server must not take back. When it fails, the next save writes it. A character that has
     * left the game has had its last save.
     */
    public void saveNow(Player player) {
        WorldPartition.assertOwner();
        final WriteBehind saves = WorldPartition.writeBehind();
        saves.find(player.getCharacterId())
                .ifPresent(character -> saves.save(character.id(), CommitMode.SYNCHRONOUS, _ -> {}));
    }
}
