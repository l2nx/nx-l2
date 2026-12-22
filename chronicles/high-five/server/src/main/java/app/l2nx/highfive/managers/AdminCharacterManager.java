/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The boolean results tell whether a character of that name exists.
 */
@Component
@SingleWriter
public class AdminCharacterManager {
    private static AdminCharacterManager instance;

    private final CharacterRepository characterRepository;
    private final CharacterShortcutRepository shortcutRepository;
    private final ItemRepository itemRepository;
    private final TransactionTemplate transactionTemplate;
    private final CharInfoTable characterInfo;
    private final PlayerPersistenceManager persistence;

    public AdminCharacterManager(
            CharacterRepository characterRepository,
            CharacterShortcutRepository shortcutRepository,
            ItemRepository itemRepository,
            TransactionTemplate transactionTemplate,
            CharInfoTable characterInfo,
            PlayerPersistenceManager persistence) {
        this.characterRepository = characterRepository;
        this.shortcutRepository = shortcutRepository;
        this.itemRepository = itemRepository;
        this.transactionTemplate = transactionTemplate;
        this.characterInfo = characterInfo;
        this.persistence = persistence;
        instance = this;
    }

    public boolean moveCharacter(String name, int x, int y, int z, Consumer<Player> inWorld) {
        WorldPartition.assertOwner();
        return applyToCharacter(name, inWorld, id -> characterRepository.updatePositionByName(name, x, y, z));
    }

    public boolean clearClanJoinPenalty(String name, Consumer<Player> inWorld) {
        WorldPartition.assertOwner();
        return applyToCharacter(name, inWorld, id -> characterRepository.clearClanJoinPenaltyByName(name));
    }

    public boolean clearClanCreatePenalty(String name, Consumer<Player> inWorld) {
        WorldPartition.assertOwner();
        return applyToCharacter(name, inWorld, id -> characterRepository.clearClanCreatePenaltyByName(name));
    }

    /**
     * Moves a stuck character to the given location, drops its shortcuts and takes off its equipment.
     */
    public boolean repairCharacter(String name, int x, int y, int z, Consumer<Player> inWorld) {
        WorldPartition.assertOwner();
        final int handle = characterInfo.getIdByName(name);
        if (handle < 0) {
            return false;
        }

        persistence.applyToCharacter(
                handle,
                inWorld,
                id -> transactionTemplate.executeWithoutResult(status -> {
                    characterRepository.updatePositionByName(name, x, y, z);
                    shortcutRepository.deleteAllByCharacterName(name);
                    itemRepository.unequipAll(handle);
                }));
        return true;
    }

    private boolean applyToCharacter(String name, Consumer<Player> inWorld, Consumer<UUID> absent) {
        final int handle = characterInfo.getIdByName(name);
        if (handle < 0) {
            return false;
        }

        persistence.applyToCharacter(handle, inWorld, absent);
        return true;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static AdminCharacterManager getInstance() {
        WorldPartition.assertOwner();
        final AdminCharacterManager current = instance;
        if (current == null) {
            throw new IllegalStateException("AdminCharacterManager is used before the Spring context created it.");
        }
        return current;
    }
}
