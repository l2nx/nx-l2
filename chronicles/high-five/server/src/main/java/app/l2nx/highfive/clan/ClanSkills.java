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
import app.l2nx.highfive.clan.view.ClanSkillsShown.SquadSkill;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** What a clan has learned: the skills of the whole clan, and those of its main unit and of each subunit. */
@Slf4j
@SingleWriter
@RequiredArgsConstructor
public final class ClanSkills {
    /** As the unit of a skill of the whole clan. */
    public static final int CLAN_WIDE = ClanSkillRepository.CLAN_WIDE;

    private static final int MAIN_UNIT = 0;

    private final ClanSubunits subunits;
    private final Int2ObjectLinkedOpenHashMap<Skill> ofTheClan = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<Skill> ofTheMainUnit = new Int2ObjectLinkedOpenHashMap<>();
    /** Rows whose skill or subunit is not there: they are kept, not deleted. */
    private List<ClanSkill> unplaced = List.of();

    /** After the subunits. */
    public void restore(List<ClanSkill> stored) {
        WorldPartition.assertOwner();
        final List<ClanSkill> left = new ArrayList<>();
        for (ClanSkill row : stored) {
            final Skill skill = SkillData.getInstance().getSkill(row.id().skillId(), row.skillLevel());
            if ((skill == null) || !add(row.id().pledgeType(), skill)) {
                log.warn("Skill {} is skipped: there is no such skill or subunit", row);
                left.add(row);
            }
        }
        unplaced = List.copyOf(left);
    }

    public List<ClanSkill> getRows(UUID clanId) {
        WorldPartition.assertOwner();
        final List<ClanSkill> rows = new ArrayList<>(unplaced);
        ofTheClan.values().forEach(skill -> rows.add(row(clanId, of(CLAN_WIDE, skill))));
        getOfAllUnits().forEach(skill -> rows.add(row(clanId, skill)));
        return rows;
    }

    private static ClanSkill row(UUID clanId, SquadSkill skill) {
        return ClanSkill.builder()
                .id(new ClanSkill.Key(clanId, skill.id(), skill.subunit()))
                .skillLevel(skill.level())
                .build();
    }

    /**
     * @param unit 0 for the main unit, {@link #CLAN_WIDE} for the whole clan
     * @return {@code false} when the clan has no such subunit
     */
    public boolean add(int unit, Skill skill) {
        WorldPartition.assertOwner();
        if (unit == CLAN_WIDE) {
            ofTheClan.put(skill.getId(), skill);
            return true;
        }
        if (unit == MAIN_UNIT) {
            ofTheMainUnit.put(skill.getId(), skill);
            return true;
        }
        final ClanSubunit subunit = subunits.get(unit);
        if (subunit == null) {
            return false;
        }
        subunit.addSkill(skill);
        return true;
    }

    /** @return the skill of the whole clan, {@code null} for none */
    public Skill get(int id) {
        WorldPartition.assertOwner();
        return ofTheClan.get(id);
    }

    /** A copy in the order they were learned. */
    public List<Skill> getOfTheClan() {
        WorldPartition.assertOwner();
        return List.copyOf(ofTheClan.values());
    }

    /** Those of the clan and of all its units; one that several units have comes once for each. */
    public List<Skill> getAll() {
        WorldPartition.assertOwner();
        final List<Skill> all = new ArrayList<>(ofTheClan.values());
        all.addAll(ofTheMainUnit.values());
        subunits.getAll().forEach(subunit -> all.addAll(subunit.getSkills()));
        return all;
    }

    /**
     * A copy in the order they were learned.
     *
     * @param unit 0 for the main unit; empty when the clan has no such subunit
     */
    public List<Skill> getOfUnit(int unit) {
        WorldPartition.assertOwner();
        if (unit == MAIN_UNIT) {
            return List.copyOf(ofTheMainUnit.values());
        }
        final ClanSubunit subunit = subunits.get(unit);
        return subunit == null ? List.of() : subunit.getSkills();
    }

    /** The main unit first. */
    public List<SquadSkill> getOfAllUnits() {
        WorldPartition.assertOwner();
        final List<SquadSkill> squad = new ArrayList<>();
        ofTheMainUnit.values().forEach(skill -> squad.add(of(MAIN_UNIT, skill)));
        for (ClanSubunit subunit : subunits.getAll()) {
            subunit.getSkills().forEach(skill -> squad.add(of(subunit.getType(), skill)));
        }
        return squad;
    }

    private static SquadSkill of(int unit, Skill skill) {
        return new SquadSkill(unit, skill.getId(), skill.getLevel());
    }

    /** Whether the main unit or any subunit can learn this level next. */
    public boolean isNextForAnyUnit(int id, int level) {
        WorldPartition.assertOwner();
        return isNextForUnit(MAIN_UNIT, id, level)
                || subunits.getAll().stream().anyMatch(subunit -> isNextForUnit(subunit.getType(), id, level));
    }

    /** @param unit from the client: the academy learns nothing, nor does a subunit there is not */
    public boolean isNextForUnit(int unit, int id, int level) {
        WorldPartition.assertOwner();
        if ((unit == Clan.SUBUNIT_ACADEMY) || ((unit != MAIN_UNIT) && (subunits.get(unit) == null))) {
            return false;
        }
        final int known = getOfUnit(unit).stream()
                .filter(skill -> skill.getId() == id)
                .mapToInt(Skill::getLevel)
                .findFirst()
                .orElse(0);
        return level == (known + 1);
    }
}
