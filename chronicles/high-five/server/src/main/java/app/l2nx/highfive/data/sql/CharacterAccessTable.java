/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class CharacterAccessTable {
    private static CharacterAccessTable instance;

    private final CharacterRepository characters;
    private final CharInfoTable characterInfo;
    private final PlayerPersistenceManager persistence;

    public CharacterAccessTable(
            CharacterRepository characters, CharInfoTable characterInfo, PlayerPersistenceManager persistence) {
        this.characters = characters;
        this.characterInfo = characterInfo;
        this.persistence = persistence;
        instance = this;
    }

    /** The rights were read anew: whoever has a level in the world gets it as it is now. */
    public void refreshOnline() {
        WorldPartition.assertOwner();
        if (GeneralConfig.EVERYBODY_HAS_ADMIN_RIGHTS) {
            // Everybody shows the highest level then, which must not become their own.
            return;
        }

        for (Player player : World.getPlayers()) {
            final int level = player.getAccessLevel().getLevel();
            if (level != 0) {
                player.setAccessLevel(level);
            }
        }
    }

    /**
     * @return whether a character of that name exists
     */
    public boolean setAccessLevel(String characterName, int accessLevel, Consumer<Player> inWorld) {
        final int handle = characterInfo.getIdByName(characterName);
        if (handle < 0) {
            return false;
        }

        setAccessLevel(handle, accessLevel, inWorld);
        return true;
    }

    public void setAccessLevel(int characterHandle, int accessLevel, Consumer<Player> inWorld) {
        characterInfo.setAccessLevel(characterHandle, accessLevel);
        persistence.applyToCharacter(
                characterHandle, inWorld, id -> characters.updateAccessLevel(characterHandle, accessLevel));
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CharacterAccessTable getInstance() {
        final CharacterAccessTable current = instance;
        if (current == null) {
            throw new IllegalStateException("CharacterAccessTable is used before the Spring context created it.");
        }
        return current;
    }
}
