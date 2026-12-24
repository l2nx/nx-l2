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
package app.l2nx.highfive.clan;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.List;

/** A part of a clan with its own members and skills: the academy, a royal guard or an order of knights. */
@SingleWriter
public final class ClanSubunit {
    private final int type;
    private String name;
    private int leaderId;
    private boolean reinforced;
    private final Int2ObjectLinkedOpenHashMap<Skill> skills = new Int2ObjectLinkedOpenHashMap<>();

    /** @param leaderId 0 for the academy and for a subunit nobody leads */
    public ClanSubunit(int type, String name, int leaderId) {
        this.type = type;
        this.name = name;
        this.leaderId = leaderId;
    }

    public int getType() {
        WorldPartition.assertOwner();
        return type;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public void setName(String name) {
        WorldPartition.assertOwner();
        this.name = name;
    }

    public int getLeaderId() {
        WorldPartition.assertOwner();
        return leaderId;
    }

    public void setLeaderId(int leaderId) {
        WorldPartition.assertOwner();
        this.leaderId = leaderId;
    }

    /** Paid for: an order of knights then has room for more. */
    public boolean isReinforced() {
        WorldPartition.assertOwner();
        return reinforced;
    }

    public void reinforce() {
        WorldPartition.assertOwner();
        reinforced = true;
    }

    public void addSkill(Skill skill) {
        WorldPartition.assertOwner();
        skills.put(skill.getId(), skill);
    }

    /** A read-only snapshot in the order the skills were learned. */
    public List<Skill> getSkills() {
        WorldPartition.assertOwner();
        return List.copyOf(skills.values());
    }
}
