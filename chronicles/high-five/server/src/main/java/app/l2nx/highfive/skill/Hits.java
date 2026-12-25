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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.options.SkillTriggers;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** What happens when a skill reaches its targets. */
@Slf4j
public final class Hits {
    private Hits() {}

    /** @param targets those a player may not help are taken out of it */
    public static void hit(Creature caster, Skill skill, List<WorldObject> targets) {
        WorldPartition.assertOwner();
        try {
            if (skill.isToggle() && caster.isAffectedBySkill(skill.getId())) {
                return;
            }
            if (targets.isEmpty() || !keepTheAllowed(caster, skill, targets)) {
                if (CastTargets.worksWithNobody(skill)) {
                    skill.activateAtSelf(caster);
                }
                return;
            }
            if (targets.size() > CrowdHit.AT_ONCE) {
                CrowdHit.land(caster, skill, targets);
                return;
            }
            for (WorldObject target : targets) {
                if (target instanceof Creature creature && isCursed(caster, skill, creature)) {
                    return;
                }
                if (target instanceof Damageable struck) {
                    beginAt(caster, skill, struck);
                }
            }
            skill.activateSkill(caster, targets);
            flagAgainstRaid(caster, skill, targets);
            for (WorldObject target : targets) {
                answer(caster, skill, target);
            }
            showToNpcs(caster, skill, targets);
            for (WorldObject target : targets) {
                provoke(caster, skill, target);
            }
        } catch (Exception e) {
            log.warn("Skill {} of {} failed at its targets", skill, caster, e);
        }
    }

    /** @return {@code false} when nobody is left */
    private static boolean keepTheAllowed(Creature caster, Skill skill, List<WorldObject> targets) {
        // Block RaidBoss from receiving heals/buffs from players (and their pet/summon).
        if (GameSettings.RAID_BOSS_SUPPORT.get().healsRefused()
                || GameSettings.RAID_BOSS_SUPPORT.get().buffsRefused()) {
            final Player actingPlayer = (caster.isPlayer() || caster.isSummon()) ? caster.controller() : null;
            if (actingPlayer != null) {
                final boolean isHealSkill = skill.hasEffectType(
                        EffectType.HEAL,
                        EffectType.CPHEAL,
                        EffectType.MANAHEAL_BY_LEVEL,
                        EffectType.MANAHEAL_PERCENT,
                        EffectType.REBALANCE_HP);
                final boolean isBuffSkill = !isHealSkill
                        && (skill.hasEffectType(
                                        EffectType.BUFF,
                                        EffectType.NOBLESSE_BLESSING,
                                        EffectType.CHARM_OF_LUCK,
                                        EffectType.RELAXING)
                                || (skill.isContinuous() && !skill.isDebuff()));
                final boolean blockRaidBoss = (isHealSkill
                                && GameSettings.RAID_BOSS_SUPPORT.get().healsRefused())
                        || (isBuffSkill && GameSettings.RAID_BOSS_SUPPORT.get().buffsRefused());

                if (blockRaidBoss) {
                    boolean hasRaidBossTarget = false;
                    for (WorldObject obj : targets) {
                        if (obj instanceof RaidBoss) {
                            hasRaidBossTarget = true;
                            break;
                        }
                    }

                    if (hasRaidBossTarget) {
                        if (targets.size() == 1) {
                            return false;
                        }

                        targets.removeIf(obj -> obj instanceof RaidBoss);

                        if (targets.isEmpty()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** Who is far above a raid boss, or helps one that is, is cursed and does nothing else. */
    static boolean isCursed(Creature caster, Skill skill, Creature target) {
        Creature targetsAttackTarget = null;
        Creature targetsCastTarget = null;
        if (target.hasAI()) {
            targetsAttackTarget = target.getAI().getAttackTarget() instanceof Creature aim ? aim : null;
            targetsCastTarget = target.getAI().getCastTarget() instanceof Creature aim ? aim : null;
        }

        if (!NpcConfig.RAID_DISABLE_CURSE
                && ((target.isRaid() && target.giveRaidCurse() && (caster.getLevel() > (target.getLevel() + 8)))
                        || (!skill.hasNegativeEffect()
                                && (targetsAttackTarget != null)
                                && targetsAttackTarget.isRaid()
                                && targetsAttackTarget.giveRaidCurse()
                                && targetsAttackTarget.isAttackedBy(target)
                                && (caster.getLevel() > (targetsAttackTarget.getLevel() + 8)))
                        || (!skill.hasNegativeEffect()
                                && (targetsCastTarget != null)
                                && targetsCastTarget.isRaid()
                                && targetsCastTarget.giveRaidCurse()
                                && targetsCastTarget.isAttackedBy(target)
                                && (caster.getLevel() > (targetsCastTarget.getLevel() + 8))))) {
            final CommonSkill curse = skill.isMagic() ? CommonSkill.RAID_CURSE : CommonSkill.RAID_CURSE2;
            final Skill curseSkill = curse.getSkill();
            if (curseSkill != null) {
                caster.abortAttack();
                caster.abortCast();
                caster.getAI().setIntentionIdle();
                curseSkill.applyEffects(target, caster);
            } else {
                log.warn("Skill ID {} level {} is missing in DP!", curse.getId(), curse.getLevel());
            }
            return true;
        }
        return false;
    }

    static void beginAt(Creature caster, Skill skill, Damageable target) {
        if (skill.isOverhit() && target.isAttackable()) {
            target.asAttackable().overhitEnabled(true);
        }

        if (!skill.isStatic()) {
            final Weapon activeWeapon = caster.getActiveWeaponItem();
            if ((activeWeapon != null) && !target.isDead()) {
                activeWeapon.castOnMagicSkill(caster, target, skill);
            }
            SkillTriggers.castWithASkill(caster, skill, target);
        }
    }

    static void flagAgainstRaid(Creature caster, Skill skill, List<WorldObject> targets) {
        if ((skill.getEffectPoint() <= 0)
                && skill.hasNegativeEffect()
                && (GameSettings.PVP.get().flag().atRaids()
                        || GameSettings.PVP.get().flag().atChampions())) {
            final Player actingPlayer = caster.isPlayer()
                            || (caster.isSummon()
                                    && GameSettings.PVP.get().flag().byServitor())
                    ? caster.controller()
                    : null;
            if (actingPlayer != null) {
                for (WorldObject target : targets) {
                    if (target.isCreature()) {
                        final Creature targetCreature = target.asCreature();
                        if (((targetCreature.isRaid()
                                        && GameSettings.PVP.get().flag().atRaids())
                                || (targetCreature.isChampion()
                                        && GameSettings.PVP.get().flag().atChampions()))) {
                            PvpFlag.raise(actingPlayer);
                            break;
                        }
                    }
                }
            }
        }
    }

    static void answer(Creature caster, Skill skill, WorldObject target) {
        final Player player = caster.controller();
        if (player == null) {
            return;
        }
        if (target instanceof Damageable struck) {
            if (skill.getEffectPoint() <= 0) {
                if ((target.isPlayable() || target.isTrap()) && skill.hasNegativeEffect()) {
                    if (!target.equals(caster)) {
                        if (target instanceof Player targetPlayer) {
                            targetPlayer.getAI().clientStartAutoAttack();
                        } else if (target.isSummon() && target.asCreature().hasAI()) {
                            final Player owner = target.asSummon().getOwner();
                            if (owner != null) {
                                owner.getAI().clientStartAutoAttack();
                            }
                        }

                        // attack of the own pet does not flag player
                        // triggering trap not flag trap owner
                        if ((player.getSummon() != target)
                                && !caster.isTrap()
                                && !((skill.getEffectPoint() == 0) && (skill.getAffectRange() > 0))) {
                            PvpFlag.raiseAgainst(player, target.asCreature());
                        }
                    }
                } else if (target.isAttackable()) {
                    switch (skill.getId()) {
                        case 51: // Lure
                        case 511: // Temptation
                        {
                            break;
                        }
                        default: {
                            target.asCreature().addAttackerToAttackByList(caster);
                        }
                    }
                }

                if (skill.hasNegativeEffect()
                        && !skill.hasEffectType(EffectType.HATE)
                        && (skill.getAbnormalType() != AbnormalType.TURN_PASSIVE)) {
                    CreatureAI.tellOfAnAttack(struck, caster);
                }
            } else {
                if (target instanceof Player other) {
                    if (!(other.equals(caster) || other.equals(player))
                            && ((PvpFlag.of(other) > 0) || (Karma.of(other) > 0))) {
                        PvpFlag.raise(player);
                    }
                } else if (target.isAttackable()) {
                    PvpFlag.raise(player);
                }
            }
        }

        if (target.isFakePlayer() && !FakePlayersConfig.FAKE_PLAYER_AUTO_ATTACKABLE) {
            PvpFlag.raise(player);
        }
    }

    static void showToNpcs(Creature caster, Skill skill, List<WorldObject> targets) {
        final Player player = caster.controller();
        if (player == null) {
            return;
        }
        World.forEachVisibleObjectInRange(player, Npc.class, 1000, npc -> {
            if (EventDispatcher.getInstance().hasListener(EventType.ON_NPC_SKILL_SEE, npc)) {
                EventDispatcher.getInstance()
                        .notifyEventAsync(new OnNpcSkillSee(npc, player, skill, targets, caster.isSummon()), npc);
            }

            if (npc.isAttackable()) {
                final Attackable attackable = npc.asAttackable();
                int skillEffectPoint = skill.getEffectPoint();
                if (player.hasSummon() && (targets.size() == 1) && targets.contains(player.getSummon())) {
                    skillEffectPoint = 0;
                }

                if ((skillEffectPoint > 0)
                        && attackable.hasAI()
                        && (attackable.getAI().getIntention() == Intention.ATTACK)) {
                    final WorldObject npcTarget = attackable.getTarget();
                    for (WorldObject skillTarget : targets) {
                        if ((npcTarget == skillTarget) || (npc == skillTarget)) {
                            final Creature originalCaster = caster.isSummon() ? caster : player;
                            attackable.addDamageHate(
                                    originalCaster, 0, (long) (((skillEffectPoint * 150) / (attackable.getLevel() + 7))
                                            * attackable.getHateRatio(originalCaster)));
                        }
                    }
                }

                // Players 9+ levels above a Raid Boss casting nearby are silenced with the Raid Curse skill;
                // static skills (recipe books, potions, item skills) are exempt.
                if (!NpcConfig.RAID_DISABLE_CURSE
                        && !skill.isStatic()
                        && attackable.isRaid()
                        && attackable.giveRaidCurse()
                        && attackable.isInCombat()
                        && ((player.getLevel() - attackable.getLevel()) > 8)) {
                    player.abortAttack();
                    player.abortCast();
                    player.getAI().setIntentionIdle();

                    final CommonSkill curse =
                            skill.hasNegativeEffect() ? CommonSkill.RAID_CURSE2 : CommonSkill.RAID_CURSE;
                    curse.getSkill().applyEffects(attackable, player);
                }
            }
        });
    }

    static void provoke(Creature caster, Skill skill, WorldObject target) {
        if (!skill.hasNegativeEffect() || skill.hasEffectType(EffectType.HATE)) {
            return;
        }
        if (target instanceof Damageable struck) {
            CreatureAI.tellOfAnAttack(struck, caster);
        }

        if (caster.isFakePlayer()) {
            if (target.isPlayable() || target.isFakePlayer()) {
                final Npc npc = caster.asNpc();
                if (!npc.isScriptValue(1)) {
                    npc.setScriptValue(1);
                    npc.broadcastInfo();
                    ScriptManager.getInstance().getScript("PvpFlaggingStopTask").notifyEvent("FLAG_CHECK", npc, null);
                }
            }
        }
    }
}
