/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Characters whose common save failed are compared with the database together. */
@ResourceLock("GameSettings.ITEM")
class RepeatedSaveJdbcTest extends CharacterLoopFixture {
    private static final int PLACE = 3;
    private static final int ACTION = 2;

    /** The row of the item takes the shortcut to it along, whose place has another one by now. */
    @Test
    void repeatedSave_shouldGoThrough_whenAnItemIsDestroyedByItsNewHolderAndItsShortcutReplaced() {
        final Player giver = login(storedCharacter());
        final Player taker = login(storedCharacter());
        WorldLoopExtension.runInPass(() -> {
            final Item stone = giver.getInventory().getItemByItemId(STONE_ID);
            Shortcuts.put(giver, new Shortcut(PLACE, ShortcutType.ITEM, stone.getObjectId(), -1, false));
        });
        saveTogether(giver, taker);
        assertThat(shortcutToAnItem(giver)).as("stored before").isTrue();

        WorldLoopExtension.runInPass(() -> {
            // The taker is written before the giver, whose shortcut goes with the row of the item it destroys.
            WorldPartition.writeBehind().link(List.of(taker.getCharacterId(), giver.getCharacterId()), List.of());
            final Item stone = giver.getInventory().getItemByItemId(STONE_ID);
            giver.getInventory()
                    .transferItem(ItemProcessType.TRANSFER, stone.getObjectId(), 1, taker.getInventory(), giver, taker);
            ItemTransfers.take(ItemProcessType.DESTROY, taker, stone, 1, null);
            Shortcuts.put(giver, new Shortcut(PLACE, ShortcutType.ACTION, ACTION, -1, false));
        });
        unanswered = 1;
        // Linked once more, the two would be written in the other order.
        saveWhatIsLinked();

        assertThat(unanswered).as("one try failed").isZero();
        assertThat(shortcutToAnItem(giver)).isFalse();
        assertThat(stones(giver)).isZero();
        assertThat(stones(taker)).as("its own one").isOne();
        assertThatAllIsSaved(giver, taker);
    }

    @Test
    void repeatedSave_shouldStoreEachCharacterItsOwn_whenManyAreReadTogether() {
        final List<Player> players = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            players.add(login(storedCharacter()));
        }
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < players.size(); i++) {
                final Player player = players.get(i);
                ItemTransfers.take(
                        ItemProcessType.NONE, player, player.getInventory().getAdenaInstance(), i + 1, null);
                Shortcuts.put(player, new Shortcut(PLACE + i, ShortcutType.ACTION, ACTION, -1, false));
            }
        });
        unanswered = 1;
        saveTogether(players.toArray(Player[]::new));

        assertThat(unanswered).as("one try failed").isZero();
        for (int i = 0; i < players.size(); i++) {
            assertThat(adena(players.get(i))).isEqualTo(1_000 - (i + 1));
        }
        assertThatAllIsSaved(players.toArray(Player[]::new));
    }

    private void saveTogether(Player... players) {
        final List<UUID> ids = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            for (Player player : players) {
                ids.add(player.getCharacterId());
            }
            WorldPartition.writeBehind().link(ids, List.of());
        });
        saveWhatIsLinked();
    }

    private void saveWhatIsLinked() {
        for (int second = 0; second < 8; second++) {
            WorldLoopExtension.settle(executor);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }
        WorldLoopExtension.settle(executor);
    }

    private static void assertThatAllIsSaved(Player... players) {
        WorldLoopExtension.runInPass(() -> {
            for (Player player : players) {
                assertThat(WorldPartition.writeBehind().hasUnsavedChanges(player.getCharacterId()))
                        .as("%s has unsaved changes", player.getCharacterId())
                        .isFalse();
            }
        });
    }

    private static boolean shortcutToAnItem(Player player) {
        return JDBC.sql(
                        "SELECT EXISTS (SELECT 1 FROM character_shortcuts WHERE character_id = ? AND item_id IS NOT NULL)")
                .param(idOf(player))
                .query(Boolean.class)
                .single();
    }

    private static int stones(Player player) {
        return JDBC.sql("SELECT count(*) FROM items WHERE owner_id = ? AND item_template_id = ?")
                .param(idOf(player))
                .param(STONE_ID)
                .query(Integer.class)
                .single();
    }

    private static long adena(Player player) {
        return JDBC.sql("SELECT count FROM items WHERE owner_id = ? AND item_template_id = 57")
                .param(idOf(player))
                .query(Long.class)
                .single();
    }

    private static UUID idOf(Player player) {
        return WorldLoopExtension.callInPass(player::getCharacterId);
    }
}
