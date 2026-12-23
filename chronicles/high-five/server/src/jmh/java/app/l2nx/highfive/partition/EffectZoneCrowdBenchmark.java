/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.network.CrowdConnections;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Benchmarks;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * The passes of the world in which one zone, such as a room of the Den of Evil, gives a crowd of players its effects: the first of a tick
 * and those that serve the rest of the crowd. The last line of a run tells how long the last player waited.
 */
@BenchmarkMode({Mode.AverageTime, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 3)
@State(Scope.Thread)
public class EffectZoneCrowdBenchmark {
    private static final int FIRST_SKILL = 6_150;
    private static final int EFFECT_SECONDS = 11;
    private static final Duration TICK = Duration.ofSeconds(9);
    private static final int FIRST_TYPE = 40;
    private static final int ENTRY_PASSES = 300;
    private static final Duration BETWEEN_PORTIONS = Duration.ofMillis(10);
    private static final List<Stat> STATS = List.of(Stat.POWER_ATTACK_SPEED, Stat.POWER_ATTACK, Stat.CRITICAL_RATE);

    @Param({"250", "2500"})
    private int players;

    /** 0 shows what the pass costs without the zone. */
    @Param({"3", "1", "0"})
    private int curses;

    /** Whether everybody gets another level each time, as when an eye was killed, or only the same for longer. */
    @Param({"true", "false"})
    private boolean another;

    private CharacterFixture fixture;
    private CrowdConnections connections;
    private EffectZone zone;
    private Player last;
    private int level = 1;

    /** Milliseconds of the game since the tick, 0 when everybody has the effect. */
    private long waited;

    private long lastWait;
    private long waits;
    private long longestWait;
    private long ticks;

    @Setup
    public void setUp() {
        // A real skill reads the skill trees and the table of the basic stats.
        ServerConfig.DATAPACK_ROOT = new File("../datapack");
        PlayerConfig.load();
        fixture = new CharacterFixture(10, 140, 0);
        fixture.open(players);
        connections = new CrowdConnections(P267Benchmarks.replication(), 267, 4);
        final Map<Integer, Skill> skills = new HashMap<>();
        final List<String> ofTheZone = new ArrayList<>();
        for (int i = 0; i < curses; i++) {
            skills.put(SkillData.getSkillHashCode(FIRST_SKILL + i, 1), curse(i, 1));
            skills.put(SkillData.getSkillHashCode(FIRST_SKILL + i, 2), curse(i, 2));
            ofTheZone.add((FIRST_SKILL + i) + "-1");
        }
        final SkillData data = new SkillData();
        Bare.set(SkillData.class, data, "skillsByHash", skills);
        Bare.set(SkillData.class, data, "enchantable", Set.of());
        letTheEntriesEnd();

        zone = new EffectZone(1);
        zone.setZone(new ZoneCuboid(-1_000, 1_000, -1_000, 1_000, -1_000, 1_000));
        zone.setParameter("showDangerIcon", "false");
        zone.setParameter("reuse", Long.toString(TICK.toMillis()));
        if (curses > 0) {
            zone.setParameter("skillIdLvl", String.join(";", ofTheZone));
        }
        for (Player player : fixture.crowd()) {
            Bare.set(Player.class, player, "client", Bare.client(connections.connect()));
            Bare.set(WorldObject.class, player, "location", new Location(500, 500, 500));
            zone.revalidateInZone(player);
            last = player;
        }
        if (zone.getCharactersInside().size() != players) {
            throw new IllegalStateException(
                    "Inside are " + zone.getCharactersInside().size() + ", the last at " + last.getX() + " "
                            + last.getY() + " " + last.getZ());
        }
    }

    /** A character that was loaded still has something to be told a moment later. */
    private void letTheEntriesEnd() {
        for (int i = 0; i < ENTRY_PASSES; i++) {
            fixture.clock().advance(Duration.ofSeconds(1));
            fixture.loop().runPass(fixture.clock().gameMillis());
        }
    }

    private static Skill curse(int number, int level) {
        final Skill skill = new Skill(new StatSet(Map.of(
                "skill_id",
                FIRST_SKILL + number,
                "level",
                level,
                "operateType",
                SkillOperateType.A2,
                "abnormalType",
                AbnormalType.values()[FIRST_TYPE + number],
                "abnormalLevel",
                1,
                "abnormalTime",
                EFFECT_SECONDS,
                "isDebuff",
                true)));
        final AbstractEffect effect = new Curse();
        effect.addModifier(ModifierTemplate.of(null, null, "mul", STATS.get(number), 1 + (0.02 * level)));
        skill.addEffect(EffectScope.GENERAL, effect);
        return skill;
    }

    private static final class Curse extends AbstractEffect {
        private Curse() {
            super(null, null, new StatSet(Map.of("name", "Debuff")), new StatSet());
        }

        @Override
        public EffectType getEffectType() {
            return EffectType.DEBUFF;
        }
    }

    @Setup(Level.Invocation)
    public void untilTheNextPass() {
        connections.drain();
        if (waited > 0) {
            fixture.clock().advance(BETWEEN_PORTIONS);
            return;
        }

        if (another) {
            level = 3 - level;
            for (int i = 0; i < curses; i++) {
                zone.addSkill(FIRST_SKILL + i, level);
            }
        }
        // To the tick itself: a clock that runs ahead of it jumps over a tick one day, and all effects end at once.
        fixture.clock().advance(TICK.minusMillis(lastWait));
    }

    @Benchmark
    public void onePass() {
        fixture.loop().runPass(fixture.clock().gameMillis());
    }

    @TearDown(Level.Invocation)
    public void check() {
        if (curses == 0) {
            return;
        }

        final BuffInfo effect = last.getEffectList().getBuffInfoBySkillId(FIRST_SKILL);
        if ((effect != null)
                && (effect.getTime() == EFFECT_SECONDS)
                && (effect.getSkill().getLevel() == level)) {
            longestWait = Math.max(longestWait, waited);
            ticks++;
            waits += waited;
            lastWait = waited;
            waited = 0;
            return;
        }

        waited += BETWEEN_PORTIONS.toMillis();
        if (waited > TICK.toMillis()) {
            throw new IllegalStateException("The last player was passed over");
        }
    }

    @TearDown
    public void tearDown() {
        System.out.printf(
                "%nThe last of %d players had %d effects (another level: %s) after %.1f ms of the game, at most %d, in %d ticks%n",
                players, curses, another, (double) waits / Math.max(ticks, 1), longestWait, ticks);
        connections.close();
        fixture.close();
    }
}
