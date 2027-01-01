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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.view.DuelEnded;
import app.l2nx.highfive.duel.view.DuelReady;
import app.l2nx.highfive.duel.view.DuelStarted;
import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.enums.player.DuelResult;
import app.l2nx.highfive.entity.actor.instance.OlympiadManager;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.Cooldowns;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.random.RandomGenerator;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class Duel {

    private static final MusicPlayed B04_S01 = new MusicPlayed("B04_S01");

    private static final int PARTY_DUEL_DURATION = 300;
    private static final int PLAYER_DUEL_DURATION = 120;

    private final int id;
    private Player playerA;
    private Player playerB;
    private final boolean partyDuel;
    private final long duelEndTime;
    private int surrenderRequest = 0;
    private int countdown = 5;
    private boolean finished = false;

    // Insertion order: conditions are restored in the order they were saved.
    private final Int2ObjectLinkedOpenHashMap<PlayerCondition> playerConditions = new Int2ObjectLinkedOpenHashMap<>();

    private int dueldInstanceId;

    // Everybody who waits for the start: who agreed, though some leave their party until then, and who joined since.
    private final Set<Player> waiting = new LinkedHashSet<>();

    // The last blow took their skills and their regeneration. A fallen member of the winners is a winner too.
    private final Set<Player> frozen = new ReferenceOpenHashSet<>();

    private boolean relationsDue;
    private final Party partyA;
    private final Party partyB;

    public Duel(Player playerA, Player playerB, int partyDuel, int duelId) {
        id = duelId;
        this.playerA = playerA;
        this.playerB = playerB;
        this.partyDuel = partyDuel == 1;
        partyA = this.partyDuel ? playerA.getParty() : null;
        partyB = this.partyDuel ? playerB.getParty() : null;
        gather();

        duelEndTime =
                ClockBridge.gameMillis() + ((this.partyDuel ? PARTY_DUEL_DURATION : PLAYER_DUEL_DURATION) * 1000L);

        if (this.partyDuel) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.IN_A_MOMENT_YOU_WILL_BE_TRANSPORTED_TO_THE_SITE_WHERE_THE_DUEL_WILL_TAKE_PLACE);
            broadcastToTeam1(sm.build());
            broadcastToTeam2(sm.build());
        }

        WorldPartition.loop().schedule(new ScheduleStartDuelTask(this), 3000, TimeUnit.MILLISECONDS);
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public Player getPlayerA() {
        WorldPartition.assertOwner();
        return playerA;
    }

    public Player getPlayerB() {
        WorldPartition.assertOwner();
        return playerB;
    }

    public boolean isPartyDuel() {
        WorldPartition.assertOwner();
        return partyDuel;
    }

    public void setFinished(boolean finished) {
        WorldPartition.assertOwner();
        this.finished = finished;
    }

    public int getDueldInstanceId() {
        WorldPartition.assertOwner();
        return dueldInstanceId;
    }

    @SingleWriter
    public static class PlayerCondition {
        private Player player;

        private double hp;
        private double mp;
        private double cp;
        private boolean paDuel;
        private int x;
        private int y;
        private int z;
        private int instanceId;
        // Skill compares by identity, so only a linked set keeps the removal order independent of the run.
        private ObjectLinkedOpenHashSet<Skill> debuffs;

        public PlayerCondition(Player player, boolean partyDuel) {
            if (player == null) {
                return;
            }

            this.player = player;
            hp = this.player.getCurrentHp();
            mp = this.player.getCurrentMp();
            cp = this.player.getCurrentCp();
            paDuel = partyDuel;
            if (paDuel) {
                x = this.player.getX();
                y = this.player.getY();
                z = this.player.getZ();
                instanceId = this.player.getInstanceId();
            }
        }

        public Player getPlayer() {
            WorldPartition.assertOwner();
            return player;
        }

        public void restoreCondition() {
            WorldPartition.assertOwner();
            if (player == null) {
                return;
            }

            Health.setHp(player, hp);
            Health.setMp(player, mp);
            Health.setCp(player, cp);

            if (paDuel) {
                teleportBack();
            }

            if (debuffs != null) {
                try (ScratchBuffers.Snapshot<Skill> removed = ScratchBuffers.snapshot(debuffs)) {
                    for (Skill skill : removed) {
                        if (skill != null) {
                            player.stopSkillEffects(SkillFinishType.REMOVED, skill.getId());
                        }
                    }
                }
            }
        }

        public void registerDebuff(Skill debuff) {
            WorldPartition.assertOwner();
            if (debuffs == null) {
                debuffs = new ObjectLinkedOpenHashSet<>();
            }

            debuffs.add(debuff);
        }

        public void teleportBack() {
            WorldPartition.assertOwner();
            if (paDuel) {
                player.teleToLocation(x, y, z, 0, instanceId);
            }
        }
    }

    private class ScheduleDuelTask implements Runnable {
        private final Duel duel;

        private ScheduleDuelTask(Duel duel) {
            this.duel = duel;
        }

        @Override
        public void run() {
            try {
                switch (duel.checkEndDuelCondition()) {
                    case CANCELED: {
                        // do not schedule duel end if it was interrupted
                        setFinished(true);
                        duel.endDuel(DuelResult.CANCELED);
                        break;
                    }
                    case CONTINUE: {
                        WorldPartition.loop().schedule(this, 1000, TimeUnit.MILLISECONDS);
                        break;
                    }
                    default: {
                        setFinished(true);
                        playKneelAnimation();
                        WorldPartition.loop()
                                .schedule(
                                        new ScheduleEndDuelTask(duel, duel.checkEndDuelCondition()),
                                        5000,
                                        TimeUnit.MILLISECONDS);
                        InstanceManager.getInstance().destroyInstance(duel.getDueldInstanceId());
                        break;
                    }
                }
            } catch (Exception e) {
                log.error("There has been a problem while runing a duel task!", e);
            }
        }
    }

    @Slf4j
    private static class ScheduleStartDuelTask implements Runnable {
        private final Duel duel;

        private ScheduleStartDuelTask(Duel duel) {
            this.duel = duel;
        }

        @Override
        public void run() {
            if (!duel.isReady()) {
                duel.callOff();
                return;
            }

            try {
                final int count = duel.countdown();
                if (count == 4) {
                    duel.savePlayerConditions();

                    duel.teleportPlayers();

                    // give players 20 seconds to complete teleport and get ready (its ought to be 30 on official..)
                    WorldPartition.loop().schedule(this, duel.isPartyDuel() ? 20000 : 1, TimeUnit.MILLISECONDS);
                } else if (count > 0) {
                    WorldPartition.loop().schedule(this, 1000, TimeUnit.MILLISECONDS);
                } else {
                    duel.startDuel();
                }
            } catch (Exception e) {
                log.error("Duel {} could not start", duel.getId(), e);
                duel.callOff();
            }
        }
    }

    @Slf4j
    private static class ScheduleEndDuelTask implements Runnable {
        private final Duel duel;
        private final DuelResult result;

        private ScheduleEndDuelTask(Duel duel, DuelResult result) {
            this.duel = duel;
            this.result = result;
        }

        @Override
        public void run() {
            try {
                duel.endDuel(result);
            } catch (Exception e) {
                log.error("There has been a problem while runing a duel end task!", e);
            }
        }
    }

    private void stopFighting() {
        if (partyDuel) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                partyA.collectMembers(members);
                for (Player temp : members) {
                    temp.abortCast();
                    temp.getAI().setIntentionActive();
                    temp.setTarget(null);
                    temp.tell(ActionCancelled.INSTANCE);
                    if (temp.hasSummon()
                            && (temp.getSummon() != null)
                            && !temp.getSummon().isDead()) {
                        temp.getSummon().abortCast();
                        temp.getSummon().getAI().setIntentionActive();
                        temp.getSummon().setTarget(null);
                        temp.getSummon().tell(ActionCancelled.INSTANCE);
                    }
                }
            }

            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                partyB.collectMembers(members);
                for (Player temp : members) {
                    temp.abortCast();
                    temp.getAI().setIntentionActive();
                    temp.setTarget(null);
                    temp.tell(ActionCancelled.INSTANCE);
                    if (temp.hasSummon()
                            && (temp.getSummon() != null)
                            && !temp.getSummon().isDead()) {
                        temp.getSummon().abortCast();
                        temp.getSummon().getAI().setIntentionActive();
                        temp.getSummon().setTarget(null);
                        temp.getSummon().tell(ActionCancelled.INSTANCE);
                    }
                }
            }
        } else {
            playerA.abortCast();
            playerB.abortCast();
            playerA.getAI().setIntentionActive();
            playerA.setTarget(null);
            playerB.getAI().setIntentionActive();
            playerB.setTarget(null);
            playerA.tell(ActionCancelled.INSTANCE);
            playerB.tell(ActionCancelled.INSTANCE);
            if (playerA.hasSummon()
                    && (playerA.getSummon() != null)
                    && !playerA.getSummon().isDead()) {
                playerA.getSummon().abortCast();
                playerA.getSummon().getAI().setIntentionActive();
                playerA.getSummon().setTarget(null);
                playerA.getSummon().tell(ActionCancelled.INSTANCE);
            }

            if (playerB.hasSummon()
                    && (playerB.getSummon() != null)
                    && !playerB.getSummon().isDead()) {
                playerB.getSummon().abortCast();
                playerB.getSummon().getAI().setIntentionActive();
                playerB.getSummon().setTarget(null);
                playerB.getSummon().tell(ActionCancelled.INSTANCE);
            }
        }
    }

    public boolean isDuelistInPvp(boolean sendMessage) {
        WorldPartition.assertOwner();
        if (partyDuel) {
            // Party duels take place in arenas - should be no other players there.
            return false;
        } else if ((PvpFlag.of(playerA) != 0) || (PvpFlag.of(playerB) != 0)) {
            if (sendMessage) {
                playerA.tell(ServerText.DUEL_CANCELLED_BY_PVP);
                playerB.tell(ServerText.DUEL_CANCELLED_BY_PVP);
            }

            return true;
        }

        return false;
    }

    /** Both parties are still the ones that agreed. */
    private boolean isReady() {
        return !partyDuel || ((playerA.getParty() == partyA) && (playerB.getParty() == partyB));
    }

    private void gather() {
        final List<Player> present = new ArrayList<>();
        if (partyDuel) {
            partyA.collectMembers(present);
            partyB.collectMembers(present);
        } else {
            present.add(playerA);
            present.add(playerB);
        }
        for (Player player : present) {
            if (waiting.add(player)) {
                Duels.agree(player);
            }
        }
    }

    /** Who fights whom has changed, for its own players only. They are told at the end of the pass, once for all of them. */
    public void tellRelations() {
        WorldPartition.assertOwner();
        if (!relationsDue) {
            relationsDue = true;
            WorldPartition.loop().defer(() -> relationsDue = false);
            RelationUpdates.changedAmong(waiting);
        }
    }

    private void callOff() {
        for (Player player : waiting) {
            // A start that failed half way has put some of them into the teams already.
            if (Duels.isInDuel(player)) {
                Teams.set(player, Team.NONE);
                player.broadcastUserInfo();
            }
            release(player);
            player.tell(ServerText.DUEL_CANCELLED);
        }
        if (dueldInstanceId != 0) {
            InstanceManager.getInstance().destroyInstance(dueldInstanceId);
        }
        DuelManager.getInstance().removeDuel(this);
    }

    private void letGo(Player player) {
        Duels.end(player, id);
        if (frozen.remove(player)) {
            Cooldowns.turnSkillsOn(player);
            player.getStatus().startHpMpRegeneration();
        }
    }

    /** The duel is over for this player, before its ordinary end. */
    private void dismiss(Player player) {
        letGo(player);
        Teams.set(player, Team.NONE);
        player.tell(new DuelEnded(partyDuel));
    }

    private void release(Player player) {
        letGo(player);
        final PlayerCondition condition = playerConditions.remove(player.getObjectId());
        // A player who has left the arena already stays in the new place.
        if ((condition != null) && (player.getInstanceId() == dueldInstanceId)) {
            condition.teleportBack();
        }
    }

    public void startDuel() {
        WorldPartition.assertOwner();
        if (Duels.isInDuel(playerA) || Duels.isInDuel(playerB)) {
            callOff();
            return;
        }

        gather();
        if (partyDuel) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                playerA.getParty().collectMembers(members);
                for (Player temp : members) {
                    Duels.begin(temp, id);
                    Teams.set(temp, Team.BLUE);
                    temp.broadcastUserInfo();
                    broadcastToTeam2(OpponentShown.of(temp));
                }
            }

            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                playerB.getParty().collectMembers(members);
                for (Player temp : members) {
                    Duels.begin(temp, id);
                    Teams.set(temp, Team.RED);
                    temp.broadcastUserInfo();
                    broadcastToTeam1(OpponentShown.of(temp));
                }
            }

            broadcastToTeam1(new DuelReady(true));
            broadcastToTeam2(new DuelReady(true));
            broadcastToTeam1(new DuelStarted(true));
            broadcastToTeam2(new DuelStarted(true));

            for (Door door : InstanceManager.getInstance()
                    .getInstance(getDueldInstanceId())
                    .getDoors()) {
                if ((door != null) && !door.isOpen()) {
                    Doors.open(door);
                }
            }
        } else {
            Duels.begin(playerA, id);
            Teams.set(playerA, Team.BLUE);
            Duels.begin(playerB, id);
            Teams.set(playerB, Team.RED);

            broadcastToTeam1(new DuelReady(false));
            broadcastToTeam2(new DuelReady(false));
            broadcastToTeam1(new DuelStarted(false));
            broadcastToTeam2(new DuelStarted(false));

            broadcastToTeam1(OpponentShown.of(playerB));
            broadcastToTeam2(OpponentShown.of(playerA));
            playerA.broadcastUserInfo();
            playerB.broadcastUserInfo();
        }

        // Who left the party since the agreement does not fight.
        waiting.stream().filter(player -> !Duels.isInDuel(player)).forEach(this::release);

        broadcastToTeam1(B04_S01);
        broadcastToTeam2(B04_S01);

        WorldPartition.loop().schedule(new ScheduleDuelTask(this), 1000, TimeUnit.MILLISECONDS);
    }

    public void savePlayerConditions() {
        WorldPartition.assertOwner();
        gather();
        if (partyDuel) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                playerA.getParty().collectMembers(members);
                for (Player player : members) {
                    playerConditions.put(player.getObjectId(), new PlayerCondition(player, partyDuel));
                }
            }

            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                playerB.getParty().collectMembers(members);
                for (Player player : members) {
                    playerConditions.put(player.getObjectId(), new PlayerCondition(player, partyDuel));
                }
            }
        } else {
            playerConditions.put(playerA.getObjectId(), new PlayerCondition(playerA, partyDuel));
            playerConditions.put(playerB.getObjectId(), new PlayerCondition(playerB, partyDuel));
        }
    }

    public void restorePlayerConditions(boolean abnormalDuelEnd) {
        WorldPartition.assertOwner();
        if (partyDuel) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                partyA.collectMembers(members);
                for (Player temp : members) {
                    letGo(temp);
                    Teams.set(temp, Team.NONE);
                    temp.broadcastUserInfo();
                }
            }

            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                partyB.collectMembers(members);
                for (Player temp : members) {
                    letGo(temp);
                    Teams.set(temp, Team.NONE);
                    temp.broadcastUserInfo();
                }
            }
        } else {
            letGo(playerA);
            Teams.set(playerA, Team.NONE);
            playerA.broadcastUserInfo();
            letGo(playerB);
            Teams.set(playerB, Team.NONE);
            playerB.broadcastUserInfo();
        }

        if (abnormalDuelEnd) {
            return;
        }

        try (ScratchBuffers.Snapshot<PlayerCondition> saved = ScratchBuffers.snapshot(playerConditions.values())) {
            for (PlayerCondition cond : saved) {
                cond.restoreCondition();
            }
        }
    }

    public int getRemainingTime() {
        WorldPartition.assertOwner();
        return (int) (duelEndTime - ClockBridge.gameMillis());
    }

    public void teleportPlayers() {
        WorldPartition.assertOwner();
        if (!partyDuel) {
            return;
        }

        dueldInstanceId = InstanceManager.getInstance()
                .createDynamicInstance(ClockBridge.random().nextInt(147, 151))
                .getId(); // Random Olympiad arena.
        final OlympiadStadiumZone zone = ZoneManager.getInstance()
                .getZone(
                        InstanceManager.getInstance().getInstance(dueldInstanceId).getNpcs().stream()
                                .findFirst()
                                .get(),
                        OlympiadStadiumZone.class);
        if (zone == null) {
            throw new RuntimeException("Unable to find a party duel arena!");
        }

        final List<Location> spawns = zone.getSpawns();

        for (Npc buffer :
                InstanceManager.getInstance().getInstance(getDueldInstanceId()).getNpcs()) {
            if ((buffer instanceof OlympiadManager) && buffer.isSpawned()) {
                buffer.decayMe();
            }
        }

        final RandomGenerator random = ClockBridge.random();
        final Location spawn1 = spawns.get(spawns.size() > 1 ? random.nextInt(spawns.size() / 2) : 0);
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            playerA.getParty().collectMembers(members);
            for (Player temp : members) {
                temp.teleToLocation(spawn1.getX(), spawn1.getY(), spawn1.getZ(), 0, dueldInstanceId, 0);
            }
        }

        final Location spawn2 = spawns.get(random.nextInt(spawns.size() / 2, spawns.size()));
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            playerB.getParty().collectMembers(members);
            for (Player temp : members) {
                temp.teleToLocation(spawn2.getX(), spawn2.getY(), spawn2.getZ(), 0, dueldInstanceId, 0);
            }
        }
    }

    public void broadcastToTeam1(ViewEvent event) {
        WorldPartition.assertOwner();
        if (playerA == null) {
            return;
        }

        if (partyDuel) {
            partyA.tell(event);
        } else {
            playerA.tell(event);
        }
    }

    public void broadcastToTeam2(ViewEvent event) {
        WorldPartition.assertOwner();
        if (playerB == null) {
            return;
        }

        if (partyDuel) {
            partyB.tell(event);
        } else {
            playerB.tell(event);
        }
    }

    public Player getLooser() {
        WorldPartition.assertOwner();
        if (!finished || (playerA == null) || (playerB == null)) {
            return null;
        }

        if (Duels.isWinner(playerA)) {
            return playerB;
        } else if (Duels.isWinner(playerB)) {
            return playerA;
        }

        return null;
    }

    public void playKneelAnimation() {
        WorldPartition.assertOwner();
        final Player looser = getLooser();
        if (looser == null) {
            return;
        }

        if (partyDuel) {
            try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                (looser == playerA ? partyA : partyB).collectMembers(members);
                for (Player temp : members) {
                    Replication.emit(temp, GestureShown.of(temp, 7));
                }
            }
        } else {
            Replication.emit(looser, GestureShown.of(looser, 7));
        }
    }

    public int countdown() {
        WorldPartition.assertOwner();
        countdown--;

        if (countdown > 3) {
            return countdown;
        }

        MessageShownBuilder sm = null;
        if (countdown > 0) {
            sm = MessageShown.builder(MessageKey.THE_DUEL_WILL_BEGIN_IN_S1_SECOND_S);
            sm.number(countdown);
        } else {
            sm = MessageShown.builder(MessageKey.LET_THE_DUEL_BEGIN);
        }

        broadcastToTeam1(sm.build());
        broadcastToTeam2(sm.build());

        return countdown;
    }

    public void endDuel(DuelResult result) {
        WorldPartition.assertOwner();
        if ((playerA == null) || (playerB == null)) {
            playerConditions.clear();
            DuelManager.getInstance().removeDuel(this);
            return;
        }

        MessageShownBuilder sm = null;
        switch (result) {
            case TEAM_1_WIN:
            case TEAM_2_SURRENDER: {
                restorePlayerConditions(false);
                sm = partyDuel
                        ? MessageShown.builder(MessageKey.C1_S_PARTY_HAS_WON_THE_DUEL)
                        : MessageShown.builder(MessageKey.C1_HAS_WON_THE_DUEL);
                sm.text(playerA.getName());

                broadcastToTeam1(sm.build());
                broadcastToTeam2(sm.build());
                break;
            }
            case TEAM_1_SURRENDER:
            case TEAM_2_WIN: {
                restorePlayerConditions(false);
                sm = partyDuel
                        ? MessageShown.builder(MessageKey.C1_S_PARTY_HAS_WON_THE_DUEL)
                        : MessageShown.builder(MessageKey.C1_HAS_WON_THE_DUEL);
                sm.text(playerB.getName());

                broadcastToTeam1(sm.build());
                broadcastToTeam2(sm.build());
                break;
            }
            case CANCELED: {
                stopFighting();

                restorePlayerConditions(true);

                // TODO: is there no other message for a canceled duel?
                sm = MessageShown.builder(MessageKey.THE_DUEL_HAS_ENDED_IN_A_TIE);
                broadcastToTeam1(sm.build());
                broadcastToTeam2(sm.build());
                break;
            }
            case TIMEOUT: {
                stopFighting();

                // hp,mp,cp seem to be restored in a timeout too...
                restorePlayerConditions(false);

                sm = MessageShown.builder(MessageKey.THE_DUEL_HAS_ENDED_IN_A_TIE);
                broadcastToTeam1(sm.build());
                broadcastToTeam2(sm.build());
                break;
            }
        }

        final DuelEnded duelEnd = new DuelEnded(partyDuel);
        broadcastToTeam1(duelEnd);
        broadcastToTeam2(duelEnd);

        playerConditions.clear();
        DuelManager.getInstance().removeDuel(this);
    }

    public DuelResult checkEndDuelCondition() {
        WorldPartition.assertOwner();
        if ((playerA == null) || (playerB == null)) {
            return DuelResult.CANCELED;
        }

        // Who goes offline in a party duel leaves the party too, and that has been judged then.
        if (!partyDuel && (!playerA.isOnline() || !playerB.isOnline())) {
            return DuelResult.CANCELED;
        }

        if (surrenderRequest != 0) {
            return surrenderRequest == 1 ? DuelResult.TEAM_1_SURRENDER : DuelResult.TEAM_2_SURRENDER;
        } else if (getRemainingTime() <= 0) {
            return DuelResult.TIMEOUT;
        } else if (Duels.isWinner(playerA)) {
            stopFighting();
            return DuelResult.TEAM_1_WIN;
        } else if (Duels.isWinner(playerB)) {
            stopFighting();
            return DuelResult.TEAM_2_WIN;
        } else if (!partyDuel) {
            if (Duels.isInterrupted(playerA) || Duels.isInterrupted(playerB)) {
                return DuelResult.CANCELED;
            }

            if (!playerA.isInsideRadius2D(playerB, 1600)) {
                return DuelResult.CANCELED;
            }

            if (isDuelistInPvp(true)) {
                return DuelResult.CANCELED;
            }

            if (playerA.isInsideZone(ZoneId.PEACE)
                    || playerB.isInsideZone(ZoneId.PEACE)
                    || playerA.isInsideZone(ZoneId.NO_PVP)
                    || playerB.isInsideZone(ZoneId.NO_PVP)
                    || playerA.isInsideZone(ZoneId.SIEGE)
                    || playerB.isInsideZone(ZoneId.SIEGE)
                    || playerA.isInsideZone(ZoneId.PVP)
                    || playerB.isInsideZone(ZoneId.PVP)) {
                return DuelResult.CANCELED;
            }
        }

        return DuelResult.CONTINUE;
    }

    private boolean isDecided() {
        return (surrenderRequest != 0) || finished || Duels.isWinner(playerA) || Duels.isWinner(playerB);
    }

    public void doSurrender(Player player) {
        WorldPartition.assertOwner();
        if (isDecided()) {
            return;
        }

        stopFighting();

        // TODO: Can every party member cancel a party duel? or only the party leaders?
        if (partyDuel) {
            if (playerA.getParty().containsPlayer(player)) {
                surrenderRequest = 1;
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerA.getParty().collectMembers(members);
                    for (Player temp : members) {
                        Duels.defeat(temp);
                    }
                }

                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerB.getParty().collectMembers(members);
                    for (Player temp : members) {
                        Duels.win(temp);
                    }
                }
            } else if (playerB.getParty().containsPlayer(player)) {
                surrenderRequest = 2;
                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerB.getParty().collectMembers(members);
                    for (Player temp : members) {
                        Duels.defeat(temp);
                    }
                }

                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    playerA.getParty().collectMembers(members);
                    for (Player temp : members) {
                        Duels.win(temp);
                    }
                }
            }
        } else if (player == playerA) {
            surrenderRequest = 1;
            Duels.defeat(playerA);
            Duels.win(playerB);
        } else if (player == playerB) {
            surrenderRequest = 2;
            Duels.defeat(playerB);
            Duels.win(playerA);
        }
    }

    public void onPlayerDefeat(Player player) {
        WorldPartition.assertOwner();
        frozen.add(player);
        Duels.defeat(player);

        if (partyDuel) {
            loseIfNobodyElseStands(player);
        } else {
            if ((player != playerA) && (player != playerB)) {
                log.warn("Error in onPlayerDefeat(): player is not part of this 1vs1 duel");
            }

            if (playerA == player) {
                Duels.win(playerB);
            } else {
                Duels.win(playerA);
            }
        }
    }

    private void loseIfNobodyElseStands(Player gone) {
        final Party party = gone.getParty();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player member : members) {
                if ((member != gone) && Duels.isInDuel(member) && !frozen.contains(member)) {
                    return;
                }
            }
        }

        try (ScratchBuffers.Snapshot<Player> winners = ScratchBuffers.empty()) {
            (party == partyA ? partyB : partyA).collectMembers(winners);
            for (Player winner : winners) {
                Duels.win(winner);
            }
        }
    }

    public void onLeavingParty(Player player) {
        WorldPartition.assertOwner();
        if (partyDuel && !isDecided()) {
            loseIfNobodyElseStands(player);
        }
    }

    /** A leader who leaves calls the duel off, unless the party has lost it already. */
    public void onRemoveFromParty(Player player) {
        WorldPartition.assertOwner();
        if (!partyDuel) {
            return;
        }

        if (((player == playerA) && !Duels.isWinner(playerB)) || ((player == playerB) && !Duels.isWinner(playerA))) {
            try (ScratchBuffers.Snapshot<PlayerCondition> saved = ScratchBuffers.snapshot(playerConditions.values())) {
                for (PlayerCondition cond : saved) {
                    cond.teleportBack();
                }
            }
            // Who joined a party after the conditions were saved has none, and fights all the same.
            for (Player duelist : waiting) {
                if (Duels.isInDuel(duelist) && (Duels.duelOf(duelist) == id)) {
                    dismiss(duelist);
                }
            }

            playerA = null;
            playerB = null;
        } else {
            final PlayerCondition cond = playerConditions.remove(player.getObjectId());
            if (cond != null) {
                cond.teleportBack();
            }

            dismiss(player);
        }
    }

    public void onBuff(Player player, Skill debuff) {
        WorldPartition.assertOwner();
        final PlayerCondition cond = playerConditions.get(player.getObjectId());
        if (cond != null) {
            cond.registerDebuff(debuff);
        }
    }
}
