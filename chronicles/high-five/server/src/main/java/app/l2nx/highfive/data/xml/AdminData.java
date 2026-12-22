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

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.holders.AccessRight;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

/**
 * Loads administrator access levels and commands.
 * @author UnAfraid, Mobius
 */
@Slf4j
public class AdminData implements IXmlReader {

    private static final AccessLevel UNDEFINED = new AccessLevel();

    // Read off the loop too (mail GM check): a plain field is safe because the published map is immutable.
    private Map<Integer, AccessLevel> accessLevels = Map.of();
    private Map<String, AccessRight> adminCommandAccessRights = Map.of();
    private Map<Integer, AccessLevel> parsedLevels;
    private Map<String, AccessRight> parsedCommandAccessRights;
    private int highestLevel = 0;

    protected AdminData() {
        load();
    }

    @Override
    public void load() {
        parsedLevels = new HashMap<>();
        parsedCommandAccessRights = new LinkedHashMap<>();

        parseFiles();
        // A file that cannot be read must not take the rights of everybody.
        if (parsedLevels.isEmpty() || parsedCommandAccessRights.isEmpty()) {
            log.error("The access levels or the access commands are empty, the rights stay as they were.");
        } else {
            highestLevel = Collections.max(parsedLevels.keySet());
            accessLevels = Map.copyOf(parsedLevels);
            adminCommandAccessRights = Collections.unmodifiableMap(parsedCommandAccessRights);
        }

        parsedLevels = null;
        parsedCommandAccessRights = null;
        log.info("Loaded {} access levels.", accessLevels.size());
        log.info("Loaded {} access commands.", adminCommandAccessRights.size());
    }

    void parseFiles() {
        parseDatapackFile("config/AccessLevels.xml");
        parseDatapackFile("config/AdminCommands.xml");
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, n -> {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                forEach(n, d -> {
                    switch (d.getNodeName()) {
                        case "access": {
                            final StatSet set = new StatSet(parseAttributes(d));
                            final AccessLevel level = new AccessLevel(set);
                            parsedLevels.put(level.getLevel(), level);
                            break;
                        }
                        case "admin": {
                            final StatSet set = new StatSet(parseAttributes(d));
                            final AccessRight command = new AccessRight(set);
                            parsedCommandAccessRights.put(command.getCommand(), command);
                            break;
                        }
                    }
                });
            }
        });
    }

    /** An undefined level yields a plain user's. */
    public AccessLevel getAccessLevel(int accessLevel) {
        if (accessLevel < 0) {
            return accessLevels.get(-1);
        }

        return accessLevels.getOrDefault(accessLevel, UNDEFINED);
    }

    public AccessLevel getMasterAccessLevel() {
        return accessLevels.get(highestLevel);
    }

    public boolean hasAccessLevel(int accessLevel) {
        return accessLevels.containsKey(accessLevel);
    }

    /** Safe off the world loop: reads one published snapshot of the levels. */
    public boolean isGm(int accessLevel) {
        final AccessLevel level = accessLevels.get(accessLevel);
        return (level != null) && level.isGm();
    }

    public boolean hasAccess(String adminCommand, AccessLevel accessLevel) {
        final AccessRight accessRight = adminCommandAccessRights.get(adminCommand);
        if (accessRight == null) {
            if ((accessLevel.getLevel() > 0) && (accessLevel.getLevel() == highestLevel)) {
                log.info(
                        "No rights defined for admin command {}, allowed to the master access level {}.",
                        adminCommand,
                        accessLevel.getLevel());
                return true;
            }

            log.info("No rights defined for admin command {} !", adminCommand);
            return false;
        }

        return accessRight.hasAccess(accessLevel);
    }

    public boolean requireConfirm(String command) {
        final AccessRight accessRight = adminCommandAccessRights.get(command);
        return (accessRight == null) || accessRight.requireConfirm();
    }

    public Collection<AccessRight> getAdminCommandAccessRights() {
        return adminCommandAccessRights.values();
    }

    public static AdminData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AdminData INSTANCE = new AdminData();
    }
}
