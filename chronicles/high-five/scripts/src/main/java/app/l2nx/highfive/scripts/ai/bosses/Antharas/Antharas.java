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
package app.l2nx.highfive.scripts.ai.bosses.Antharas;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.raidboss.BossStatus;
import app.l2nx.highfive.raidboss.GrandBosses;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scene.Shot;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** @author BazookaRpm */
@Slf4j
@RequiredArgsConstructor
public final class Antharas implements Script, BossFight {
    private static final int ANTHARAS = 29068;
    private static final int BEHEMOTH = 29069;
    private static final int TERASQUE = 29190;
    private static final int BOMBER = 29070;
    private static final int HEART_OF_WARDING = 13001;
    private static final int TELEPORT_CUBE = 31859;
    private static final Set<Integer> MINIONS = Set.of(BEHEMOTH, TERASQUE, BOMBER);

    private static final int PORTAL_STONE = 3865;
    private static final int MAX_PLAYERS = 200;

    private static final SkillHolder STUN = new SkillHolder(4106, 1);
    private static final SkillHolder TAIL_STUN = new SkillHolder(4107, 1);
    private static final SkillHolder TERROR = new SkillHolder(4108, 1);
    private static final SkillHolder SHORT_TERROR = new SkillHolder(5092, 1);
    private static final SkillHolder CURSE = new SkillHolder(4109, 1);
    private static final SkillHolder BREATH = new SkillHolder(4110, 2);
    private static final SkillHolder FOSSILIZATION = new SkillHolder(4111, 1);
    private static final SkillHolder ORDINARY_ATTACK = new SkillHolder(4112, 1);
    private static final SkillHolder STRONG_ATTACK = new SkillHolder(4113, 1);
    private static final SkillHolder METEOR = new SkillHolder(5093, 1);
    private static final SkillHolder HINDER_STRIDER = new SkillHolder(4258, 1);
    private static final SkillHolder DISPEL_BOMB = new SkillHolder(5042, 1);
    private static final int SKILL_HATE = 100;

    private static final int NEST = 70050;
    private static final Location IDLE = new Location(185708, 114298, -8221);
    private static final Location ARENA = new Location(181323, 114850, -7623, 32542);
    private static final Location FIRST_STEPS = new Location(179011, 114871, -7704);
    private static final Location SANDSTORM = new Location(177648, 114816, -7735);
    private static final Location CUBE_PLACE = new Location(177615, 114941, -7709);
    private static final Location THROWN_OUT = new Location(80464, 152294, -3534);

    private static final Duration CHECK_PERIOD = Duration.ofMinutes(1);
    private static final Duration MINION_PERIOD = Duration.ofMinutes(5);
    private static final Duration PATIENCE = Duration.ofMinutes(15);
    private static final Duration TIME_TO_LEAVE = Duration.ofMinutes(15);
    private static final Duration BOMBER_LIFE = Duration.ofSeconds(15);
    private static final Duration SANDSTORM_PAUSE = Duration.ofMinutes(5);

    private static final int MAX_MINIONS = 100;
    private static final int MAX_WAVE = 4;
    private static final int BOMBER_RANGE = 230;
    private static final int MAX_WALKS_TO_SANDSTORM = 4;

    /** The dens the bombers of the sandstorm come from; the template of each names where they run. */
    private static final Map<Integer, Location> DENS = Map.ofEntries(
            Map.entry(29077, new Location(177229, 113298, -7735)),
            Map.entry(29078, new Location(176707, 113585, -7735)),
            Map.entry(29079, new Location(176385, 113889, -7735)),
            Map.entry(29080, new Location(176082, 114241, -7735)),
            Map.entry(29081, new Location(176066, 114802, -7735)),
            Map.entry(29082, new Location(176095, 115313, -7735)),
            Map.entry(29083, new Location(176425, 115829, -7735)),
            Map.entry(29084, new Location(176949, 116378, -7735)),
            Map.entry(29085, new Location(177655, 116402, -7735)),
            Map.entry(29086, new Location(178248, 116395, -7735)),
            Map.entry(29087, new Location(178706, 115998, -7735)),
            Map.entry(29088, new Location(179208, 115452, -7735)),
            Map.entry(29089, new Location(179191, 115079, -7735)),
            Map.entry(29090, new Location(179221, 114546, -7735)),
            Map.entry(29091, new Location(178916, 113925, -7735)),
            Map.entry(29092, new Location(178782, 113814, -7735)),
            Map.entry(29093, new Location(178419, 113417, -7735)),
            Map.entry(29094, new Location(177855, 113282, -7735)));

    private static final int BOMBERS_OF_A_DEN = 6;

    /** The healthier the boss, the slower it recovers in a fight. */
    private static final List<Phase> PHASES = List.of(
            new Phase(
                    0.25,
                    new SkillHolder(4241, 1),
                    List.of(
                            new Choice(BREATH, 30, true, _ -> true),
                            new Choice(TAIL_STUN, 80, false, Antharas::isBehind),
                            new Choice(CURSE, 40, false, Antharas::isAtTheFlank),
                            new Choice(STUN, 10, false, Antharas::isNear),
                            new Choice(METEOR, 10, true, _ -> true))),
            new Phase(
                    0.5,
                    new SkillHolder(4240, 1),
                    List.of(
                            new Choice(TAIL_STUN, 80, false, Antharas::isBehind),
                            new Choice(CURSE, 40, false, Antharas::isAtTheFlank),
                            new Choice(STUN, 10, false, Antharas::isNear),
                            new Choice(METEOR, 7, true, _ -> true))),
            new Phase(
                    0.75,
                    new SkillHolder(4239, 1),
                    List.of(
                            new Choice(TAIL_STUN, 80, false, Antharas::isBehind),
                            new Choice(STUN, 10, false, Antharas::isNear),
                            new Choice(METEOR, 5, true, _ -> true))),
            new Phase(
                    Double.POSITIVE_INFINITY,
                    new SkillHolder(4125, 1),
                    List.of(
                            new Choice(TAIL_STUN, 80, false, Antharas::isBehind),
                            new Choice(METEOR, 3, true, _ -> true))));

    /** What follows in every phase; the last one always comes. */
    private static final List<Choice> ALWAYS = List.of(
            new Choice(FOSSILIZATION, 6, true, _ -> true),
            new Choice(STRONG_ATTACK, 50, true, _ -> true),
            new Choice(TERROR, 2.5, true, _ -> true),
            new Choice(SHORT_TERROR, 2.5, true, _ -> true),
            new Choice(ORDINARY_ATTACK, 100, true, _ -> true));

    private final GrandBosses bosses;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final Death death;
    private final Scenes scenes;
    private final Items items;
    private final Parties parties;

    /** {@code null} while the boss is dead. */
    private Npc boss;
    /** {@code null} unless a fight is on. */
    private Fight fight;
    /** The time between the first entry and the coming of the boss; {@code null} at any other time. */
    private TimerScope waiting;

    private record Aim(double distance, double direction) {
        boolean isWithin(int range, int degreesFromBehind) {
            return (distance < range) && (Math.abs(direction - 180) < degreesFromBehind);
        }
    }

    /**
     * One skill the boss may choose. The choices of a phase are tried in their order.
     *
     * @param chance in percent
     */
    private record Choice(SkillHolder skill, double chance, boolean onTarget, Predicate<Aim> fits) {}

    /** @param below the part of its health under which it begins */
    private record Phase(double below, SkillHolder recovery, List<Choice> choices) {}

    /** All that is true of one fight; a new fight is a new object. */
    @RequiredArgsConstructor
    private static final class Fight {
        private final TimerScope timers;
        private final Threat threat = new Threat();
        private long lastHit = ClockBridge.gameMillis();
        private int minions;
        private int wave;
        /** Stays set for some minutes after the sandstorm, so the next one does not follow at once. */
        private boolean sandstorm;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(HEART_OF_WARDING).firstTalk("13001.html").link("ENTER", this::enter);
        on.npc(TELEPORT_CUBE).link("EXIT", click -> putOut(click.player()));
        on.npc(ANTHARAS).attack(this::struck).castFinished(this::castFinished).died(this::died);
        on.npc(BEHEMOTH, TERASQUE).kill(this::minionDied);
        on.npc(BOMBER)
                .attack(this::bomberStruck)
                .aggroRange(this::bomberMet)
                .moveFinished(bomber -> explode(bomber, null));
        on.whenLoaded(this::restore);
        bosses.operate(ANTHARAS, this);
    }

    private void restore() {
        switch (bosses.status(ANTHARAS)) {
            case ALIVE -> boss = prepared(bosses.restore(ANTHARAS, IDLE));
            case WAITING -> {
                boss = prepared(bosses.restore(ANTHARAS, IDLE));
                waitForTheRaid();
            }
            case IN_FIGHT -> {
                boss = prepared(bosses.restore(ANTHARAS, bosses.storedPlace(ANTHARAS)));
                fight = new Fight(timers.with(boss));
                watchTheFight();
            }
            case DEAD -> bosses.returnAt(ANTHARAS, bosses.storedReturn(ANTHARAS), this::comeBack);
        }
    }

    private Npc prepared(Npc antharas) {
        ai.neverReturn(antharas);
        ai.letWander(antharas, false);
        return antharas;
    }

    private void comeBack() {
        boss = prepared(bosses.spawn(ANTHARAS, IDLE));
        bosses.setStatus(ANTHARAS, BossStatus.ALIVE);
        scenes.everywhere().earthquake(IDLE, 20, Duration.ofSeconds(10));
    }

    private void enter(Click click) {
        final Player player = click.player();
        final BossStatus status = bosses.status(ANTHARAS);
        final int places = MAX_PLAYERS - nest().getPlayerCount();
        final List<Player> raid = parties.raidOf(player);
        if (status == BossStatus.DEAD) {
            click.open("13001-01.html");
        } else if (status == BossStatus.IN_FIGHT) {
            click.open("13001-02.html");
        } else if (places <= 0) {
            click.open("13001-04.html");
        } else if (!parties.leadsRaid(player)) {
            click.open("13001-05.html");
        } else if (!items.has(player, PORTAL_STONE)) {
            click.open("13001-03.html");
        } else if (raid.size() > places) {
            click.open("13001-04.html");
        } else {
            raid.stream()
                    .filter(member -> member.isInsideRadius3D(click.npc(), 1_000))
                    .forEach(member -> movements.teleport(member, somewhere(179_700, 700, 113_800, 2_100, -7_709)));
            if (status == BossStatus.ALIVE) {
                bosses.setStatus(ANTHARAS, BossStatus.WAITING);
                waitForTheRaid();
            }
        }
    }

    private void waitForTheRaid() {
        waiting = timers.with(boss);
        waiting.after(GameSettings.RAID_BOSS.get().antharas().gathering(), this::begin);
    }

    private void begin() {
        waiting = null;
        fight = new Fight(timers.with(boss));
        ai.pause(boss);
        movements.teleport(boss, ARENA);
        bosses.setStatus(ANTHARAS, BossStatus.IN_FIGHT);
        scene().sound("BS02_A");
        openingScene();
    }

    private void openingScene() {
        at(23, () -> scene().camera(boss, shot(700, 13, -19, 0, 20)));
        at(3_023, () -> scene().camera(boss, shot(700, 13, 0, 6_000, 20)));
        at(13_023, () -> {
            scene().camera(boss, shot(3_700, 0, -3, 0, 10));
            scene().gesture(boss, 1);
        });
        at(13_223, () -> scene().camera(boss, shot(1_100, 0, -3, 22_000, 30)));
        at(18_223, () -> scene().gesture(boss, 2));
        at(24_023, () -> scene().camera(boss, shot(1_100, 0, -3, 300, 7)));
        at(25_923, this::startMoving);
    }

    private void at(int millis, Runnable picture) {
        fight.timers.after(Duration.ofMillis(millis), picture);
    }

    private static Shot shot(int distance, int yaw, int pitch, int travelMillis, int staySeconds) {
        return new Shot(distance, yaw, pitch, Duration.ofMillis(travelMillis), Duration.ofSeconds(staySeconds));
    }

    private void startMoving() {
        ai.resume(boss);
        ai.letWander(boss, true);
        if (GameSettings.RAID_BOSS.get().antharas().greetsHeroes()) {
            World.forFirstVisibleObjectInRange(
                    boss,
                    Player.class,
                    4_000,
                    Ranks::isHero,
                    hero -> scene().screenLine(
                                    NpcStringId.S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH,
                                    Duration.ofSeconds(4),
                                    hero.getName()));
        }
        movements.moveTo(boss, FIRST_STEPS);
        watchTheFight();
    }

    private void watchTheFight() {
        fight.timers.every(CHECK_PERIOD, this::checkActivity);
        fight.timers.every(CHECK_PERIOD, this::slowItsRecovery);
        fight.timers.every(MINION_PERIOD, this::spawnMinions);
    }

    /** Gives up a fight nobody struck in for a while; else the threat fades and the boss picks a skill. */
    private void checkActivity() {
        if ((ClockBridge.gameMillis() - fight.lastHit) > PATIENCE.toMillis()) {
            abandon(_ -> true);
        } else {
            fight.threat.fade();
            chooseSkill();
        }
    }

    /** @param leaves which of the players inside have to go */
    private void abandon(Predicate<Player> leaves) {
        fight.timers.cancelAll();
        fight = null;
        bosses.setStatus(ANTHARAS, BossStatus.ALIVE);
        ai.resume(boss);
        ai.letWander(boss, false);
        movements.teleport(boss, IDLE);
        emptyNest(leaves);
    }

    private void emptyNest(Predicate<Player> leaves) {
        for (Creature inside : nest().getCharactersInside()) {
            if (inside instanceof Player player) {
                if (leaves.test(player)) {
                    putOut(player);
                }
            } else if ((inside instanceof Npc npc) && (npc != boss)) {
                spawns.despawn(npc);
            }
        }
    }

    private void spawnMinions() {
        if ((fight.wave > 1) && (fight.minions < (MAX_MINIONS - (fight.wave * 2)))) {
            spawnPairs(fight.wave);
        } else if (fight.minions < (MAX_MINIONS - 2)) {
            spawnPairs(1);
        } else if (fight.minions < (MAX_MINIONS - 1)) {
            spawns.spawnNear(random().nextBoolean() ? BEHEMOTH : TERASQUE, boss.getLocation());
            fight.minions++;
        }
        if ((fight.wave < MAX_WAVE) && (random().nextInt(100) >= 11)) {
            fight.wave++;
        }
    }

    private void spawnPairs(int pairs) {
        for (int i = 0; i < pairs; i++) {
            spawns.spawnNear(BEHEMOTH, boss.getLocation());
            spawns.spawnNear(TERASQUE, boss.getLocation());
        }
        fight.minions += pairs * 2;
    }

    private void minionDied(Kill kill) {
        if (fight != null) {
            fight.minions--;
        }
    }

    private void struck(Attack hit) {
        // The blow that kills is told after the death.
        if (boss == null) {
            return;
        }

        final Player attacker = hit.player();
        if ((fight == null) || !nest().isCharacterInZone(attacker)) {
            log.warn("Player {} attacked Antharas from outside or without a fight", attacker.getName());
            movements.teleport(attacker, THROWN_OUT);
            return;
        }

        fight.lastHit = ClockBridge.gameMillis();
        if ((Mounts.typeOf(attacker) == MountType.STRIDER)
                && !attacker.isAffectedBySkill(HINDER_STRIDER.getSkillId())
                && casting.canCast(boss, HINDER_STRIDER)) {
            ai.cast(boss, attacker, HINDER_STRIDER, SKILL_HATE);
        }
        fight.threat.add(attacker, threatOf(hit));
        chooseSkill();
    }

    /** Whoever strikes with a weapon stands close and draws far more than a caster. */
    private int threatOf(Attack hit) {
        final int damage = hit.damage();
        if (hit.skill() == null) {
            return damage * 1_000;
        }

        final double health = healthOf(boss);
        if (health < 0.25) {
            return (damage / 3) * 100;
        } else if (health < 0.5) {
            return damage * 20;
        } else if (health < 0.75) {
            return damage * 10;
        }
        return (damage / 3) * 20;
    }

    private void castFinished(Cast cast) {
        if (fight == null) {
            return;
        }

        final int skillId = cast.skill() == null ? 0 : cast.skill().getId();
        if ((skillId == TERROR.getSkillId()) || (skillId == SHORT_TERROR.getSkillId())) {
            fight.timers.after(Duration.ofSeconds(7), this::goToTheSandstorm);
        }
        fight.timers.after(Duration.ofSeconds(1), this::chooseSkill);
    }

    private void chooseSkill() {
        if (boss.isCastingNow() || boss.isCoreAIDisabled() || !boss.isInCombat()) {
            return;
        }

        final Player target = fight.threat.strongest(boss);
        if (target == null) {
            return;
        }

        final Aim aim = new Aim(boss.calculateDistance3D(target), boss.calculateDirectionTo(target));
        final Choice choice = choiceFor(aim);
        if (!casting.canCast(boss, choice.skill())) {
            return;
        }
        if (choice.onTarget()) {
            ai.cast(boss, target, choice.skill(), SKILL_HATE);
        } else {
            ai.castOnSelf(boss, choice.skill());
        }
    }

    private Choice choiceFor(Aim aim) {
        for (Choice choice : phaseOf(boss).choices()) {
            if (isDrawn(choice, aim)) {
                return choice;
            }
        }
        for (Choice choice : ALWAYS) {
            if (isDrawn(choice, aim)) {
                return choice;
            }
        }
        throw new IllegalStateException("The last choice always comes");
    }

    private static boolean isDrawn(Choice choice, Aim aim) {
        return ((random().nextDouble() * 100) < choice.chance())
                && choice.fits().test(aim);
    }

    private static boolean isBehind(Aim aim) {
        return aim.isWithin(1_423, 8) || aim.isWithin(802, 14);
    }

    private static boolean isAtTheFlank(Aim aim) {
        return aim.isWithin(850, 30) || aim.isWithin(425, 90);
    }

    private static boolean isNear(Aim aim) {
        return aim.distance() < 1_100;
    }

    /** Out of a fight the boss recovers at its own pace, about a day from nearly dead to full. */
    private void slowItsRecovery() {
        final SkillHolder recovery = phaseOf(boss).recovery();
        if (!boss.isAffectedBySkill(recovery.getSkillId())) {
            ai.castOnSelf(boss, recovery);
        }
    }

    private static Phase phaseOf(Npc antharas) {
        final double health = healthOf(antharas);
        return PHASES.stream()
                .filter(phase -> health < phase.below())
                .findFirst()
                .orElseThrow();
    }

    private static double healthOf(Npc antharas) {
        return antharas.getCurrentHp() / antharas.getMaxHp();
    }

    /** After a terror the boss walks to the middle of its nest and calls the bombers out of their dens. */
    private void goToTheSandstorm() {
        if (!fight.sandstorm) {
            final Fight current = fight;
            current.sandstorm = true;
            ai.pause(boss);
            movements.moveTo(boss, SANDSTORM);
            current.timers.after(Duration.ofSeconds(2), () -> checkArrival(1));
            current.timers.after(SANDSTORM_PAUSE, () -> current.sandstorm = false);
        }
    }

    private void checkArrival(int walks) {
        if ((boss.getX() == SANDSTORM.getX()) && (boss.getY() == SANDSTORM.getY())) {
            ai.resume(boss);
            DENS.forEach(this::callBombers);
        } else if (walks <= MAX_WALKS_TO_SANDSTORM) {
            movements.moveTo(boss, SANDSTORM);
            fight.timers.after(Duration.ofSeconds(5), () -> checkArrival(walks + 1));
        } else {
            movements.teleport(boss, SANDSTORM);
            fight.timers.after(Duration.ofSeconds(1), () -> checkArrival(walks));
        }
    }

    private void callBombers(int den, Location place) {
        final StatSet ways = NpcData.getInstance().getTemplate(den).getParameters();
        for (int way = 1; way <= BOMBERS_OF_A_DEN; way++) {
            final Npc bomber = spawns.summonNear(BOMBER, place);
            timers.with(bomber).after(BOMBER_LIFE, () -> spawns.despawn(bomber));
            movements.moveTo(
                    bomber,
                    new Location(
                            ways.getInt("suicide" + way + "_x"), ways.getInt("suicide" + way + "_y"), place.getZ()));
        }
    }

    private void bomberStruck(Attack hit) {
        if (hit.npc().calculateDistance3D(hit.player()) < BOMBER_RANGE) {
            explode(hit.npc(), hit.player());
        }
    }

    private void bomberMet(Approach approach) {
        explode(approach.npc(), approach.player());
    }

    private void explode(Npc bomber, Player victim) {
        casting.cast(bomber, DISPEL_BOMB);
        death.kill(bomber, victim);
    }

    private void died(Npc corpse) {
        if (fight != null) {
            fight.timers.cancelAll();
            fight = null;
        }
        if (waiting != null) {
            waiting.cancelAll();
            waiting = null;
        }
        boss = null;
        removeTheMinions();
        scene().camera(corpse, shot(1_200, 20, -10, 0, 13));
        scene().sound("BS01_D");

        final Instant back = nextReturn();
        bosses.died(ANTHARAS, back, this::comeBack);

        // The corpse decays long before the players have to leave, so the cube keeps the time.
        final Npc cube = spawns.spawn(TELEPORT_CUBE, CUBE_PLACE);
        timers.with(cube).after(TIME_TO_LEAVE, () -> {
            // A game master may have called the boss back, and the players inside are its next raid.
            if (boss == null) {
                emptyNest(_ -> true);
            }
            spawns.despawn(cube);
        });
    }

    private static Instant nextReturn() {
        final RaidBossSettings.Antharas antharas = GameSettings.RAID_BOSS.get().antharas();
        final long spread = antharas.respawnSpread().toMillis();
        return Instant.ofEpochMilli(ClockBridge.wallMillis())
                .plus(antharas.respawn())
                .plusMillis(random().nextLong(-spread, spread + 1));
    }

    private void removeTheMinions() {
        for (Creature inside : nest().getCharactersInside()) {
            if ((inside instanceof Npc npc) && MINIONS.contains(npc.getId())) {
                spawns.despawn(npc);
            }
        }
    }

    @Override
    public boolean skipWaiting() {
        if (waiting == null) {
            return false;
        }

        waiting.cancelAll();
        begin();
        return true;
    }

    @Override
    public boolean respawn() {
        if (bosses.status(ANTHARAS) != BossStatus.DEAD) {
            return false;
        }

        bosses.returnNow(ANTHARAS);
        return true;
    }

    @Override
    public boolean removeMinions() {
        if (fight == null) {
            return false;
        }

        fight.minions = 0;
        removeTheMinions();
        return true;
    }

    @Override
    public boolean abort() {
        if (fight == null) {
            return false;
        }

        abandon(player -> !player.isGM());
        return true;
    }

    private void putOut(Player player) {
        movements.teleport(player, somewhere(79_800, 600, 151_200, 1_100, -3_534));
    }

    private static Location somewhere(int x, int width, int y, int depth, int z) {
        return new Location(x + random().nextInt(width), y + random().nextInt(depth), z);
    }

    private Scene scene() {
        return scenes.in(nest());
    }

    private static NoRestartZone nest() {
        return ZoneManager.getInstance().getZoneById(NEST, NoRestartZone.class);
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
