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
import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.SiegeGuardAI;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.npc.DropType;
import app.l2nx.highfive.entity.actor.holders.npc.AbsorberInfo;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.actor.holders.npc.DamageDoneInfo;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.tasks.attackable.CommandChannelTimer;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.loot.Loot;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.EventDropManager;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAggroRangeEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.teleport.ArrivalProtection;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vitality.Vitality;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMaps;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Attackable extends Npc {
    private boolean raid = false;

    private boolean raidMinion = false;

    private boolean champion = false;

    // Insertion order makes hate ties and random picks over the list replay the same; identity order changes per run.
    private final Object2ObjectLinkedOpenHashMap<Creature, AggroInfo> aggroList =
            new Object2ObjectLinkedOpenHashMap<>();

    private boolean canReturnToSpawnPoint = true;

    private boolean sleepless;

    private boolean seeThroughSilentMove = false;

    private boolean seeded = false;

    private Seed seed = null;

    private int seederId = 0;

    private ItemHolder harvestItem;

    private int spoilerObjectId;

    private Collection<ItemHolder> sweepItems;

    private boolean overhit;

    private double overhitDamage;

    private Creature overhitAttacker;

    private CommandChannel firstCommandChannelAttacked = null;

    private CommandChannelTimer commandChannelTimer = null;

    private long commandChannelLastAttack = 0;

    private boolean absorbed;

    private final Int2ObjectOpenHashMap<AbsorberInfo> absorbersList = new Int2ObjectOpenHashMap<>();

    private boolean mustGiveExpSp;

    private long spawnTime = ClockBridge.gameMillis();

    /** What the enemies of a fake player have left for it; {@code null} for everybody else. */
    private List<GroundItem> fakePlayerDrops;

    protected int onKillDelay = 2500;

    /** {@code null} once the scripts have heard of the kill. */
    private KillNews killNews;

    public Attackable(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Attackable);
        setInvul(false);
        mustGiveExpSp = true;
        setSeeThroughSilentMove(template.seesThroughSilentMove());
    }

    @Override
    public boolean isRaid() {
        WorldPartition.assertOwner();
        return raid;
    }

    @Override
    public boolean isRaidMinion() {
        WorldPartition.assertOwner();
        return raidMinion;
    }

    @Override
    public boolean isChampion() {
        WorldPartition.assertOwner();
        return champion;
    }

    /** A read-only copy of the aggro list; its entries are the live {@link AggroInfo} objects. */
    public Map<Creature, AggroInfo> getAggroList() {
        WorldPartition.assertOwner();
        return Object2ObjectMaps.unmodifiable(new Object2ObjectLinkedOpenHashMap<>(aggroList));
    }

    public AggroInfo getAggroInfo(Creature attacker) {
        WorldPartition.assertOwner();
        return aggroList.get(attacker);
    }

    public boolean isAggroListEmpty() {
        WorldPartition.assertOwner();
        return aggroList.isEmpty();
    }

    /**
     * Copies the source's per-attacker hate into this aggro list. Damage is not copied: each attackable rewards only
     * the damage it took itself.
     */
    public void addAggroFrom(Attackable source) {
        WorldPartition.assertOwner();
        if (source == this) {
            return;
        }

        for (AggroInfo info : source.aggroList.values()) {
            aggroList.computeIfAbsent(info.getAttacker(), AggroInfo::new).addHate(info.getHate());
        }
    }

    public void setCanReturnToSpawnPoint(boolean canReturnToSpawnPoint) {
        WorldPartition.assertOwner();
        this.canReturnToSpawnPoint = canReturnToSpawnPoint;
    }

    /** A sleepless one goes on with what it does when no player is near. */
    public void setSleepless(boolean sleepless) {
        WorldPartition.assertOwner();
        this.sleepless = sleepless;
    }

    public boolean isSleepless() {
        WorldPartition.assertOwner();
        return sleepless;
    }

    public void setSeeThroughSilentMove(boolean seeThroughSilentMove) {
        WorldPartition.assertOwner();
        this.seeThroughSilentMove = seeThroughSilentMove;
    }

    public boolean isSeeded() {
        WorldPartition.assertOwner();
        return seeded;
    }

    public Seed getSeed() {
        WorldPartition.assertOwner();
        return seed;
    }

    public int getSeederId() {
        WorldPartition.assertOwner();
        return seederId;
    }

    public void setSpoilerObjectId(int spoilerObjectId) {
        WorldPartition.assertOwner();
        this.spoilerObjectId = spoilerObjectId;
    }

    public boolean isOverhit() {
        WorldPartition.assertOwner();
        return overhit;
    }

    public double getOverhitDamage() {
        WorldPartition.assertOwner();
        return overhitDamage;
    }

    public CommandChannel getFirstCommandChannelAttacked() {
        WorldPartition.assertOwner();
        return firstCommandChannelAttacked;
    }

    public void setFirstCommandChannelAttacked(CommandChannel firstCommandChannelAttacked) {
        WorldPartition.assertOwner();
        this.firstCommandChannelAttacked = firstCommandChannelAttacked;
    }

    public void setCommandChannelTimer(CommandChannelTimer commandChannelTimer) {
        WorldPartition.assertOwner();
        this.commandChannelTimer = commandChannelTimer;
    }

    public long getCommandChannelLastAttack() {
        WorldPartition.assertOwner();
        return commandChannelLastAttack;
    }

    public void setCommandChannelLastAttack(long commandChannelLastAttack) {
        WorldPartition.assertOwner();
        this.commandChannelLastAttack = commandChannelLastAttack;
    }

    public boolean isAbsorbed() {
        WorldPartition.assertOwner();
        return absorbed;
    }

    public AbsorberInfo getAbsorberInfo(int objectId) {
        WorldPartition.assertOwner();
        return absorbersList.get(objectId);
    }

    public long getSpawnTime() {
        WorldPartition.assertOwner();
        return spawnTime;
    }

    public int getOnKillDelay() {
        WorldPartition.assertOwner();
        return onKillDelay;
    }

    public void setOnKillDelay(int onKillDelay) {
        WorldPartition.assertOwner();
        this.onKillDelay = onKillDelay;
    }

    @Override
    protected CreatureAI initAI() {
        return new AttackableAI(this);
    }

    public boolean canReturnToSpawnPoint() {
        WorldPartition.assertOwner();
        return canReturnToSpawnPoint;
    }

    public boolean canSeeThroughSilentMove() {
        WorldPartition.assertOwner();
        return seeThroughSilentMove;
    }

    public void useMagic(Skill skill) {
        WorldPartition.assertOwner();
        if ((skill == null) || isAlikeDead() || skill.isPassive() || isCastingNow() || isSkillDisabled(skill)) {
            return;
        }

        if ((getCurrentMp() < (getStat().getMpConsume(skill) + getStat().getMpInitialConsume(skill)))
                || (getCurrentHp() <= skill.getHpConsume())) {
            return;
        }

        if (!skill.isStatic()) {
            if (skill.isMagic()) {
                if (isMuted()) {
                    return;
                }
            } else if (isPhysicalMuted()) {
                return;
            }
        }

        final WorldObject target = skill.getFirstOfTargetList(this);
        if (target != null) {
            getAI().setIntentionCast(skill, target);
        }
    }

    /** Before it is hurt: who may loot it, who has done how much, and who comes to help. */
    public void noteDamage(double damage, Creature attacker, Skill skill) {
        WorldPartition.assertOwner();
        if (raid
                && !isMinion()
                && (attacker != null)
                && (attacker.getParty() != null)
                && attacker.getParty().isInCommandChannel()
                && attacker.getParty().getCommandChannel().meetRaidWarCondition(this)) {
            if (firstCommandChannelAttacked == null) {
                firstCommandChannelAttacked = attacker.getParty().getCommandChannel();
                if (firstCommandChannelAttacked != null) {
                    commandChannelTimer = new CommandChannelTimer(this);
                    commandChannelLastAttack = ClockBridge.gameMillis();
                    WorldPartition.loop().schedule(commandChannelTimer, 10000, TimeUnit.MILLISECONDS);
                    firstCommandChannelAttacked.tell(ScreenLineShown.of(
                            NpcStringId.S1_S_COMMAND_CHANNEL_HAS_LOOTING_RIGHTS,
                            Duration.ofSeconds(5),
                            firstCommandChannelAttacked.getLeader().getName()));
                }
            } else if (attacker.getParty().getCommandChannel().equals(firstCommandChannelAttacked)) {
                commandChannelLastAttack = ClockBridge.gameMillis();
            }
        }

        if (attacker != null) {
            addDamage(attacker, (int) damage, skill);
        }

        if (isMonster()) {
            Monster master = asMonster();

            if (master.hasMinions()) {
                master.getMinionList().onAssist(this, attacker);
            }

            master = master.getLeader();
            if ((master != null) && master.hasMinions()) {
                master.getMinionList().onAssist(this, attacker);
            }
        }
    }

    public void setMustRewardExpSp(boolean value) {
        WorldPartition.assertOwner();
        mustGiveExpSp = value;
    }

    public boolean getMustRewardExpSP() {
        WorldPartition.assertOwner();
        return mustGiveExpSp && !isFakePlayer();
    }

    @Override
    protected boolean die(Creature killer) {
        WorldPartition.assertOwner();
        if (!super.die(killer)) {
            return false;
        }

        if (killer != null) {
            WorldPartition.loop().defer(() -> notifyKill(killer));
        }

        if (isMonster()) {
            final Monster mob = asMonster();
            final Monster leader = mob.getLeader();
            if ((leader != null) && leader.hasMinions()) {
                leader.getMinionList().onMinionDie(mob);
            }

            if (mob.hasMinions()) {
                mob.getMinionList().onMasterDie(false);
            }
        }

        return true;
    }

    protected void notifyKill(Creature killer) {
        final Player player = killer.controller();
        if ((player != null) && EventDispatcher.getInstance().hasListener(EventType.ON_ATTACKABLE_KILL, this)) {
            tellOfTheKill(OnAttackableKill.builder()
                    .attacker(player)
                    .target(this)
                    .summon(killer.isSummon())
                    .build());
        }
    }

    /** After a while, or with the end of the body if that comes first: a skill can consume it at once. */
    protected final void tellOfTheKill(OnAttackableKill kill) {
        killNews = new KillNews(kill);
        WorldPartition.loop().schedule(killNews, onKillDelay, TimeUnit.MILLISECONDS);
    }

    /** It is dead, but the scripts have still to answer the kill. */
    public boolean isKillUntold() {
        WorldPartition.assertOwner();
        return killNews != null;
    }

    /** What the scripts keep on this NPC goes with the body, and they need it to answer the kill. */
    @Override
    public void onDecay() {
        WorldPartition.assertOwner();
        if (killNews != null) {
            killNews.run();
        }
        super.onDecay();
    }

    /** A script or an instance clears the place up: this is no moment for scripts to answer, the news keeps its time. */
    @Override
    public boolean deleteMe() {
        WorldPartition.assertOwner();
        killNews = null;
        return super.deleteMe();
    }

    @RequiredArgsConstructor
    private final class KillNews implements Runnable {
        private final OnAttackableKill kill;
        private boolean told;

        @Override
        public void run() {
            if (told) {
                return;
            }

            told = true;
            // A new life of the same object has news of its own.
            if (killNews == this) {
                killNews = null;
            }
            EventDispatcher.getInstance().notifyEvent(kill, Attackable.this, null);
        }
    }

    private static class PartyContainer {
        public Party party;
        public long damage;

        public PartyContainer(Party party, long damage) {
            this.party = party;
            this.damage = damage;
        }
    }

    /**
     * Rewards run later, in the side-effect phase, so everything they read is snapshotted here: by then the death, or
     * a script deleting the corpse, has cleared the aggro list and over-hit and lowered the maximum HP.
     */
    @Override
    protected void calculateRewards(Creature lastAttacker) {
        if (aggroList.isEmpty()) {
            return;
        }

        final Map<Creature, Long> damage = new LinkedHashMap<>();
        for (AggroInfo info : aggroList.values()) {
            damage.put(info.getAttacker(), info.getDamage());
        }

        final boolean overhitStrike = overhit && (overhitAttacker != null);
        final DeathRewards death = DeathRewards.builder()
                .lastAttacker(lastAttacker)
                .damage(Collections.unmodifiableMap(damage))
                .overhitAttacker(overhitStrike ? overhitAttacker : null)
                .overhitExpShare(overhitStrike ? overhitExpShare() : 0)
                .rewardExpSp(getMustRewardExpSP())
                .region(getWorldRegion())
                .maxHp(getMaxHp())
                .champion(champion)
                .useVitalityRate(useVitalityRate())
                .build();
        WorldPartition.assertOwner();
        WorldPartition.loop().defer(() -> distributeRewards(death));
    }

    private void distributeRewards(DeathRewards death) {
        final Creature lastAttacker = death.lastAttacker();

        final Object2ObjectLinkedOpenHashMap<Player, DamageDoneInfo> rewards = new Object2ObjectLinkedOpenHashMap<>();

        Player maxDealer = null;
        long maxDamage = 0;
        long totalDamage = 0;

        for (Map.Entry<Creature, Long> dealt : death.damage().entrySet()) {
            final Creature dealer = inTheGame(dealt.getKey().controller());
            if (!(dealer instanceof Player attacker)) {
                continue;
            }

            final long damage = dealt.getValue();

            if (damage > 1) {
                if (calculateDistance3D(attacker) > PlayerConfig.ALT_PARTY_RANGE) {
                    continue;
                }

                totalDamage += damage;

                // Calculate real damages (Summoners should get own damage plus summon's damage).
                final DamageDoneInfo reward = rewards.computeIfAbsent(attacker, DamageDoneInfo::new);
                reward.addDamage(damage);

                if (reward.getDamage() > maxDamage) {
                    maxDealer = attacker;
                    maxDamage = reward.getDamage();
                }
            }
        }

        final List<PartyContainer> damagingParties = new ArrayList<>();
        for (Creature attacker : death.damage().keySet()) {
            long totalMemberDamage = 0;
            final Party party = attacker.getParty();
            if (party == null) {
                continue;
            }

            PartyContainer found = null;
            for (int i = 0, damagingPartiesSize = damagingParties.size(); i < damagingPartiesSize; i++) {
                final PartyContainer p = damagingParties.get(i);
                if (p.party == party) {
                    found = p;
                    break;
                }
            }

            final PartyContainer container = found != null ? found : new PartyContainer(party, 0L);
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                party.collectMembers(members);
                for (Player e : members) {
                    final Long memberDamage = death.damage().get(e);
                    if (memberDamage == null) {
                        continue;
                    }

                    if (memberDamage > 1) {
                        totalMemberDamage += memberDamage;
                    }
                }
            }

            container.damage = totalMemberDamage;

            if (found == null) {
                damagingParties.add(container);
            }
        }

        final PartyContainer mostDamageParty;
        damagingParties.sort(Comparator.comparingLong(c -> -c.damage));
        mostDamageParty = !damagingParties.isEmpty() ? damagingParties.get(0) : null;

        if ((mostDamageParty != null) && (mostDamageParty.damage > maxDamage)) {
            Player leader = mostDamageParty.party.getLeader();
            doItemDrop(leader);
            EventDropManager.getInstance().doEventDrop(leader, this);
        } else {
            doItemDrop((maxDealer != null) && maxDealer.isOnline() ? maxDealer : lastAttacker);
            EventDropManager.getInstance().doEventDrop(lastAttacker, this);
        }

        if (!death.rewardExpSp()) {
            return;
        }

        if (!rewards.isEmpty()) {
            // A party reward removes the members it paid from rewards: the walk is over a copy and skips them.
            try (ScratchBuffers.Snapshot<DamageDoneInfo> toPay = ScratchBuffers.snapshot(rewards.values())) {
                for (DamageDoneInfo reward : toPay) {
                    if (rewards.containsKey(reward.getAttacker())) {
                        payReward(reward, rewards, death, totalDamage);
                    }
                }
            }
        }
    }

    private void payReward(
            DamageDoneInfo reward, Map<Player, DamageDoneInfo> rewards, DeathRewards death, long totalDamage) {
        final Player attacker = reward.getAttacker();

        final long damage = reward.getDamage();

        final Party attackerParty = attacker.getParty();

        final float penalty =
                attacker.hasServitor() ? attacker.getSummon().asServitor().getExpMultiplier() : 1;

        if (attackerParty == null) {
            if (death.isInSurroundingRegion(attacker)) {
                final double[] expSp = calculateExpAndSp(attacker.getLevel(), damage, totalDamage);
                double exp = expSp[0];
                double sp = expSp[1];

                if (ChampionMonstersConfig.CHAMPION_ENABLE && death.champion()) {
                    exp *= ChampionMonstersConfig.CHAMPION_REWARDS_EXP_SP;
                    sp *= ChampionMonstersConfig.CHAMPION_REWARDS_EXP_SP;
                }

                exp *= penalty;

                final Creature overhitAttacker = death.overhitAttacker();
                if (overhitAttacker != null) {
                    final Player player = overhitAttacker.controller();
                    if ((player != null) && (attacker == player)) {
                        attacker.tell(MessageKey.OVER_HIT);
                        exp += exp * death.overhitExpShare();
                    }
                }

                if (!attacker.isDead()) {
                    final double expShare = exp;
                    final double spShare = sp;
                    final float vitalityPoints = getVitalityPoints(attacker.getLevel(), damage, death.maxHp());
                    MassWork.run(
                            MassWork.Kind.LOOT,
                            attacker,
                            () -> payShare(attacker, expShare, spShare, vitalityPoints, death.useVitalityRate()));
                }
            }
        } else {
            long partyDmg = 0;
            double partyMul = 1;
            int partyLvl = 0;

            final List<Player> rewardedMembers = new ArrayList<>();

            try (ScratchBuffers.Snapshot<Player> groupMembers = ScratchBuffers.empty()) {
                (attackerParty.isInCommandChannel() ? attackerParty.getCommandChannel() : attackerParty)
                        .collectMembers(groupMembers);
                for (Player partyPlayer : groupMembers) {
                    if ((partyPlayer == null) || partyPlayer.isDead()) {
                        continue;
                    }

                    final DamageDoneInfo reward2 = rewards.get(partyPlayer);

                    if (reward2 != null) {
                        if (calculateDistance3D(partyPlayer) < PlayerConfig.ALT_PARTY_RANGE) {
                            partyDmg += reward2.getDamage();
                            rewardedMembers.add(partyPlayer);

                            if (partyPlayer.getLevel() > partyLvl) {
                                if (attackerParty.isInCommandChannel()) {
                                    partyLvl = attackerParty.getCommandChannel().getLevel();
                                } else {
                                    partyLvl = partyPlayer.getLevel();
                                }
                            }
                        }

                        rewards.remove(partyPlayer);
                    } else if (calculateDistance3D(partyPlayer) < PlayerConfig.ALT_PARTY_RANGE) {
                        rewardedMembers.add(partyPlayer);
                        if (partyPlayer.getLevel() > partyLvl) {
                            if (attackerParty.isInCommandChannel()) {
                                partyLvl = attackerParty.getCommandChannel().getLevel();
                            } else {
                                partyLvl = partyPlayer.getLevel();
                            }
                        }
                    }
                }
            }

            if (partyDmg < totalDamage) {
                partyMul = ((double) partyDmg / totalDamage);
            }

            final double[] expSp = calculateExpAndSp(partyLvl, partyDmg, totalDamage);
            double exp = expSp[0];
            double sp = expSp[1];

            if (ChampionMonstersConfig.CHAMPION_ENABLE && death.champion()) {
                exp *= ChampionMonstersConfig.CHAMPION_REWARDS_EXP_SP;
                sp *= ChampionMonstersConfig.CHAMPION_REWARDS_EXP_SP;
            }

            exp *= partyMul;
            sp *= partyMul;

            final Creature overhitAttacker = death.overhitAttacker();
            if (overhitAttacker != null) {
                final Player player = overhitAttacker.controller();
                if ((player != null) && (attacker == player)) {
                    attacker.tell(MessageKey.OVER_HIT);
                    exp += exp * death.overhitExpShare();
                }
            }

            if (partyDmg > 0) {
                attackerParty.distributeXpAndSp(
                        exp, sp, rewardedMembers, partyLvl, partyDmg, this, death.maxHp(), death.useVitalityRate());
            }
        }
    }

    private static void payShare(
            Player attacker, double exp, double sp, float vitalityPoints, boolean useVitalityRate) {
        long addExp = Math.round(attacker.calcStat(Stat.EXPSP_RATE, exp, null, null));
        int addSp = (int) attacker.calcStat(Stat.EXPSP_RATE, sp, null, null);

        if (Premiums.isOn(attacker)) {
            addExp *= PremiumSystemConfig.PREMIUM_RATE_XP;
            addSp *= PremiumSystemConfig.PREMIUM_RATE_SP;
        }

        attacker.addExpAndSp(addExp, addSp, useVitalityRate);
        if ((addExp > 0) && useVitalityRate) {
            Vitality.applyKill(attacker, vitalityPoints);
            PcCafePointsManager.givePcCafePoint(attacker, exp);
        }
    }

    @Builder(toBuilder = true)
    private record DeathRewards(
            Creature lastAttacker,
            Map<Creature, Long> damage,
            Creature overhitAttacker,
            double overhitExpShare,
            boolean rewardExpSp,
            WorldRegion region,
            int maxHp,
            boolean champion,
            boolean useVitalityRate) {
        boolean isInSurroundingRegion(Creature attacker) {
            final WorldRegion attackerRegion = attacker.getWorldRegion();
            return (region != null) && (attackerRegion != null) && attackerRegion.isSurroundingRegion(region);
        }
    }

    @Override
    public void addAttackerToAttackByList(Creature creature) {
        WorldPartition.assertOwner();
        if ((creature == null) || (creature == this)) {
            return;
        }

        addToAttackByList(creature);
    }

    public Creature getMainDamageDealer() {
        WorldPartition.assertOwner();
        if (aggroList.isEmpty()) {
            return null;
        }

        long damage = 0;
        Creature damageDealer = null;
        for (AggroInfo info : aggroList.values()) {
            if (info.getDamage() <= damage) {
                continue;
            }
            final Creature dealer = inTheGame(info.getAttacker());
            if (calculateDistance3D(dealer) < PlayerConfig.ALT_PARTY_RANGE) {
                damage = info.getDamage();
                damageDealer = dealer;
            }
        }

        return damageDealer;
    }

    public void addDamage(Creature attacker, int damage, Skill skill) {
        WorldPartition.assertOwner();
        if (attacker == null) {
            return;
        }

        if (!isDead()) {
            try {
                if (isWalker()
                        && !isCoreAIDisabled()
                        && WalkingManager.getInstance().isOnWalk(this)) {
                    WalkingManager.getInstance().stopForAnAttack(this);
                }

                getAI().notifyActionAttacked(attacker);

                final long hateValue = (long) ((((long) damage * 100) / (getLevel() + 7)) * getHateRatio(attacker));
                addDamageHate(attacker, damage, (int) hateValue);

                final Player player = attacker.controller();
                if ((player != null)
                        && EventDispatcher.getInstance().hasListener(EventType.ON_ATTACKABLE_ATTACK, this)) {
                    EventDispatcher.getInstance()
                            .notifyEventAsync(
                                    OnAttackableAttack.builder()
                                            .attacker(player)
                                            .target(this)
                                            .damage(damage)
                                            .skill(skill)
                                            .summon(attacker.isSummon())
                                            .build(),
                                    this);
                }
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

    /** Hate multiplier from the AI parameters SetHateGroup, SetHateOccupation and SetHateRace. */
    public double getHateRatio(Creature attacker) {
        WorldPartition.assertOwner();
        if (!(attacker instanceof Player player)) {
            return 1;
        }

        final StatSet params = getTemplate().getParameters();
        if (params.isEmpty()) {
            return 1;
        }

        int ratio = 0;
        final CategoryType group = params.getEnum("SetHateGroup", CategoryType.class, null);
        if ((group != null) && player.isInCategory(group)) {
            ratio += params.getInt("SetHateGroupRatio", 0);
        }

        if (player.getPlayerClass().getId() == params.getInt("SetHateOccupation", -1)) {
            ratio += params.getInt("SetHateOccupationRatio", 0);
        }

        if (player.getRace() == params.getEnum("SetHateRace", Race.class, null)) {
            ratio += params.getInt("SetHateRaceRatio", 0);
        }

        return 1 + (ratio / 100.0);
    }

    public void addDamageHate(Creature attacker, long damage, long aggroValue) {
        WorldPartition.assertOwner();
        if ((attacker == null) || (attacker == this)) {
            return;
        }

        if (isFakePlayer() && !FakePlayersConfig.FAKE_PLAYER_AGGRO_FPC && attacker.isFakePlayer()) {
            return;
        }

        final AggroInfo ai = entryOf(attacker);
        ai.addDamage(damage);

        // Trap damage cannot be told apart, so a triggered trap's hate is skipped.
        long aggro = aggroValue;
        final Player targetPlayer = attacker.controller();
        if ((targetPlayer == null)
                || (targetPlayer.getTrap() == null)
                || !targetPlayer.getTrap().isTriggered()) {
            ai.addHate(aggro);
        }

        if ((targetPlayer != null) && (aggro == 0)) {
            addDamageHate(attacker, 0, 1);

            if (getAI().getIntention() == Intention.IDLE) {
                getAI().setIntentionActive();
            }

            if (EventDispatcher.getInstance().hasListener(EventType.ON_ATTACKABLE_AGGRO_RANGE_ENTER, this)) {
                EventDispatcher.getInstance()
                        .notifyEventAsync(
                                OnAttackableAggroRangeEnter.builder()
                                        .npc(this)
                                        .player(targetPlayer)
                                        .summon(attacker.isSummon())
                                        .build(),
                                this);
            }
        } else if ((targetPlayer == null) && (aggro == 0)) {
            aggro = 1;
            ai.addHate(1);
        }

        if ((aggro != 0) && (getAI().getIntention() == Intention.IDLE)) {
            getAI().setIntentionActive();
        }
    }

    /** Its script has named the target: it goes for this one alone also when it would not fight it by itself. */
    public void attackByOrder(Creature target, long hate) {
        WorldPartition.assertOwner();
        aggroList.values().forEach(info -> info.setOrdered(false));
        addDamageHate(target, 0, hate);
        final AggroInfo info = aggroList.get(target);
        if (info != null) {
            info.setOrdered(true);
        }
    }

    /** Until it forgets the target, for whatever reason, or gets another order. */
    public boolean isOrderedAt(Creature target) {
        WorldPartition.assertOwner();
        final AggroInfo info = aggroList.get(target);
        return (info != null) && info.isOrdered() && (target.getInstanceId() == getInstanceId());
    }

    /**
     * A character that has left the game and come back is a new object equal to the old one. The entry names the one that is
     * in the game, also when an effect of the old one still bites. The damage goes on.
     */
    private AggroInfo entryOf(Creature attacker) {
        final AggroInfo known = aggroList.get(attacker);
        if ((known != null)
                && ((known.getAttacker() == attacker) || known.getAttacker().isSpawned())) {
            return known;
        }
        final AggroInfo entry = new AggroInfo(attacker);
        if (known != null) {
            entry.addDamage(known.getDamage());
            // The map would keep the old object as the key.
            aggroList.remove(attacker);
        }
        aggroList.put(attacker, entry);
        return entry;
    }

    /** @return the object of the character that is in the game, for one that has left it and come back */
    private static Creature inTheGame(Creature attacker) {
        if (!(attacker instanceof Player player) || player.isSpawned()) {
            return attacker;
        }
        final Player back = World.getPlayer(player.getObjectId());
        return back == null ? player : back;
    }

    /** The other has the damage and the hate of this one from now on, once: a servant that has fallen counts for its owner anyway. */
    public void handOver(Creature from, Creature to) {
        WorldPartition.assertOwner();
        final AggroInfo info = aggroList.remove(from);
        if (info != null) {
            addDamageHate(to, info.getDamage(), info.getHate());
        }
    }

    public void reduceHate(Creature target, long amount) {
        WorldPartition.assertOwner();
        if (getAI() instanceof SiegeGuardAI) {
            // TODO: this just prevents error until siege guards are handled properly
            stopHating(target);
            setTarget(null);
            getAI().setIntentionIdle();
            return;
        }

        if (target == null) {
            final Creature mostHated = getMostHated();
            if (mostHated == null) {
                ((AttackableAI) getAI()).setGlobalAggro(-25);
                return;
            }

            for (AggroInfo ai : aggroList.values()) {
                ai.addHate(amount);
            }

            if (getHating(mostHated) >= 0) {
                ((AttackableAI) getAI()).setGlobalAggro(-25);
                stopHatingEverybody();
                getAI().setIntentionActive();
                if (!isFakePlayer()) {
                    setWalking();
                }
            }
            return;
        }

        final AggroInfo ai = aggroList.get(target);
        if (ai == null) {
            return;
        }

        ai.addHate(amount);
        if ((ai.getHate() >= 0) && (getMostHated() == null)) {
            ((AttackableAI) getAI()).setGlobalAggro(-25);
            stopHatingEverybody();
            getAI().setIntentionActive();
            if (!isFakePlayer()) {
                setWalking();
            }
        }
    }

    public void stopHating(Creature target) {
        WorldPartition.assertOwner();
        if (target == null) {
            return;
        }

        final AggroInfo ai = aggroList.get(target);
        if (ai != null) {
            ai.stopHate();
        }
    }

    /** By a teleport it takes its wounds along, and who has dealt them keeps the share. Anywhere else it goes, it forgets everything. */
    void leaveItsPlace() {
        if (isTeleporting()) {
            stopHatingEverybody();
        } else {
            clearAggroList();
        }
    }

    /** What a skill does to its hate. The damage stays, unlike when it gives up the fight itself: {@link #clearAggroList}. */
    public void stopHatingEverybody() {
        WorldPartition.assertOwner();
        aggroList.values().forEach(AggroInfo::stopHate);
    }

    /** Healed, and with nobody left to hate, it has given up the fight: of a wound that is no more nobody has a share. */
    public void forgetHealedWounds() {
        WorldPartition.assertOwner();
        if ((getCurrentHp() >= getMaxHp()) && !aggroList.isEmpty() && (getMostHated() == null)) {
            clearAggroList();
        }
    }

    public Creature getMostHated() {
        WorldPartition.assertOwner();
        if (aggroList.isEmpty() || isAlikeDead()) {
            return null;
        }

        Creature mostHated = null;
        long maxHate = 0;

        for (AggroInfo ai : aggroList.values()) {
            if (ai == null) {
                continue;
            }

            final long hate = ai.checkHate(this);
            if (hate > maxHate) {
                mostHated = ai.getAttacker();
                maxHate = hate;
            }
        }

        return mostHated;
    }

    /** Walks a copy of the aggro list, so the filter may call out and change it. */
    public void collectAttackers(Predicate<? super Creature> filter, List<? super Creature> into) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<AggroInfo> entries = ScratchBuffers.snapshot(aggroList.values())) {
            for (AggroInfo info : entries) {
                final Creature attacker = info.getAttacker();
                if (filter.test(attacker)) {
                    into.add(attacker);
                }
            }
        }
    }

    /**
     * Unlike {@link #getMostHated()}, zero and negative hate count. Walks a copy, so the filter may call out. Returns
     * the first in aggro list order on a tie, {@code null} when the filter accepts none.
     */
    public Creature getMostHatedAttacker(Predicate<? super Creature> filter) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<AggroInfo> entries = ScratchBuffers.snapshot(aggroList.values())) {
            long maxHate = Long.MIN_VALUE;
            Creature mostHated = null;
            for (AggroInfo info : entries) {
                final Creature attacker = info.getAttacker();
                if (!filter.test(attacker)) {
                    continue;
                }

                final long hate = info.getHate();
                if (hate > maxHate) {
                    maxHate = hate;
                    mostHated = attacker;
                }
            }

            return mostHated;
        }
    }

    /**
     * Negative {@code hate} lowers it.
     */
    public void addHateToAttackers(long hate) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Creature> attackers = ScratchBuffers.snapshot(aggroList.keySet())) {
            for (Creature attacker : attackers) {
                addDamageHate(attacker, 0, hate);
            }
        }
    }

    /** Whether it would attack this one of its attackers. Unlike {@link #getHating} it changes nothing. */
    public boolean hates(Creature attacker) {
        WorldPartition.assertOwner();
        final AggroInfo info = aggroList.get(attacker);
        return (info != null) && (info.getHate() > 0) && canBeHated(info.getAttacker());
    }

    /** Whom it cannot attack now it hates no more. The damage stays: it decides about the reward when the monster dies. */
    public long getHating(Creature target) {
        WorldPartition.assertOwner();
        final AggroInfo info = target == null ? null : aggroList.get(target);
        if (info == null) {
            return 0;
        }

        if (!canBeHated(info.getAttacker())) {
            info.stopHate();
        }
        return info.getHate();
    }

    private static boolean canBeHated(Creature attacker) {
        return attacker.isSpawned()
                && !attacker.isAlikeDead()
                && !attacker.isInvisible()
                && !((attacker instanceof Player player) && (player.isInvul() || ArrivalProtection.SPAWN.isOn(player)));
    }

    public void addFakePlayerDrop(GroundItem drop) {
        WorldPartition.assertOwner();
        if (fakePlayerDrops == null) {
            fakePlayerDrops = new ArrayList<>();
        }
        fakePlayerDrops.add(drop);
    }

    /** @return {@code null} for none */
    public GroundItem getLastFakePlayerDrop() {
        WorldPartition.assertOwner();
        return (fakePlayerDrops == null) || fakePlayerDrops.isEmpty() ? null : fakePlayerDrops.getLast();
    }

    public void removeLastFakePlayerDrop() {
        WorldPartition.assertOwner();
        fakePlayerDrops.removeLast();
    }

    public void clearFakePlayerDrops() {
        WorldPartition.assertOwner();
        fakePlayerDrops = null;
    }

    public void doItemDrop(Creature mainDamageDealer) {
        WorldPartition.assertOwner();
        doItemDrop(getTemplate(), mainDamageDealer);
    }

    public void doItemDrop(NpcTemplate npcTemplate, Creature mainDamageDealer) {
        WorldPartition.assertOwner();
        if (mainDamageDealer == null) {
            return;
        }

        final Player player = mainDamageDealer.controller();

        if (player == null) {
            // Only a fake player may drop without a player owner.
            if (mainDamageDealer.isFakePlayer() && FakePlayersConfig.FAKE_PLAYER_CAN_DROP_ITEMS) {
                final Collection<ItemHolder> deathItems =
                        npcTemplate.calculateDrops(DropType.DROP, this, mainDamageDealer);
                if (deathItems != null) {
                    for (ItemHolder drop : deathItems) {
                        final ItemTemplate item = ItemData.getInstance().getTemplate(drop.getId());

                        if (GameSettings.LOOT.get().auto().items().contains(item.getId())
                                || isFlying()
                                || (!item.hasExImmediateEffect()
                                        && ((!raid
                                                        && GameSettings.LOOT
                                                                .get()
                                                                .auto()
                                                                .monsters())
                                                || (raid
                                                        && GameSettings.LOOT
                                                                .get()
                                                                .auto()
                                                                .raids())))) {
                            // Do nothing.
                        } else if (GameSettings.LOOT.get().auto().herbs() && item.hasExImmediateEffect()) {
                            for (SkillHolder skillHolder : item.getSkills()) {
                                doSimultaneousCast(skillHolder.getSkill());
                            }

                            mainDamageDealer.broadcastInfo();
                        } else {
                            final GroundItem droppedItem = dropItem(mainDamageDealer, drop);
                            if (FakePlayersConfig.FAKE_PLAYER_CAN_PICKUP
                                    && (droppedItem != null)
                                    && (mainDamageDealer instanceof Attackable fakePlayer)) {
                                fakePlayer.addFakePlayerDrop(droppedItem);
                            }
                        }
                    }

                    deathItems.clear();
                }
            }
            return;
        }

        CursedWeaponsManager.getInstance().checkDrop(this, player);

        if (isSpoiled()) {
            sweepItems = npcTemplate.calculateDrops(DropType.SPOIL, this, player);
        }

        final Collection<ItemHolder> deathItems = npcTemplate.calculateDrops(DropType.DROP, this, player);
        if (deathItems != null) {
            for (ItemHolder drop : deathItems) {
                final ItemTemplate item = ItemData.getInstance().getTemplate(drop.getId());

                if (GameSettings.LOOT.get().auto().items().contains(item.getId())
                        || isFlying()
                        || (!item.hasExImmediateEffect()
                                && ((!raid && GameSettings.LOOT.get().auto().monsters())
                                        || (raid
                                                && GameSettings.LOOT
                                                        .get()
                                                        .auto()
                                                        .raids())))
                        || (item.hasExImmediateEffect()
                                && GameSettings.LOOT.get().auto().herbs())) {
                    Loot.autoLoot(player, drop.getId(), drop.getCount(), this);
                } else {
                    GroundItems.dropInPortions(this, player, drop.getId(), drop.getCount());
                }

                if (raid && !raidMinion && (drop.getCount() > 0)) {
                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_DIED_AND_DROPPED_S3_S2);
                    sm.text(getName());
                    sm.item(item.getId());
                    sm.number(drop.getCount());
                    Replication.emit(this, sm.build());
                }
            }

            deathItems.clear();
        }
    }

    public Item getActiveWeapon() {
        WorldPartition.assertOwner();
        return null;
    }

    public boolean isInAggroList(Creature creature) {
        WorldPartition.assertOwner();
        return (creature != null) && aggroList.containsKey(creature);
    }

    public void clearAggroList() {
        WorldPartition.assertOwner();
        aggroList.clear();

        overhit = false;
        overhitDamage = 0;
        overhitAttacker = null;
    }

    @Override
    public boolean isSweepActive() {
        WorldPartition.assertOwner();
        return sweepItems != null;
    }

    public List<ItemTemplate> getSpoilLootItems() {
        WorldPartition.assertOwner();
        final List<ItemTemplate> lootItems = new ArrayList<>();
        if (sweepItems != null) {
            for (ItemHolder item : sweepItems) {
                lootItems.add(ItemData.getInstance().getTemplate(item.getId()));
            }
        }

        return lootItems;
    }

    public Collection<ItemHolder> takeSweep() {
        WorldPartition.assertOwner();
        final Collection<ItemHolder> items = sweepItems;
        sweepItems = null;
        return items;
    }

    public ItemHolder takeHarvest() {
        WorldPartition.assertOwner();
        final ItemHolder item = harvestItem;
        harvestItem = null;
        return item;
    }

    public boolean isOldCorpse(Player attacker, int remainingTime, boolean sendMessage) {
        WorldPartition.assertOwner();
        if (!isDead() || (DecayTaskManager.getInstance().getRemainingTime(this) >= remainingTime)) {
            return false;
        }

        if (sendMessage && (attacker != null)) {
            attacker.tell(MessageKey.THE_CORPSE_IS_TOO_OLD_THE_SKILL_CANNOT_BE_USED);
        }

        return true;
    }

    public boolean checkSpoilOwner(Player sweeper, boolean sendMessage) {
        WorldPartition.assertOwner();
        if (isSpoiledFor(sweeper)) {
            return true;
        }

        if (sendMessage) {
            sweeper.tell(MessageKey.THERE_ARE_NO_PRIORITY_RIGHTS_ON_A_SWEEPER);
        }

        return false;
    }

    public void overhitEnabled(boolean status) {
        WorldPartition.assertOwner();
        overhit = status;
    }

    public void setOverhitValues(Creature attacker, double damage) {
        WorldPartition.assertOwner();
        // Damage beyond the HP left: 10 HP left and 50 dealt is an over-hit of 40.
        final double overhitDmg = -(getCurrentHp() - damage);
        if (overhitDmg < 0) {
            // The strike did not kill, so it was not an over-hit.
            overhitEnabled(false);
            overhitDamage = 0;
            overhitAttacker = null;
            return;
        }

        overhitEnabled(true);
        overhitDamage = overhitDmg;
        overhitAttacker = attacker;
    }

    public void absorbSoul() {
        WorldPartition.assertOwner();
        absorbed = true;
    }

    public void addAbsorber(Player attacker) {
        WorldPartition.assertOwner();
        final AbsorberInfo ai = absorbersList.get(attacker.getObjectId());

        if (ai == null) {
            absorbersList.put(attacker.getObjectId(), new AbsorberInfo(attacker.getObjectId(), getCurrentHp()));
        } else {
            ai.setAbsorbedHp(getCurrentHp());
        }

        absorbSoul();
    }

    public void resetAbsorbList() {
        WorldPartition.assertOwner();
        absorbed = false;
        absorbersList.clear();
    }

    private double[] calculateExpAndSp(int charLevel, long damage, long totalDamage) {
        final int levelDiff = charLevel - getLevel();
        double xp = 0;
        double sp = 0;
        final int monsterLevelGap = GameSettings.RATES.get().monsterLevelGap();

        if ((levelDiff < monsterLevelGap) && (levelDiff > -monsterLevelGap)) {
            xp = Math.max(0, (getExpReward(charLevel) * damage) / totalDamage);
            sp = Math.max(0, (getSpReward(charLevel) * damage) / totalDamage);

            if ((charLevel > 84) && (levelDiff <= -3)) {
                double mul;
                switch (levelDiff) {
                    case -3: {
                        mul = 0.97;
                        break;
                    }
                    case -4: {
                        mul = 0.67;
                        break;
                    }
                    case -5: {
                        mul = 0.42;
                        break;
                    }
                    case -6: {
                        mul = 0.25;
                        break;
                    }
                    case -7: {
                        mul = 0.15;
                        break;
                    }
                    case -8: {
                        mul = 0.09;
                        break;
                    }
                    case -9: {
                        mul = 0.05;
                        break;
                    }
                    case -10: {
                        mul = 0.03;
                        break;
                    }
                    default: {
                        mul = 1;
                        break;
                    }
                }

                xp *= mul;
                sp *= mul;
            }
        }

        return new double[] {xp, sp};
    }

    private double overhitExpShare() {
        return Math.min(overhitDamage / getMaxHp(), 0.25);
    }

    @Override
    public void onSpawn() {
        WorldPartition.assertOwner();
        spawnTime = ClockBridge.gameMillis();

        super.onSpawn();

        setSpoilerObjectId(0);

        leaveItsPlace();

        harvestItem = null;

        if (isFakePlayer()) {
            clearFakePlayerDrops();
            Karma.set(this, 0);
            setScriptValue(0);
            setRunning();
        } else {
            setWalking();
        }

        seeded = false;
        seed = null;
        seederId = 0;

        overhitEnabled(false);

        sweepItems = null;
        resetAbsorbList();

        setWalking();

        if (hasAI()) {
            // Roll the aggro timeout again, the AI object survives a respawn.
            if (getAI() instanceof AttackableAI) {
                ((AttackableAI) getAI()).rollGlobalAggro();
            }

            getAI().setIntentionActive();

            // A player in the next region sees it already, and nobody would wake it again when he comes in.
            final WorldRegion region = getWorldRegion();
            if ((region == null) || !region.areNeighborsActive()) {
                getAI().stopAITask();
            }
        }
    }

    /** Whether it was spoiled by the player or by one of the party they loot with. */
    public boolean isSpoiledFor(Player player) {
        WorldPartition.assertOwner();
        return (player.getObjectId() == spoilerObjectId) || player.isInLooterParty(spoilerObjectId);
    }

    public boolean isSpoiled() {
        WorldPartition.assertOwner();
        return spoilerObjectId != 0;
    }

    /** Needs the seed parameters set first, see {@link #setSeeded(Seed, Player)}. */
    public void setSeeded(Player seeder) {
        WorldPartition.assertOwner();
        if ((seed == null) || (seederId != seeder.getObjectId())) {
            return;
        }

        seeded = true;
        int count = 1;
        for (int skillId : getTemplate().getSkills().keySet()) {
            switch (skillId) {
                case 4303: {
                    count *= 2;
                    break;
                }
                case 4304: {
                    count *= 3;
                    break;
                }
                case 4305: {
                    count *= 4;
                    break;
                }
                case 4306: {
                    count *= 5;
                    break;
                }
                case 4307: {
                    count *= 6;
                    break;
                }
                case 4308: {
                    count *= 7;
                    break;
                }
                case 4309: {
                    count *= 8;
                    break;
                }
                case 4310: {
                    count *= 9;
                    break;
                }
            }
        }

        final int diff = getLevel() - seed.getLevel() - 5;
        if (diff > 0) {
            count += diff;
        }

        harvestItem = new ItemHolder(
                seed.getCropId(), count * GameSettings.RATES.get().manor());
    }

    public void setSeeded(Seed seed, Player seeder) {
        WorldPartition.assertOwner();
        if (seeded) {
            return;
        }

        this.seed = seed;
        seederId = seeder.getObjectId();
    }

    // Here because Monster and FriendlyMob both extend this class.
    @Override
    public boolean hasRandomAnimation() {
        WorldPartition.assertOwner();
        return ((GeneralConfig.MAX_MONSTER_ANIMATION > 0)
                && isRandomAnimationEnabled()
                && !(this instanceof GrandBoss));
    }

    public void returnHome() {
        WorldPartition.assertOwner();
        clearAggroList();

        if (hasAI() && (getSpawn() != null)) {
            getAI().setIntentionMoveTo(getSpawn().getLocation());
        }
    }

    /*
     * Return vitality points decrease (if positive) or increase (if negative) based on damage. Maximum for damage = maxHp.
     */
    public float getVitalityPoints(int level, long damage, int maxHp) {
        WorldPartition.assertOwner();
        if (damage <= 0) {
            return 0;
        }

        final long expReward = getExpReward(level);
        final float divider = (getLevel() > 0) && (expReward > 0)
                ? (getTemplate().getBaseHpMax() * 9 * getLevel() * getLevel()) / (100 * expReward)
                : 0;
        if (divider == 0) {
            return 0;
        }

        return -Math.min(damage, maxHp) / divider;
    }

    public boolean useVitalityRate() {
        WorldPartition.assertOwner();
        return !champion || ChampionMonstersConfig.CHAMPION_ENABLE_VITALITY;
    }

    public void setIsRaid(boolean isRaid) {
        WorldPartition.assertOwner();
        raid = isRaid;
    }

    public void setIsRaidMinion(boolean value) {
        WorldPartition.assertOwner();
        raid = value;
        raidMinion = value;
    }

    @Override
    public boolean isMinion() {
        WorldPartition.assertOwner();
        return getLeader() != null;
    }

    public Attackable getLeader() {
        WorldPartition.assertOwner();
        return null;
    }

    public void setChampion(boolean champ) {
        WorldPartition.assertOwner();
        champion = champ;
        if (ChampionMonstersConfig.SHOW_CHAMPION_AURA) {
            Teams.set(this, champ ? Team.RED : Team.NONE);
        }
    }

    @Override
    public boolean isAttackable() {
        WorldPartition.assertOwner();
        return true;
    }

    @Override
    public Attackable asAttackable() {
        WorldPartition.assertOwner();
        return this;
    }
}
