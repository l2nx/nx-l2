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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.actor.stat.SummonStat;
import app.l2nx.highfive.entity.actor.status.SummonStatus;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.entity.itemcontainer.PetInventory;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonSpawn;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.StoredEffect;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbstractNpcInfo.SummonInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyPetWindowAdd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyPetWindowDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExPartyPetWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetDelete;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RelationChanged;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.util.ArrayUtil;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@SingleWriter
public abstract class Summon extends Playable {
    private static final int SUMMONED = 0;
    public static final int UPDATED = 1;

    private Player owner;

    private int attackRange = 36;

    private boolean followStatus = true;
    private boolean previousFollowStatus = true;
    protected boolean restoreSummon = true;
    private int shotsMask = 0;

    // @formatter:off
    private static final int[] PASSIVE_SUMMONS = {
        12564, 12621, 14702, 14703, 14704, 14705, 14706, 14707, 14708, 14709, 14710, 14711, 14712, 14713, 14714, 14715,
        14716, 14717, 14718, 14719, 14720, 14721, 14722, 14723, 14724, 14725, 14726, 14727, 14728, 14729, 14730, 14731,
        14732, 14733, 14734, 14735, 14736
    };
    // @formatter:on

    public Summon(NpcTemplate template, Player owner) {
        super(template);
        setInstanceType(InstanceType.Summon);
        setInstanceId(owner.getInstanceId());
        setShowSummonAnimation(true);
        this.owner = owner;
        getAI();

        final int x = owner.getX();
        final int y = owner.getY();
        final int z = owner.getZ();
        final Location location = Geo.reachable(
                x,
                y,
                z,
                x + ClockBridge.random().nextInt(-100, 101),
                y + ClockBridge.random().nextInt(-100, 101),
                z,
                owner.getInstanceId());
        setXYZInvisible(location.getX(), location.getY(), location.getZ());
    }

    public Player getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    public void setOwner(Player owner) {
        WorldPartition.assertOwner();
        this.owner = owner;
    }

    public int getAttackRange() {
        WorldPartition.assertOwner();
        return attackRange;
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        super.onSpawn();

        if (PlayerConfig.SUMMON_STORE_SKILL_COOLTIME && !isTeleporting()) {
            restoreEffects();
        }

        setFollowStatus(true);
        showSummoned();
        sendPacket(new RelationChanged(this, owner.getRelation(owner), false));
        forEachViewer(player -> {
            if (player != owner) {
                player.sendPacket(
                        new RelationChanged(this, owner.getRelation(player), Hostility.attacksOnClick(player, this)));
            }
        });
        final Party party = owner.getParty();
        if (party != null) {
            party.broadcastToPartyMembers(owner, new ExPartyPetWindowAdd(this));
        }

        setShowSummonAnimation(false);

        // If someone comes into range now, the animation shouldn't show any more.
        restoreSummon = false;
        rechargeShots(true, true);

        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_SUMMON_SPAWN, this)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnPlayerSummonSpawn(this), this);
        }
    }

    @Override
    public SummonStat getStat() {
        WorldPartition.assertOwner();
        return (SummonStat) super.getStat();
    }

    @Override
    public void initCharStat() {
        WorldPartition.assertOwner();
        setStat(new SummonStat(this));
    }

    @Override
    public SummonStatus getStatus() {
        WorldPartition.assertOwner();
        return (SummonStatus) super.getStatus();
    }

    @Override
    public void initCharStatus() {
        WorldPartition.assertOwner();
        setStatus(new SummonStatus(this));
    }

    @Override
    protected CreatureAI initAI() {
        return new SummonAI(this);
    }

    @Override
    public NpcTemplate getTemplate() {
        WorldPartition.assertOwner();
        return (NpcTemplate) super.getTemplate();
    }

    // This defines the action buttons, 1 for Summon, 2 for Pets.
    public abstract int getSummonType();

    public abstract void storeMe();

    public abstract void storeEffect(boolean storeEffects);

    @Override
    public void stopAllEffects() {
        WorldPartition.assertOwner();
        super.stopAllEffects();
        updateAndBroadcastStatus();
    }

    @Override
    public void stopAllEffectsExceptThoseThatLastThroughDeath() {
        WorldPartition.assertOwner();
        super.stopAllEffectsExceptThoseThatLastThroughDeath();
        updateAndBroadcastStatus();
    }

    @Override
    public void updateAbnormalEffect() {
        WorldPartition.assertOwner();
        updateAndBroadcastStatus();
    }

    public boolean isMountable() {
        WorldPartition.assertOwner();
        return false;
    }

    public long getExpForThisLevel() {
        WorldPartition.assertOwner();
        if (getLevel() >= ExperienceData.getInstance().getMaxPetLevel()) {
            return 0;
        }

        return ExperienceData.getInstance().getExpForLevel(getLevel());
    }

    public long getExpForNextLevel() {
        WorldPartition.assertOwner();
        if (getLevel() >= (ExperienceData.getInstance().getMaxPetLevel() - 1)) {
            return 0;
        }

        return ExperienceData.getInstance().getExpForLevel(getLevel() + 1);
    }

    @Override
    public int getKarma() {
        WorldPartition.assertOwner();
        return owner != null ? owner.getKarma() : 0;
    }

    @Override
    public byte getPvpFlag() {
        WorldPartition.assertOwner();
        return owner != null ? owner.getPvpFlag() : 0;
    }

    @Override
    public Team getTeam() {
        WorldPartition.assertOwner();
        return owner != null ? owner.getTeam() : Team.NONE;
    }

    @Override
    public int getId() {
        WorldPartition.assertOwner();
        return getTemplate().getId();
    }

    public short getSoulShotsPerHit() {
        WorldPartition.assertOwner();
        if (getTemplate().getSoulShot() > 0) {
            return (short) getTemplate().getSoulShot();
        }

        return 1;
    }

    public short getSpiritShotsPerHit() {
        WorldPartition.assertOwner();
        if (getTemplate().getSpiritShot() > 0) {
            return (short) getTemplate().getSpiritShot();
        }

        return 1;
    }

    public void followOwner() {
        WorldPartition.assertOwner();
        setFollowStatus(true);
    }

    protected Map<Skill, StoredEffect> effectsToStore(long now) {
        final Map<Skill, StoredEffect> effects = new LinkedHashMap<>();
        final Set<Integer> storedSkills = new HashSet<>();
        for (BuffInfo info : getEffectList().getEffects()) {
            if (info == null) {
                continue;
            }

            final Skill skill = info.getSkill();

            if (skill.getAbnormalType() == AbnormalType.LIFE_FORCE_OTHERS) {
                continue;
            }

            if (skill.isToggle()) {
                continue;
            }

            // Dances and songs are not kept in retail.
            if (skill.isDance() && !PlayerConfig.ALT_STORE_DANCES) {
                continue;
            }

            if (storedSkills.contains(skill.getReuseHashCode())) {
                continue;
            }

            final StoredEffect stored = info.toStoredEffect(now);
            if (stored == null) {
                continue;
            }

            storedSkills.add(skill.getReuseHashCode());
            effects.put(skill, stored);
        }

        return effects;
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (isNoblesseBlessedAffected()) {
            stopEffects(EffectType.NOBLESSE_BLESSING);
            storeEffect(true);
        } else {
            storeEffect(false);
        }

        if (!super.die(killer)) {
            return false;
        }

        if (owner != null) {
            World.forEachVisibleObject(this, Attackable.class, targetMob -> {
                if (targetMob.isDead()) {
                    return;
                }

                final AggroInfo info = targetMob.getAggroInfo(this);
                if (info != null) {
                    targetMob.addDamageHate(owner, info.getDamage(), info.getHate());
                }
            });
        }

        addKillerHate(killer);

        DecayTaskManager.getInstance().add(this);
        return true;
    }

    protected boolean die(Creature killer, boolean decayed) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        addKillerHate(killer);

        if (!decayed) {
            DecayTaskManager.getInstance().add(this);
        }

        return true;
    }

    /**
     * Retail monster AIs add 500 hate against the owner to the monster that finishes a summon or pet.
     */
    private void addKillerHate(Creature killer) {
        if ((owner != null) && (killer != null) && killer.isAttackable() && !killer.isDead()) {
            killer.asAttackable().addDamageHate(owner, 0, 500);
        }
    }

    public void stopDecay() {
        WorldPartition.assertOwner();
        DecayTaskManager.getInstance().cancel(this);
    }

    @Override
    public void onDecay() {
        WorldPartition.assertOwner();
        deleteMe(owner);
    }

    @Override
    public void broadcastStatusUpdate() {
        WorldPartition.assertOwner();
        Replication.markChanged(this, StateChange.STATUS);
        // The PetInfo packet of the status wipes the list of effect icons.
        Replication.markChanged(this, StateChange.EFFECTS);
    }

    public void deleteMe(Player owner) {
        WorldPartition.assertOwner();
        if (owner != null) {
            owner.sendPacket(new PetDelete(getSummonType(), getObjectId()));
            final Party party = owner.getParty();
            if (party != null) {
                party.broadcastToPartyMembers(owner, new ExPartyPetWindowDelete(this));
            }
        }

        if (getInventory() != null) {
            getInventory().destroyAllItems(ItemProcessType.DESTROY, this.owner, this);
        }

        decayMe();
        if (owner != null) {
            owner.setPet(null);
        }

        super.deleteMe();
    }

    public void unSummon(Player owner) {
        WorldPartition.assertOwner();
        if (isSpawned() && !isDead()) {
            getAI().stopFollow();
            if (owner != null) {
                owner.sendPacket(new PetDelete(getSummonType(), getObjectId()));
                final Party party = owner.getParty();
                if (party != null) {
                    party.broadcastToPartyMembers(owner, new ExPartyPetWindowDelete(this));
                }

                if ((getInventory() != null) && (getInventory().getSize() > 0)) {
                    this.owner.setPetInvItems(true);
                    sendPacket(
                            SystemMessageId
                                    .THERE_ARE_ITEMS_IN_YOUR_PET_INVENTORY_RENDERING_YOU_UNABLE_TO_SELL_TRADE_DROP_PET_SUMMONING_ITEMS_PLEASE_EMPTY_YOUR_PET_INVENTORY);
                } else {
                    this.owner.setPetInvItems(false);
                }
            }

            final ZoneRegion oldRegion = ZoneManager.getInstance().getRegion(this);
            try {
                abortAttack();
                abortCast();
                storeMe();
                storeEffect(true);
                if (owner != null) {
                    owner.setPet(null);
                }

                if (hasAI()) {
                    getAI().stopAITask();
                }

                stopAllEffects();
            } finally {
                // An owner left with a summon that is gone could not call another one.
                if ((owner != null) && (owner.getSummon() == this)) {
                    owner.setPet(null);
                }
                try {
                    decayMe();
                } finally {
                    oldRegion.removeFromZones(this);
                }
            }

            setTarget(null);
            if (owner != null) {
                owner.disableAutoShots(itemId -> {
                    final String handler = ((EtcItem) ItemData.getInstance().getTemplate(itemId)).getHandlerName();
                    return (handler != null) && handler.contains("Beast");
                });
            }
        }
    }

    public void setAttackRange(int range) {
        WorldPartition.assertOwner();
        attackRange = (range < 36) ? 36 : range;
    }

    public void setFollowStatus(boolean value) {
        WorldPartition.assertOwner();
        followStatus = value;
        if (followStatus) {
            getAI().setIntentionFollow(owner);
        } else {
            getAI().setIntentionIdle();
        }
    }

    public boolean getFollowStatus() {
        WorldPartition.assertOwner();
        return followStatus;
    }

    public int getControlObjectId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public Weapon getActiveWeapon() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public PetInventory getInventory() {
        WorldPartition.assertOwner();
        return null;
    }

    public void setRestoreSummon(boolean value) {
        WorldPartition.assertOwner();
    }

    @Override
    public Item getActiveWeaponInstance() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Weapon getActiveWeaponItem() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Item getSecondaryWeaponInstance() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public Weapon getSecondaryWeaponItem() {
        WorldPartition.assertOwner();
        return null;
    }

    @Override
    public boolean isInvul() {
        WorldPartition.assertOwner();
        return super.isInvul() || owner.isSpawnProtected();
    }

    @Override
    public Party getParty() {
        WorldPartition.assertOwner();
        if (owner == null) {
            return null;
        }

        return owner.getParty();
    }

    @Override
    public boolean isInParty() {
        WorldPartition.assertOwner();
        return (owner != null) && owner.isInParty();
    }

    @Override
    public boolean useMagic(Skill skill, boolean forceUse, boolean dontMove) {
        WorldPartition.assertOwner();
        if ((skill == null) || isDead() || (owner == null)) {
            return false;
        }

        if (skill.isPassive()) {
            return false;
        }

        if (isCastingNow()) {
            return false;
        }

        owner.setCurrentPetSkill(skill, forceUse, dontMove);

        WorldObject target = null;
        switch (skill.getTargetType()) {
            case OWNER_PET: {
                target = owner;
                break;
            }
            case PARTY:
            case AURA:
            case FRONT_AURA:
            case BEHIND_AURA:
            case SELF:
            case AURA_CORPSE_MOB:
            case COMMAND_CHANNEL: {
                target = this;
                break;
            }
            default: {
                target = skill.getFirstOfTargetList(this);
                break;
            }
        }

        if (target == null) {
            sendPacket(SystemMessageId.YOUR_TARGET_CANNOT_BE_FOUND);
            return false;
        }

        if (isSkillDisabled(skill)) {
            sendPacket(SystemMessageId.THAT_PET_SERVITOR_SKILL_CANNOT_BE_USED_BECAUSE_IT_IS_RECHARGING);
            return false;
        }

        if (getCurrentMp() < (getStat().getMpConsume(skill) + getStat().getMpInitialConsume(skill))) {
            sendPacket(SystemMessageId.NOT_ENOUGH_MP);
            return false;
        }

        if (getCurrentHp() <= skill.getHpConsume()) {
            sendPacket(SystemMessageId.NOT_ENOUGH_HP);
            return false;
        }

        if ((this != target) && skill.isPhysical() && !Routes.canReach(this, target)) {
            sendPacket(SystemMessageId.CANNOT_SEE_TARGET);
            return false;
        }

        if (skill.hasNegativeEffect()) {
            if (owner == target) {
                return false;
            }

            // Summons can cast skills on NPCs inside peace zones.
            if ((isInsidePeaceZone(this, target) || owner.isInsidePeaceZone(owner, (WorldObject) target))
                    && !owner.getAccessLevel().allowPeaceAttack()) {
                sendPacket(SystemMessageId.YOU_MAY_NOT_ATTACK_THIS_TARGET_IN_A_PEACEFUL_ZONE);
                return false;
            }

            if (owner.isInOlympiadMode() && !owner.isOlympiadStart()) {
                sendPacket(ActionFailed.STATIC_PACKET);
                return false;
            }

            if (Hostility.areSiegeAllies(owner, target)) {
                if (TerritoryWarManager.getInstance().isTWInProgress()) {
                    sendPacket(SystemMessageId.YOU_CANNOT_FORCE_ATTACK_A_MEMBER_OF_THE_SAME_TERRITORY);
                } else {
                    sendPacket(
                            SystemMessageId
                                    .FORCE_ATTACK_IS_IMPOSSIBLE_AGAINST_A_TEMPORARY_ALLIED_MEMBER_DURING_A_SIEGE);
                }

                sendPacket(ActionFailed.STATIC_PACKET);
                return false;
            }

            if (target.isDoor()) {
                if (!Hostility.attacksOnClick(owner, target)) {
                    return false;
                }
            } else {
                if (!Hostility.mayAttack(target) && !owner.getAccessLevel().allowPeaceAttack()) {
                    return false;
                }

                if (!Hostility.attacksOnClick(this, target)
                        && !forceUse
                        && !target.isNpc()
                        && (skill.getTargetType() != TargetType.AURA)
                        && (skill.getTargetType() != TargetType.FRONT_AURA)
                        && (skill.getTargetType() != TargetType.BEHIND_AURA)
                        && (skill.getTargetType() != TargetType.CLAN)
                        && (skill.getTargetType() != TargetType.PARTY)
                        && (skill.getTargetType() != TargetType.SELF)) {
                    return false;
                }
            }
        }

        getAI().setIntentionCast(skill, target);
        return true;
    }

    @Override
    public void setImmobilized(boolean value) {
        WorldPartition.assertOwner();
        super.setImmobilized(value);

        if (value) {
            previousFollowStatus = followStatus;

            if (previousFollowStatus) {
                setFollowStatus(false);
            }
        } else {
            setFollowStatus(previousFollowStatus);
        }
    }

    @Override
    public void sendDamageMessage(Creature target, int damage, boolean mcrit, boolean pcrit, boolean miss) {
        WorldPartition.assertOwner();
        if (miss || (owner == null)) {
            return;
        }

        // Prevents the double spam of system messages, if the target is the owning player.
        if (target.getObjectId() != owner.getObjectId()) {
            if (pcrit || mcrit) {
                if (isServitor()) {
                    sendPacket(SystemMessageId.SUMMONED_MONSTER_S_CRITICAL_HIT);
                } else {
                    sendPacket(SystemMessageId.PET_S_CRITICAL_HIT);
                }
            }

            if (owner.isInOlympiadMode()
                    && (target instanceof Player targetPlayer)
                    && targetPlayer.isInOlympiadMode()
                    && (targetPlayer.getOlympiadGameId() == owner.getOlympiadGameId())) {
                OlympiadGameManager.getInstance().notifyCompetitorDamage(getOwner(), damage);
            }

            final SystemMessage sm;
            if (target.isInvul() && !target.isNpc()) {
                sm = new SystemMessage(SystemMessageId.THE_ATTACK_HAS_BEEN_BLOCKED);
            } else {
                sm = new SystemMessage(SystemMessageId.C1_HAS_DONE_S3_POINTS_OF_DAMAGE_TO_C2);
                sm.addNpcName(this);
                sm.addString(target.getName());
                sm.addInt(damage);
            }

            sendPacket(sm);
        }
    }

    @Override
    public void reduceCurrentHp(double damage, Creature attacker, Skill skill) {
        WorldPartition.assertOwner();
        super.reduceCurrentHp(damage, attacker, skill);
        if ((owner != null) && (attacker != null)) {
            final SystemMessage sm = new SystemMessage(SystemMessageId.C1_HAS_RECEIVED_S3_DAMAGE_FROM_C2);
            sm.addNpcName(this);
            sm.addString(attacker.getName());
            sm.addInt((int) damage);
            sendPacket(sm);
        }
    }

    @Override
    public void doCast(Skill skill) {
        WorldPartition.assertOwner();
        final Player actingPlayer = getOwner();
        if (!actingPlayer.checkPvpSkill(getTarget(), skill)
                && !actingPlayer.getAccessLevel().allowPeaceAttack()) {
            actingPlayer.sendPacket(SystemMessageId.THAT_IS_AN_INCORRECT_TARGET);

            actingPlayer.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        super.doCast(skill);
    }

    @Override
    public boolean isInCombat() {
        WorldPartition.assertOwner();
        return (owner != null) && owner.isInCombat();
    }

    @Override
    public Player controller() {
        WorldPartition.assertOwner();
        return owner;
    }

    public void updateAndBroadcastStatus() {
        WorldPartition.assertOwner();
        broadcastStatusUpdate();
        Replication.markChanged(this, StateChange.APPEARANCE);
    }

    /** At once and with the animation of its arrival, which a later update would lose. */
    public void showSummoned() {
        WorldPartition.assertOwner();
        sendToOwner(SUMMONED);
        broadcastNpcInfo(SUMMONED);
        updateEffectIcons();
    }

    public void sendToOwner(int animation) {
        WorldPartition.assertOwner();
        if (!isSpawned()) {
            return;
        }

        sendPacket(new PetInfo(this, animation));
        sendPacket(new PetStatusUpdate(this));

        final Party party = owner.getParty();
        if (party != null) {
            party.broadcastToPartyMembers(owner, new ExPartyPetWindowUpdate(this));
        }
    }

    public void broadcastNpcInfo(int value) {
        WorldPartition.assertOwner();
        final CrowdEvent.Kind kind = value == UPDATED ? CrowdEvent.Kind.APPEARANCE : CrowdEvent.Kind.OTHER;
        if (kind == CrowdEvent.Kind.APPEARANCE && crowd() != null) {
            crowd().appearanceSentToWhole();
        }
        forEachViewer(player -> {
            if (player == owner || !Replication.reaches(this, kind, player)) {
                return;
            }

            player.sendPacket(new SummonInfo(this, player, value));
        });
    }

    public boolean isHungry() {
        WorldPartition.assertOwner();
        return false;
    }

    public int getWeapon() {
        WorldPartition.assertOwner();
        return 0;
    }

    public int getArmor() {
        WorldPartition.assertOwner();
        return 0;
    }

    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (player == owner) {
            player.sendPacket(new PetInfo(this, 0));

            // The PetInfo packet wipes the PartySpelled (list of active spells' icons). Re-add them.
            updateEffectIcons(true);
            if (isPet()) {
                player.sendPacket(new PetItemList(getInventory().getItems()));
            }
        } else {
            player.sendPacket(new SummonInfo(this, player, 0));
        }
    }

    @Override
    public void onTeleported() {
        WorldPartition.assertOwner();
        super.onTeleported();
        if (owner != null) {
            owner.getPort()
                    .emit(Teleported.builder()
                            .handle(getObjectId())
                            .x(getX())
                            .y(getY())
                            .z(getZ())
                            .heading(getHeading())
                            .build());
        }
    }

    @Override
    public boolean isUndead() {
        WorldPartition.assertOwner();
        return getTemplate().getRace() == Race.UNDEAD;
    }

    public void switchMode() {
        WorldPartition.assertOwner();
    }

    public void cancelAction() {
        WorldPartition.assertOwner();
        if (!isMovementDisabled()) {
            getAI().setIntentionActive();
        }
    }

    public void doSummonAttack(WorldObject target) {
        WorldPartition.assertOwner();
        if ((owner != null) && (target != null)) {
            setTarget(target);
            getAI().setIntentionAttack(target);
            if (target.isFakePlayer() && !FakePlayersConfig.FAKE_PLAYER_AUTO_ATTACKABLE) {
                owner.updatePvPStatus();
            }
        }
    }

    public boolean canAttack(boolean ctrlPressed) {
        WorldPartition.assertOwner();
        if (owner == null) {
            return false;
        }

        final WorldObject target = owner.getTarget();
        if ((target == null) || (this == target) || (owner == target)) {
            return false;
        }

        // Sin eater, Big Boom, Wyvern can't attack with attack button.
        final int npcId = getId();
        if (ArrayUtil.contains(PASSIVE_SUMMONS, npcId)) {
            owner.sendPacket(ActionFailed.STATIC_PACKET);
            return false;
        }

        if (isBetrayed()) {
            sendPacket(SystemMessageId.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);
            sendPacket(ActionFailed.STATIC_PACKET);
            return false;
        }

        if (isPet() && ((getLevel() - owner.getLevel()) > 20)) {
            sendPacket(SystemMessageId.YOUR_PET_IS_TOO_HIGH_LEVEL_TO_CONTROL);
            sendPacket(ActionFailed.STATIC_PACKET);
            return false;
        }

        if (owner.isInOlympiadMode() && !owner.isOlympiadStart()) {
            owner.sendPacket(ActionFailed.STATIC_PACKET);
            return false;
        }

        if (Hostility.areSiegeAllies(owner, target)) {
            if (TerritoryWarManager.getInstance().isTWInProgress()) {
                sendPacket(SystemMessageId.YOU_CANNOT_FORCE_ATTACK_A_MEMBER_OF_THE_SAME_TERRITORY);
            } else {
                sendPacket(SystemMessageId.FORCE_ATTACK_IS_IMPOSSIBLE_AGAINST_A_TEMPORARY_ALLIED_MEMBER_DURING_A_SIEGE);
            }

            sendPacket(ActionFailed.STATIC_PACKET);
            return false;
        }

        if (!owner.getAccessLevel().allowPeaceAttack() && owner.isInsidePeaceZone(this, target)) {
            sendPacket(SystemMessageId.YOU_MAY_NOT_ATTACK_THIS_TARGET_IN_A_PEACEFUL_ZONE);
            return false;
        }

        if (isLockedTarget()) {
            sendPacket(SystemMessageId.FAILED_TO_CHANGE_ATTACK_TARGET);
            return false;
        }

        // Summons can attack NPCs even when the owner cannot.
        if (!Hostility.attacksOnClick(owner, target) && !ctrlPressed && !target.isNpc()) {
            setFollowStatus(false);
            getAI().setIntentionFollow(target);
            sendPacket(SystemMessageId.INVALID_TARGET);
            return false;
        }

        // Siege golem AI only supports attacking doors and walls.
        if (target.isDoor() && (getTemplate().getRace() != Race.SIEGE_WEAPON)) {
            return false;
        }

        if (owner.calculateDistance3D(target) > 3000) {
            getAI().setIntentionFollow(owner);
            sendPacket(SystemMessageId.YOUR_TARGET_IS_OUT_OF_RANGE);
            return false;
        }

        if (!Geo.canSee(this, target)) {
            getAI().setIntentionFollow(owner);
            sendPacket(SystemMessageId.CANNOT_SEE_TARGET);
            return false;
        }

        return true;
    }

    @Override
    public void sendPacket(ServerPacket packet) {
        WorldPartition.assertOwner();
        if (owner != null) {
            owner.sendPacket(packet);
        }
    }

    @Override
    public void tell(ViewEvent event) {
        WorldPartition.assertOwner();
        if (owner != null) {
            owner.tell(event);
        }
    }

    @Override
    public void sendPacket(SystemMessageId id) {
        WorldPartition.assertOwner();
        if (owner != null) {
            owner.sendPacket(id);
        }
    }

    @Override
    public boolean isSummon() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Summon asSummon() {
        WorldPartition.assertOwner();
        return this;
    }

    @Override
    public boolean isChargedShot(ShotType type) {
        WorldPartition.assertOwner();
        return (shotsMask & type.getMask()) == type.getMask();
    }

    @Override
    public void setChargedShot(ShotType type, boolean charged) {
        WorldPartition.assertOwner();
        if (charged) {
            shotsMask |= type.getMask();
        } else {
            shotsMask &= ~type.getMask();
        }
    }

    @Override
    public void rechargeShots(boolean physical, boolean magic) {
        WorldPartition.assertOwner();
        owner.chargeAutoShots(
                physical ? ActionType.SUMMON_SOULSHOT : null, magic ? ActionType.SUMMON_SPIRITSHOT : null);
    }

    @Override
    public int getClanId() {
        WorldPartition.assertOwner();
        return (owner != null) ? owner.getClanId() : 0;
    }

    @Override
    public int getAllyId() {
        WorldPartition.assertOwner();
        return (owner != null) ? owner.getAllyId() : 0;
    }

    public int getFormId() {
        WorldPartition.assertOwner();
        int formId = 0;
        final int npcId = getId();
        if ((npcId == 16041) || (npcId == 16042)) {
            if (getLevel() > 69) {
                formId = 3;
            } else if (getLevel() > 64) {
                formId = 2;
            } else if (getLevel() > 59) {
                formId = 1;
            }
        } else if ((npcId == 16025) || (npcId == 16037)) {
            if (getLevel() > 69) {
                formId = 3;
            } else if (getLevel() > 64) {
                formId = 2;
            } else if (getLevel() > 59) {
                formId = 1;
            }
        }

        return formId;
    }

    @Override
    public boolean isOnEvent() {
        WorldPartition.assertOwner();
        return (owner != null) && owner.isOnEvent();
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(super.toString());
        sb.append('(');
        sb.append(((NpcTemplate) uncheckedTemplate()).getId());
        sb.append(") Owner: ");
        sb.append(owner);
        return sb.toString();
    }

    public void say(ChatType type, NpcStringId string) {
        WorldPartition.assertOwner();
        final NpcSpoke speech = NpcSpoke.builder()
                .npcHandle(getObjectId())
                .npcDisplayId(getId())
                .type(type)
                .line(NpcLine.localized(string))
                .build();
        Audience.emit(speech, this::forEachViewerPort);
    }
}
