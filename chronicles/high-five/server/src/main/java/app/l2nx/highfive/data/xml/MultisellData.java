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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.mechanics.multisell.ListContainer;
import app.l2nx.highfive.reload.Reload;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MultisellData implements Reload<Map<Integer, ListContainer>> {
    private Map<Integer, ListContainer> entries;

    protected MultisellData() {
        swap(new MultisellReader(false).read());
    }

    @Override
    public Map<Integer, ListContainer> read() {
        return new MultisellReader(true).read();
    }

    @Override
    public void swap(Map<Integer, ListContainer> lists) {
        entries = lists;
        log.info("Loaded {} multisell lists.", entries.size());
    }

    /** @return {@code null} when there is none */
    public ListContainer getList(int listId) {
        return entries.get(listId);
    }

    public static MultisellData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final MultisellData INSTANCE = new MultisellData();
    }
}
