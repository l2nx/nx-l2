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

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.NameSettings;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.util.Names;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class PetNameTable {
    private static PetNameTable instance;

    private final PetRepository petRepository;
    private final BackgroundQueries queries;
    private final Supplier<NameSettings> settings;

    public PetNameTable(PetRepository petRepository, BackgroundQueries queries, Supplier<NameSettings> settings) {
        this.petRepository = petRepository;
        this.queries = queries;
        this.settings = settings;
        instance = this;
    }

    /**
     * Pets of every character are asked, loaded or not, so the database answers off the loop.
     *
     * @param exists on the world loop: whether a pet of that kind has the name
     */
    public void checkPetName(String name, int petNpcId, Consumer<Boolean> exists) {
        final int petItemId = PetDataTable.getInstance().getPetItemsByNpc(petNpcId);
        queries.run(() -> petRepository.nameExists(name, petItemId), WorldPartition::offer, exists);
    }

    public boolean isValidPetName(String name) {
        // Only allow alphanumeric names.
        if (!Names.isPlain(name)) {
            return false;
        }

        return settings.get().pet().matcher(name).matches();
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static PetNameTable getInstance() {
        final PetNameTable current = instance;
        if (current == null) {
            throw new IllegalStateException("PetNameTable is used before the Spring context created it.");
        }
        return current;
    }
}
