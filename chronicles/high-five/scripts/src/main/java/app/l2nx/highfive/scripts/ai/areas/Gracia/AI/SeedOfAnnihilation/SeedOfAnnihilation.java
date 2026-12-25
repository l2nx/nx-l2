/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.SeedOfAnnihilation;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.SavedDates;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Each region of the seed gives those inside one of three blessings, which its furnaces show. Every Monday they are dealt anew.
 *
 * @author Gigiikun
 */
@RequiredArgsConstructor
public final class SeedOfAnnihilation implements Script {
    private static final int BOMONA = 32739;
    private static final int FURNACE = 18928;
    private static final SkillHolder SOUL_WEAKNESS = new SkillHolder(6408, 1);
    private static final SkillHolder TREYKAN_TRANSFORMATION = new SkillHolder(6649, 1);

    private static final Map<Integer, Location> WAY_BEHIND_A_GATE = Map.of(
            60002, new Location(-213175, 182648, -10992),
            60003, new Location(-181317, 186711, -10528),
            60004, new Location(-180211, 182984, -15152),
            60005, new Location(-179275, 186802, -10720));

    /** An index of {@link #DEALS}. */
    private static final ServerValue BUFFS_NOW = ServerValue.named("SeedOfAnnihilation", "buffsNow");

    private static final ServerValue NEXT_CHANGE_AT = ServerValue.named("SeedOfAnnihilation", "nextChangeAt");
    private static final LocalTime TIME_OF_THE_CHANGE = LocalTime.of(13, 0);

    /** What {@link Region#values()} get. */
    private static final List<List<Blessing>> DEALS = List.of(
            List.of(Blessing.STRENGTH, Blessing.AGILITY, Blessing.WISDOM),
            List.of(Blessing.STRENGTH, Blessing.WISDOM, Blessing.AGILITY),
            List.of(Blessing.AGILITY, Blessing.STRENGTH, Blessing.WISDOM),
            List.of(Blessing.AGILITY, Blessing.WISDOM, Blessing.STRENGTH),
            List.of(Blessing.WISDOM, Blessing.AGILITY, Blessing.STRENGTH),
            List.of(Blessing.WISDOM, Blessing.STRENGTH, Blessing.AGILITY));

    private final Casting casting;
    private final Movements movements;
    private final SavedDates dates;
    private final Scenes scenes;
    private final Spawns spawns;

    @RequiredArgsConstructor
    private enum Blessing {
        STRENGTH(1, new SkillHolder(6443, 1)),
        AGILITY(2, new SkillHolder(6444, 1)),
        WISDOM(3, new SkillHolder(6442, 1));

        private final int look;
        private final SkillHolder skill;
    }

    /** Its elite monsters come with one of the escorts. */
    @RequiredArgsConstructor
    private enum Region {
        BISTAKON(
                60006,
                List.of(new Location(-180450, 185507, -10544, 11632), new Location(-180005, 185489, -10544, 11632)),
                new int[] {22750, 22751, 22752, 22753},
                new int[][] {
                    {22746, 22746, 22746},
                    {22747, 22747, 22747},
                    {22748, 22748, 22748},
                    {22749, 22749, 22749}
                }),
        REPTILIKON(
                60007,
                List.of(new Location(-179600, 186998, -10704, 11632), new Location(-179295, 186444, -10704, 11632)),
                new int[] {22757, 22758, 22759},
                new int[][] {{22754, 22755, 22756}}),
        COKRAKON(
                60008,
                List.of(new Location(-180971, 186361, -10528, 11632), new Location(-180758, 186739, -10528, 11632)),
                new int[] {22763, 22764, 22765},
                new int[][] {
                    {22760, 22760, 22761},
                    {22760, 22760, 22762},
                    {22761, 22761, 22760},
                    {22761, 22761, 22762},
                    {22762, 22762, 22760},
                    {22762, 22762, 22761}
                });

        private final int zoneId;
        private final List<Location> furnaces;
        private final int[] elites;
        private final int[][] escorts;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(this::lightTheFurnaces);
        for (Region region : Region.values()) {
            on.npc(region.elites).spawn(elite -> escort(elite, region));
        }
        WAY_BEHIND_A_GATE.forEach(
                (gate, place) -> on.zone(gate).enter(visit -> movements.teleport(visit.creature(), place)));
        on.npc(BOMONA).link("transform", this::transform);
    }

    private void lightTheFurnaces() {
        final Map<Region, List<Npc>> furnaces = new EnumMap<>(Region.class);
        for (Region region : Region.values()) {
            furnaces.put(
                    region,
                    region.furnaces.stream()
                            .map(place -> spawns.spawn(FURNACE, place))
                            .toList());
        }
        if (dates.resume(NEXT_CHANGE_AT, () -> deal(furnaces))) {
            bless(furnaces);
        } else {
            deal(furnaces);
        }
    }

    private void deal(Map<Region, List<Npc>> furnaces) {
        BUFFS_NOW.set(ClockBridge.random().nextInt(DEALS.size()));
        bless(furnaces);
        dates.runAt(
                NEXT_CHANGE_AT,
                changeAfter(ZonedDateTime.now(ClockBridge.wallClock())).toInstant(),
                () -> deal(furnaces));
    }

    static ZonedDateTime changeAfter(ZonedDateTime moment) {
        final ZonedDateTime change =
                moment.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).with(TIME_OF_THE_CHANGE);
        return change.isAfter(moment) ? change : change.plusWeeks(1);
    }

    private void bless(Map<Region, List<Npc>> furnaces) {
        final List<Blessing> deal = DEALS.get((int) BUFFS_NOW.get());
        furnaces.forEach((region, ofTheRegion) -> {
            final Blessing blessing = deal.get(region.ordinal());
            ofTheRegion.forEach(furnace -> scenes.changeLook(furnace, blessing.look));
            final EffectZone zone = ZoneManager.getInstance().getZoneById(region.zoneId, EffectZone.class);
            zone.clearSkills();
            zone.addSkill(blessing.skill.getSkillId(), blessing.skill.getSkillLevel());
        });
    }

    private void escort(Npc elite, Region region) {
        for (int minionId : region.escorts[ClockBridge.random().nextInt(region.escorts.length)]) {
            spawns.spawnMinion(elite, minionId);
        }
    }

    private void transform(Click click) {
        if (click.player().isAffectedBySkill(SOUL_WEAKNESS.getSkillId())) {
            click.open("32739-2.htm");
            return;
        }
        casting.cast(click.npc(), click.player(), SOUL_WEAKNESS);
        casting.cast(click.npc(), click.player(), TREYKAN_TRANSFORMATION);
        click.open("32739-1.htm");
    }
}
