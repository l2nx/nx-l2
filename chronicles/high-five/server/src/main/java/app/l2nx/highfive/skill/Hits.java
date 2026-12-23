/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.config.GrandBossConfig;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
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
                if (target.isCreature()) {
                    if (isCursed(caster, skill, target.asCreature())) {
                        return;
                    }
                    beginAt(caster, skill, target.asCreature());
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
        if (GrandBossConfig.DISABLE_RAIDBOSS_HEAL_FROM_PLAYERS || GrandBossConfig.DISABLE_RAIDBOSS_BUFF_FROM_PLAYERS) {
            final Player actingPlayer = (caster instanceof Player self)
                    ? self
                    : (caster.isSummon()
                            ? caster.asSummon().getOwner()
                            : (caster.isPet() ? caster.asPet().getOwner() : null));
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
                final boolean blockRaidBoss = (isHealSkill && GrandBossConfig.DISABLE_RAIDBOSS_HEAL_FROM_PLAYERS)
                        || (isBuffSkill && GrandBossConfig.DISABLE_RAIDBOSS_BUFF_FROM_PLAYERS);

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

    static void beginAt(Creature caster, Skill skill, Creature target) {
        if (skill.isOverhit() && target.isAttackable()) {
            target.asAttackable().overhitEnabled(true);
        }

        if (!skill.isStatic()) {
            final Weapon activeWeapon = caster.getActiveWeaponItem();
            if ((activeWeapon != null) && !target.isDead()) {
                activeWeapon.castOnMagicSkill(caster, target, skill);
            }
            caster.castTriggersOfASkill(skill, target);
        }
    }

    static void flagAgainstRaid(Creature caster, Skill skill, List<WorldObject> targets) {
        if ((skill.getEffectPoint() <= 0)
                && skill.hasNegativeEffect()
                && (PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK || PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK)) {
            final Player actingPlayer;
            if (caster instanceof Player self) {
                actingPlayer = self;
            } else if (PvpConfig.FLAG_PLAYER_ON_SUMMON_PET_RAID_CHAMPION_ATTACK
                    && (caster.isSummon() || caster.isPet())) {
                actingPlayer = caster.isSummon()
                        ? caster.asSummon().getOwner()
                        : caster.asPet().getOwner();
            } else {
                actingPlayer = null;
            }

            if (actingPlayer != null) {
                for (WorldObject target : targets) {
                    if (target.isCreature()) {
                        final Creature targetCreature = target.asCreature();
                        if (((targetCreature.isRaid() && PvpConfig.FLAG_PLAYER_ON_RAID_ATTACK)
                                || (targetCreature.isChampion() && PvpConfig.FLAG_PLAYER_ON_CHAMPION_ATTACK))) {
                            actingPlayer.updatePvPStatus();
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
        if (target.isCreature()) {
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
                            player.updatePvPStatus(target.asCreature());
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

                if (target.asCreature().hasAI()
                        && skill.hasNegativeEffect()
                        && !skill.hasEffectType(EffectType.HATE)
                        && (skill.getAbnormalType() != AbnormalType.TURN_PASSIVE)) {
                    target.asCreature().getAI().notifyActionAttacked(caster);
                }
            } else {
                if (target instanceof Player other) {
                    if (!(other.equals(caster) || other.equals(player))
                            && ((other.getPvpFlag() > 0) || (other.getKarma() > 0))) {
                        player.updatePvPStatus();
                    }
                } else if (target.isAttackable()) {
                    player.updatePvPStatus();
                }
            }
        }

        if (target.isFakePlayer() && !FakePlayersConfig.FAKE_PLAYER_AUTO_ATTACKABLE) {
            player.updatePvPStatus();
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
        if (target.isCreature()) {
            final Creature creature = target.asCreature();
            if (creature.hasAI()) {
                creature.getAI().notifyActionAttacked(caster);
            }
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
