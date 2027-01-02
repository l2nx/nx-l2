/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.groups;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.ClassBalanceSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.managers.PcCafePointsManager;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.mechanics.sevensigns.DimensionalRift;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.GapShare;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.PartyLeaderChanged;
import app.l2nx.highfive.party.PartyWindows;
import app.l2nx.highfive.party.PartyXpSettings;
import app.l2nx.highfive.party.view.ChannelClosed;
import app.l2nx.highfive.party.view.ChannelOpened;
import app.l2nx.highfive.party.view.PartyClosed;
import app.l2nx.highfive.party.view.PartyDistributionAsked;
import app.l2nx.highfive.party.view.PartyDistributionDecided;
import app.l2nx.highfive.party.view.PartyMemberLeft;
import app.l2nx.highfive.party.view.PartySummonLeft;
import app.l2nx.highfive.party.view.PartySummonShown;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vitality.Vitality;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * @author nuocnam
 */
@Slf4j
@SingleWriter
public class Party extends AbstractPlayerGroup {

    // @formatter:off
    private static final double[] BONUS_EXP_SP = {1.0, 1.10, 1.20, 1.30, 1.40, 1.50, 2.0, 2.10, 2.20};
    // @formatter:on

    private static final Duration PARTY_POSITION_BROADCAST_INTERVAL = Duration.ofSeconds(12);
    private static final Duration PARTY_DISTRIBUTION_TYPE_REQUEST_TIMEOUT = Duration.ofSeconds(15);

    // The order is the client's party window: the leader first, then the members in joining order.
    private final ObjectArrayList<Player> members = new ObjectArrayList<>();

    private int level = 0;

    private PartyDistributionType distributionType = PartyDistributionType.FINDERS_KEEPERS;

    private PartyDistributionType changeRequestDistributionType;
    private ScheduledFuture<?> changeDistributionTypeRequestTask = null;
    private IntSet changeDistributionTypeAnswers = null;
    private int itemLastLoot = 0;

    private CommandChannel commandChannel = null;

    private DimensionalRift dimensionalRift;

    private ScheduledFuture<?> positionBroadcastTask = null;
    private boolean disbanding = false;
    // Taken when the disband starts: its leader may leave before the last member, who resolves the channel.
    private boolean ledChannelWhenDisbanding;
    private Object ucState = null;

    public Party(Player leader, PartyDistributionType partyDistributionType) {
        members.add(leader);
        level = leader.getLevel();
        distributionType = partyDistributionType;
    }

    /** Who lives and is there, the player among them. All are measured before the caller moves the first of them. */
    public List<Player> membersNear(Player player, int range) {
        WorldPartition.assertOwner();
        return members.stream()
                .filter(member -> !member.isDead() && (member.getInstanceId() == player.getInstanceId()))
                .filter(member -> member.isInsideRadius3D(player, range))
                .toList();
    }

    @Override
    public void collectMembers(List<? super Player> target) {
        WorldPartition.assertOwner();
        target.addAll(members);
    }

    @Override
    public boolean containsPlayer(Player player) {
        WorldPartition.assertOwner();
        return members.contains(player);
    }

    @Override
    public int getMemberCount() {
        WorldPartition.assertOwner();
        return members.size();
    }

    @Override
    public Player getLeader() {
        WorldPartition.assertOwner();
        return members.isEmpty() ? null : members.get(0);
    }

    public Player getMember(int index) {
        WorldPartition.assertOwner();
        return members.get(index);
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        return level;
    }

    public PartyDistributionType getDistributionType() {
        WorldPartition.assertOwner();
        return distributionType;
    }

    public CommandChannel getCommandChannel() {
        WorldPartition.assertOwner();
        return commandChannel;
    }

    public void setCommandChannel(CommandChannel commandChannel) {
        WorldPartition.assertOwner();
        this.commandChannel = commandChannel;
    }

    public DimensionalRift getDimensionalRift() {
        WorldPartition.assertOwner();
        return dimensionalRift;
    }

    public void setDimensionalRift(DimensionalRift dimensionalRift) {
        WorldPartition.assertOwner();
        this.dimensionalRift = dimensionalRift;
    }

    /** @return the member whose turn it is now */
    public Player passLootTurn() {
        WorldPartition.assertOwner();
        if (++itemLastLoot >= members.size()) {
            itemLastLoot = 0;
        }
        return members.get(itemLastLoot);
    }

    public void broadcastToPartyMembersNewLeader() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(members)) {
            for (Player member : walk) {
                if (member != null) {
                    member.tell(new PartyClosed());
                    member.tell(PartyWindows.shown(this, member));
                }
            }
        }
        RelationUpdates.changedAmong(members);
    }

    public void broadcastToPartyMembers(Player player, ViewEvent event) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(members)) {
            walk.removeIf(member -> member.getObjectId() == player.getObjectId());
            Replication.tell(walk, event);
        }
    }

    public void addPartyMember(Player player) {
        WorldPartition.assertOwner();
        if (members.contains(player)) {
            return;
        }

        if (changeRequestDistributionType != null) {
            finishLootRequest(false);
        }

        members.add(player);

        player.tell(PartyWindows.shown(this, player));

        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(members)) {
            for (Player pMember : walk) {
                if ((pMember != null) && pMember.hasSummon()) {
                    player.tell(new PartySummonShown(PartyWindows.summon(pMember.getSummon())));
                }
            }
        }

        MessageShownBuilder msg = MessageShown.builder(MessageKey.YOU_HAVE_JOINED_S1_S_PARTY);
        msg.text(getLeader().getName());
        player.tell(msg.build());

        msg = MessageShown.builder(MessageKey.C1_HAS_JOINED_THE_PARTY);
        msg.text(player.getName());
        broadcastToPartyMembers(player, msg.build());

        broadcastToPartyMembers(player, PartyWindows.joined(this, player));

        if (player.hasSummon()) {
            tell(new PartySummonShown(PartyWindows.summon(player.getSummon())));
        }

        if (player.getLevel() > level) {
            level = player.getLevel();
        }

        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(members)) {
            for (Player member : walk) {
                if (member != null) {
                    member.updateEffectIcons(true);
                    final Summon summon = member.getSummon();
                    if (summon != null) {
                        summon.updateEffectIcons();
                    }
                }
            }
        }
        tellRelationsWith(player, members);

        if (dimensionalRift != null) {
            dimensionalRift.partyMemberInvited();
        }

        if (commandChannel != null) {
            player.tell(ChannelOpened.INSTANCE);
        }

        if (positionBroadcastTask == null) {
            positionBroadcastTask = WorldPartition.loop()
                    .scheduleAtFixedRate(
                            () -> tell(PartyWindows.positions(this)),
                            PARTY_POSITION_BROADCAST_INTERVAL.toMillis() / 2,
                            PARTY_POSITION_BROADCAST_INTERVAL.toMillis(),
                            TimeUnit.MILLISECONDS);
        }
        DomainEvents.publish(new PartyChanged(this, player));
    }

    public void removePartyMember(String name, PartyMessageType type) {
        WorldPartition.assertOwner();
        removePartyMember(getPlayerByName(name), type);
    }

    /** Who comes or goes changes the places of the others too, and is of the command channel with them or no more. */
    private void tellRelationsWith(Player player, List<Player> together) {
        RelationUpdates.changedAmong(together);
        if (commandChannel != null) {
            RelationUpdates.changedBothWays(player);
        }
    }

    public void removePartyMember(Player player, PartyMessageType type) {
        WorldPartition.assertOwner();
        if (members.contains(player)) {
            // Before a party breaks up: that takes the leader out first, and the duel would end without a loser.
            if (!disbanding && Duels.isInDuel(player)) {
                DuelManager.getInstance().onLeavingParty(player);
            }

            final boolean isLeader = isLeader(player);
            final boolean outlivesItsLeader = GameSettings.PARTY.get().outlivesItsLeader();
            if (!disbanding
                    && ((members.size() == 2)
                            || (isLeader && !outlivesItsLeader && (type != PartyMessageType.DISCONNECTED)))) {
                disbandParty();
                return;
            }

            if ((members.size() == 1) && isInCommandChannel()) {
                // While somebody is in it: whoever hears of the change asks for the leader of the party.
                commandChannel.removeParty(this);
            }

            tellRelationsWith(player, members);
            members.remove(player);
            // As when somebody joins: the votes were given by another party.
            finishLootRequest(false);
            recalculatePartyLevel();

            if (player.isFestivalParticipant()) {
                SevenSignsFestival.getInstance().updateParticipants(player, this);
            }

            if (Duels.isInDuel(player)) {
                DuelManager.getInstance().onRemoveFromParty(player);
            }

            try {
                if (player.isChanneling() && (player.getSkillChannelizer().hasChannelized())) {
                    player.abortCast();
                } else if (player.isChannelized()) {
                    player.getSkillChannelized().abortChannelization();
                }
            } catch (Exception e) {
                log.warn("removePartyMember: ", e);
            }

            MessageShownBuilder msg;
            if (type == PartyMessageType.EXPELLED) {
                player.tell(MessageKey.YOU_HAVE_BEEN_EXPELLED_FROM_THE_PARTY);
                msg = MessageShown.builder(MessageKey.C1_WAS_EXPELLED_FROM_THE_PARTY);
                msg.text(player.getName());
                tell(msg.build());
            } else if ((type == PartyMessageType.LEFT) || (type == PartyMessageType.DISCONNECTED)) {
                player.tell(MessageKey.YOU_HAVE_WITHDRAWN_FROM_THE_PARTY);
                msg = MessageShown.builder(MessageKey.C1_HAS_LEFT_THE_PARTY);
                msg.text(player.getName());
                tell(msg.build());
            }

            player.tell(new PartyClosed());
            player.setParty(null);
            tell(new PartyMemberLeft(player.getObjectId(), player.getName()));
            if (player.hasSummon()) {
                tell(new PartySummonLeft(PartyWindows.summon(player.getSummon())));
            }

            if (isInDimensionalRift()) {
                dimensionalRift.partyMemberExited(player);
            }

            if (isInCommandChannel()) {
                player.tell(ChannelClosed.INSTANCE);
            }

            if (isLeader && (members.size() > 1) && (outlivesItsLeader || (type == PartyMessageType.DISCONNECTED))) {
                msg = MessageShown.builder(MessageKey.C1_HAS_BECOME_THE_PARTY_LEADER);
                msg.text(getLeader().getName());
                tell(msg.build());
                broadcastToPartyMembersNewLeader();
                if (!disbanding) {
                    handOverChannelLeadership(player);
                }
            } else if (members.size() == 1) {
                if (commandChannel != null) {
                    final boolean ledChannel =
                            disbanding ? ledChannelWhenDisbanding : commandChannel.isLeader(getLeader());
                    if (ledChannel) {
                        commandChannel.disbandChannel();
                    } else {
                        commandChannel.removeParty(this);
                    }
                }

                final Player leader = getLeader();
                if (leader != null) {
                    leader.setParty(null);
                    // Still so when the one who left had joined after the sign-up.
                    if (leader.isFestivalParticipant()) {
                        SevenSignsFestival.getInstance().updateParticipants(leader, null);
                    }
                    if (Duels.isInDuel(leader)) {
                        DuelManager.getInstance().onRemoveFromParty(leader);
                    }
                }

                if (changeDistributionTypeRequestTask != null) {
                    changeDistributionTypeRequestTask.cancel(true);
                    changeDistributionTypeRequestTask = null;
                }

                if (positionBroadcastTask != null) {
                    positionBroadcastTask.cancel(false);
                    positionBroadcastTask = null;
                }

                members.clear();
            }
            if (!disbanding) {
                DomainEvents.publish(new PartyChanged(this, player));
            }
        }
    }

    public void disbandParty() {
        WorldPartition.assertOwner();
        disbanding = true;
        ledChannelWhenDisbanding = (commandChannel != null) && members.contains(commandChannel.getLeader());
        tell(MessageShown.of(MessageKey.THE_PARTY_HAS_DISPERSED));
        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(members)) {
            for (Player member : walk) {
                if (member != null) {
                    removePartyMember(member, PartyMessageType.NONE);
                }
            }
            walk.forEach(member -> DomainEvents.publish(new PartyChanged(this, member)));
        }
    }

    @Override
    public void setLeader(Player player) {
        WorldPartition.assertOwner();
        if ((player != null) && !Duels.isInDuel(player)) {
            if (members.contains(player)) {
                if (isLeader(player)) {
                    player.tell(MessageKey.SLOW_DOWN_YOU_ARE_ALREADY_THE_PARTY_LEADER);
                } else {
                    final Player temp = getLeader();
                    final int p1 = members.indexOf(player);
                    members.set(0, player);
                    members.set(p1, temp);
                    // The former leader has not agreed, and would now have a vote on their own proposal.
                    finishLootRequest(false);
                    MessageShownBuilder msg = MessageShown.builder(MessageKey.C1_HAS_BECOME_THE_PARTY_LEADER);
                    msg.text(getLeader().getName());
                    tell(msg.build());
                    broadcastToPartyMembersNewLeader();
                    handOverChannelLeadership(temp);
                    DomainEvents.publish(new PartyLeaderChanged(temp, player));
                    DomainEvents.publish(new PartyChanged(this, temp));
                }
            } else {
                player.tell(MessageKey.YOU_MAY_ONLY_TRANSFER_PARTY_LEADERSHIP_TO_ANOTHER_MEMBER_OF_THE_PARTY);
            }
        }
    }

    /** Passes the command channel to this party's new leader when the old one led the channel. */
    private void handOverChannelLeadership(Player oldLeader) {
        if ((commandChannel == null) || !commandChannel.isLeader(oldLeader)) {
            return;
        }

        final Player newLeader = getLeader();
        commandChannel.setLeader(newLeader);
        final MessageShownBuilder msg =
                MessageShown.builder(MessageKey.COMMAND_CHANNEL_AUTHORITY_HAS_BEEN_TRANSFERRED_TO_C1);
        msg.text(newLeader.getName());
        commandChannel.tell(msg.build());
    }

    public Player getPlayerByName(String name) {
        WorldPartition.assertOwner();
        for (Player member : members) {
            if (member.getName().equalsIgnoreCase(name)) {
                return member;
            }
        }

        return null;
    }

    public void distributeXpAndSp(
            double xpRewardValue,
            double spRewardValue,
            List<Player> rewardedMembers,
            int topLvl,
            long partyDmg,
            Attackable target,
            int targetMaxHp,
            boolean useVitalityRate) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> validMembers = ScratchBuffers.empty()) {
            collectValidMembers(rewardedMembers, topLvl, target, validMembers);
            distributeXpAndSp(
                    xpRewardValue,
                    spRewardValue,
                    rewardedMembers,
                    validMembers,
                    topLvl,
                    partyDmg,
                    target,
                    targetMaxHp,
                    useVitalityRate);
        }
    }

    private void distributeXpAndSp(
            double xpRewardValue,
            double spRewardValue,
            List<Player> rewardedMembers,
            List<Player> validMembers,
            int topLvl,
            long partyDmg,
            Attackable target,
            int targetMaxHp,
            boolean useVitalityRate) {
        double xpReward = xpRewardValue * getExpBonus(validMembers.size());
        double spReward = spRewardValue * getSpBonus(validMembers.size());
        int sqLevelSum = 0;
        int averagePartyMemberLevel = 0;
        for (Player member : validMembers) {
            sqLevelSum += member.getLevel() * member.getLevel();
            averagePartyMemberLevel += member.getLevel();
        }

        averagePartyMemberLevel /= Math.max(1, validMembers.size());

        final float vitalityPoints = (target.getVitalityPoints(averagePartyMemberLevel, partyDmg, targetMaxHp)
                        * GameSettings.RATES.get().partyXp())
                / validMembers.size();
        final Set<Player> valid = new ReferenceOpenHashSet<>(validMembers);
        for (Player member : rewardedMembers) {
            if (member.isDead()) {
                continue;
            }

            if (valid.contains(member)) {
                final float penalty =
                        member.hasServitor() ? member.getSummon().asServitor().getExpMultiplier() : 1;
                final double sqLevel = member.getLevel() * member.getLevel();
                final double preCalculation = (sqLevel / sqLevelSum) * penalty;

                final int levelDiff = topLvl - member.getLevel();
                final double xpShare = xpReward * preCalculation;
                final double spShare = spReward * preCalculation;
                MassWork.run(
                        MassWork.Kind.LOOT,
                        member,
                        () -> payShare(member, levelDiff, xpShare, spShare, vitalityPoints, useVitalityRate));
            } else {
                MassWork.run(MassWork.Kind.LOOT, member, () -> member.addExpAndSp(0, 0));
            }
        }
    }

    private void payShare(
            Player member, int levelDiff, double xp, double sp, float vitalityPoints, boolean useVitalityRate) {
        double addexp = Math.round(member.calcStat(Stat.EXPSP_RATE, xp, null, null));
        final double addsp = member.calcStat(Stat.EXPSP_RATE, sp, null, null);
        addexp = calculateExpSpPartyCutoff(member.controller(), levelDiff, addexp, addsp, useVitalityRate);
        if (addexp > 0) {
            Vitality.applyKill(member, vitalityPoints);
            PcCafePointsManager.givePcCafePoint(member, addexp);
        }
    }

    private double calculateExpSpPartyCutoff(
            Player player, int levelDiff, double addExpValue, double addSpValue, boolean vit) {
        double addExp = addExpValue
                * ClassBalanceSettings.factorOf(GameSettings.CLASS_BALANCE.get().xp(), player.getPlayerClass());
        double addSp = addSpValue
                * ClassBalanceSettings.factorOf(GameSettings.CLASS_BALANCE.get().sp(), player.getPlayerClass());

        if (Premiums.isOn(player)) {
            addExp *= GameSettings.PREMIUM_RATES.get().xp();
            addSp *= GameSettings.PREMIUM_RATES.get().sp();
        }

        double xp = addExp;
        double sp = addSp;
        final PartyXpSettings settings = GameSettings.PARTY_XP.get();
        if (settings.cutoff() == PartyExpType.HIGHFIVE) {
            for (GapShare gap : settings.gaps()) {
                if (gap.covers(levelDiff)) {
                    xp = (addExp * gap.percent()) / 100;
                    sp = (addSp * gap.percent()) / 100;
                    player.addExpAndSp(xp, sp, vit);
                    break;
                }
            }
        } else {
            player.addExpAndSp(addExp, addSp, vit);
        }

        return xp;
    }

    public void recalculatePartyLevel() {
        WorldPartition.assertOwner();
        int newLevel = 0;
        for (Player member : members) {
            if (member.getLevel() > newLevel) {
                newLevel = member.getLevel();
            }
        }

        level = newLevel;
    }

    private void collectValidMembers(List<Player> members, int topLvl, Attackable target, List<Player> validMembers) {
        final PartyXpSettings settings = GameSettings.PARTY_XP.get();
        switch (settings.cutoff()) {
            case LEVEL: {
                for (Player member : members) {
                    if ((target.getInstanceId() == member.getInstanceId())
                            && ((topLvl - member.getLevel()) <= settings.levels())) {
                        validMembers.add(member);
                    }
                }
                break;
            }
            case PERCENTAGE: {
                int sqLevelSum = 0;
                for (Player member : members) {
                    if (target.getInstanceId() == member.getInstanceId()) {
                        sqLevelSum += (member.getLevel() * member.getLevel());
                    }
                }

                for (Player member : members) {
                    final int sqLevel = member.getLevel() * member.getLevel();
                    if ((target.getInstanceId() == member.getInstanceId())
                            && ((sqLevel * 100) >= (sqLevelSum * settings.percent()))) {
                        validMembers.add(member);
                    }
                }
                break;
            }
            case AUTO: {
                int sqLevelSum = 0;
                for (Player member : members) {
                    sqLevelSum += (member.getLevel() * member.getLevel());
                }

                int i = members.size() - 1;
                if (i < 1) {
                    validMembers.addAll(members);
                    return;
                }

                if (i >= BONUS_EXP_SP.length) {
                    i = BONUS_EXP_SP.length - 1;
                }

                for (Player member : members) {
                    final int sqLevel = member.getLevel() * member.getLevel();
                    if ((target.getInstanceId() == member.getInstanceId())
                            && (sqLevel >= (sqLevelSum / (members.size() * members.size())))) {
                        validMembers.add(member);
                    }
                }
                break;
            }
            case HIGHFIVE: {
                for (Player member : members) {
                    if (target.getInstanceId() == member.getInstanceId()) {
                        validMembers.add(member);
                    }
                }
                break;
            }
            case NONE: {
                for (Player member : members) {
                    if (target.getInstanceId() == member.getInstanceId()) {
                        validMembers.add(member);
                    }
                }
                break;
            }
        }
    }

    private double getBaseExpSpBonus(int membersCount) {
        int i = membersCount - 1;
        if (i < 1) {
            return 1;
        }

        if (i >= BONUS_EXP_SP.length) {
            i = BONUS_EXP_SP.length - 1;
        }

        return BONUS_EXP_SP[i];
    }

    private double getExpBonus(int membersCount) {
        return (membersCount < 2)
                ? getBaseExpSpBonus(membersCount)
                : (getBaseExpSpBonus(membersCount) * GameSettings.RATES.get().partyXp());
    }

    private double getSpBonus(int membersCount) {
        return (membersCount < 2)
                ? getBaseExpSpBonus(membersCount)
                : (getBaseExpSpBonus(membersCount) * GameSettings.RATES.get().partySp());
    }

    public boolean isInCommandChannel() {
        WorldPartition.assertOwner();
        return commandChannel != null;
    }

    public boolean isInDimensionalRift() {
        WorldPartition.assertOwner();
        return dimensionalRift != null;
    }

    public void requestLootChange(PartyDistributionType partyDistributionType) {
        WorldPartition.assertOwner();
        if (changeRequestDistributionType != null) {
            return;
        }

        changeRequestDistributionType = partyDistributionType;
        changeDistributionTypeAnswers = new IntOpenHashSet();
        changeDistributionTypeRequestTask = WorldPartition.loop()
                .schedule(
                        () -> finishLootRequest(false),
                        PARTY_DISTRIBUTION_TYPE_REQUEST_TIMEOUT.toMillis(),
                        TimeUnit.MILLISECONDS);
        final Player leader = getLeader();
        broadcastToPartyMembers(leader, new PartyDistributionAsked(leader.getName(), partyDistributionType));

        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.REQUESTING_APPROVAL_FOR_CHANGING_PARTY_LOOT_TO_S1);
        sm.clientString(partyDistributionType.getSysStringId());
        leader.tell(sm.build());
    }

    public void answerLootChangeRequest(Player member, boolean answer) {
        WorldPartition.assertOwner();
        if ((changeRequestDistributionType == null)
                || isLeader(member)
                || changeDistributionTypeAnswers.contains(member.getObjectId())) {
            return;
        }

        if (!answer) {
            finishLootRequest(false);
            return;
        }

        changeDistributionTypeAnswers.add(member.getObjectId());
        if (changeDistributionTypeAnswers.size() >= (members.size() - 1)) {
            finishLootRequest(true);
        }
    }

    protected void finishLootRequest(boolean success) {
        if (changeRequestDistributionType == null) {
            return;
        }

        if (changeDistributionTypeRequestTask != null) {
            changeDistributionTypeRequestTask.cancel(false);
            changeDistributionTypeRequestTask = null;
        }

        if (success) {
            tell(new PartyDistributionDecided(true, changeRequestDistributionType));
            distributionType = changeRequestDistributionType;
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.PARTY_LOOT_WAS_CHANGED_TO_S1);
            sm.clientString(changeRequestDistributionType.getSysStringId());
            tell(sm.build());
        } else {
            tell(new PartyDistributionDecided(false, distributionType));
            tell(MessageShown.of(MessageKey.PARTY_LOOT_CHANGE_WAS_CANCELLED));
        }

        changeRequestDistributionType = null;
        changeDistributionTypeAnswers = null;
    }

    public Object getUCState() {
        WorldPartition.assertOwner();
        return ucState;
    }

    public void setUCState(Object uc) {
        WorldPartition.assertOwner();
        ucState = uc;
    }
}
