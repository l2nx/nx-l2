/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Values the client's own windows never send, and the database would refuse with every save that follows. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class BadClientValuesTest {
    private static final UUID CHARACTER_ID = new UUID(0, 1);

    private final Player player = mock(Player.class);

    @Test
    void shortcut_shouldStoreALevel_onlyOfASkillThatHasOne() {
        final List<CharacterShortcut> actual = WorldLoopExtension.callInPass(() -> {
            Shortcuts.load(player, Map.of());
            Shortcuts.put(player, new Shortcut(1, ShortcutType.SKILL, 3, -5, false));
            Shortcuts.put(player, new Shortcut(2, ShortcutType.ACTION, 7, 5, false));
            return Shortcuts.rows(player);
        });

        assertThat(actual).hasSize(2).allMatch(row -> row.skillLevel() == null);
    }
}
