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

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.Collection;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class CharInfoTable {
    private static CharInfoTable instance;

    private final Int2ObjectOpenHashMap<String> names = new Int2ObjectOpenHashMap<>();
    /** Lower-case names: players look each other up whatever the case, and clients ask often. */
    private final Object2IntOpenHashMap<String> idsByName = new Object2IntOpenHashMap<>();

    private final Int2IntOpenHashMap accessLevels = new Int2IntOpenHashMap();

    private final CharacterRepository characterRepository;

    public CharInfoTable(CharacterRepository characterRepository) {
        this.characterRepository = characterRepository;
        idsByName.defaultReturnValue(-1);
        instance = this;
    }

    /** Must run before any lookup: a character missing from the table does not exist. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final Collection<CharacterAccess> stored = characterRepository.findAllAccess();
        // As many again may be created before the next start: a table that grows would hold the pass that creates one.
        names.ensureCapacity(2 * stored.size());
        idsByName.ensureCapacity(2 * stored.size());
        accessLevels.ensureCapacity(2 * stored.size());
        for (CharacterAccess character : stored) {
            add(character);
        }

        log.info("Loaded {} char names.", names.size());
    }

    public void add(CharacterAccess character) {
        WorldPartition.assertOwner();
        addName(character.objectId(), character.name());
        accessLevels.put(character.objectId(), character.accessLevel());
    }

    public void addName(Player player) {
        WorldPartition.assertOwner();
        if (player != null) {
            addName(player.getObjectId(), player.getName());
            accessLevels.put(player.getObjectId(), player.getAccessLevel().getLevel());
        }
    }

    private void addName(int objectId, String name) {
        if ((name != null) && !name.equals(names.get(objectId))) {
            dropName(objectId);
            names.put(objectId, name);
            idsByName.put(name.toLowerCase(Locale.ROOT), objectId);
        }
    }

    public void removeName(int objId) {
        WorldPartition.assertOwner();
        dropName(objId);
        accessLevels.remove(objId);
    }

    private void dropName(int objectId) {
        final String name = names.remove(objectId);
        if (name != null) {
            idsByName.remove(name.toLowerCase(Locale.ROOT), objectId);
        }
    }

    public void setAccessLevel(int objectId, int accessLevel) {
        WorldPartition.assertOwner();
        accessLevels.replace(objectId, accessLevel);
    }

    public int getIdByName(String name) {
        WorldPartition.assertOwner();
        return (name == null) ? -1 : idsByName.getInt(name.toLowerCase(Locale.ROOT));
    }

    public String getNameById(int id) {
        WorldPartition.assertOwner();
        return names.get(id);
    }

    public int getAccessLevelById(int objectId) {
        WorldPartition.assertOwner();
        return names.containsKey(objectId) ? accessLevels.get(objectId) : 0;
    }

    public boolean doesCharNameExist(String name) {
        WorldPartition.assertOwner();
        return getIdByName(name) > 0;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static CharInfoTable getInstance() {
        WorldPartition.assertOwner();
        final CharInfoTable current = instance;
        if (current == null) {
            throw new IllegalStateException("CharInfoTable is used before the Spring context created it.");
        }
        return current;
    }
}
