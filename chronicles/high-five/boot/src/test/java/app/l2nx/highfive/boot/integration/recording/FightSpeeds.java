/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * What a blow and a cast cost with a real character, the real datapack and two clients that get their packets. JMH starts
 * a JVM of its own for each measurement, which here would be a server with its database; two versions are compared by
 * running this in turns.
 */
public final class FightSpeeds {
    private static final int ROUNDS = 25;
    private static final int WARM_UP = 15;
    private static final int STEPS = 2_000;
    private static final Duration PASS = Duration.ofSeconds(3);
    // Longer than any swing and reload here.
    private static final int PASSES_OF_A_BLOW = 2;
    // Of eight seconds, with what follows it.
    private static final int PASSES_OF_A_CAST = 4;
    private static final int SOULSHOT = 1_835;
    private static final int POLEARM_MASTERY = 216;
    private static final int WIND_STRIKE = 1_177;
    private static final int BLAZING_CIRCLE = 1_171;

    /** Of a high level: a weaker spell is resisted. */
    private static final int HURRICANE = 1_239;

    private static final int GATE_OF_GLUDIO = 19_210_001;
    private static final int KAT_THE_CAT = 14_111;
    /** Of the mixture before all else: enough for the compiler to see every kind of target in each place. */
    private static final int MIXED_STEPS = 20_000;

    private FightSpeeds() {}

    /**
     * Blows and casts at targets of every kind by turns. On a server one place in the code meets them all, and a call there
     * costs more than one that has only ever met monsters.
     */
    public static void mix(RecordedFight fight) {
        fight.act(() -> {
            // Strong enough, or who is struck has its HP back before anybody looks.
            final Player hero = fight.player("hero", PlayerClass.WARRIOR, 80, 1);
            fight.equip(hero, 1);
            final SkillData skills = SkillData.getInstance();
            Skills.add(hero, SkillSource.LEARNED, skills.getSkill(HURRICANE, skills.getMaxLevel(HURRICANE)));
            final Player other = fight.player("other", PlayerClass.CLERIC, 80, 20);
            fight.monster("monster", 20).disableCoreAI(true);
            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(KAT_THE_CAT), other);
            servitor.setLifeTime((int) Duration.ofDays(20).toMillis());
            other.setPet(servitor);
            fight.place("servitor", servitor, 20);
            FightScenes.door(fight, "gate", GATE_OF_GLUDIO);
            fight.<Door>creature("gate").setIsAttackableDoor(true);
            fight.creatures().forEach(creature -> Unkillable.begin(creature));
        });
        final Player hero = fight.creature("hero");
        final Skill hurricane = hero.getKnownSkill(HURRICANE);
        final List<Measured> kinds = new ArrayList<>();
        for (Damageable target : creatures(fight, "monster", "other", "servitor", "gate")) {
            kinds.add(new Measured(hero, () -> hero.doAttack(target), PASSES_OF_A_BLOW, List.of(target)));
            kinds.add(new Measured(
                    hero,
                    () -> {
                        hero.setTarget(target);
                        hero.doCast(hurricane);
                    },
                    PASSES_OF_A_CAST,
                    List.of(target)));
        }
        final double[][] lost = new double[kinds.size()][1];
        for (int step = 0; step < MIXED_STEPS; step++) {
            final int kind = step % kinds.size();
            // Or its CP would take it all.
            fight.act(() -> Health.setCp(fight.creature("other"), 0));
            step(fight, kinds.get(kind), lost[kind]);
        }
        for (double[] byOneKind : lost) {
            require("targets of every kind are hit, not " + Arrays.deepToString(lost), byOneKind[0] > 0);
        }
    }

    /**
     * @param action a blow or a cast of the fighter, {@code null} for nothing but the passes
     * @param targets each loses HP to it
     */
    public record Measured(Creature fighter, Runnable action, int passes, List<? extends Damageable> targets) {}

    public static Map<String, Function<RecordedFight, Measured>> all() {
        final Map<String, Function<RecordedFight, Measured>> scenes = new LinkedHashMap<>();
        // To be taken off the blows and off the casts: the same step without either.
        scenes.put("no blow", fight -> nothing(fight, PASSES_OF_A_BLOW));
        scenes.put("no cast", fight -> nothing(fight, PASSES_OF_A_CAST));
        scenes.put("sword", fight -> blow(fight, 1, 0, 0));
        scenes.put("sword with soulshots", fight -> blow(fight, 1, 0, SOULSHOT));
        scenes.put("dual swords", fight -> blow(fight, 2_516, 0, 0));
        scenes.put("bow", fight -> blow(fight, 13, 17, 0));
        scenes.put("pole on three", FightSpeeds::pole);
        scenes.put("monster on a player", fight -> {
            fight.act(() -> fighters(fight, PlayerClass.WARRIOR));
            return attack(fight, "monster0", "hero");
        });
        scenes.put("cast", fight -> cast(fight, WIND_STRIKE, "monster0"));
        scenes.put("cast at all around", fight -> cast(fight, BLAZING_CIRCLE, "monster0", "monster1", "monster2"));
        return scenes;
    }

    private static void fighters(RecordedFight fight, PlayerClass heroClass) {
        fight.player("hero", heroClass, 1);
        fight.player("stranger", PlayerClass.CLERIC, -200);
        for (int i = 0; i < 3; i++) {
            // It would strike of its own will, and that blow would be measured too.
            fight.monster("monster" + i, 20 + (5 * i)).disableCoreAI(true);
        }
        fight.creatures().forEach(creature -> Unkillable.begin(creature));
    }

    private static Measured nothing(RecordedFight fight, int passes) {
        fight.act(() -> fighters(fight, PlayerClass.WARRIOR));
        return new Measured(fight.creature("hero"), null, passes, List.of());
    }

    /** {@code 0} for no ammunition, no shots. */
    private static Measured blow(RecordedFight fight, int weapon, int ammunition, int shots) {
        fight.act(() -> {
            fighters(fight, PlayerClass.WARRIOR);
            final Player hero = fight.creature("hero");
            fight.equip(hero, weapon);
            if (ammunition != 0) {
                fight.give(hero, ammunition, 1_000_000);
            }
            if (shots != 0) {
                fight.give(hero, shots, 1_000_000);
                AutoShots.turnOn(hero, shots);
                hero.rechargeShots(true, false);
            }
        });
        return attack(fight, "hero", "monster0");
    }

    private static Measured pole(RecordedFight fight) {
        fight.act(() -> {
            fighters(fight, PlayerClass.WARRIOR);
            final Player hero = fight.creature("hero");
            fight.equip(hero, 15);
            Skills.add(hero, SkillSource.LEARNED, SkillData.getInstance().getSkill(POLEARM_MASTERY, 1));
        });
        return attack(fight, "hero", "monster0", "monster1", "monster2");
    }

    /** @param targets the first is attacked, the others are hit with it */
    private static void letThink(Creature creature, boolean thinks) {
        if (creature instanceof Npc npc) {
            npc.disableCoreAI(!thinks);
        }
    }

    private static Measured attack(RecordedFight fight, String attacker, String... targets) {
        final Creature by = fight.creature(attacker);
        final Damageable on = fight.creature(targets[0]);
        fight.act(() -> by.setTarget(on));
        final Runnable blow = () -> {
            // A monster that thinks nothing may not strike either.
            final boolean thinksNothing = (by instanceof Npc npc) && npc.isCoreAIDisabled();
            letThink(by, true);
            by.doAttack(on);
            letThink(by, !thinksNothing);
        };
        return new Measured(by, blow, PASSES_OF_A_BLOW, creatures(fight, targets));
    }

    private static Measured cast(RecordedFight fight, int skillId, String... targets) {
        fight.act(() -> {
            fighters(fight, PlayerClass.MAGE);
            Skills.add(
                    fight.<Player>creature("hero"),
                    SkillSource.LEARNED,
                    SkillData.getInstance().getSkill(skillId, 1));
        });
        final Player hero = fight.creature("hero");
        fight.act(() -> hero.setTarget(fight.creature(targets[0])));
        return new Measured(
                hero,
                () -> hero.useMagic(hero.getKnownSkill(skillId), false, false),
                PASSES_OF_A_CAST,
                creatures(fight, targets));
    }

    private static List<Damageable> creatures(RecordedFight fight, String... names) {
        return Stream.of(names).map(fight::<Damageable>creature).toList();
    }

    /** The median time and the bytes of a step; the first rounds warm the code up. */
    public static String measure(RecordedFight fight, Measured measured) {
        final ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final List<Double> nanos = new ArrayList<>();
        long bytes = 0;
        for (int round = 0; round < ROUNDS; round++) {
            final double[] lost = new double[measured.targets().size()];
            final long allocated = threads.getCurrentThreadAllocatedBytes();
            final long started = System.nanoTime();
            for (int step = 0; step < STEPS; step++) {
                step(fight, measured, lost);
            }
            final long took = System.nanoTime() - started;
            if (round >= WARM_UP) {
                nanos.add((double) took / STEPS);
                bytes = (threads.getCurrentThreadAllocatedBytes() - allocated) / STEPS;
            }
            // A single blow may miss.
            for (double lostByOne : lost) {
                require("every target is hit", lostByOne > 0);
            }
        }
        Collections.sort(nanos);
        return "%.0f ns|%d B".formatted(nanos.get(nanos.size() / 2), bytes);
    }

    private static void step(RecordedFight fight, Measured measured, double[] lost) {
        final Creature fighter = measured.fighter();
        fight.act(() -> {
            if (measured.action() != null) {
                measured.action().run();
                require("the action begins", isBusy(fighter));
            }
        });
        for (int pass = 0; pass < measured.passes(); pass++) {
            fight.skip(PASS);
        }
        // A hit in the last pass ends its cast in the next one. Any later, and the target has its HP back.
        fight.skip(Duration.ofMillis(1));
        fight.act(() -> {
            // Or the next one would be refused, and half of what is measured would be a refusal.
            require("the action is over", !isBusy(fighter));
            for (int i = 0; i < lost.length; i++) {
                final Damageable target = measured.targets().get(i);
                lost[i] += target.getMaxHp() - target.vitals().hp();
            }
            restore(fight);
        });
    }

    private static boolean isBusy(Creature creature) {
        return creature.isAttackingNow() || creature.isCastingNow();
    }

    private static void require(String what, boolean isSo) {
        if (!isSo) {
            throw new IllegalStateException("Not so: " + what);
        }
    }

    // Nobody dies, and no monster grows a list of whom it hates.
    private static void restore(RecordedFight fight) {
        if (fight.creature("gate") instanceof Door gate) {
            Health.setHp(gate, gate.getMaxHp());
        }
        fight.creatures().forEach(creature -> {
            Health.fillHpMp(creature);
            if (creature instanceof Monster monster) {
                monster.clearAggroList();
                monster.getAI().setIntentionIdle();
            }
        });
    }
}
