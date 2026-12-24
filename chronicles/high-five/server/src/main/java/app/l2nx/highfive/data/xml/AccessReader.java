/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.holders.AccessRight;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.w3c.dom.Document;

@RequiredArgsConstructor
class AccessReader implements IXmlReader {
    private final Map<Integer, AccessLevel> levels = new HashMap<>();
    private final Map<String, AccessRight> commands = new LinkedHashMap<>();
    private final boolean refusesBadFiles;

    /** Without levels and commands there is no game master: neither the start nor a reload goes on. */
    AccessRights read() {
        load();
        if (levels.isEmpty() || commands.isEmpty()) {
            throw new IllegalStateException("AccessLevels.xml or AdminCommands.xml gives no rights at all");
        }
        return AccessRights.of(levels, commands);
    }

    @Override
    public void load() {
        parseDatapackFile("config/AccessLevels.xml");
        parseDatapackFile("config/AdminCommands.xml");
    }

    @Override
    public boolean refusesBadFiles() {
        return refusesBadFiles;
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, "list", list -> {
            forEach(list, "access", node -> {
                final AccessLevel level = new AccessLevel(new StatSet(parseAttributes(node)));
                levels.put(level.getLevel(), level);
            });
            forEach(list, "admin", node -> {
                final AccessRight right = new AccessRight(new StatSet(parseAttributes(node)));
                commands.put(right.getCommand(), right);
            });
        });
    }
}
