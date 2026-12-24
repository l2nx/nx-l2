/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.account.model.StoredAccount;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterSkill;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Logs a character in that does not exist, before the port opens. Otherwise the first player pays for it in the middle of a
 * pass: the JVM makes the class of a lambda when its line first runs, and a login has more than two hundred of them. The
 * first message to a player builds the tables of all messages, 160 ms and more.
 *
 * <p>The character is built from rows as a real one and shown to a client of each protocol. It never enters the world, is not
 * registered for saves, and nothing of it is left.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginWarmUp {
    /** After so many no entry was measured that takes much longer than the others; ten were too few. */
    static final int ROUNDS = 30;

    /** Longer than a character may be called: no real one loses its name to it. */
    private static final String NAME = "The warm-up of the login";

    private static final PlayerClass CLASS = PlayerClass.DUELIST;
    private static final PlayerClass SUBCLASS = PlayerClass.STORM_SCREAMER;
    private static final int LEVEL = 80;
    private static final int ADENA = 57;
    private static final int SOULSHOT = 1_835;
    private static final int SQUIRES_SWORD = 2_369;
    private static final int SQUIRES_SHIRT = 1_146;
    private static final int SWORDS = 40;

    private final CharacterLoader characters;
    private final UnconnectedClients clients;

    /**
     * A failure costs only the warm-up: the server starts without it.
     *
     * @return whether it went through
     */
    public boolean run() {
        WorldPartition.assertOwner();
        final long start = ClockBridge.gameMillis();
        try {
            final List<GameClient> viewers = clients.ofEachProtocol();
            for (int round = 0; round < ROUNDS; round++) {
                for (GameClient viewer : viewers) {
                    logIn(viewer);
                }
            }
            log.info("Warmed up the login by {} rounds in {} ms", ROUNDS, ClockBridge.gameMillis() - start);
            return true;
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.warn("The login is not warmed up, the first player waits longer", e);
            return false;
        }
    }

    private void logIn(GameClient viewer) {
        characters.rehearse(sample(), player -> {
            player.setClient(viewer);
            viewer.setPlayer(player);
            try {
                PlayerWorldEntry.showWindows(player);
            } finally {
                viewer.setPlayer(null);
                player.setClient(null);
            }
        });
    }

    private static StoredCharacter sample() {
        final UUID id = EntityIds.next();
        return StoredCharacter.builder()
                .characterId(id)
                .character(CharacterEntity.builder()
                        .id(id)
                        .accountId(EntityIds.next())
                        .name(NAME)
                        .classId(CLASS.getId())
                        .baseClassId(CLASS.getId())
                        .level(LEVEL)
                        .exp(ExperienceData.getInstance().getExpForLevel(LEVEL))
                        .currentHp(1_000)
                        .currentCp(1_000)
                        .currentMp(1_000)
                        .build())
                .subclasses(List.of(CharacterSubclass.builder()
                        .id(new CharacterSubclass.Key(id, 1))
                        .classId(SUBCLASS.getId())
                        .level(LEVEL)
                        .exp(ExperienceData.getInstance().getExpForLevel(LEVEL))
                        .build()))
                .otherCharacters(Map.of())
                .inventory(bag(id))
                .warehouse(List.of(item(id, SQUIRES_SHIRT, 1, ItemLocation.WAREHOUSE, null)))
                .freight(List.of())
                .skills(Map.of(0, skills(id)))
                .skillSaves(Map.of())
                .shortcuts(Map.of())
                .premiumItems(List.of())
                .petItems(List.of())
                .itemReuses(List.of())
                .friends(List.of())
                .blocked(List.of())
                .contacts(Map.of())
                .account(StoredAccount.NONE)
                .rebirthSkillIds(List.of())
                .summons(List.of())
                .summonSkillSaves(List.of())
                .offlineTradeItems(List.of())
                .offlinePlaySettings(List.of())
                .ofSlices(SavedRows.NONE)
                .worldEntry(StoredCharacter.WorldEntry.builder()
                        .transmogItemIds(List.of())
                        .build())
                .build();
    }

    private static List<ItemEntity> bag(UUID owner) {
        final List<ItemEntity> bag = new ArrayList<>();
        bag.add(item(owner, ADENA, 1_000_000, ItemLocation.INVENTORY, null));
        bag.add(item(owner, SOULSHOT, 1_000, ItemLocation.INVENTORY, null));
        for (int i = 0; i < SWORDS; i++) {
            bag.add(item(owner, SQUIRES_SWORD, 1, ItemLocation.INVENTORY, null));
        }
        bag.add(item(owner, SQUIRES_SWORD, 1, ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_RHAND));
        bag.add(item(owner, SQUIRES_SHIRT, 1, ItemLocation.PAPERDOLL, Inventory.PAPERDOLL_CHEST));
        return bag;
    }

    private static ItemEntity item(UUID owner, int template, long count, ItemLocation location, Integer slot) {
        return ItemEntity.builder()
                .id(EntityIds.next())
                .ownerId(owner)
                .itemTemplateId(template)
                .count(count)
                .location(location)
                .locationSlot(slot)
                .build();
    }

    // Those the class may learn at its level: another skill would be punished as a forbidden one.
    private static List<CharacterSkill> skills(UUID owner) {
        final Map<Integer, Integer> levels = new HashMap<>();
        SkillTreeData.getInstance().getCompleteClassSkillTree(CLASS).values().stream()
                .filter(skill -> skill.getGetLevel() <= LEVEL)
                .forEach(skill -> levels.merge(skill.getSkillId(), skill.getSkillLevel(), Math::max));
        return levels.entrySet().stream()
                .map(skill -> new CharacterSkill(
                        CharacterSkill.Key.builder()
                                .characterId(owner)
                                .classIndex(0)
                                .skillId(skill.getKey())
                                .build(),
                        skill.getValue()))
                .toList();
    }
}
