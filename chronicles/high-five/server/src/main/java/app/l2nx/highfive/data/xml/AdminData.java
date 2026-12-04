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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;

/**
 * Loads administrator access levels and commands.
 * @author UnAfraid, Mobius
 */
@Slf4j
public class AdminData implements IXmlReader {

    private static final AccessLevel UNDEFINED = new AccessLevel();

    // Read off the loop too (a mail transaction asks whether a receiver is a GM), so a load publishes a new map whole.
    private volatile Map<Integer, AccessLevel> accessLevels = Map.of();
    private Map<Integer, AccessLevel> parsedLevels;
    private final Map<String, AccessRight> adminCommandAccessRights = new LinkedHashMap<>();
    private final Map<Player, Boolean> gmList = new ConcurrentHashMap<>();
    private int highestLevel = 0;

    protected AdminData() {
        load();
    }

    @Override
    public synchronized void load() {
        parsedLevels = new HashMap<>();
        adminCommandAccessRights.clear();

        parseDatapackFile("config/AccessLevels.xml");
        accessLevels = Map.copyOf(parsedLevels);
        parsedLevels = null;
        log.info("Loaded {} access levels.", accessLevels.size());

        parseDatapackFile("config/AdminCommands.xml");
        log.info("Loaded {} access commands.", adminCommandAccessRights.size());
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
                            if (level.getLevel() > highestLevel) {
                                highestLevel = level.getLevel();
                            }

                            parsedLevels.put(level.getLevel(), level);
                            break;
                        }
                        case "admin": {
                            final StatSet set = new StatSet(parseAttributes(d));
                            final AccessRight command = new AccessRight(set);
                            adminCommandAccessRights.put(command.getCommand(), command);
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
        AccessRight accessRight = adminCommandAccessRights.get(adminCommand);
        if (accessRight == null) {
            // Trying to avoid the spam for next time when the GM would try to use the same command.
            if ((accessLevel.getLevel() > 0) && (accessLevel.getLevel() == highestLevel)) {
                accessRight = new AccessRight(adminCommand, "", true, accessLevel.getLevel());
                adminCommandAccessRights.put(accessRight.getCommand(), accessRight);
                log.info(
                        "No rights defined for admin command {} auto setting accesslevel: {} !",
                        adminCommand,
                        accessLevel.getLevel());
            } else {
                log.info("No rights defined for admin command {} !", adminCommand);
                return false;
            }
        }

        return accessRight.hasAccess(accessLevel);
    }

    public boolean requireConfirm(String command) {
        final AccessRight accessRight = adminCommandAccessRights.get(command);
        if (accessRight == null) {
            log.info("No rights defined for admin command {}.", command);
            return false;
        }

        return accessRight.requireConfirm();
    }

    public Collection<Player> getAllGms(boolean includeHidden) {
        final List<Player> result = new ArrayList<>();
        for (Entry<Player, Boolean> entry : gmList.entrySet()) {
            if (includeHidden || !entry.getValue()) {
                result.add(entry.getKey());
            }
        }

        return result;
    }

    public Collection<String> getAllGmNames(boolean includeHidden) {
        final List<String> result = new ArrayList<>();
        for (Entry<Player, Boolean> entry : gmList.entrySet()) {
            if (!entry.getValue()) {
                result.add(entry.getKey().getName());
            } else if (includeHidden) {
                result.add(entry.getKey().getName() + " (invis)");
            }
        }

        return result;
    }

    public void addGm(Player player, boolean hidden) {
        gmList.put(player, hidden);
    }

    public void deleteGm(Player player) {
        gmList.remove(player);
    }

    public boolean isGmOnline(boolean includeHidden) {
        for (Entry<Player, Boolean> entry : gmList.entrySet()) {
            if (includeHidden || !entry.getValue()) {
                return true;
            }
        }

        return false;
    }

    public void sendListToPlayer(Player player) {
        if (isGmOnline(player.isGM())) {
            player.sendPacket(SystemMessageId.GM_LIST);
            for (String name : getAllGmNames(player.isGM())) {
                final SystemMessage sm = new SystemMessage(SystemMessageId.GM_C1);
                sm.addString(name);
                player.sendPacket(sm);
            }
        } else {
            player.sendPacket(
                    SystemMessageId
                            .THERE_ARE_NO_GMS_CURRENTLY_VISIBLE_IN_THE_PUBLIC_LIST_AS_THEY_MAY_BE_PERFORMING_OTHER_FUNCTIONS_AT_THE_MOMENT);
        }
    }

    public void broadcastToGMs(ServerPacket packet) {
        for (Player player : getAllGms(true)) {
            player.sendPacket(packet);
        }
    }

    public void broadcastMessageToGMs(String message) {
        for (Player player : getAllGms(true)) {
            player.sendMessage(message);
        }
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
