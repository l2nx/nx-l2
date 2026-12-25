/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

/**
 * Random damage to random targets, and what is left of everybody afterwards. A case is a line: what happened, the health,
 * mana and CP of those it may touch, and a digest of the messages about it.
 */
public final class DamageCases {
    private static final int NEAR = 40;
    private static final int FAR = -3_000;
    private static final int KAT_THE_CAT = 14_111;
    private static final int GREYCLAW_KUTUS = 25_001;
    private static final int DUEL = 1_000_000;
    private static final int TOUGHNESS_OF_A_CHAMPION = 7;
    private static final int WOLF = 12_077;
    private static final int SHIELD_OF_FAITH = 528;
    private static final int TRANSFER_PAIN = 1_262;
    private static final int ARCANE_SHIELD = 1_556;
    /** Goes past the CP. */
    private static final int BACKSTAB = 30;
    /** A toggle: what it takes is a price, no blow. */
    private static final int RELAX = 226;

    private static final int WIND_STRIKE = 1_177;
    private static final int STUN_ATTACK = 100;
    private static final int SLEEP = 1_069;
    private static final List<String> SEEN = List.of("hero", "servitor", "companion", "wolf", "monster", "raid");

    private final RecordedFight fight;
    private final RandomGenerator random;

    private DamageCases(RecordedFight fight, long seed) {
        this.fight = fight;
        random = RandomGeneratorFactory.of("L64X128MixRandom").create(seed);
    }

    /** @param results a line for each case is added */
    public static void play(RecordedFight fight, long seed, int count, List<String> results) {
        final DamageCases cases = new DamageCases(fight, seed);
        final boolean champions = ChampionMonstersConfig.CHAMPION_ENABLE;
        final int toughness = ChampionMonstersConfig.CHAMPION_HP;
        try {
            ChampionMonstersConfig.CHAMPION_ENABLE = true;
            ChampionMonstersConfig.CHAMPION_HP = TOUGHNESS_OF_A_CHAMPION;
            cases.gather();
            fight.play(Duration.ofSeconds(1));
            fight.record();
            for (int i = 0; i < count; i++) {
                results.add(cases.next());
            }
            // The duels are set by hand, without the one that would say it.
            fight.act(() -> RelationUpdates.changedAmong(List.of(fight.creature("hero"), fight.creature("stranger"))));
        } finally {
            ChampionMonstersConfig.CHAMPION_ENABLE = champions;
            ChampionMonstersConfig.CHAMPION_HP = toughness;
        }
    }

    private void gather() {
        fight.act(() -> {
            final Player hero = fight.player("hero", PlayerClass.WARRIOR, 1);
            final Player companion = fight.player("companion", PlayerClass.KNIGHT, NEAR);
            fight.player("stranger", PlayerClass.CLERIC, -200);
            Unkillable.begin(fight.monster("monster", 20));
            Unkillable.begin(
                    fight.place("raid", new RaidBoss(NpcData.getInstance().getTemplate(GREYCLAW_KUTUS)), NEAR));
            final Party party = new Party(companion, PartyDistributionType.FINDERS_KEEPERS);
            companion.setParty(party);
            hero.joinParty(party);
            // What the companion takes is shared by those of the party who stand near it.
            fight.player("fellow", PlayerClass.CLERIC, NEAR).joinParty(party);

            final Servitor servitor = new Servitor(NpcData.getInstance().getTemplate(KAT_THE_CAT), hero);
            servitor.setLifeTime((int) Duration.ofDays(1).toMillis());
            hero.setPet(servitor);
            Unkillable.begin(fight.place("servitor", servitor, NEAR));

            final Item collar = fight.give(companion, PetDataTable.getInstance().getPetItemsByNpc(WOLF), 1);
            final Pet wolf = new Pet(NpcData.getInstance().getTemplate(WOLF), companion, collar);
            companion.setPet(wolf);
            World.addPet(companion.getObjectId(), wolf);
            Unkillable.begin(fight.place("wolf", wolf, NEAR));
        });
    }

    private String next() {
        final StringBuilder line = new StringBuilder();
        fight.act(() -> prepare(line));
        final int before = fight.recorded();
        fight.act(() -> strike(line));
        fight.act(() -> {
            for (String name : SEEN) {
                final Creature creature = fight.creature(name);
                final Vitals vitals = creature.vitals();
                line.append(String.format(
                        Locale.ROOT,
                        " %s %.3f/%.3f/%.3f%s",
                        name,
                        vitals.hp(),
                        vitals.mp(),
                        vitals.cp(),
                        vitals.isDead() ? " dead" : ""));
            }
            final Player hero = fight.creature("hero");
            line.append(hero.isAffectedBySkill(ARCANE_SHIELD) ? " shielded" : "");
            line.append(Seats.isSitting(hero) ? " sits" : "");
            line.append(hero.isStunned() ? " stunned" : "");
            line.append(hero.isSleeping() ? " sleeps" : "");
            line.append(PrivateStores.isOpen(hero) ? " sells" : "");
            line.append(stageOf(hero));
            for (String name : List.of("monster", "raid")) {
                final Monster monster = fight.creature(name);
                line.append(
                        monster.isOverhit()
                                ? String.format(Locale.ROOT, " over by %.3f", monster.getOverhitDamage())
                                : "");
            }
        });
        final List<String> messages = new ArrayList<>(fight.since(before));
        // Messages, and who sits down or stands up.
        messages.removeIf(packet -> !packet.contains(" gets 62") && !packet.contains(" gets 29"));
        line.append(" | ").append(messages.size()).append(' ').append(Integer.toHexString(messages.hashCode()));
        return line.toString();
    }

    private void prepare(StringBuilder line) {
        for (String name : SEEN) {
            restore(fight.creature(name));
        }
        restore(fight.creature("stranger"));
        final Player hero = fight.creature("hero");
        final Player companion = fight.creature("companion");
        final Creature servitor = fight.creature("servitor");
        hero.setInvul(chance(5));
        companion.setXYZ(chance(80) ? NEAR : FAR, 1, 0);
        servitor.setXYZ(chance(80) ? NEAR : FAR, 1, 0);
        fight.creature("fellow").setXYZ(chance(50) ? NEAR : FAR, 1, 0);
        if (chance(40)) {
            line.append(put(TRANSFER_PAIN, 1 + random.nextInt(5), hero, hero));
        }
        if (chance(25)) {
            line.append(put(ARCANE_SHIELD, 1, hero, hero));
        }
        if (chance(40)) {
            line.append(put(SHIELD_OF_FAITH, 1, companion, hero));
        }
        if (chance(20)) {
            line.append(put(SHIELD_OF_FAITH, 1, companion, servitor));
        }
        if (chance(15)) {
            line.append(put(STUN_ATTACK, 1, fight.creature("stranger"), hero));
        }
        if (chance(15)) {
            line.append(put(SLEEP, 1, fight.creature("stranger"), hero));
        }
        if (chance(15)) {
            beginADuel(line);
        }
        final Monster monster = fight.creature("monster");
        monster.setChampion(chance(30));
        line.append(monster.isChampion() ? " champion" : "");
        monster.overhitEnabled(chance(50));
        fight.<Monster>creature("raid").overhitEnabled(chance(50));
        for (String name : SEEN) {
            final Creature creature = fight.creature(name);
            Health.setHp(creature, some(creature.getMaxHp(), 1));
            Health.setMp(creature, some(creature.getMaxMp(), 0));
            Health.setCp(creature, some(creature.getMaxCp(), 0));
        }
        if (chance(10)) {
            Seats.take(hero);
        }
        if (chance(5)) {
            PrivateStores.open(hero, PrivateStoreType.SELL);
        }
    }

    /** The hero against the stranger, or against somebody who is not here. */
    private void beginADuel(StringBuilder line) {
        final Player hero = fight.creature("hero");
        Duels.begin(hero, DUEL);
        if (chance(70)) {
            Duels.begin(fight.creature("stranger"), DUEL);
            line.append(" duel");
        } else {
            line.append(" duel elsewhere");
        }
        if (chance(15)) {
            Duels.defeat(hero);
        } else if (chance(15)) {
            Duels.win(hero);
        }
    }

    private static String stageOf(Player player) {
        if (!Duels.isInDuel(player)) {
            return "";
        }
        return Duels.isFighting(player)
                ? " fights"
                : Duels.isDefeated(player) ? " defeated" : Duels.isWinner(player) ? " won" : " interrupted";
    }

    private static void restore(Creature creature) {
        if (creature instanceof Player player) {
            if (Duels.end(player, DUEL)) {
                Cooldowns.turnSkillsOn(player);
                player.getStatus().startHpMpRegeneration();
            }
            player.doRevive();
            Karma.set(player, 0);
            PvpFlag.end(player);
            Seats.leave(player);
            PrivateStores.close(player);
        }
        creature.stopAllEffects();
        creature.setInvul(false);
        Health.fill(creature);
    }

    private void strike(StringBuilder line) {
        final int kind = random.nextInt(100);
        final String target = kind < 60
                ? "hero"
                : kind < 75
                        ? "servitor"
                        : kind < 85 ? "wolf" : kind < 88 ? "companion" : kind < 96 ? "monster" : "raid";
        final String attacker =
                List.of("monster", "stranger", "stranger", "hero", "nobody").get(random.nextInt(5));
        final double amount = damage();
        final boolean awake = random.nextBoolean();
        final boolean overTime = chance(20);
        final int skillId = List.of(0, 0, BACKSTAB, RELAX, WIND_STRIKE).get(random.nextInt(5));
        final Skill skill = skillId == 0 ? null : SkillData.getInstance().getSkill(skillId, 1);
        line.append(String.format(
                Locale.ROOT,
                " %s hits %s for %.3f%s%s with %d:",
                attacker,
                target,
                amount,
                awake ? "" : " asleep",
                overTime ? " over time" : "",
                skillId));

        final Creature victim = fight.creature(target);
        final Creature from = attacker.equals("nobody") ? null : fight.creature(attacker);
        if (overTime && (skill != null)) {
            victim.reduceCurrentHpByDOT(amount, from, skill);
        } else if (awake) {
            victim.reduceCurrentHp(amount, from, skill);
        } else {
            victim.reduceCurrentHp(amount, from, false, overTime, skill);
        }
    }

    private String put(int skillId, int level, Creature by, Creature on) {
        SkillData.getInstance().getSkill(skillId, level).applyEffects(by, on);
        return " " + skillId + "-" + level + (on instanceof Player ? "" : "s");
    }

    /** Often at one of the limits, where the rules meet. */
    private double some(int maximum, int least) {
        return switch (random.nextInt(6)) {
            case 0 -> least;
            case 1 -> least + random.nextDouble();
            case 2, 3 -> maximum;
            default -> least + random.nextDouble() * Math.max(0, maximum - least);
        };
    }

    private double damage() {
        return switch (random.nextInt(8)) {
            case 0 -> 0;
            case 1 -> random.nextDouble();
            case 2, 3 -> random.nextDouble(1, 50);
            case 4 -> random.nextInt(1, 400);
            case 5, 6 -> random.nextDouble(50, 1_500);
            default -> 20_000;
        };
    }

    private boolean chance(int percent) {
        return random.nextInt(100) < percent;
    }
}
