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
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private static final String QUEST_STATE_VARIABLE = "<state>";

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

    /**
     * @return the names of the quests the loaded character has a state of, in name order
     */
    public List<String> findQuestNames(Player target) {
        WorldPartition.assertOwner();
        return target.questRows().stream()
                .filter(row -> QUEST_STATE_VARIABLE.equals(row.id().name()))
                .map(row -> row.id().questName())
                .sorted()
                .toList();
    }

    public List<String> findQuestNames(Player target, String state) {
        WorldPartition.assertOwner();
        return target.questRows().stream()
                .filter(row -> QUEST_STATE_VARIABLE.equals(row.id().name()) && state.equals(row.content()))
                .map(row -> row.id().questName())
                .sorted()
                .toList();
    }

    /**
     * @return the variables of the quest by name, its state excluded; a value may be {@code null}
     */
    public Map<String, String> findQuestVariables(Player target, String questName) {
        WorldPartition.assertOwner();
        final Map<String, String> variables = new LinkedHashMap<>();
        for (CharacterQuestVariable variable : target.questRows()) {
            if (questName.equals(variable.id().questName())
                    && !QUEST_STATE_VARIABLE.equals(variable.id().name())) {
                variables.put(variable.id().name(), variable.content());
            }
        }
        return variables;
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
