/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.SceneLoop;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What a gate and a wall make of blows, of skills and of every effect there is. Each case is a scene of its own, so that a
 * number drawn in one does not change the others, and leaves a line: the door, the hero, and a digest of what the hero was
 * sent.
 */
public final class DoorCases {
    private static final int REACH = 20;
    private static final int GATE_OF_GLUDIO = 19_210_001;
    private static final int WALL_OF_GLUDIO = 19_210_003;
    /** Not one of those a cannon may be aimed at. */
    private static final int INNER_GATE_OF_GLUDIO = 19_210_005;

    private static final int ANTEROOM_DOOR = 19_160_002;
    private static final int ANTEROOM_DOOR_KEY = 2_235;
    private static final int HIDDEN_DOOR = 16_200_010;
    private static final int CASTLE_OF_GLUDIO = 1;

    private static final int SIEGE_GOLEM = 14_737;
    private static final int FLASH_GUNPOWDER = 8_872;
    private static final int POLEARM_MASTERY = 216;
    private static final int RUSH = 484;
    private static final int SPOIL = 254;
    private static final int WIND_STRIKE = 1_177;
    private static final int CURSE_POISON = 1_168;
    private static final int GUARD = 35_010;

    private static final Duration SOME_SWINGS = Duration.ofSeconds(10);
    private static final Duration CAST = Duration.ofSeconds(9);
    private static final Duration SHOT_OF_A_CANNON = Duration.ofSeconds(25);

    private static final int LAST_SKILL = 30_000;
    /** Its number follows the opcode. */
    private static final Pattern MESSAGE = Pattern.compile(" gets 62([0-9a-f]{8})");

    private DoorCases() {}

    /** The skills of siege weapons, by the button that orders them. */
    private enum Cannon {
        SIEGE_HAMMER(SIEGE_GOLEM, 1_000),
        WILD_CANNON(14_768, 41),
        CANNON_FODDER(14_839, 1_039),
        BIG_BANG(14_839, 1_040);

        private final int summon;
        private final int action;

        Cannon(int summon, int action) {
            this.summon = summon;
            this.action = action;
        }
    }

    /** By name; what a scene returns is its line. */
    public static Map<String, Function<RecordedFight, String>> all() {
        final Map<String, Function<RecordedFight, String>> cases = new TreeMap<>();
        Map.of("fists", 0, "sword", 1, "dual swords", 2_516, "dagger", 10, "bow", 13, "pole", 15)
                .forEach((weapon, template) -> {
                    put(cases, "blow with " + weapon + " at a gate", fight -> strike(fight, template, GATE_OF_GLUDIO));
                    put(cases, "blow with " + weapon + " at a wall", fight -> strike(fight, template, WALL_OF_GLUDIO));
                });
        put(cases, "blow with pole at a monster beside a gate", DoorCases::strikeBesideTheGate);
        put(cases, "blow of a golem at a gate", fight -> strikeWithTheGolem(fight, GATE_OF_GLUDIO));
        put(cases, "blow of a golem at a wall", fight -> strikeWithTheGolem(fight, WALL_OF_GLUDIO));
        for (Cannon cannon : Cannon.values()) {
            put(cases, cannon + " at a gate", fight -> shoot(fight, cannon, GATE_OF_GLUDIO));
            put(cases, cannon + " at a wall", fight -> shoot(fight, cannon, WALL_OF_GLUDIO));
            put(cases, cannon + " at an inner gate", fight -> shoot(fight, cannon, INNER_GATE_OF_GLUDIO));
        }
        for (Cannon cannon : List.of(Cannon.CANNON_FODDER, Cannon.BIG_BANG)) {
            cases.put(cannon + " among the defenders", fight -> shootAmongTheDefenders(fight, cannon));
        }
        Map.of(
                        "power strike", 3,
                        "stun attack", 100,
                        "poison", 1_168,
                        "wind strike", 1_177,
                        "vampiric touch", 1_147,
                        "heal", 1_011,
                        "might", 1_068,
                        "sleep", 1_069)
                .forEach((name, skill) -> put(cases, "cast of " + name + " at a gate", fight -> cast(fight, skill)));
        final Map<String, Integer> skills = firstSkills();
        put(cases, "rush at a gate", fight -> {
            begin(fight, GATE_OF_GLUDIO, hero -> {
                fight.equip(hero, 1);
                hero.setXYZ(-300, 1, 0);
                Skills.add(hero, SkillSource.LEARNED, skill(RUSH));
            });
            castAtTheDoor(fight, RUSH);
        });
        put(cases, "cast of spoil at a gate", fight -> cast(fight, SPOIL));
        cases.put("key at its door", fight -> land(fight, ANTEROOM_DOOR_KEY, ANTEROOM_DOOR));
        cases.put("detection at a hidden door", fight -> land(fight, skills.get("DetectHiddenObjects"), HIDDEN_DOOR));
        put(cases, "blow with pole at a gate beside a murderer", DoorCases::strikeTheGateBesideAMurderer);
        cases.put("guard at a gate struck with a sword", fight -> hateOfTheGuard(fight, 0));
        cases.put("guard at a gate hurt by a skill", fight -> hateOfTheGuard(fight, WIND_STRIKE));
        cases.put("guard at a gate a harmless skill lands on", fight -> hateOfTheGuard(fight, CURSE_POISON));
        cases.put("way through the gate of Gludio", DoorCases::way);
        cases.put("repair of the gate of Gludio", DoorCases::repair);
        skills.forEach((effect, skill) -> cases.put("effect " + effect, fight -> land(fight, skill, GATE_OF_GLUDIO)));
        return cases;
    }

    private static void put(
            Map<String, Function<RecordedFight, String>> cases, String name, Consumer<RecordedFight> scene) {
        cases.put(name, fight -> {
            scene.accept(fight);
            return lineOf(fight);
        });
    }

    /** By effect: the first skill that has it for its target. */
    private static Map<String, Integer> firstSkills() {
        final Map<String, Integer> skills = new TreeMap<>();
        for (int id = 1; id <= LAST_SKILL; id++) {
            if (SkillData.getInstance().getMaxLevel(id) == 0) {
                continue;
            }
            final List<AbstractEffect> effects = skill(id).getEffects(EffectScope.GENERAL);
            if (effects == null) {
                continue;
            }
            for (AbstractEffect effect : effects) {
                if (effect != null) {
                    skills.putIfAbsent(effect.getClass().getSimpleName(), id);
                }
            }
        }
        return skills;
    }

    private static void strike(RecordedFight fight, int weapon, int template) {
        begin(fight, template, hero -> {
            if (weapon != 0) {
                fight.equip(hero, weapon);
            }
            fight.give(hero, 17, 100);
        });
        fight.act(() -> hero(fight).getAI().setIntentionAttack(door(fight)));
        fight.play(SOME_SWINGS);
    }

    private static void strikeBesideTheGate(RecordedFight fight) {
        begin(fight, GATE_OF_GLUDIO, hero -> {
            fight.equip(hero, 15);
            Skills.add(hero, SkillSource.LEARNED, SkillData.getInstance().getSkill(POLEARM_MASTERY, 1));
            Unkillable.begin(fight.monster("victim", REACH));
        });
        fight.act(() -> hero(fight).getAI().setIntentionAttack(fight.creature("victim")));
        fight.play(SOME_SWINGS);
    }

    private static void strikeTheGateBesideAMurderer(RecordedFight fight) {
        begin(fight, GATE_OF_GLUDIO, hero -> {
            fight.equip(hero, 15);
            Skills.add(hero, SkillSource.LEARNED, SkillData.getInstance().getSkill(POLEARM_MASTERY, 1));
            Karma.set(fight.player("victim", PlayerClass.KNIGHT, REACH + 5), 1_000);
        });
        fight.act(() -> hero(fight).getAI().setIntentionAttack(door(fight)));
        fight.play(SOME_SWINGS);
    }

    /** @param skill 0 for a blow */
    private static String hateOfTheGuard(RecordedFight fight, int skill) {
        SceneLoop.expectWarning("Defender spawned outside of Fortress");
        begin(fight, GATE_OF_GLUDIO, hero -> {
            fight.equip(hero, 1);
            fight.place("guard", new Defender(NpcData.getInstance().getTemplate(GUARD)), -REACH);
        });
        if (skill == 0) {
            fight.act(() -> hero(fight).getAI().setIntentionAttack(door(fight)));
            fight.play(SOME_SWINGS);
        } else {
            castAtTheDoor(fight, skill);
        }
        final String[] hate = new String[1];
        fight.act(() -> {
            final Defender guard = fight.creature("guard");
            final AggroInfo info = guard.getAggroInfo(hero(fight));
            hate[0] = info == null ? "none" : String.valueOf(info.getHate());
        });
        return "hates " + hate[0];
    }

    /** Whether the real gate stands in the way, whatever happens to it. */
    private static String way(RecordedFight fight) {
        final List<String> ways = new ArrayList<>();
        fight.act(() -> {
            final Door gate = DoorData.getInstance().getDoor(GATE_OF_GLUDIO);
            ways.add("closed " + isBarred(gate, 0));
            ways.add("in an instance " + isBarred(gate, 1));
            gate.setOpen(true);
            ways.add("open " + isBarred(gate, 0));
            gate.setOpen(false);
            gate.destroy();
            ways.add("broken " + isBarred(gate, 0));
            CastleManager.getInstance().getCastleById(CASTLE_OF_GLUDIO).spawnDoor(false);
            ways.add("repaired " + isBarred(gate, 0));
        });
        return String.join(", ", ways);
    }

    private static boolean isBarred(Door gate, int instance) {
        final int x = (gate.getX(0) + gate.getX(1)) / 2;
        final int z = (gate.getZMin() + gate.getZMax()) / 2;
        return DoorData.getInstance()
                .checkIfDoorsBetween(x, gate.getY(0) - 50, z, x, gate.getY(2) + 50, z, instance, false);
    }

    private static String repair(RecordedFight fight) {
        final List<String> states = new ArrayList<>();
        fight.act(() -> {
            final Door gate = DoorData.getInstance().getDoor(GATE_OF_GLUDIO);
            final Castle castle = CastleManager.getInstance().getCastleById(CASTLE_OF_GLUDIO);
            states.add("whole " + healthOf(gate));
            Damage.strike(gate, gate.getMaxHp(), null, null);
            states.add("broken " + healthOf(gate));
            castle.spawnDoor(true);
            states.add("weak " + healthOf(gate));
            castle.spawnDoor(false);
            states.add("whole again " + healthOf(gate));
            gate.setHpRatio(3);
            castle.spawnDoor(false);
            states.add("strengthened " + healthOf(gate));
            Damage.strike(gate, 1_000_000, null, null);
            states.add("damaged " + healthOf(gate));
            castle.spawnDoor(true);
            states.add("in the middle of a siege " + healthOf(gate));
            castle.spawnDoor(false);
            states.add("for the next one " + healthOf(gate));
            gate.destroy();
            castle.spawnDoor(false);
            states.add("after it was broken " + healthOf(gate));
            gate.setHpRatio(1);
            gate.destroy();
            castle.spawnDoor(false);
            states.add("again " + healthOf(gate));
        });
        return String.join(", ", states);
    }

    private static String healthOf(Door door) {
        return (int) door.vitals().hp() + "/" + door.getMaxHp() + (door.vitals().isDead() ? " dead" : "");
    }

    private static void strikeWithTheGolem(RecordedFight fight, int template) {
        begin(fight, template, hero -> summon(fight, hero, SIEGE_GOLEM));
        fight.act(() -> fight.<Creature>creature("golem").getAI().setIntentionAttack(door(fight)));
        fight.play(SOME_SWINGS);
    }

    /** As the player does it: the target first, then the button of the summon. */
    private static void shoot(RecordedFight fight, Cannon cannon, int template) {
        shoot(fight, cannon, template, _ -> {});
    }

    private static void shoot(RecordedFight fight, Cannon cannon, int template, Consumer<Player> more) {
        begin(fight, template, hero -> {
            summon(fight, hero, cannon.summon);
            fight.give(hero, FLASH_GUNPOWDER, 100);
            more.accept(hero);
        });
        fight.act(() -> hero(fight).setTarget(door(fight)));
        fight.send("hero", "56 " + RecordedFight.hex(cannon.action) + " 00000000 00");
        fight.play(SHOT_OF_A_CANNON);
    }

    /** Whom the shot reaches beside the gate it is aimed at. */
    private static String shootAmongTheDefenders(RecordedFight fight, Cannon cannon) {
        final List<String> beside = List.of("monster", "murderer", "stranger", "mate", "inner gate", "far monster");
        shoot(fight, cannon, GATE_OF_GLUDIO, hero -> {
            Unkillable.begin(fight.monster("monster", 60));
            Unkillable.begin(fight.monster("far monster", 400));
            Karma.set(fight.player("murderer", PlayerClass.KNIGHT, 80), 1_000);
            fight.player("stranger", PlayerClass.KNIGHT, 100);
            final Party party = new Party(hero, PartyDistributionType.FINDERS_KEEPERS);
            hero.setParty(party);
            fight.player("mate", PlayerClass.KNIGHT, 120).joinParty(party);
            FightScenes.door(fight, "inner gate", INNER_GATE_OF_GLUDIO);
        });
        final List<String> line = new ArrayList<>(List.of(lineOf(fight)));
        // A player loses CP first.
        fight.act(() -> beside.forEach(name -> line.add(numbers(name, fight.creature(name)))));
        return String.join(" | ", line);
    }

    private static void cast(RecordedFight fight, int skill) {
        begin(fight, GATE_OF_GLUDIO, hero -> Skills.add(hero, SkillSource.LEARNED, skill(skill)));
        castAtTheDoor(fight, skill);
    }

    private static void castAtTheDoor(RecordedFight fight, int skill) {
        fight.act(() -> {
            hero(fight).setTarget(door(fight));
            hero(fight).doCast(skill(skill));
        });
        fight.play(CAST);
    }

    /** Only the effects, whatever the skill costs and may be aimed at. */
    private static String land(RecordedFight fight, int skill, int template) {
        begin(fight, template, _ -> {});
        final String[] failure = {""};
        fight.act(() -> {
            try {
                skill(skill).activateAt(hero(fight), door(fight), false);
            } catch (RuntimeException e) {
                failure[0] = " fails with " + e.getClass().getSimpleName();
            }
        });
        fight.play(Duration.ofSeconds(1));
        return lineOf(fight) + failure[0];
    }

    private static void begin(RecordedFight fight, int template, Consumer<Player> more) {
        fight.act(() -> {
            more.accept(fight.player("hero", PlayerClass.WARRIOR, 1));
            FightScenes.door(fight, "door", template);
            door(fight).setIsAttackableDoor(true);
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
    }

    private static void summon(RecordedFight fight, Player hero, int template) {
        final Servitor golem = new Servitor(NpcData.getInstance().getTemplate(template), hero);
        golem.setLifeTime((int) Duration.ofHours(1).toMillis());
        hero.setPet(golem);
        Health.fillHpMp(golem);
        fight.place("golem", golem, -REACH);
    }

    private static String lineOf(RecordedFight fight) {
        final List<String> line = new ArrayList<>();
        fight.act(() -> {
            final Door door = door(fight);
            line.add(numbers("door", door)
                    + (door.isOpen() ? " open" : "")
                    + (door.isTargetable() ? "" : " hidden")
                    + " mesh " + door.getMeshIndex());
            line.add(numbers("hero", hero(fight)));
            final Damageable victim = fight.creature("victim");
            if (victim != null) {
                line.add(numbers("victim", victim));
            }
        });
        final List<String> sent = fight.since(0).stream()
                .filter(packet -> packet.contains(" hero gets "))
                .toList();
        line.add("told "
                + sent.stream()
                        .map(MESSAGE::matcher)
                        .filter(Matcher::find)
                        .map(message ->
                                Integer.toString(Integer.reverseBytes(Integer.parseUnsignedInt(message.group(1), 16))))
                        .collect(Collectors.joining(",")));
        line.add(sent.size() + " " + Integer.toHexString(sent.hashCode()));
        return String.join(" | ", line);
    }

    private static String numbers(String name, Damageable creature) {
        return String.format(
                Locale.ROOT,
                "%s %.3f/%.3f/%.3f%s effects %d at %d %d %d",
                name,
                creature.vitals().hp(),
                creature.vitals().mp(),
                creature.vitals().cp(),
                creature.vitals().isDead() ? " dead" : "",
                creature instanceof Creature affected
                        ? affected.getEffectList().getEffects().size()
                        : 0,
                creature.getX(),
                creature.getY(),
                creature.getZ());
    }

    private static Player hero(RecordedFight fight) {
        return fight.creature("hero");
    }

    private static Door door(RecordedFight fight) {
        return fight.creature("door");
    }

    private static Skill skill(int id) {
        return SkillData.getInstance().getSkill(id, 1);
    }
}
