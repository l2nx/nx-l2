/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
