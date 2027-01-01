/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.mechanics.undergroundColiseum;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.games.UndergroundColiseumManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.minigame.view.ColiseumKillsShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;

@SingleWriter
public class UCTeam {
    public static final byte NOT_DECIDED = 0;
    public static final byte WIN = 1;
    public static final byte FAIL = 2;

    private final int index;
    private final UCArena baseArena;
    protected final int x;
    protected final int y;
    protected final int z;
    private final int npcId;
    private UCTower tower = null;
    private Party party;
    private int killCount;
    private byte status;
    private Party lastParty;
    private int consecutiveWins;
    private long registerTime;
    // Whom the arena has taken in for the match: the party may lose, win or break up meanwhile.
    private final List<Player> fighters = new ArrayList<>();

    public UCTeam(int index, UCArena baseArena, int x, int y, int z, int npcId) {
        this.index = index;
        this.baseArena = baseArena;
        this.x = x;
        this.y = y;
        this.z = z;
        this.npcId = npcId;

        setStatus(NOT_DECIDED);
    }

    public int getIndex() {
        WorldPartition.assertOwner();
        return index;
    }

    public Party getParty() {
        WorldPartition.assertOwner();
        return party;
    }

    public boolean hasEnoughMembers() {
        WorldPartition.assertOwner();
        return (party != null)
                && (party.getMemberCount()
                        >= GameSettings.UNDERGROUND_COLISEUM.get().partySize());
    }

    public int getKillCount() {
        WorldPartition.assertOwner();
        return killCount;
    }

    public byte getStatus() {
        WorldPartition.assertOwner();
        return status;
    }

    public void setLastParty(Party lastParty) {
        WorldPartition.assertOwner();
        this.lastParty = lastParty;
    }

    public long getRegisterTime() {
        WorldPartition.assertOwner();
        return registerTime;
    }

    public void setRegisterTime(long registerTime) {
        WorldPartition.assertOwner();
        this.registerTime = registerTime;
    }

    public void takeIn(Player player) {
        WorldPartition.assertOwner();
        fighters.add(player);
        UndergroundColiseum.enterPoint(player, this);
    }

    /** Whom the arena has to bring back now. */
    public List<Player> letOut() {
        WorldPartition.assertOwner();
        final List<Player> leaving = List.copyOf(fighters);
        fighters.clear();
        return leaving;
    }

    /** Who leaves the game comes back at the next login, and has no part in the match any more. */
    public void onLeave(Player player) {
        WorldPartition.assertOwner();
        fighters.remove(player);
        if ((tower == null) && !isDecided()) {
            loseIfNobodyStands();
        }
    }

    public void increaseConsecutiveWins() {
        WorldPartition.assertOwner();
        consecutiveWins++;
        if ((consecutiveWins > 1) && (party != null) && (party.getLeader() != null)) {
            UndergroundColiseumManager.getInstance()
                    .updateBestTeam(baseArena.getId(), party.getLeader(), consecutiveWins);
        }
    }

    public void spawnTower() {
        WorldPartition.assertOwner();
        if (tower != null) {
            return;
        }

        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        if (template != null) {
            tower = new UCTower(this, template);
            tower.setInvul(false);
            Health.fillHpMp(tower);
            tower.spawnMe(x, y, z);
        }
    }

    public void deleteTower() {
        WorldPartition.assertOwner();
        if (tower != null) {
            tower.deleteMe();
            tower = null;
            // The end of the match takes the towers away too.
            if (!isDecided()) {
                loseIfNobodyStands();
            }
        }
    }

    private boolean isDecided() {
        return (status != NOT_DECIDED) || (getOtherTeam().getStatus() != NOT_DECIDED);
    }

    private void loseIfNobodyStands() {
        if (fighters.stream().anyMatch(fighter -> !fighter.isDead())) {
            return;
        }

        setStatus(FAIL);
        getOtherTeam().setStatus(WIN);
        baseArena.runTaskNow();
    }

    public void onKill(Player player, Player killer) {
        WorldPartition.assertOwner();
        if ((player == null) || (killer == null) || (getParty() == null)) {
            return;
        }

        if ((player.getParty() != null) && (player.getParty() == killer.getParty())) {
            return;
        }

        // Nobody has lost a match by dying somewhere else, before it has begun.
        if (!UndergroundColiseum.isFighting(player)) {
            return;
        }

        // Decided already: the end of the match runs after this pass.
        if (isDecided()) {
            return;
        }

        getOtherTeam().increaseKillCount();
        UndergroundColiseum.countDeath(player);
        UndergroundColiseum.countKill(killer);

        baseArena.broadcastToAll(ColiseumKillsShown.of(baseArena));

        if (UndergroundColiseum.isAtPoint(player)) {
            baseArena.leavePoint(player);
        }

        if (tower == null) {
            loseIfNobodyStands();
            return;
        }

        WorldPartition.loop()
                .schedule(
                        () -> {
                            if (tower == null) {
                                return;
                            }

                            if (player.isDead()) {
                                resPlayer(player);
                                final RandomGenerator random = ClockBridge.random();
                                player.teleToLocation(x + random.nextInt(2, 51), y + random.nextInt(10, 101), z, true);
                                if (player.hasSummon()) {
                                    final Summon summon = player.getSummon();
                                    summon.abortAttack();
                                    summon.abortCast();
                                    if (!summon.isDead()) {
                                        Health.fillHpMp(summon);
                                        summon.teleToLocation(
                                                x + random.nextInt(2, 51), y + random.nextInt(10, 101), z, true);
                                    }
                                }
                            }
                        },
                        GameSettings.UNDERGROUND_COLISEUM
                                .get()
                                .resurrectionDelay()
                                .toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    public void increaseKillCount() {
        WorldPartition.assertOwner();
        killCount++;
    }

    public static void resPlayer(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        LostExp.giveBack(player, 100.0);
        player.doRevive();
        Health.fill(player);
    }

    public void cleanUp() {
        WorldPartition.assertOwner();
        if (getParty() != null) {
            getParty().setUCState(null);
            party = null;
        }

        party = null;
        lastParty = null;
        consecutiveWins = 0;
        setStatus(NOT_DECIDED);
        killCount = 0;
    }

    /** For the winner, who meets the next team: that match begins as open as the first one. */
    public void stayForNextMatch() {
        WorldPartition.assertOwner();
        setStatus(NOT_DECIDED);
        killCount = 0;
    }

    public void computeReward() {
        WorldPartition.assertOwner();
        if ((lastParty == null) || (lastParty != getOtherTeam().getParty())) {
            final List<UCReward> rewards = baseArena.getRewards();
            double modifier = 1;
            switch (consecutiveWins) {
                case 1: {
                    modifier = 1.0;
                    break;
                }
                case 2: {
                    modifier = 1.06;
                    break;
                }
                case 3: {
                    modifier = 1.12;
                    break;
                }
                case 4: {
                    modifier = 1.18;
                    break;
                }
                case 5: {
                    modifier = 1.25;
                    break;
                }
                case 6: {
                    modifier = 1.27;
                    break;
                }
                case 7: {
                    modifier = 1.3;
                    break;
                }
                case 8: {
                    modifier = 1.32;
                    break;
                }
                case 9: {
                    modifier = 1.35;
                    break;
                }
                case 10: {
                    modifier = 1.37;
                    break;
                }
                default: {
                    if (consecutiveWins > 10) {
                        modifier = 1.4;
                    }
                    break;
                }
            }

            if ((rewards == null) || rewards.isEmpty()) {
                return;
            }

            for (Player member : fighters) {
                for (UCReward reward : rewards) {
                    if (reward.id() == -100) {
                        long amount = reward.allowMidifier() ? (long) (reward.amount() * modifier) : reward.amount();
                        if ((PcCafePoints.of(member) + amount)
                                > GameSettings.PC_CAFE.get().mostPoints()) {
                            amount = GameSettings.PC_CAFE.get().mostPoints() - PcCafePoints.of(member);
                        }

                        final MessageShownBuilder sm =
                                MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_PC_CAFE_POINTS);
                        sm.number((int) amount);
                        member.tell(sm.build());
                        PcCafePoints.set(member, (int) (PcCafePoints.of(member) + amount));
                        member.tell(new PcCafePointsShown(PcCafePoints.of(member), (int) amount, 1));
                    } else if (reward.id() == -200) {
                        if (member.getClan() != null) {
                            final long amount =
                                    reward.allowMidifier() ? (long) (reward.amount() * modifier) : reward.amount();
                            member.getClan().addReputationScore((int) amount);
                        }
                    } else if (reward.id() == -300) {
                        final long amount =
                                reward.allowMidifier() ? (long) (reward.amount() * modifier) : reward.amount();
                        Fame.set(member, (int) (Fame.of(member) + amount));
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_ACQUIRED_S1_REPUTATION);
                        sm.number((int) amount);
                        member.tell(sm.build());
                        member.updateUserInfo();
                    } else if (reward.id() > 0) {
                        final long amount =
                                reward.allowMidifier() ? (long) (reward.amount() * modifier) : reward.amount();
                        Items.grant(ItemProcessType.REWARD, member, reward.id(), amount, null);
                    }
                }
            }
        }
    }

    public void setStatus(byte status) {
        WorldPartition.assertOwner();
        this.status = status;

        if (this.status == WIN) {
            if (getIndex() == 0) {
                baseArena.broadcastToAll(MessageShown.of(MessageKey.THE_BLUE_TEAM_IS_VICTORIOUS));
            } else {
                baseArena.broadcastToAll(MessageShown.of(MessageKey.THE_RED_TEAM_IS_VICTORIOUS));
            }
        }

        switch (this.status) {
            case NOT_DECIDED: {
                break;
            }
            case WIN: {
                increaseConsecutiveWins();
                computeReward();
                deleteTower();
                break;
            }
            case FAIL: {
                deleteTower();
                break;
            }
        }
    }

    public UCTeam getOtherTeam() {
        WorldPartition.assertOwner();
        return baseArena.getTeam(getOtherTeamIndex());
    }

    public int getOtherTeamIndex() {
        WorldPartition.assertOwner();
        return index == 0 ? 1 : 0;
    }

    public void setParty(Party party) {
        WorldPartition.assertOwner();
        final Party oldParty = this.party;
        this.party = party;
        if (oldParty != null) {
            oldParty.setUCState(null);
        }

        if (this.party != null) {
            this.party.setUCState(this);
        }
    }
}
