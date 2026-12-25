/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.PendingRevivals;
import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The recorded fights by name. In each there is a hero, whom it is about, and a stranger, who only looks on. A scene fails
 * when what its name says has not happened.
 */
public final class FightScenes {
    private static final int REACH = 20;
    private static final Duration SOME_SWINGS = Duration.ofSeconds(6);
    private static final Duration ATTACK_STANCE = Duration.ofSeconds(20);
    private static final Duration CAST = Duration.ofSeconds(9);
    private static final int WIND_STRIKE = 1_177;
    private static final int BLAZING_CIRCLE = 1_171;
    private static final int RESURRECTION = 1_016;
    private static final int POLEARM_MASTERY = 216;
    private static final int WOLF = 12_077;
    private static final int TIMAK_ORC_ARCHER = 20_584;
    private static final int ZENTA_LIZARDMAN_WARRIOR = 20_302;
    private static final int SWORD = 1;
    private static final int KAT_THE_CAT = 14_111;
    private static final int SHIELD_OF_FAITH = 528;
    private static final int TRANSFER_PAIN = 1_262;
    private static final int ARCANE_SHIELD = 1_556;
    private static final int SIEGE_GOLEM = 14_737;
    private static final int GATE_OF_GLUDIO = 19_210_001;
    private static final int WALL_OF_GLUDIO = 19_210_003;
    private static final int BOW = 13;
    private static final int POLE = 15;
    private static final int ARROW = 17;
    private static final int BOLT_D = 9_633;
    private static final int SOULSHOT = 1_835;
    private static final int SOULSHOT_D = 1_463;
    private static final int HEALING_POTION = 1_060;
    private static final int SCROLL_OF_ESCAPE = 736;
    // The hero has given somebody damage.
    private static final String MESSAGE_OF_DAMAGE = "62d508";

    private FightScenes() {}

    public static Map<String, Consumer<RecordedFight>> all() {
        final Map<String, Consumer<RecordedFight>> scenes = new LinkedHashMap<>();
        scenes.put("fists", fight -> swings(fight, 0, 0, 0));
        scenes.put("sword", fight -> swings(fight, SWORD, SOULSHOT, 0));
        scenes.put("dual swords", fight -> swings(fight, 2_516, SOULSHOT_D, 0));
        scenes.put("bow", fight -> swings(fight, BOW, SOULSHOT, ARROW));
        scenes.put("crossbow", fight -> swings(fight, 9_212, SOULSHOT_D, BOLT_D));
        scenes.put("bow without arrows", FightScenes::noArrows);
        scenes.put("pole among three", FightScenes::pole);
        scenes.put("monster with a bow", fight -> struckBy(fight, TIMAK_ORC_ARCHER, 400));
        scenes.put("monster with a spear", fight -> struckBy(fight, ZENTA_LIZARDMAN_WARRIOR, REACH));
        scenes.put("kill of a monster", FightScenes::kill);
        scenes.put("kill of a player", FightScenes::killOfAPlayer);
        scenes.put("death on the run", FightScenes::deathOnTheRun);
        scenes.put("death and return to town", FightScenes::death);
        scenes.put("death and resurrection", FightScenes::resurrection);
        scenes.put("death that costs an item", FightScenes::deathWithDrop);
        scenes.put("death with karma", FightScenes::deathWithKarma);
        scenes.put("death with a pet out", FightScenes::deathWithPet);
        scenes.put("a pet gains a level", FightScenes::petGainsALevel);
        scenes.put("blows on CP and health", FightScenes::blowsOnCp);
        scenes.put("blows shared with a servitor", FightScenes::blowsSharedWithAServitor);
        scenes.put("blows shared with a companion", FightScenes::blowsSharedWithACompanion);
        scenes.put("blows on an arcane shield", FightScenes::blowsOnAnArcaneShield);
        scenes.put("blows on a gate", FightScenes::blowsOnAGate);
        scenes.put("blows on a wall", FightScenes::blowsOnAWall);
        scenes.put("attack on a gate", FightScenes::attackOnAGate);
        scenes.put("target dies before the blow lands", FightScenes::targetDies);
        scenes.put("target leaves before the blow lands", FightScenes::targetLeaves);
        scenes.put("defeat in a duel", FightScenes::duel);
        scenes.put("defeat in the olympiad", FightScenes::olympiad);
        scenes.put("cast", FightScenes::cast);
        scenes.put("cast at all around", FightScenes::castAround);
        scenes.put("cast given up", FightScenes::castGivenUp);
        scenes.put("cast interrupted by a stun", FightScenes::castStunned);
        scenes.put("death during a cast", FightScenes::deathDuringACast);
        scenes.put("potion", FightScenes::potion);
        scenes.put("scroll with a cast time", FightScenes::scroll);
        return scenes;
    }

    /** {@code 0} for no weapon, no shots, no ammunition. */
    private static void swings(RecordedFight fight, int weapon, int shots, int ammunition) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            if (ammunition != 0) {
                fight.give(hero, ammunition, 100);
            }
            if (weapon != 0) {
                fight.equip(hero, weapon);
            }
            if (shots != 0) {
                fight.give(hero, shots, 100);
                AutoShots.turnOn(hero, shots);
                hero.rechargeShots(true, false);
            }
            stranger(fight);
            monster(fight);
        });
        attack(fight, "monster");
        fight.play(SOME_SWINGS);
        fight.require("the monster is hit", () -> isHurt(fight.creature("monster")));
        fight.require(
                "shots are used up",
                () -> (shots == 0)
                        || (hero(fight).getInventory().getItemByItemId(shots).getCount() < 99));
    }

    private static Player warrior(RecordedFight fight) {
        return fight.player("hero", PlayerClass.WARRIOR, 1);
    }

    private static void stranger(RecordedFight fight) {
        fight.player("stranger", PlayerClass.CLERIC, -200);
    }

    private static Monster monster(RecordedFight fight) {
        return fight.monster("monster", REACH);
    }

    private static Player hero(RecordedFight fight) {
        return fight.creature("hero");
    }

    private static boolean isHurt(Damageable creature) {
        return creature.vitals().hp() < creature.getMaxHp();
    }

    // The client selects the target first and then attacks it.
    private static void attack(RecordedFight fight, String target) {
        fight.play(Duration.ofSeconds(1));
        fight.record();
        fight.send("hero", "1f <" + target + "> 01000000 01000000 00000000 00");
        fight.play(Duration.ofSeconds(1));
        fight.send("hero", "01 <" + target + "> 01000000 01000000 00000000 00");
    }

    private static void noArrows(RecordedFight fight) {
        fight.act(() -> {
            fight.equip(warrior(fight), BOW);
            stranger(fight);
            monster(fight);
        });
        attack(fight, "monster");
        fight.play(Duration.ofSeconds(2));
        fight.require("nothing is shot", () -> !isHurt(fight.creature("monster")));
    }

    private static void pole(RecordedFight fight) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            fight.equip(hero, POLE);
            Skills.add(hero, SkillSource.LEARNED, skill(POLEARM_MASTERY, 1));
            stranger(fight);
            monster(fight);
            fight.monster("second", REACH + 5);
            fight.monster("third", REACH + 10);
        });
        attack(fight, "monster");
        fight.play(SOME_SWINGS);
        for (String target : List.of("monster", "second", "third")) {
            fight.require(target + " is hit", () -> isHurt(fight.creature(target)));
        }
    }

    private static void struckBy(RecordedFight fight, int monster, int distance) {
        fight.act(() -> {
            warrior(fight);
            stranger(fight);
            fight.monster("monster", monster, distance);
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        fight.act(() -> goForTheHero(fight));
        fight.playUntil(() -> isHurt(hero(fight)));
        fight.play(Duration.ofSeconds(3));
    }

    private static void kill(RecordedFight fight) {
        fight.act(() -> {
            fight.equip(warrior(fight), SWORD);
            stranger(fight);
            Health.setHp(monster(fight), 1);
        });
        attack(fight, "monster");
        fight.playUntil(() -> fight.<Monster>creature("monster").isDead());
        fight.play(ATTACK_STANCE);
        fight.require("the body is gone", () -> !fight.creature("monster").isSpawned());
    }

    /** Whoever sees it has to be told where it stopped; one that stood is only shown dead. */
    private static void deathOnTheRun(RecordedFight fight) {
        fight.act(() -> {
            warrior(fight);
            stranger(fight);
            hero(fight).getAI().setIntentionMoveTo(new Location(1_000, 1, 0));
        });
        fight.play(Duration.ofMillis(500));
        fight.record();
        fight.require("the hero runs", () -> hero(fight).isMoving());
        fight.act(() -> hero(fight).doDie(null));
        fight.play(Duration.ofSeconds(1));
    }

    private static void killOfAPlayer(RecordedFight fight) {
        fight.act(() -> {
            fight.equip(warrior(fight), SWORD);
            stranger(fight);
            nearDeath(fight.player("victim", PlayerClass.WARRIOR, REACH));
        });
        attack(fight, "victim");
        fight.playUntil(() -> fight.<Player>creature("victim").isDead());
        fight.play(ATTACK_STANCE);
        fight.require("the hero is a murderer", () -> Karma.of(hero(fight)) > 0);
    }

    private static void nearDeath(Player player) {
        Health.setCp(player, 0);
        Health.setHp(player, 1);
    }

    private static void death(RecordedFight fight) {
        fight.act(() -> warrior(fight));
        dieByTheMonster(fight);
        fight.send("hero", "7d 00000000");
        fight.play(Duration.ofSeconds(2));
        fight.require("the hero is on its way", () -> hero(fight).isTeleporting());
    }

    private static void dieByTheMonster(RecordedFight fight) {
        fight.act(() -> {
            stranger(fight);
            monster(fight);
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        attackedByTheMonster(fight);
        fight.play(Duration.ofSeconds(1));
    }

    private static void attackedByTheMonster(RecordedFight fight) {
        fight.act(() -> {
            nearDeath(hero(fight));
            goForTheHero(fight);
        });
        fight.playUntil(() -> hero(fight).isDead());
    }

    private static void goForTheHero(RecordedFight fight) {
        final Monster monster = fight.creature("monster");
        monster.addDamageHate(hero(fight), 0, 100);
        monster.getAI().setIntentionAttack(hero(fight));
    }

    private static void resurrection(RecordedFight fight) {
        fight.act(() -> warrior(fight));
        dieByTheMonster(fight);
        fight.act(() -> {
            fight.creature("monster").decayMe();
            final Player healer = fight.creature("stranger");
            Skills.add(healer, SkillSource.LEARNED, skill(RESURRECTION, 9));
            healer.setTarget(hero(fight));
            healer.useMagic(healer.getKnownSkill(RESURRECTION), false, false);
        });
        fight.playUntil(() -> Resurrections.isOffered(hero(fight)));
        // The message of the question, "yes", the number of the question.
        fight.send("hero", "c6 e6050000 01000000 01000000");
        fight.play(Duration.ofSeconds(2));
        fight.require("the hero is alive", () -> !hero(fight).isDead());
    }

    private static void deathWithDrop(RecordedFight fight) {
        final int chance = RatesConfig.PLAYER_RATE_DROP;
        final int chanceOfAnItem = RatesConfig.PLAYER_RATE_DROP_ITEM;
        final int limit = RatesConfig.PLAYER_DROP_LIMIT;
        try {
            RatesConfig.PLAYER_RATE_DROP = 100;
            RatesConfig.PLAYER_RATE_DROP_ITEM = 100;
            RatesConfig.PLAYER_DROP_LIMIT = 1;
            fight.act(() -> fight.give(warrior(fight), SWORD, 1));
            dieByTheMonster(fight);
            fight.require(
                    "the sword lies on the ground",
                    () -> World.getVisibleObjects(hero(fight), GroundItem.class).stream()
                            .anyMatch(item -> item.getId() == SWORD));
        } finally {
            RatesConfig.PLAYER_RATE_DROP = chance;
            RatesConfig.PLAYER_RATE_DROP_ITEM = chanceOfAnItem;
            RatesConfig.PLAYER_DROP_LIMIT = limit;
        }
    }

    private static void deathWithKarma(RecordedFight fight) {
        KarmaDeath.sure(() -> {
            fight.act(() -> {
                KarmaDeath.prepare(warrior(fight));
                fight.give(hero(fight), SWORD, 1);
                stranger(fight);
            });
            fight.play(Duration.ofSeconds(1));
            fight.record();
            fight.act(() -> hero(fight).doDie(fight.creature("stranger")));
            fight.play(ATTACK_STANCE);
            fight.require("the karma is gone", () -> Karma.of(hero(fight)) == 0);
        });
    }

    private static void deathWithPet(RecordedFight fight) {
        fight.act(() -> warriorWithAPet(fight));
        dieByTheMonster(fight);
        // It would kill the pet next.
        fight.act(() -> fight.creature("monster").decayMe());
        fight.play(Duration.ofSeconds(5));
        fight.require(
                "the pet stays with its dead master",
                () -> hero(fight).hasPet() && !fight.creature("pet").isDead());
    }

    /** A stranger that has the pet as its target sees the new health. */
    private static void petGainsALevel(RecordedFight fight) {
        fight.act(() -> {
            warriorWithAPet(fight);
            stranger(fight);
            fight.<Player>creature("stranger").setTarget(fight.creature("pet"));
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        final int[] before = new int[1];
        fight.act(() -> {
            final Pet pet = fight.creature("pet");
            before[0] = pet.getMaxHp();
            pet.getStat().addLevel((byte) 1);
        });
        fight.play(Duration.ofSeconds(1));
        fight.require(
                "the pet has more health", () -> fight.<Pet>creature("pet").getMaxHp() > before[0]);
    }

    private static void warriorWithAPet(RecordedFight fight) {
        final Player hero = warrior(fight);
        final Item collar = fight.give(hero, PetDataTable.getInstance().getPetItemsByNpc(WOLF), 1);
        final Pet pet = new Pet(NpcData.getInstance().getTemplate(WOLF), hero, collar);
        hero.setPet(pet);
        World.addPet(hero.getObjectId(), pet);
        Health.fillHpMp(pet);
        fight.place("pet", pet, -REACH);
    }

    private static void targetDies(RecordedFight fight) {
        swingAnd(fight, () -> fight.<Creature>creature("monster").doDie(null));
        fight.require("the monster is dead", () -> fight.creature("monster").isDead());
    }

    private static void targetLeaves(RecordedFight fight) {
        swingAnd(fight, () -> fight.<Creature>creature("monster").teleToLocation(10_000, 10_000, 0));
    }

    private static void swingAnd(RecordedFight fight, Runnable between) {
        fight.act(() -> {
            fight.equip(warrior(fight), SWORD);
            stranger(fight);
            monster(fight);
        });
        attack(fight, "monster");
        fight.playUntil(() -> hero(fight).isAttackingNow() && fight.lastSwingHits("hero"));
        fight.act(between);
        fight.play(Duration.ofSeconds(3));
        fight.require("the blow does not land", () -> !fight.got("hero", MESSAGE_OF_DAMAGE));
    }

    private static void duel(RecordedFight fight) {
        fight.act(() -> {
            armedRivals(fight);
            DuelManager.getInstance().addDuel(hero(fight), fight.creature("rival"), 0);
        });
        // The countdown of a duel.
        fight.play(Duration.ofSeconds(8));
        fight.require("the duel runs", () -> Duels.isInDuel(hero(fight)));
        fight.record();
        strikeTheRival(fight);
        fight.require("the duel is over", () -> !Duels.isInDuel(hero(fight)));
        fight.require("nobody dies of it", () -> !fight.creature("rival").isDead());
    }

    private static void armedRivals(RecordedFight fight) {
        fight.equip(warrior(fight), SWORD);
        stranger(fight);
        fight.equip(fight.player("rival", PlayerClass.WARRIOR, REACH), SWORD);
    }

    private static void strikeTheRival(RecordedFight fight) {
        fight.act(() -> {
            final Player rival = fight.creature("rival");
            nearDeath(rival);
            hero(fight).setTarget(rival);
            hero(fight).getAI().setIntentionAttack(rival);
        });
        fight.play(Duration.ofSeconds(8));
    }

    /** The rule for the last blow only: there is no match behind it, which would end it. */
    private static void olympiad(RecordedFight fight) {
        fight.act(() -> {
            armedRivals(fight);
            for (String fighter : List.of("hero", "rival")) {
                final Player player = fight.creature(fighter);
                OlympiadMatches.enterArena(player, 1, "hero".equals(fighter) ? 1 : 2, 0);
                OlympiadMatches.begin(player);
            }
            // The stadium says it at the start of a match.
            RelationUpdates.changedAmong(List.of(hero(fight), fight.creature("rival")));
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        strikeTheRival(fight);
        fight.require(
                "the rival lies there and waits", () -> PendingRevivals.isPending(fight.<Creature>creature("rival")));
    }

    private static void cast(RecordedFight fight) {
        beginCast(fight, WIND_STRIKE);
        fight.play(CAST);
        fight.require("the skill hits", () -> isHurt(fight.creature("monster")));
    }

    private static void castAround(RecordedFight fight) {
        fight.act(() -> fight.monster("second", REACH + 5));
        beginCast(fight, BLAZING_CIRCLE);
        // A blow of theirs would break the cast off, or not, as chance has it.
        fight.act(() -> List.of("monster", "second")
                .forEach(name -> fight.<Npc>creature(name).disableCoreAI(true)));
        fight.play(CAST);
        for (String target : List.of("monster", "second")) {
            fight.require("the skill hits " + target, () -> isHurt(fight.creature(target)));
        }
    }

    private static void beginCast(RecordedFight fight, int skillId) {
        fight.act(() -> {
            Skills.add(fight.player("hero", PlayerClass.MAGE, 1), SkillSource.LEARNED, skill(skillId, 1));
            stranger(fight);
            monster(fight);
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        fight.act(() -> hero(fight).setTarget(fight.creature("monster")));
        fight.send("hero", "39 %08x 00000000 00".formatted(Integer.reverseBytes(skillId)));
        fight.playUntil(() -> hero(fight).isCastingNow());
        fight.play(Duration.ofMillis(500));
    }

    private static void castGivenUp(RecordedFight fight) {
        beginCast(fight, WIND_STRIKE);
        fight.send("hero", "48 0000");
        castHasEnded(fight);
    }

    private static void castStunned(RecordedFight fight) {
        beginCast(fight, WIND_STRIKE);
        fight.act(() -> hero(fight).startStunning());
        castHasEnded(fight);
    }

    private static void castHasEnded(RecordedFight fight) {
        fight.require("the cast has ended", () -> !hero(fight).isCastingNow());
        fight.play(CAST);
        fight.require("the skill hits nobody", () -> !isHurt(fight.creature("monster")));
    }

    private static void deathDuringACast(RecordedFight fight) {
        beginCast(fight, WIND_STRIKE);
        attackedByTheMonster(fight);
        // It would go for the stranger next, and nobody walks here.
        fight.act(() -> fight.creature("monster").decayMe());
        fight.play(CAST);
        fight.require("the skill hits nobody", () -> !isHurt(fight.creature("monster")));
    }

    private static void potion(RecordedFight fight) {
        useItem(fight, HEALING_POTION);
        fight.play(Duration.ofSeconds(5));
        fight.require(
                "the potion is drunk",
                () -> !hero(fight).getInventory().getItems().stream()
                        .map(Item::getId)
                        .toList()
                        .contains(HEALING_POTION));
    }

    private static void scroll(RecordedFight fight) {
        useItem(fight, SCROLL_OF_ESCAPE);
        fight.playUntil(() -> hero(fight).isTeleporting());
    }

    private static void useItem(RecordedFight fight, int template) {
        fight.act(() -> {
            fight.give(warrior(fight), template, 1);
            Health.setHp(hero(fight), 100);
            stranger(fight);
        });
        fight.play(Duration.ofSeconds(1));
        fight.record();
        fight.send("hero", "19 <item" + template + "> 00000000");
    }

    /** Of a player: CP goes before the health. The last one takes more than there is. */
    private static void blowsOnCp(RecordedFight fight) {
        fight.act(() -> {
            warrior(fight);
            stranger(fight);
        });
        hurt(fight, "stranger", 100, 400, 100, 5_000);
        fight.require("the hero is dead", () -> hero(fight).isDead());
    }

    private static void blowsSharedWithAServitor(RecordedFight fight) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(KAT_THE_CAT), hero);
            servitor.setLifeTime((int) Duration.ofHours(1).toMillis());
            hero.setPet(servitor);
            Health.fillHpMp(servitor);
            fight.place("servitor", servitor, -REACH);
            skill(TRANSFER_PAIN, 5).applyEffects(hero, hero);
            stranger(fight);
            monster(fight);
        });
        fight.act(() -> Health.setHp(fight.creature("servitor"), 60));
        // It takes its part until one point of its health is left.
        hurt(fight, "monster", 40, 100, 200);
        fight.require("the servitor lives", () -> !fight.creature("servitor").isDead());
        fight.require("the hero is hurt", () -> isHurt(hero(fight)));
    }

    private static void blowsSharedWithACompanion(RecordedFight fight) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            final Player companion = fight.player("companion", PlayerClass.KNIGHT, -REACH);
            final Party party = new Party(companion, PartyDistributionType.FINDERS_KEEPERS);
            companion.setParty(party);
            hero.joinParty(party);
            stranger(fight);
            skill(SHIELD_OF_FAITH, 1).applyEffects(companion, hero);
        });
        hurt(fight, "stranger", 100, 400);
        // Too far away to share any more.
        fight.act(() -> fight.creature("companion").setXYZ(-3_000, 1, 0));
        hurt(fight, "stranger", 100);
        fight.act(() -> hero(fight).leaveParty());
    }

    private static void blowsOnAnArcaneShield(RecordedFight fight) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            stranger(fight);
            monster(fight);
            skill(ARCANE_SHIELD, 1).applyEffects(hero, hero);
            Health.setMp(hero, 60);
        });
        // The last one finds less mana than it takes, and the shield is gone.
        hurt(fight, "monster", 40, 40, 400);
        fight.require("the shield is gone", () -> !hero(fight).isAffectedBySkill(ARCANE_SHIELD));
    }

    /** The last one takes more than there is, and the way is free. */
    private static void blowsOnAGate(RecordedFight fight) {
        fight.act(() -> {
            warrior(fight);
            stranger(fight);
            door(fight, "gate", GATE_OF_GLUDIO);
        });
        hurt(fight, "gate", "hero", 1_000, 300_000, 1_000_000);
        fight.require("the gate is destroyed", () -> fight.creature("gate").isDead());
    }

    /** By clicks: a gate is not attacked by force, but the second click on an enemy's gate strikes until it is broken. */
    private static void attackOnAGate(RecordedFight fight) {
        fight.act(() -> {
            fight.equip(warrior(fight), SWORD);
            stranger(fight);
            door(fight, "gate", GATE_OF_GLUDIO);
            fight.<Door>creature("gate").setIsAttackableDoor(true);
            Health.setHp(fight.creature("gate"), 10);
        });
        attack(fight, "gate");
        fight.play(Duration.ofSeconds(1));
        fight.send("hero", "1f <gate> 01000000 01000000 00000000 00");
        fight.playUntil(() -> fight.creature("gate").isDead());
        fight.play(Duration.ofSeconds(2));
    }

    private static void blowsOnAWall(RecordedFight fight) {
        fight.act(() -> {
            final Player hero = warrior(fight);
            stranger(fight);
            final Servitor golem = new Servitor(NpcData.getInstance().getTemplate(SIEGE_GOLEM), hero);
            golem.setLifeTime((int) Duration.ofHours(1).toMillis());
            hero.setPet(golem);
            Health.fillHpMp(golem);
            fight.place("golem", golem, -REACH);
            door(fight, "wall", WALL_OF_GLUDIO);
        });
        hurt(fight, "wall", "hero", 400_000);
        fight.require("a hero does not break a wall", () -> !isHurt(fight.creature("wall")));
        hurt(fight, "wall", "golem", 400_000);
        fight.require("a siege weapon does", () -> isHurt(fight.creature("wall")));
    }

    static void door(RecordedFight fight, String name, int template) {
        final Door door = new Door(new DoorTemplate(DoorData.getInstance().getDoorTemplate(template)));
        Health.setHp(door, door.getMaxHp());
        fight.place(name, door, REACH);
    }

    /** One a second, of so much damage. */
    private static void hurt(RecordedFight fight, String attacker, int... damages) {
        hurt(fight, "hero", attacker, damages);
    }

    private static void hurt(RecordedFight fight, String target, String attacker, int... damages) {
        fight.play(Duration.ofSeconds(1));
        fight.record();
        for (int damage : damages) {
            fight.act(() -> Damage.strike(fight.creature(target), damage, fight.creature(attacker), null));
            fight.play(Duration.ofSeconds(1));
        }
    }

    private static Skill skill(int id, int level) {
        return SkillData.getInstance().getSkill(id, level);
    }
}
