/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.npc.AISkillScope;
import app.l2nx.highfive.entity.actor.enums.npc.AIType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.stat.NpcStat;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Hostility;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.mockito.MockedStatic;

/**
 * One NPC, its enemy and who else is near, all on one line; the NPC stands at 0. A turn of its AI leaves the orders it
 * has given, in words.
 */
final class FightScene {
    private static final int BODY = 10;
    private static final int WEAPON = 40;
    /** The weapon and both bodies. */
    static final int REACH = WEAPON + BODY + BODY;

    private final List<String> orders = new ArrayList<>();
    private final Deque<Integer> draws = new ArrayDeque<>();
    private final List<Integer> thrown = new ArrayList<>();
    private final Map<AISkillScope, List<Skill>> skills = new EnumMap<>(AISkillScope.class);
    private final NpcTemplate template = mock(NpcTemplate.class);
    private final GeoEngine geo = mock(GeoEngine.class);
    private final Player enemy = mock(Player.class);
    private final Spawn spawn = mock(Spawn.class);
    private final Attackable npc;
    private Player other;
    private Player bystander;
    private Attackable ally;
    private WorldObject target = enemy;
    private AIType type = AIType.FIGHTER;
    private int life = 100;
    private int mana = 100;
    private boolean seen = true;
    private boolean untouchable;
    private boolean crowded;
    private boolean skillChance = true;
    private final List<Skill> own = new ArrayList<>();
    private int home;
    private final Map<String, Object> parameters = new HashMap<>();
    private final List<Consumer<Attackable>> traits = new ArrayList<>();

    FightScene(Attackable npc) {
        this.npc = npc;
    }

    FightScene enemyAt(int x) {
        place(enemy, "enemy", x);
        traits.add(m -> when(m.getMostHated()).thenReturn(enemy));
        return this;
    }

    FightScene nobody() {
        return this;
    }

    FightScene deadEnemy() {
        when(enemy.isAlikeDead()).thenReturn(true);
        return this;
    }

    /** Nothing between the NPC and its enemy can be seen through. */
    FightScene hidden() {
        seen = false;
        return this;
    }

    FightScene below(int height) {
        when(enemy.getZ()).thenReturn(-height);
        return this;
    }

    /** The rules forbid to hit it, as a guard may not hit a player without karma who has shot at it. */
    FightScene untouchable() {
        untouchable = true;
        return this;
    }

    /** Another monster stands on the same spot. */
    FightScene crowded() {
        crowded = true;
        return this;
    }

    /** Its script has sent it to the enemy. */
    FightScene ordered() {
        traits.add(m -> when(m.isOrderedAt(enemy)).thenReturn(true));
        return this;
    }

    FightScene moving() {
        traits.add(m -> when(m.isMoving()).thenReturn(true));
        return this;
    }

    FightScene striking() {
        traits.add(m -> when(m.isAttackingNow()).thenReturn(true));
        return this;
    }

    FightScene rooted() {
        traits.add(m -> when(m.isMovementDisabled()).thenReturn(true));
        return this;
    }

    FightScene spawnedAt(int x) {
        home = x;
        return this;
    }

    /** A guard decides by all its skills, not by their uses. */
    FightScene knows(Skill skill) {
        own.add(skill);
        return this;
    }

    FightScene is(AIType kind) {
        type = kind;
        return this;
    }

    FightScene life(int percent) {
        life = percent;
        return this;
    }

    FightScene mana(int points) {
        mana = points;
        return this;
    }

    FightScene noSkillChance() {
        skillChance = false;
        return this;
    }

    FightScene shortRange(Skill skill) {
        traits.add(m -> when(m.getShortRangeSkills()).thenReturn(List.of(skill)));
        return this;
    }

    FightScene longRange(Skill skill) {
        traits.add(m -> when(m.getLongRangeSkills()).thenReturn(List.of(skill)));
        return this;
    }

    FightScene has(AISkillScope use, Skill skill) {
        skills.put(use, List.of(skill));
        // Heals and raising are looked at only by a monster with any skill of its own.
        skills.put(AISkillScope.GENERAL, List.of(skill));
        return this;
    }

    FightScene leaderAt(int x, int percent) {
        final Monster leader = mock(Monster.class);
        body(leader, "leader", x);
        when(leader.isDead()).thenReturn(percent == 0);
        when(leader.getCurrentHp()).thenReturn((double) percent);
        when(leader.getMaxHp()).thenReturn(100);
        traits.add(m -> {
            when(m.isMinion()).thenReturn(true);
            when(m.getLeader()).thenReturn(leader);
        });
        return this;
    }

    /** The leader runs. */
    FightScene running() {
        traits.add(m -> {
            final Attackable leader = m.getLeader();
            when(leader.isRunning()).thenReturn(true);
        });
        return this;
    }

    FightScene ally(boolean dead, int percent) {
        ally = mock(Monster.class);
        body(ally, "ally", 100);
        when(ally.isDead()).thenReturn(dead);
        when(ally.getCurrentHp()).thenReturn((double) percent);
        when(ally.getMaxHp()).thenReturn(100);
        traits.add(m -> {
            when(ally.isInMyClan(m)).thenReturn(true);
            when(m.isInMyClan(ally)).thenReturn(true);
        });
        return this;
    }

    FightScene otherAttackerAt(int x) {
        return otherAttackerAt(x, 1);
    }

    /** Has done nothing to the NPC, which attacks on sight. */
    FightScene aggressiveWithBystanderAt(int x) {
        bystander = mock(Player.class);
        place(bystander, "bystander", x);
        traits.add(m -> {
            when(m.isAggressive()).thenReturn(true);
            when(m.getAggroRange()).thenReturn(x);
        });
        return this;
    }

    /** @param hate 0 for one the NPC has forgotten, or who has left the world: both stay on its list */
    FightScene otherAttackerAt(int x, long hate) {
        other = mock(Player.class);
        place(other, "other", x);
        traits.add(m -> {
            doAnswer(call -> call.<List<Creature>>getArgument(1).add(other))
                    .when(m)
                    .collectAttackers(any(), any());
            when(m.getHating(enemy)).thenReturn(2L);
            when(m.getHating(other)).thenReturn(hate);
            when(m.hates(enemy)).thenReturn(true);
            when(m.hates(other)).thenReturn(hate > 0);
            when(m.getMostHatedAttacker(any()))
                    .thenAnswer(call -> Stream.of(enemy, other)
                            .filter(call.<Predicate<Creature>>getArgument(0))
                            .findFirst()
                            .orElse(null));
        });
        return this;
    }

    /** What the dice show, in the order they are thrown; after that always the highest number. */
    FightScene draws(int... numbers) {
        for (int number : numbers) {
            thrown.add(number);
        }
        return this;
    }

    Skill skill(String name, int range) {
        return skill(name, range, range);
    }

    Skill skill(String name, int range, int radius) {
        final Skill skill = mock(Skill.class);
        when(skill.getName()).thenReturn(name);
        when(skill.getCastRange()).thenReturn(range);
        when(skill.getAffectRange()).thenReturn(radius);
        when(skill.getTargetType()).thenReturn(TargetType.ONE);
        return skill;
    }

    /** The first of the skills whose use the data of the NPC narrows, with one of its limits. */
    Skill skill(String name, int range, String limit, int value) {
        final Skill skill = skill(name, range);
        when(skill.getId()).thenReturn(4_001);
        parameters.put("Skill01_ID", new SkillHolder(4_001, 1));
        parameters.put("Skill01_" + limit, value);
        return skill;
    }

    FightScene also(String limit, int value) {
        parameters.put("Skill01_" + limit, value);
        return this;
    }

    FightScene enemyLife(int percent) {
        when(enemy.getMaxHp()).thenReturn(100);
        when(enemy.getCurrentHp()).thenReturn((double) percent);
        return this;
    }

    FightScene looksAtNobody() {
        target = null;
        return this;
    }

    /** It belongs to an area, from {@code from} to {@code to}, instead of a point. */
    FightScene livesBetween(int from, int to) {
        final NpcSpawnTerritory area = mock(NpcSpawnTerritory.class);
        when(area.isInsideZone(anyInt(), anyInt()))
                .thenAnswer(call -> (call.<Integer>getArgument(0) >= from) && (call.<Integer>getArgument(0) <= to));
        when(spawn.getSpawnTerritory()).thenReturn(area);
        return this;
    }

    FightScene like(Consumer<Attackable> trait) {
        traits.add(trait);
        return this;
    }

    /** As after a buff it has cast on itself. */
    FightScene looksAtItself() {
        target = npc;
        return this;
    }

    /** Hits whoever stands around the caster. */
    Skill auraSkill(String name, int radius) {
        final Skill skill = skill(name, -1, radius);
        when(skill.getTargetType()).thenReturn(TargetType.AURA);
        return skill;
    }

    Skill partySkill(String name) {
        final Skill skill = skill(name, 600);
        when(skill.getTargetType()).thenReturn(TargetType.PARTY);
        return skill;
    }

    private void place(Player player, String name, int x) {
        final PlayerTemplate looks = mock(PlayerTemplate.class);
        when(looks.getCollisionRadius()).thenReturn(BODY);
        when(player.getTemplate()).thenReturn(looks);
        when(player.isPlayer()).thenReturn(true);
        creature(player, name, x);
    }

    private void body(Attackable npc, String name, int x) {
        when(npc.getTemplate()).thenReturn(template);
        creature(npc, name, x);
    }

    private static void creature(Creature creature, String name, int x) {
        when(creature.getName()).thenReturn(name);
        when(creature.getX()).thenReturn(x);
        when(creature.isCreature()).thenReturn(true);
        when(creature.bodyRadius()).thenReturn(BODY);
        when(creature.asCreature()).thenReturn(creature);
        doAnswer(call -> distance(creature, call.getArgument(0)))
                .when(creature)
                .calculateDistance2D(any(ILocational.class));
        doAnswer(call -> distance(creature, call.getArgument(0)))
                .when(creature)
                .calculateDistance3D(any(ILocational.class));
    }

    private static double distance(Creature from, ILocational to) {
        return Math.abs(from.getX() - to.getX());
    }

    void order(String order) {
        orders.add(order);
    }

    String nameOf(WorldObject object) {
        return object == npc ? "self" : object.getName();
    }

    /** @param turn makes the AI of the NPC and lets it think once */
    List<String> play(Consumer<FightScene> turn) {
        when(template.getCollisionRadius()).thenReturn(BODY);
        when(template.getParameters()).thenReturn(new StatSet(parameters));
        when(template.getAISkills(any()))
                .thenAnswer(call -> skills.getOrDefault(call.<AISkillScope>getArgument(0), List.of()));
        when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> seen || (call.<Integer>getArgument(3) != enemy.getX()));
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        when(geo.canMove(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);
        when(spawn.getLocation()).thenReturn(new Location(home, 0, 0));
        when(spawn.getX()).thenReturn(home);
        describe();

        try (FixedClockBinding _ = FixedClockBinding.bind(
                        new ManualGameClock(ClockBridgeExtension.WALL_START, ZoneOffset.UTC), Dice::new);
                MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
            world.when(() -> World.getFirstVisibleObjectInRange(any(), any(), anyInt(), any()))
                    .thenAnswer(call -> firstOf(call.getArgument(1), call.getArgument(2), call.getArgument(3)));
            world.when(() -> World.getFirstVisibleObject(any(), any(), any()))
                    .thenAnswer(_ -> crowded ? mock(Monster.class) : null);
            world.when(() -> World.forEachVisibleObjectInRange(any(), any(), anyInt(), any()))
                    .thenAnswer(call -> {
                        if (enemy.getX() <= call.<Integer>getArgument(2)) {
                            call.<Consumer<WorldObject>>getArgument(3).accept(enemy);
                        }
                        return null;
                    });
            hostility
                    .when(() -> Hostility.attacksOnClick(any(), any()))
                    .thenAnswer(call -> !untouchable || (call.getArgument(1) != enemy));
            WorldLoopExtension.runInPass(() -> {
                Geo.bind(geo, null);
                try {
                    turn.accept(this);
                } finally {
                    Geo.bind(null, null);
                }
            });
        }
        return orders;
    }

    private WorldObject firstOf(Class<?> kind, int range, Predicate<WorldObject> wanted) {
        if (kind == Attackable.class) {
            return (ally != null) && (ally.getX() <= range) && wanted.test(ally) ? ally : null;
        }
        if (kind != Creature.class) {
            return null;
        }
        return Stream.of(enemy, bystander)
                .filter(near -> (near != null) && (near.getX() <= range) && wanted.test(near))
                .findFirst()
                .orElse(null);
    }

    /** The dice of the scene, from now on: the making of an AI throws some of its own. */
    void throwTheDice() {
        draws.addAll(thrown);
    }

    Creature enemy() {
        return enemy;
    }

    boolean isTurnedToTheOther(CreatureAI ai) {
        return (other != null) && (ai.getAttackTarget() == other);
    }

    private void describe() {
        body(npc, "npc", 0);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.asNpc()).thenReturn(npc);
        when(npc.getSpawn()).thenReturn(spawn);
        when(npc.getAiType()).thenReturn(type);
        when(template.getAIType()).thenReturn(type);
        when(npc.getPhysicalAttackRange()).thenReturn(WEAPON);
        when(npc.getMaxHp()).thenReturn(100);
        when(npc.getCurrentHp()).thenReturn((double) life);
        when(npc.getCurrentMp()).thenReturn((double) mana);
        when(npc.hasSkillChance()).thenReturn(skillChance);
        when(npc.isInCombat()).thenReturn(true);
        when(npc.isInSurroundingRegion(any())).thenReturn(true);
        doAnswer(call -> distance(npc, call.getArgument(0)) < call.<Integer>getArgument(1))
                .when(npc)
                .isInsideRadius2D(any(ILocational.class), anyInt());
        doAnswer(call -> Math.abs(npc.getX() - call.<Integer>getArgument(0)) < call.<Integer>getArgument(3))
                .when(npc)
                .isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt());
        when(npc.getRunSpeed()).thenReturn(120.0);
        when(npc.getWalkSpeed()).thenReturn(60.0);
        when(npc.getAllSkills()).thenReturn(own);
        final NpcStat stat = mock(NpcStat.class);
        when(npc.getStat()).thenReturn(stat);
        when(npc.getTarget()).thenAnswer(_ -> target);
        doAnswer(call -> target = call.getArgument(0)).when(npc).setTarget(any());
        traits.forEach(trait -> trait.accept(npc));

        doAnswer(call -> record("attack " + nameOf(call.getArgument(0))))
                .when(npc)
                .doAttack(any());
        doAnswer(call -> record("cast " + call.<Skill>getArgument(0).getName() + " on " + nameOf(target)))
                .when(npc)
                .doCast(any(Skill.class));
        doAnswer(call -> record("forget " + nameOf(call.getArgument(0))))
                .when(npc)
                .stopHating(any());
        doAnswer(_ -> record("forget everybody")).when(npc).clearAggroList();
        doAnswer(_ -> record("stop hitting")).when(npc).abortAttack();
        doAnswer(_ -> record("walk")).when(npc).setWalking();
        doAnswer(_ -> record("run")).when(npc).setRunning();
        doAnswer(_ -> record("return home")).when(npc).returnHome();
        doAnswer(_ -> record("back to the spawn by teleport"))
                .when(npc)
                .teleToLocation(any(ILocational.class), anyBoolean());
    }

    private Object record(String order) {
        order(order);
        return null;
    }

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public int nextInt(int bound) {
            final Integer next = draws.poll();
            return next == null ? bound - 1 : Math.min(next, bound - 1);
        }

        @Override
        public int nextInt(int origin, int bound) {
            return Math.max(origin, nextInt(bound));
        }
    }
}
