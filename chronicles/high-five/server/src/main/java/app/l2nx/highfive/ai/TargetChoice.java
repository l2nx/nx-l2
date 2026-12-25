/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.ai;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.instance.RiftInvader;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableHate;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/** Whom a monster fights: who it attacks on sight, whom it turns to, and who of its clan helps. */
@RequiredArgsConstructor
final class TargetChoice {
    private static final List<Class<? extends Creature>> EVERYONE = List.of(Creature.class);
    private static final List<Class<? extends Creature>> PLAYERS = List.of(Playable.class, Decoy.class);
    /** Who has just appeared helps nobody. */
    private static final int HELPLESS_AFTER_SPAWN_MILLIS = 7_000;

    private static final int HELP_HEIGHT = 600;

    private static final int TURNS_IT_STANDS = 5;

    private final Attackable npc;
    /** Turns of a fight since a raid has last changed its enemy. */
    private int patience;
    /** Turns in a row in which it has neither walked nor struck, though it was ordered to. */
    private int turnsStood;

    /**
     * Guards and faction guards search everyone: what a player owns (traps, effect points) is an npc, not a
     * {@link Playable}.
     */
    static List<Class<? extends Creature>> soughtTargets(Attackable npc) {
        if (npc.isFakePlayer() || npc.isChaos() || (npc instanceof Guard) || isFactionGuard(npc)) {
            return EVERYONE;
        }

        return npc.isAggressive() ? PLAYERS : List.of();
    }

    private static boolean isFactionGuard(Attackable npc) {
        return FactionSystemConfig.FACTION_SYSTEM_ENABLED
                && FactionSystemConfig.FACTION_GUARDS_ENABLED
                && npc.getTemplate()
                        .isClan(FactionSystemConfig.FACTION_GOOD_TEAM_NAME, FactionSystemConfig.FACTION_EVIL_TEAM_NAME);
    }

    /** Whoever it attacks on sight goes on its list, with no hate yet. */
    void lookAround() {
        for (Class<? extends Creature> sought : soughtTargets(npc)) {
            World.forEachVisibleObject(npc, sought, target -> {
                if (attacksOnSight(target) && (npc.getHating(target) == 0)) {
                    npc.addDamageHate(target, 0, 0);
                }
            });
        }
    }

    void lookAroundAsFakePlayer() {
        final Creature nearest = World.getNearestVisibleObjectInRange(
                npc,
                Creature.class,
                npc.getAggroRange(),
                near -> (near != npc) && !near.isDead() && isPreyOfFakePlayers(near) && (npc.getHating(near) == 0));
        if (nearest != null) {
            npc.addDamageHate(nearest, 0, 1);
        }
    }

    private static boolean isPreyOfFakePlayers(Creature creature) {
        return (FakePlayersConfig.FAKE_PLAYER_AGGRO_FPC && creature.isFakePlayer())
                || (FakePlayersConfig.FAKE_PLAYER_AGGRO_MONSTERS && creature.isMonster() && !creature.isFakePlayer())
                || (FakePlayersConfig.FAKE_PLAYER_AGGRO_PLAYERS && creature.isPlayer());
    }

    /** A raid gets the more impatient with its enemy the less life it has. Asked once a turn. */
    boolean losesPatience() {
        if (!npc.isRaid() && !npc.isRaidMinion()) {
            return false;
        }

        patience++;
        final double life = npc.getCurrentHp() / npc.getMaxHp();
        final RaidBossSettings.Patience turns = GameSettings.RAID_BOSS.get().patience();
        if ((npc instanceof RaidBoss) && (patience > turns.raidBoss())) {
            return roll(100) <= (100 - (life * (npc.asMonster().hasMinions() ? 200 : 100)));
        }
        if ((npc instanceof GrandBoss) && (patience > turns.grandBoss())) {
            return roll(100) <= Math.max(10, 100 - (life * 300));
        }
        return (patience > turns.minion()) && (roll(100) <= (100 - (life * 200)));
    }

    void calmDown() {
        patience = 0;
    }

    /** One of its attackers, or of those an aggressive one has near, by chance; {@code null} for none. */
    Creature anyone() {
        try (ScratchBuffers.Snapshot<Creature> enemies = ScratchBuffers.empty()) {
            npc.collectAttackers(this::mayFight, enemies);
            if (npc.isAggressive()) {
                World.forEachVisibleObjectInRange(npc, Creature.class, npc.getAggroRange(), near -> {
                    if (mayFight(near)) {
                        enemies.add(near);
                    }
                });
            }
            return enemies.isEmpty() ? null : enemies.get(roll(enemies.size()));
        }
    }

    /** The most hated of those it can fight, or for an aggressive one whoever is near; {@code null} for none. */
    Creature next() {
        final Creature attacker = nextAttacker();
        return (attacker != null) || !npc.isAggressive()
                ? attacker
                : World.getFirstVisibleObjectInRange(npc, Creature.class, npc.getAggroRange(), this::mayFight);
    }

    /** The most hated of those it can fight; {@code null} for none. */
    Creature nextAttacker() {
        return npc.getMostHatedAttacker(hated -> npc.hates(hated) && mayFight(hated));
    }

    /** Alive, no friend, and within reach if the monster cannot walk. */
    boolean mayFight(Creature target) {
        return !target.isDead()
                && (!npc.isMovementDisabled()
                        || (npc.isInsideRadius2D(
                                        target,
                                        npc.getPhysicalAttackRange()
                                                + npc.getTemplate().getCollisionRadius()
                                                + target.getTemplate().getCollisionRadius())
                                && Geo.canSee(npc, target)))
                && (Hostility.attacksOnClick(npc, target) || npc.isOrderedAt(target));
    }

    /** Its script has sent it to one it would not fight by itself, and it does not get there. Asked once a turn. */
    boolean cannotFollowTheOrder(Creature target) {
        if (npc.isMoving()
                || npc.isAttackingNow()
                || !npc.isOrderedAt(target)
                || Hostility.attacksOnClick(npc, target)) {
            turnsStood = 0;
            return false;
        }
        turnsStood++;
        return turnsStood > TURNS_IT_STANDS;
    }

    /** Its clan comes when it has been hit, all but those who fight already or have just appeared. */
    void callForHelp(Creature attacker) {
        final NpcTemplate template = npc.getTemplate();
        final Set<Integer> clans = template.getClans();
        if ((clans == null) || clans.isEmpty() || !npc.isAttackedBy(attacker)) {
            return;
        }

        World.forEachVisibleObjectInRange(
                npc, Attackable.class, template.getClanHelpRange() + template.getCollisionRadius(), friend -> {
                    if (isFreeToHelp(friend, attacker) && helps(friend.getTemplate())) {
                        help(friend, attacker);
                    }
                });
    }

    private static boolean isFreeToHelp(Attackable friend, Creature attacker) {
        return !friend.isDead()
                && friend.hasAI()
                && (Math.abs(attacker.getZ() - friend.getZ()) <= HELP_HEIGHT)
                && ((ClockBridge.gameMillis() - friend.getSpawnTime()) >= HELPLESS_AFTER_SPAWN_MILLIS)
                && ((friend.getAI().getIntention() == Intention.IDLE)
                        || (friend.getAI().getIntention() == Intention.ACTIVE));
    }

    private boolean helps(NpcTemplate friend) {
        return npc.getTemplate().isClan(friend.getClans())
                && !(friend.hasIgnoreClanNpcIds()
                        && friend.getIgnoreClanNpcIds().contains(npc.getId()));
    }

    private void help(Attackable friend, Creature attacker) {
        if (!attacker.isPlayable()) {
            if (Geo.canSee(friend, attacker)) {
                friend.addDamageHate(attacker, 0, npc.getHating(attacker));
                friend.getAI().setIntentionAttack(attacker);
            }
            return;
        }

        if (isInAnotherRiftRoom(attacker)) {
            return;
        }
        if (Geo.canSee(friend, attacker)) {
            friend.getAI().notifyActionAggression(attacker, 1);
        }
        if (EventDispatcher.getInstance().hasListener(EventType.ON_ATTACKABLE_FACTION_CALL, friend)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnAttackableFactionCall.builder()
                                    .npc(friend)
                                    .caller(npc)
                                    .attacker(attacker.controller())
                                    .summon(attacker.isSummon())
                                    .build(),
                            friend);
        }
    }

    private boolean attacksOnSight(Creature target) {
        if (((npc instanceof FestivalMonster) && (target instanceof Player player) && !player.isFestivalParticipant())
                || !isAggressiveTowards(target)) {
            return false;
        }
        if (target.isFakePlayer()) {
            return !npc.isFakePlayer() || FakePlayersConfig.FAKE_PLAYER_AGGRO_FPC;
        }
        return !target.isPlayable() || isAllowedByScripts(target);
    }

    private boolean isAllowedByScripts(Creature target) {
        if (!EventDispatcher.getInstance().hasListener(EventType.ON_NPC_HATE, npc)) {
            return true;
        }
        final TerminateReturn answer = EventDispatcher.getInstance()
                .notifyEvent(
                        OnAttackableHate.builder()
                                .npc(npc)
                                .player(target.controller())
                                .summon(target.isSummon())
                                .build(),
                        npc,
                        TerminateReturn.class);
        return (answer == null) || !answer.terminate();
    }

    private boolean isAggressiveTowards(Creature target) {
        if (isInvulnerableGm(target) || target.isAlikeDead()) {
            return false;
        }
        if (target.isPlayable()
                && (!npc.isInsideRadius3D(target, npc.getAggroRange())
                        || (!npc.isRaid()
                                && !npc.canSeeThroughSilentMove()
                                && target.asPlayable().isSilentMovingAffected()))) {
            return false;
        }

        final Player player = target.controller();
        if (player != null) {
            if (!player.getAccessLevel().canTakeAggro() || FakeDeaths.isSpared(player)) {
                return false;
            }
            if (Hostility.isOfOtherFaction(npc, player)) {
                return true;
            }
            if (isInAnotherRiftRoom(player)) {
                return false;
            }
        }

        return Hostility.aggressiveTo(npc, target) && Geo.canSee(npc, target);
    }

    private static boolean isInvulnerableGm(Creature target) {
        return target.isInvul()
                && ((target.isPlayer() && target.isGM())
                        || (target.isSummon() && target.asSummon().getOwner().isGM()));
    }

    private boolean isInAnotherRiftRoom(Creature target) {
        final Party party = (npc instanceof RiftInvader) && target.isInParty() ? target.getParty() : null;
        return (party != null)
                && party.isInDimensionalRift()
                && !DimensionalRiftManager.getInstance()
                        .getRoom(
                                party.getDimensionalRift().getType(),
                                party.getDimensionalRift().getCurrentRoom())
                        .checkIfInZone(npc.getX(), npc.getY(), npc.getZ());
    }

    private static int roll(int bound) {
        return ClockBridge.random().nextInt(bound);
    }
}
