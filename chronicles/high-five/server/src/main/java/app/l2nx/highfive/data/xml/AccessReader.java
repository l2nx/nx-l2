/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
