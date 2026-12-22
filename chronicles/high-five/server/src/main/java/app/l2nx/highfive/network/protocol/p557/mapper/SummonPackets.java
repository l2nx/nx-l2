/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.replication.view.OwnSummonShown;
import app.l2nx.highfive.replication.view.SummonShown;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.SummonStateView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p557.wire.SExPetInfo;
import app.l2nx.protocol.game.p557.wire.SNpcInfo;
import app.l2nx.protocol.game.p557.wire.SPetInfo;
import java.util.List;

/** Pets and servitors. */
final class SummonPackets {
    private static final int IN_WATER = 1;
    private static final int IN_FLIGHT = 2;
    /** A stranger is told the share of the HP, never the number. */
    private static final int WHOLE = 100;

    private SummonPackets() {}

    static SExPetInfo foreign(SummonShown event) {
        final NpcLooksView looks = event.looks();
        final SpeedView speed = event.speed();
        final SNpcInfo npc = SNpcInfo.builder()
                .objectId(event.handle())
                .summoned(looks.summoned())
                .attackable(event.attackable())
                .title(looks.title())
                .npcId(looks.displayId())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .attackSpeed(speed.attackSpeed())
                .castSpeed(speed.castSpeed())
                .movementMultiplier(speed.movementMultiplier())
                .attackSpeedMultiplier(speed.attackMultiplier())
                .rightHandItemId(zeroIfNull(looks.rightHand()))
                .chestItemId(zeroIfNull(looks.chest()))
                .dead(event.health().looksDead())
                .running(speed.running())
                .waterOrFlight(speed.inWater() ? IN_WATER : speed.flying() ? IN_FLIGHT : 0)
                .team(looks.team().getId())
                .weaponEnchant(looks.enchantEffect())
                .petForm(looks.colorEffect())
                .hp((long) Math.ceil(event.health().hpShare() * WHOLE))
                .maxHp(WHOLE)
                .name(looks.name())
                .pvpFlag(looks.pvpFlag())
                .reputation(-looks.karma())
                .inCombat(event.activity().inCombat())
                .targetable(looks.targetable())
                .nameShown(looks.nameShown())
                .visualEffectIds(effects(looks))
                .build();
        return new SExPetInfo(npc, event.appears());
    }

    static SPetInfo own(OwnSummonShown event) {
        final NpcLooksView looks = event.looks();
        final VitalsView vitals = event.vitals();
        final SummonStateView state = event.state();
        return SPetInfo.builder()
                .pet(event.pet())
                .objectId(event.handle())
                .npcId(looks.displayId())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .speeds(speeds(event.speed()))
                .collisionRadius(looks.collisionRadius())
                .collisionHeight(looks.collisionHeight())
                .weaponItemId(zeroIfNull(looks.rightHand()))
                .armourItemId(zeroIfNull(looks.chest()))
                .appears(event.appears())
                .summoned(looks.summoned())
                .name(looks.name())
                .title(looks.title())
                .pvpFlag(looks.pvpFlag())
                .reputation(-looks.karma())
                .feed(state.feed())
                .maxFeed(state.maxFeed())
                .hp((int) vitals.hp())
                .maxHp(vitals.maxHp())
                .mp((int) vitals.mp())
                .maxMp(vitals.maxMp())
                .sp(state.sp())
                .level(state.level())
                .exp(state.exp())
                .levelExp(state.levelExp())
                .nextLevelExp(state.nextLevelExp())
                .load(state.load())
                .maxLoad(state.maxLoad())
                .combat(combat(event.combatStats(), event.speed()))
                .team(looks.team().getId())
                .soulshotsPerHit(state.soulshotsPerHit())
                .spiritshotsPerHit(state.spiritshotsPerHit())
                .form(looks.colorEffect())
                .visualEffectIds(effects(looks))
                .running(event.speed().running())
                .inCombat(event.activity().inCombat())
                .dead(vitals.looksDead())
                .mountable(state.mountable())
                .build();
    }

    private static SPetInfo.Speeds speeds(SpeedView speed) {
        final int run = rounded(speed.run());
        final int walk = rounded(speed.walk());
        return SPetInfo.Speeds.builder()
                .run(run)
                .walk(walk)
                .swimRun(rounded(speed.swimRun()))
                .swimWalk(rounded(speed.swimWalk()))
                .flyRun(speed.flying() ? run : 0)
                .flyWalk(speed.flying() ? walk : 0)
                .movementMultiplier(speed.movementMultiplier())
                .attackMultiplier(speed.attackMultiplier())
                .attack(speed.attackSpeed())
                .cast(speed.castSpeed())
                .build();
    }

    private static SPetInfo.Combat combat(CombatStatsView stats, SpeedView speed) {
        final double run = speed.inWater() ? speed.swimRun() : speed.run();
        final double walk = speed.inWater() ? speed.swimWalk() : speed.walk();
        return SPetInfo.Combat.builder()
                .physicalAttack((int) stats.physicalAttack())
                .physicalDefence((int) stats.physicalDefence())
                .accuracy(stats.accuracy())
                .evasion(stats.evasion())
                .criticalRate(stats.criticalRate())
                .magicAttack((int) stats.magicAttack())
                .magicDefence((int) stats.magicDefence())
                .magicCriticalRate(stats.magicCriticalRate())
                .movementSpeed(rounded((speed.running() ? run : walk) * speed.movementMultiplier()))
                .build();
    }

    private static List<Integer> effects(NpcLooksView looks) {
        return P557Effects.ids(looks.visualEffects(), looks.specialVisualEffects(), 0);
    }

    private static int rounded(double value) {
        return (int) Math.round(value);
    }

    private static int zeroIfNull(Integer id) {
        return id == null ? 0 : id;
    }
}
