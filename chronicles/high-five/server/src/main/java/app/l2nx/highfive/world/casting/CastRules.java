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
package app.l2nx.highfive.world.casting;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.EventMonster;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.siege.Gates;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.world.combat.Hostility;

/** Whether a player may use a skill now. Of several reasons against it the player hears only the first. */
public final class CastRules {
    private static final int SECONDS_OF_A_MINUTE = 60;
    private static final int SECONDS_OF_AN_HOUR = 3_600;

    private CastRules() {}

    /**
     * Asked when the skill is pressed and again when the cast begins, as the player may walk in between.
     *
     * @return {@code false} once the client was told why not; a toggle that is on is turned off by that
     */
    public static boolean allow(Player player, Skill skill, boolean forced, boolean standing) {
        if (!isFree(player, skill)) {
            return false;
        }
        final WorldObject target = targetOf(player, skill);
        return isFit(player, skill, target)
                && isReady(player, skill)
                && (skill.checkCondition(player, target, false) || refuse(player))
                && (!skill.hasNegativeEffect() || mayHarm(player, skill, target, forced, standing))
                && ((skill.getEffectPoint() <= 0) || !target.isMonster() || forced || refuse(player))
                && isRightPlayable(player, skill, target)
                && isInSight(player, skill, target);
    }

    private static boolean refuse(Player player) {
        player.tell(ActionCancelled.INSTANCE);
        return false;
    }

    private static boolean refuse(Player player, MessageKey reason) {
        player.tell(reason);
        return refuse(player);
    }

    /** By what it is doing itself. */
    private static boolean isFree(Player player, Skill skill) {
        if (player.isOutOfControl()
                || player.isParalyzed()
                || player.isStunned()
                || player.isSleeping()
                || player.isDead()) {
            return refuse(player);
        }
        if (Angling.isFishing(player) && !skill.hasEffectType(EffectType.FISHING, EffectType.FISHING_START)) {
            player.tell(MessageKey.ONLY_FISHING_SKILLS_MAY_BE_USED_AT_THIS_TIME);
            return false;
        }
        // Not left to the skill itself: it would start its cooldown.
        if (!Angling.hasHookedFish(player) && skill.hasEffectType(EffectType.FISHING)) {
            return refuse(
                    player,
                    skill.getId() == CommonSkill.PUMPING.getId()
                            ? MessageKey.YOU_MAY_ONLY_USE_THE_PUMPING_SKILL_WHILE_YOU_ARE_FISHING
                            : MessageKey.YOU_MAY_ONLY_USE_THE_REELING_SKILL_WHILE_YOU_ARE_FISHING);
        }
        if (Observers.isObserver(player)) {
            player.tell(MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
            player.abortCast();
            return refuse(player);
        }
        if (Seats.isSitting(player)) {
            return refuse(player, MessageKey.YOU_CANNOT_MOVE_WHILE_SITTING);
        }
        if (skill.isToggle() && player.isAffectedBySkill(skill.getId())) {
            player.stopSkillEffects(SkillFinishType.REMOVED, skill.getId());
            return refuse(player);
        }
        // After the toggle: feigning death is one, and is ended by it.
        return !FakeDeaths.isLying(player) || refuse(player);
    }

    private static WorldObject targetOf(Player player, Skill skill) {
        return switch (skill.getTargetType()) {
            case GROUND -> PressedSkills.point(player) == null ? null : player;
            case AURA,
                    FRONT_AURA,
                    BEHIND_AURA,
                    PARTY,
                    CLAN,
                    PARTY_CLAN,
                    SELF,
                    AREA_SUMMON,
                    AURA_CORPSE_MOB,
                    COMMAND_CHANNEL,
                    AURA_FRIENDLY -> player;
            case PET, SERVITOR, SUMMON -> player.getSummon();
            default -> player.getTarget();
        };
    }

    private static boolean isFit(Player player, Skill skill, WorldObject target) {
        if (target == null) {
            return refuse(player);
        }
        if (!(target instanceof Damageable) && !findsItsTargetsItself(skill.getTargetType())) {
            return refuse(player, MessageKey.INVALID_TARGET);
        }
        if ((target instanceof Door door) && !isOpenToAttack(door, skill)) {
            player.tell(MessageKey.INVALID_TARGET);
            return false;
        }
        if (Duels.isInDuel(player) && target.isPlayable() && !Duels.areInOneDuel(player, target.controller())) {
            player.tell(ServerText.CANNOT_DO_WHILE_DUELLING);
            return refuse(player);
        }
        return true;
    }

    /** A corpse or the party, whatever is selected. */
    private static boolean findsItsTargetsItself(TargetType type) {
        return (type == TargetType.FLAGPOLE) || (type == TargetType.CORPSE_CLAN) || (type == TargetType.PARTY_NOTME);
    }

    /** Gates and walls are, while their castle or fort is under siege. */
    private static boolean isOpenToAttack(Door door, Skill skill) {
        if (!Gates.isUnderSiege(door)) {
            return skill.getTargetType() == TargetType.UNLOCKABLE;
        }
        final Castle castle = door.getCastle();
        if ((castle != null)
                && (castle.getResidenceId() > 0)
                && !castle.getSiege().isInProgress()) {
            return false;
        }
        final Fort fort = door.getFort();
        return (fort == null)
                || (fort.getResidenceId() <= 0)
                || (fort.getSiege().isInProgress() && door.isShowHp());
    }

    private static boolean isReady(Player player, Skill skill) {
        if (!player.isSkillDisabled(skill)) {
            return true;
        }
        final long left = Cooldowns.leftMillis(player, skill);
        final int seconds = (int) (left / 1_000);
        final int hours = seconds / SECONDS_OF_AN_HOUR;
        final int minutes = (seconds % SECONDS_OF_AN_HOUR) / SECONDS_OF_A_MINUTE;
        final MessageShownBuilder message = MessageShown.builder(
                        left <= 0
                                ? MessageKey.S1_IS_NOT_AVAILABLE_AT_THIS_TIME_BEING_PREPARED_FOR_REUSE
                                : hours > 0
                                        ? MessageKey
                                                .THERE_ARE_S2_HOUR_S_S3_MINUTE_S_AND_S4_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME
                                        : minutes > 0
                                                ? MessageKey
                                                        .THERE_ARE_S2_MINUTE_S_S3_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME
                                                : MessageKey.THERE_ARE_S2_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME)
                .skill(skill.getId(), skill.getLevel());
        if (hours > 0) {
            message.number(hours);
        }
        if ((hours > 0) || (minutes > 0)) {
            message.number(minutes);
        }
        if (left > 0) {
            message.number(seconds % SECONDS_OF_A_MINUTE);
        }
        player.tell(message.build());
        return false;
    }

    private static boolean mayHarm(Player player, Skill skill, WorldObject target, boolean forced, boolean standing) {
        final boolean goesAnywhere = player.getAccessLevel().allowPeaceAttack();
        if (player.isInsidePeaceZone(player, target) && !goesAnywhere) {
            return refuse(player, MessageKey.YOU_MAY_NOT_ATTACK_THIS_TARGET_IN_A_PEACEFUL_ZONE);
        }
        if (OlympiadMatches.isInArena(player) && !OlympiadMatches.hasBegun(player)) {
            return refuse(player);
        }
        if (Hostility.areSiegeAllies(player, target)) {
            return refuse(player, alliesOfASiege());
        }
        if (!Hostility.mayAttack(target) && !goesAnywhere && !target.isDoor()) {
            return refuse(player);
        }
        if ((target instanceof EventMonster monster) && monster.eventSkillAttackBlocked()) {
            return refuse(player);
        }
        if (!forced && !Hostility.attacksOnClick(player, target) && !needsNoForce(skill.getTargetType())) {
            return refuse(player);
        }
        return !standing || isInReach(player, skill, target) || refuse(player, MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE);
    }

    private static MessageKey alliesOfASiege() {
        return TerritoryWarManager.getInstance().isTWInProgress()
                ? MessageKey.YOU_CANNOT_FORCE_ATTACK_A_MEMBER_OF_THE_SAME_TERRITORY
                : MessageKey.FORCE_ATTACK_IS_IMPOSSIBLE_AGAINST_A_TEMPORARY_ALLIED_MEMBER_DURING_A_SIEGE;
    }

    private static boolean needsNoForce(TargetType type) {
        return switch (type) {
            case AURA,
                    FRONT_AURA,
                    BEHIND_AURA,
                    AURA_CORPSE_MOB,
                    CLAN,
                    PARTY,
                    SELF,
                    GROUND,
                    AREA_SUMMON,
                    UNLOCKABLE,
                    AURA_FRIENDLY -> true;
            default -> false;
        };
    }

    private static boolean isInReach(Player player, Skill skill, WorldObject target) {
        final int reach = skill.getCastRange() + player.getTemplate().getCollisionRadius();
        if (skill.getTargetType() == TargetType.GROUND) {
            return player.isInsideRadius2D(PressedSkills.point(player), reach);
        }
        return (skill.getCastRange() <= 0) || player.isInsideRadius2D(target, reach);
    }

    private static boolean isRightPlayable(Player player, Skill skill, WorldObject target) {
        return switch (skill.getTargetType()) {
            // Those pick their targets themselves, and ask mayLandOn of each.
            case PARTY, CLAN, PARTY_CLAN, AURA, FRONT_AURA, BEHIND_AURA, AREA_SUMMON, GROUND, SELF -> true;
            default ->
                !target.isPlayable()
                        || player.getAccessLevel().allowPeaceAttack()
                        || mayLandOn(player, target, skill)
                        || refuse(player, MessageKey.THAT_IS_AN_INCORRECT_TARGET);
        };
    }

    private static boolean isInSight(Player player, Skill skill, WorldObject target) {
        if (skill.getCastRange() > 0) {
            final boolean seen = skill.getTargetType() == TargetType.GROUND
                    ? Geo.canSee(player, PressedSkills.point(player))
                    : Geo.canSee(player, target);
            if (!seen) {
                return refuse(player, MessageKey.CANNOT_SEE_TARGET);
            }
        }
        if ((skill.getFlyType() == FlyType.CHARGE) && !Geo.canMove(player, target)) {
            player.tell(MessageKey.THE_TARGET_IS_LOCATED_WHERE_YOU_CANNOT_CHARGE);
            return false;
        }
        return true;
    }

    /** Whether the harm of a skill may reach that player or summon. Who is neither may always be reached. */
    public static boolean mayLandOn(Player caster, WorldObject target, Skill skill) {
        if (target == null) {
            return false;
        }
        if (!target.isPlayable()
                || !(skill.isDebuff() || skill.hasEffectType(EffectType.STEAL_ABNORMAL) || skill.hasNegativeEffect())) {
            return true;
        }

        final Player other = target.controller();
        if ((other == null) || (caster == target)) {
            return false;
        }
        if (Duels.areInOneDuel(caster, other)) {
            return true;
        }
        if (OlympiadMatches.isInArena(caster)
                && OlympiadMatches.isInArena(other)
                && (OlympiadMatches.idOf(caster) == OlympiadMatches.idOf(other))) {
            return OlympiadMatches.hasBegun(caster);
        }
        if (target.isInsideZone(ZoneId.PEACE)) {
            return false;
        }
        final boolean peaceful = (PvpFlag.of(other) == 0) && (Karma.of(other) == 0);
        if (skill.isPvPOnly() && peaceful && !caster.isInsideZone(ZoneId.PVP) && !caster.isInsideZone(ZoneId.SIEGE)) {
            return false;
        }
        if (Hostility.areSiegeAllies(caster, other)) {
            caster.tell(alliesOfASiege());
            return false;
        }
        if (areInOneGroup(caster, other)) {
            return isForcedAt(caster, target, skill);
        }
        // In an arena everybody but the own group.
        if (caster.isInsideZone(ZoneId.PVP) && other.isInsideZone(ZoneId.PVP)) {
            return true;
        }
        final Clan clan = caster.getClan();
        final Clan otherClan = other.getClan();
        if ((clan != null) && (otherClan != null)) {
            if (clan.isAtWarWith(otherClan.getId()) && otherClan.isAtWarWith(clan.getId())) {
                return true;
            }
            if ((caster.getClanId() == other.getClanId())
                    || ((caster.getAllyId() > 0) && (caster.getAllyId() == other.getAllyId()))) {
                return isForcedAt(caster, target, skill);
            }
        }
        return !peaceful || isForcedAt(caster, target, skill);
    }

    private static boolean areInOneGroup(Player caster, Player other) {
        final Party party = caster.getParty();
        final Party otherParty = other.getParty();
        return (party != null)
                && (otherParty != null)
                && ((party.getLeader() == otherParty.getLeader())
                        || ((party.getCommandChannel() != null)
                                && party.getCommandChannel().containsPlayer(other)));
    }

    private static boolean isForcedAt(Player caster, WorldObject target, Skill skill) {
        final SkillUseHolder pressed = PressedSkills.current(caster);
        return (skill.getEffectRange() > 0)
                && (pressed != null)
                && pressed.isCtrlPressed()
                && (caster.getTarget() == target)
                && skill.isDamage();
    }
}
