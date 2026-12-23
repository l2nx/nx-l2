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
import app.l2nx.highfive.reload.Reload;
import java.util.Collection;
import lombok.extern.slf4j.Slf4j;

/**
 * Loads administrator access levels and commands.
 * @author UnAfraid, Mobius
 */
@Slf4j
public class AdminData implements Reload<AccessRights> {
    private static final AccessLevel UNDEFINED = new AccessLevel();

    // Read off the loop too (mail GM check): a plain field is safe because the published maps are immutable.
    private AccessRights rights;

    protected AdminData() {
        swap(new AccessReader(false).read());
    }

    @Override
    public AccessRights read() {
        return new AccessReader(true).read();
    }

    @Override
    public void swap(AccessRights read) {
        rights = read;
        log.info(
                "Loaded {} access levels and {} access commands.",
                read.levels().size(),
                read.commands().size());
    }

    /** An undefined level yields a plain user's. */
    public AccessLevel getAccessLevel(int accessLevel) {
        if (accessLevel < 0) {
            return rights.levels().get(-1);
        }

        return rights.levels().getOrDefault(accessLevel, UNDEFINED);
    }

    public AccessLevel getMasterAccessLevel() {
        return rights.levels().get(rights.highestLevel());
    }

    public boolean hasAccessLevel(int accessLevel) {
        return rights.levels().containsKey(accessLevel);
    }

    /** Safe off the world loop: reads one published snapshot of the levels. */
    public boolean isGm(int accessLevel) {
        final AccessLevel level = rights.levels().get(accessLevel);
        return (level != null) && level.isGm();
    }

    public boolean hasAccess(String adminCommand, AccessLevel accessLevel) {
        final AccessRight accessRight = rights.commands().get(adminCommand);
        if (accessRight == null) {
            if ((accessLevel.getLevel() > 0) && (accessLevel.getLevel() == rights.highestLevel())) {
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
        final AccessRight accessRight = rights.commands().get(command);
        return (accessRight == null) || accessRight.requireConfirm();
    }

    public Collection<AccessRight> getAdminCommandAccessRights() {
        return rights.commands().values();
    }

    public static AdminData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AdminData INSTANCE = new AdminData();
    }
}
