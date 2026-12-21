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
package app.l2nx.highfive.mechanics.variables;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;

/**
 * Persistent variables saved whole: a save writes them when anything changed since the last load or save.
 * @author UnAfraid, Mobius
 */
@Slf4j
@SingleWriter
public abstract class AbstractVariables extends Variables {
    private boolean changed;

    /** Without {@code markAsChanged} the value is not written by the next save: for values just restored. */
    public void set(String name, String value, boolean markAsChanged) {
        WorldPartition.assertOwner();
        changed |= markAsChanged;
        super.put(name, value);
    }

    public boolean saveNow() {
        WorldPartition.assertOwner();
        if (!changed) {
            return false;
        }

        try {
            persist();
            changed = false;
            return true;
        } catch (DataAccessException e) {
            log.warn("Could not update variables for: {}", variablesKey(), e);
            return false;
        }
    }

    /**
     * @throws DataAccessException when the write fails; the changes stay pending
     */
    protected abstract void persist();

    protected abstract String variablesKey();

    public boolean hasChanges() {
        WorldPartition.assertOwner();
        return changed;
    }

    // A null value, which the put ignores, still counts as a change.
    @Override
    protected void put(String name, Object value) {
        changed = true;
        super.put(name, value);
    }

    @Override
    protected void delete(String name) {
        changed = true;
        super.delete(name);
    }

    protected void markSaved() {
        changed = false;
    }
}
