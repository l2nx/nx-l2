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
package app.l2nx.highfive.entity.clan;

/** The rights of a rank in its clan. The client knows them as a mask with one bit for each {@link ClanAccess}. */
public record ClanPrivileges(int mask) {
    public static final ClanPrivileges NONE = new ClanPrivileges(0);
    /** The leader has them whatever their rank. */
    public static final ClanPrivileges ALL = new ClanPrivileges((1 << ClanAccess.values().length) - 1);

    /** Whoever is in the academy may not invite, dismiss, manage or decide for the clan. */
    public static final ClanPrivileges MOST_OF_THE_ACADEMY = new ClanPrivileges(ClanAccess.ACCESS_WAREHOUSE.getMask()
            | ClanAccess.HALL_OPEN_DOOR.getMask()
            | ClanAccess.CASTLE_OPEN_DOOR.getMask());

    /** Nothing in the other is missing here. The client may have sent bits that are no right, they do not count. */
    public boolean includes(ClanPrivileges other) {
        for (ClanAccess access : ClanAccess.values()) {
            if ((access != ClanAccess.NONE) && other.has(access) && !has(access)) {
                return false;
            }
        }
        return true;
    }

    public boolean has(ClanAccess access) {
        return (mask & access.getMask()) != 0;
    }
}
