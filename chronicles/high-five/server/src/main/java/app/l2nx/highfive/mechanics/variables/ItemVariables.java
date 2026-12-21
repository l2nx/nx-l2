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
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.ItemVariable;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;

/**
 * The variables of an item, saved with the item's row as its children.
 *
 * @author UnAfraid, Mobius
 */
@Slf4j
@SingleWriter
public class ItemVariables extends Variables {

    public static final String TRANSMOG_ID = "transmogId";

    /** Reads the variables of a stored item loaded without them. */
    public ItemVariables(int objectId) {
        WorldPartition.assertOwner();
        try {
            ItemManager.getInstance().findVariables(objectId).forEach(this::load);
        } catch (DataAccessException e) {
            log.warn("Could not restore variables for: {}", objectId, e);
        }
    }

    public ItemVariables(Collection<ItemVariable> stored) {
        WorldPartition.assertOwner();
        stored.forEach(variable -> load(variable.name(), variable.content()));
    }

    /** An empty value is no value and has no row. */
    public Set<ItemVariable> rows() {
        WorldPartition.assertOwner();
        return allValues().entrySet().stream()
                .map(variable -> ItemVariable.builder()
                        .name(variable.getKey())
                        .content(contentOf(variable.getValue()))
                        .build())
                .filter(variable -> variable.content() != null)
                .collect(Collectors.toSet());
    }
}
