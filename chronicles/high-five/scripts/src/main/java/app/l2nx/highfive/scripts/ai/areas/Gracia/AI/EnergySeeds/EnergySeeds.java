/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.gracia.SeedOfDestruction;
import app.l2nx.highfive.gracia.SeedOfDestructionStageBegan;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedOfInfinityStageBegan;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q00692_HowtoOpposeEvil.Q00692_HowtoOpposeEvil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import lombok.RequiredArgsConstructor;

/**
 * Energy seeds grow in the seeds of Gracia. Who collects one gets stones of its element, another one grows at its place some minutes later,
 * and in the Seed of Annihilation a monster may jump out of it. The Seeds of Infinity and of Destruction are open only for a time: outside
 * of it nothing stands there and nobody may be there.
 *
 * @author Gigiikun, Mobius
 */
@RequiredArgsConstructor
public final class EnergySeeds implements Script {
    private static final int WATER = 18678;
    private static final int FIRE = 18679;
    private static final int WIND = 18680;
    private static final int EARTH = 18681;
    private static final int DIVINITY = 18682;
    private static final int DARKNESS = 18683;
    private static final int TEMPORARY_TELEPORTER = 32602;

    private static final int COLLECTION = 5780;
    private static final int CHANCE_OF_TWO_STONES = 33;

    /** Of the quest "How to Oppose Evil". */
    private static final int OPPOSE_THE_EVIL = 3;

    private static final int CHANCE_OF_A_FIND = 60;
    private static final int CHANCE_OF_A_MONSTER = 50;
    private static final Duration UNTIL_THE_MONSTER_GOES = Duration.ofSeconds(30);

    private static final int LEAST_MILLIS_TO_GROW = 480_000;
    private static final int MOST_MILLIS_TO_GROW = 659_999;

    private static final int SEED_OF_DESTRUCTION = 60009;
    private static final int SEED_OF_INFINITY = 60010;
    private static final int OPEN_TO_ALL = 3;
    private static final int OPEN_WORLD = 0;

    private final SeedOfInfinity seedOfInfinity;
    private final SeedOfDestruction seedOfDestruction;
    private final Spawns spawns;
    private final Items items;
    private final Quests quests;
    private final NpcAi ai;
    private final Movements movements;
    private final Timers timers;

    private final SeedPlaces places = new SeedPlaces();
    private final ScriptState<Growth> growths = ScriptState.of(Growth.class, Growth::new);

    private static final class Growth {
        /** {@code null} for an NPC somebody else has brought. */
        private Place place;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> Arrays.stream(Seed.values()).filter(this::isOpen).forEach(seed -> growAll(on, seed)));
        on.happened(SeedOfInfinityStageBegan.class, _ -> follow(on, Seed.INFINITY));
        on.happened(SeedOfDestructionStageBegan.class, _ -> follow(on, Seed.DESTRUCTION));

        on.npc(WATER, FIRE, WIND, EARTH, DIVINITY, DARKNESS).firstTalk(_ -> {}).skillSeen(seen -> collect(on, seen));
        on.npc(TEMPORARY_TELEPORTER)
                .firstTalk(talk -> movements.teleport(talk.player(), SeedOfDestruction.BEFORE_THE_GATE, OPEN_WORLD));

        keepOut(on, SEED_OF_DESTRUCTION, () -> !seedOfDestruction.isOpen(), SeedOfDestruction.BEFORE_THE_GATE);
        keepOut(on, SEED_OF_INFINITY, () -> seedOfInfinity.stage() != OPEN_TO_ALL, SeedOfInfinity.BEFORE_THE_GATE);
    }

    private boolean isOpen(Seed seed) {
        return switch (seed) {
            case INFINITY -> seedOfInfinity.isOpen();
            case DESTRUCTION -> seedOfDestruction.isOpen();
            case BISTAKON, REPTILIKON, COKRAKON -> true;
        };
    }

    private void follow(ScriptRegistration on, Seed seed) {
        if (isOpen(seed)) {
            growAll(on, seed);
        } else {
            clear(on, seed);
        }
    }

    private void growAll(ScriptRegistration on, Seed seed) {
        places.of(seed).forEach(place -> growInTurn(on, place));
    }

    private void growInTurn(ScriptRegistration on, Place place) {
        on.runInTurn("growth of a seed", () -> grow(place));
    }

    private void grow(Place place) {
        // The place is taken when the seed has closed and opened again while this waited.
        if (isOpen(place.seed()) && !isTaken(place)) {
            growths.of(spawns.spawn(oneOf(place.npcIds()), place.where())).place = place;
        }
    }

    private boolean isTaken(Place place) {
        return place.npcIds().stream()
                .flatMap(npcId -> spawns.findAll(npcId).stream())
                .anyMatch(npc -> place.equals(growths.of(npc).place));
    }

    private void clear(ScriptRegistration on, Seed seed) {
        places.of(seed).stream()
                .flatMap(place -> place.npcIds().stream())
                .distinct()
                .flatMap(npcId -> spawns.findAll(npcId).stream())
                .filter(npc -> standsIn(npc, seed))
                .forEach(npc -> on.runInTurn("end of a seed", () -> spawns.despawn(npc)));
    }

    private boolean standsIn(Npc npc, Seed seed) {
        final Place place = growths.of(npc).place;
        return (place != null) && (place.seed() == seed);
    }

    private static int oneOf(List<Integer> npcIds) {
        return npcIds.get(ClockBridge.random().nextInt(npcIds.size()));
    }

    private static boolean hits(int chance) {
        return ClockBridge.random().nextInt(100) < chance;
    }

    private void collect(ScriptRegistration on, SkillSeen seen) {
        final Npc energy = seen.npc();
        if ((seen.skill().getId() != COLLECTION) || !seen.targets().contains(energy)) {
            return;
        }

        final Place place = growths.of(energy).place;
        spawns.despawn(energy);
        if (place == null) {
            return;
        }
        timers.with(Lives.begin()).after(untilItGrowsAgain(), () -> growInTurn(on, place));
        if (isOpen(place.seed())) {
            reward(seen.caster(), energy, place.seed());
        }
    }

    private static Duration untilItGrowsAgain() {
        return Duration.ofMillis(ClockBridge.random().nextInt(LEAST_MILLIS_TO_GROW, MOST_MILLIS_TO_GROW + 1));
    }

    private void reward(Player player, Npc energy, Seed seed) {
        player.tell(MessageKey.YOUR_COLLECTION_HAS_SUCCEEDED);
        items.give(player, stoneOf(energy.getId()), hits(CHANCE_OF_TWO_STONES) ? 2 : 1);
        if (quests.of(player, Q00692_HowtoOpposeEvil.class).isAtStep(OPPOSE_THE_EVIL) && hits(CHANCE_OF_A_FIND)) {
            items.collect(player, seed.find(), 1);
            quests.playFound(player);
        }
        if (!seed.monsters().isEmpty() && hits(CHANCE_OF_A_MONSTER)) {
            final Npc monster = spawns.summonWithoutHome(oneOf(seed.monsters()), energy.getLocation());
            ai.attack(monster, player);
            leaveLater(monster);
        }
    }

    private static int stoneOf(int energy) {
        return switch (energy) {
            case WATER -> 14016;
            case FIRE -> 14015;
            case WIND -> 14017;
            case EARTH -> 14018;
            case DIVINITY -> 14020;
            case DARKNESS -> 14019;
            default -> throw new IllegalArgumentException("The NPC " + energy + " is no energy seed");
        };
    }

    private void leaveLater(Npc monster) {
        timers.with(monster).after(UNTIL_THE_MONSTER_GOES, () -> {
            if (monster.isInCombat()) {
                leaveLater(monster);
            } else {
                spawns.despawn(monster);
            }
        });
    }

    private void keepOut(ScriptRegistration on, int zoneId, BooleanSupplier isClosed, Location gate) {
        on.zone(zoneId).enter(visit -> {
            final Creature creature = visit.creature();
            if (creature.isPlayer()
                    && !creature.isGM()
                    && (creature.getInstanceId() == OPEN_WORLD)
                    && isClosed.getAsBoolean()) {
                movements.teleport(creature, gate);
            }
        });
        ZoneManager.getInstance()
                .getZoneById(zoneId, ScriptZone.class)
                .setWayOutAtEntry(_ -> isClosed.getAsBoolean() ? gate : null);
    }
}
