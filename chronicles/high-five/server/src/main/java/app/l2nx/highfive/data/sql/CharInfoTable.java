/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.data.sql;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class CharInfoTable {
    private static volatile CharInfoTable instance;

    private final Map<Integer, String> names = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> accessLevels = new ConcurrentHashMap<>();

    private final CharacterRepository characterRepository;

    public CharInfoTable(CharacterRepository characterRepository) {
        this.characterRepository = characterRepository;
        instance = this;
    }

    /** Must run before any lookup: a character missing from the table does not exist. */
    public void load() {
        for (CharacterAccess character : characterRepository.findAllAccess()) {
            add(character);
        }

        log.info("Loaded {} char names.", names.size());
    }

    public void add(CharacterAccess character) {
        names.put(character.objectId(), character.name());
        accessLevels.put(character.objectId(), character.accessLevel());
    }

    public void addName(Player player) {
        if (player != null) {
            addName(player.getObjectId(), player.getName());
            accessLevels.put(player.getObjectId(), player.getAccessLevel().getLevel());
        }
    }

    private void addName(int objectId, String name) {
        if ((name != null) && !name.equals(names.get(objectId))) {
            names.put(objectId, name);
        }
    }

    public void removeName(int objId) {
        names.remove(objId);
        accessLevels.remove(objId);
    }

    public void setAccessLevel(int objectId, int accessLevel) {
        accessLevels.replace(objectId, accessLevel);
    }

    public int getIdByName(String name) {
        if ((name == null) || name.isEmpty()) {
            return -1;
        }

        for (Entry<Integer, String> entry : names.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(name)) {
                return entry.getKey();
            }
        }
        return -1;
    }

    public String getNameById(int id) {
        return names.get(id);
    }

    public int getAccessLevelById(int objectId) {
        return getNameById(objectId) != null ? accessLevels.get(objectId) : 0;
    }

    public boolean doesCharNameExist(String name) {
        return getIdByName(name) > 0;
    }

    // TODO: remove the static accessor when callers receive the bean through their constructor (#41).
    public static CharInfoTable getInstance() {
        final CharInfoTable current = instance;
        if (current == null) {
            throw new IllegalStateException("CharInfoTable is used before the Spring context created it.");
        }
        return current;
    }
}
