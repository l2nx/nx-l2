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
package app.l2nx.highfive.scripts.conquerablehalls.BanditStronghold;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.SpecialSiegeGuardAI;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.zone.type.ResidenceHallTeleportZone;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * @author LordWinter
 */
@Slf4j
@SingleWriter
public class BanditStronghold extends ClanHallSiegeEngine {

    private static final int ROYAL_FLAG = 35422;
    private static final int FLAG_RED = 35423;

    private static final int ALLY_1 = 35428;
    private static final int ALLY_2 = 35429;
    private static final int ALLY_3 = 35430;
    private static final int ALLY_4 = 35431;
    private static final int ALLY_5 = 35432;

    private static final int TELEPORT_1 = 35560;

    private static final int MESSENGER = 35437;

    protected static final int[] OUTTER_DOORS_TO_OPEN = {22170001, 22170002};
    protected static final int[] INNER_DOORS_TO_OPEN = {22170003, 22170004};
    private static final Location[] FLAG_COORDS = {
        new Location(83699, -17468, -1774, 19048),
        new Location(82053, -17060, -1784, 5432),
        new Location(82142, -15528, -1799, 58792),
        new Location(83544, -15266, -1770, 44976),
        new Location(84609, -16041, -1769, 35816),
        new Location(81981, -15708, -1858, 60392),
        new Location(84375, -17060, -1860, 27712)
    };

    private static void checkTeleportTask(int residenceZoneId) {
        for (ResidenceHallTeleportZone zone : ZoneManager.getInstance().getAllZones(ResidenceHallTeleportZone.class)) {
            if ((zone.getResidenceId() == BANDIT_STRONGHOLD) && (zone.getResidenceZoneId() == residenceZoneId)) {
                zone.checkTeleportTask();
                return;
            }
        }
    }

    private static final int QUEST_REWARD = 5009;
    private static final int TARLK_AMULET = 4332;

    private static final Location CENTER = new Location(82882, -16280, -1894, 0);

    protected static final Map<Integer, ClanData> data = new HashMap<>();

    private Clan winner;

    private boolean firstPhase;

    public BanditStronghold() {
        super(BANDIT_STRONGHOLD);

        addStartNpc(MESSENGER);
        addFirstTalkId(MESSENGER);
        addTalkId(MESSENGER);

        for (int i = 0; i < 6; i++) {
            addFirstTalkId(TELEPORT_1 + i);
        }

        addKillId(ALLY_1);
        addKillId(ALLY_2);
        addKillId(ALLY_3);
        addKillId(ALLY_4);
        addKillId(ALLY_5);

        addSpawnId(ALLY_1);
        addSpawnId(ALLY_2);
        addSpawnId(ALLY_3);
        addSpawnId(ALLY_4);
        addSpawnId(ALLY_5);

        winner = ClanTable.getInstance().getClan(hall.getOwnerId());
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        WorldPartition.assertOwner();
        String htmltext = event;
        final Clan clan = player.getClan();

        if (event.startsWith("Register")) {
            if (!hall.isRegistering()) {
                if (hall.isInSiege()) {
                    htmltext = "35437-02.htm";
                } else {
                    sendRegistrationPageDate(player);
                    return null;
                }
            } else if ((clan == null) || !player.isClanLeader()) {
                htmltext = "35437-03.htm";
            } else if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
                player.tell(
                        MessageKey
                                .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
                return null;
            } else if (getAttackerCount() >= 5) {
                htmltext = "35437-04.htm";
            } else if (checkIsAttacker(clan)) {
                htmltext = "35437-05.htm";
            } else if (hall.getOwnerId() == clan.getId()) {
                htmltext = "35437-06.htm";
            } else {
                final String[] arg = event.split(" ");
                if (arg.length >= 2) {
                    if (arg[1].equals("wQuest")) {
                        if (Items.charge(ItemProcessType.QUEST, player, QUEST_REWARD, 1, player)) {
                            registerClan(clan);
                            htmltext = getFlagHtml(BanditStronghold.data.get(clan.getId()).flag);
                        } else {
                            htmltext = "35437-07.htm";
                        }
                    } else if (arg[1].equals("wFee") && canPayRegistration()) {
                        if (Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, 200000, player)) {
                            registerClan(clan);
                            htmltext = getFlagHtml(BanditStronghold.data.get(clan.getId()).flag);
                        } else {
                            htmltext = "35437-08.htm";
                        }
                    }
                }
            }
        } else if (event.startsWith("Select_NPC")) {
            if (!player.isClanLeader()) {
                htmltext = "35437-09.htm";
            } else if (!BanditStronghold.data.containsKey(clan.getId())) {
                htmltext = "35437-10.htm";
            } else {
                final String[] var = event.split(" ");
                if (var.length >= 2) {
                    int id = 0;
                    try {
                        id = Integer.parseInt(var[1]);
                    } catch (Exception e) {
                        log.warn(
                                "{}->select_clan_npc->Wrong mahum warrior id: {}",
                                getClass().getSimpleName(),
                                var[1]);
                    }

                    if ((id > 0) && ((htmltext = getAllyHtml(id)) != null)) {
                        BanditStronghold.data.get(clan.getId()).npc = id;
                    }
                } else {
                    log.warn("Siege: Not enough parameters to save clan npc for clan: {}", clan.getName());
                }
            }
        } else if (event.startsWith("View")) {
            ClanData cd = null;
            if (clan == null) {
                htmltext = "35437-10.htm";
            } else if ((cd = BanditStronghold.data.get(clan.getId())) == null) {
                htmltext = "35437-03.htm";
            } else if (cd.npc == 0) {
                htmltext = "35437-11.htm";
            } else {
                htmltext = getAllyHtml(cd.npc);
            }
        } else if (event.startsWith("RegisterMember")) {
            if (clan == null) {
                htmltext = "35437-10.htm";
            } else if (!hall.isRegistering()) {
                htmltext = "35437-02.htm";
            } else if (!BanditStronghold.data.containsKey(clan.getId())) {
                htmltext = "35437-03.htm";
            } else if (BanditStronghold.data.get(clan.getId()).players.size() >= 18) {
                htmltext = "35437-12.htm";
            } else {
                final ClanData data = BanditStronghold.data.get(clan.getId());
                if (!data.players.contains(player.getObjectId())) {
                    data.players.add(player.getObjectId());
                }

                if (data.npc == 0) {
                    htmltext = "35437-11.htm";
                } else {
                    htmltext = "35437-05.htm";
                }
            }
        } else if (event.startsWith("Attackers")) {
            if (hall.isRegistering()) {
                sendRegistrationPageDate(player);
                return null;
            }

            htmltext = HtmCache.getInstance()
                    .getHtm(player, "data/scripts/conquerablehalls/BanditStronghold/35437-13.htm");
            int i = 1;
            for (Entry<Integer, ClanData> clanData : BanditStronghold.data.entrySet()) {
                final Clan attacker = ClanTable.getInstance().getClan(clanData.getKey());
                if (attacker == null) {
                    continue;
                }

                htmltext = htmltext.replaceAll("%clan" + i + "%", clan.getName());
                htmltext = htmltext.replaceAll(
                        "%clanMem" + i + "%",
                        String.valueOf(clanData.getValue().players.size()));
                i++;
            }

            if (BanditStronghold.data.size() < 5) {
                for (int c = i; c < 5; c++) {
                    htmltext = htmltext.replaceAll("%clan" + c + "%", "Empty pos.");
                    htmltext = htmltext.replaceAll("%clanMem" + c + "%", String.valueOf(0));
                }
            }
        } else if (event.startsWith("CheckQuest")) {
            if ((clan == null) || (clan.getLevel() < 4)) {
                htmltext = "35437-22.htm";
            } else if (!player.isClanLeader()) {
                htmltext = "35437-23.htm";
            } else if ((clan.getHideoutId() > 0) || (clan.getFortId() > 0) || (clan.getCastleId() > 0)) {
                htmltext = "35437-24.htm";
            } else if (!hall.isWaitingBattle()) {
                sendRegistrationPageDate(player);
                return null;
            } else if (player.getInventory().getItemByItemId(QUEST_REWARD) != null) {
                htmltext = "35437-25.htm";
            } else {
                if (player.getInventory().getInventoryItemCount(TARLK_AMULET, -1) >= 30) {
                    htmltext = "35437-21a.htm";
                } else {
                    htmltext = "35437-21.htm";
                }
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        WorldPartition.assertOwner();
        if (npc.getId() == MESSENGER) {
            if (!checkIsAttacker(player.getClan())) {
                final Clan clan = ClanTable.getInstance().getClan(hall.getOwnerId());
                final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                html.setFile(player, "data/scripts/conquerablehalls/BanditStronghold/35437-00.htm");
                html.replace("%clanName%", clan == null ? "no owner" : clan.getName());
                player.showHtml(html);
            } else {
                return "35437-01.htm";
            }
        } else {
            final int index = npc.getId() - TELEPORT_1;
            if ((index == 0) && firstPhase) {
                return "35560-00.htm";
            }

            checkTeleportTask(index);
            return "35560-01.htm";
        }

        return "";
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        WorldPartition.assertOwner();
        if (hall.isInSiege()) {
            final int npcId = npc.getId();
            try (Snapshot<Integer> clanIds = ScratchBuffers.snapshot(BanditStronghold.data.keySet())) {
                for (int clanId : clanIds) {
                    final ClanData clan = BanditStronghold.data.get(clanId);
                    if ((clan != null) && (clan.npc == npcId)) {
                        removeParticipant(clanId, true);
                    }
                }
            }

            goOnWithTheRest();
        }
    }

    /** A clan is out: the last one wins, and the last challenger meets the owner. */
    private void goOnWithTheRest() {
        final List<Integer> clanIds = new ArrayList<>(BanditStronghold.data.keySet());
        if (clanIds.isEmpty()) {
            return;
        }

        if (firstPhase) {
            if (((clanIds.size() == 1) && (hall.getOwnerId() <= 0))
                    || (BanditStronghold.data.get(clanIds.get(0)).npc == 0)) {
                missionAccomplished = true;
                cancelSiegeTask();
                endSiege();
            } else if ((BanditStronghold.data.size() == 2) && (hall.getOwnerId() > 0)) {
                cancelSiegeTask();
                firstPhase = false;
                hall.getSiegeZone().setActive(false);
                for (int doorId : INNER_DOORS_TO_OPEN) {
                    hall.openCloseDoor(doorId, true);
                }

                try (Snapshot<ClanData> clans = ScratchBuffers.snapshot(BanditStronghold.data.values())) {
                    for (ClanData data : clans) {
                        doUnSpawns(data);
                    }
                }

                WorldPartition.loop()
                        .schedule(
                                () -> {
                                    for (int doorId : INNER_DOORS_TO_OPEN) {
                                        hall.openCloseDoor(doorId, false);
                                    }

                                    // Without a fight the war can end between the phases: a clan is dissolved.
                                    if (!hall.isInSiege()) {
                                        return;
                                    }

                                    try (Snapshot<Integer> clanIdsToSpawn =
                                            ScratchBuffers.snapshot(BanditStronghold.data.keySet())) {
                                        for (int clanId : clanIdsToSpawn) {
                                            final ClanData clanData = BanditStronghold.data.get(clanId);
                                            if (clanData != null) {
                                                doSpawns(clanId, clanData);
                                            }
                                        }
                                    }

                                    hall.getSiegeZone().setActive(true);
                                },
                                300000,
                                TimeUnit.MILLISECONDS);
            }
        } else {
            missionAccomplished = true;
            winner = ClanTable.getInstance().getClan(clanIds.get(0));
            removeParticipant(clanIds.get(0), false);
            endSiege();
        }
    }

    @Override
    public void onSpawn(Npc npc) {
        WorldPartition.assertOwner();
        npc.getAI().setIntentionMoveTo(CENTER);
    }

    @Override
    public void prepareOwner() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            registerClan(ClanTable.getInstance().getClan(hall.getOwnerId()));
        }

        hall.banishForeigners();
        final MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_REGISTRATION_TERM_FOR_S1_HAS_ENDED);
        msg.text(ClanHallTable.getInstance().getClanHallById(hall.getId()).getName());
        World.broadcastToAllOnlinePlayers(msg.build());
        hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);

        scheduleSiegeStart(3600000);
    }

    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        if (getAttackerCount() < 2) {
            onSiegeEnds();
            clearAttackers();
            hall.updateNextSiege();
            scheduleNextSiege();
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.THE_SIEGE_OF_S1_HAS_BEEN_CANCELED_DUE_TO_LACK_OF_INTEREST);
            sm.text(ClanHallTable.getInstance().getClanHallById(hall.getId()).getName());
            World.broadcastToAllOnlinePlayers(sm.build());
            return;
        }

        for (int door : OUTTER_DOORS_TO_OPEN) {
            hall.openCloseDoor(door, true);
        }

        if (hall.getOwnerId() > 0) {
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            final Location loc = hall.getZone().getSpawns().get(0);
            try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
                owner.collectMembers(members);
                for (ClanMember member : members) {
                    if (member != null) {
                        final Player player = member.getPlayer();
                        if ((player != null) && player.isOnline()) {
                            player.teleToLocation(loc, false);
                        }
                    }
                }
            }
        }

        WorldPartition.loop()
                .schedule(
                        () -> {
                            for (int door : OUTTER_DOORS_TO_OPEN) {
                                hall.openCloseDoor(door, false);
                            }

                            hall.getZone().banishNonSiegeParticipants();

                            startSiege();
                        },
                        300000,
                        TimeUnit.MILLISECONDS);
    }

    @Override
    protected void onSiegeStarts() {
        try (Snapshot<Integer> clanIds = ScratchBuffers.snapshot(BanditStronghold.data.keySet())) {
            for (int clanId : clanIds) {
                try {
                    final ClanData clanData = BanditStronghold.data.get(clanId);
                    if (clanData != null) {
                        doSpawns(clanId, clanData);
                        fillPlayerList(clanData);
                    }
                } catch (Exception e) {
                    endSiege();
                    log.warn("Problems in siege initialization! {}", e.getMessage());
                }
            }
        }
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            final Clan clan = ClanTable.getInstance().getClan(hall.getOwnerId());
            clan.setHideoutId(0);
            hall.free();
        }

        super.endSiege();
    }

    @Override
    protected void onSiegeEnds() {
        if (!data.isEmpty()) {
            try (Snapshot<Integer> clanIds = ScratchBuffers.snapshot(data.keySet())) {
                for (int clanId : clanIds) {
                    removeParticipant(clanId, hall.getOwnerId() != clanId);
                }
            }
        }
    }

    @Override
    public Location getInnerSpawnLoc(Player player) {
        WorldPartition.assertOwner();
        Location loc = null;
        if (player.getId() == hall.getOwnerId()) {
            loc = hall.getZone().getSpawns().get(0);
        } else {
            final ClanData cd = data.get(player.getId());
            if (cd != null) {
                final int index = cd.flag - FLAG_RED;
                if ((index >= 0) && (index <= 4)) {
                    loc = hall.getZone().getChallengerSpawns().get(index);
                } else {
                    throw new ArrayIndexOutOfBoundsException();
                }
            }
        }

        return loc;
    }

    @Override
    public boolean canPlantFlag() {
        WorldPartition.assertOwner();
        return false;
    }

    @Override
    public boolean doorIsAutoAttackable() {
        WorldPartition.assertOwner();
        return false;
    }

    void doSpawns(int clanId, ClanData data) {
        try {
            final NpcTemplate mahumTemplate = NpcData.getInstance().getTemplate(data.npc);
            final NpcTemplate flagTemplate = NpcData.getInstance().getTemplate(data.flag);
            if (flagTemplate == null) {
                log.warn("Flag NpcTemplate[{}] does not exist!", data.flag);
                throw new NullPointerException();
            } else if (mahumTemplate == null) {
                log.warn("Ally NpcTemplate[{}] does not exist!", data.npc);
                throw new NullPointerException();
            }

            final int index;
            if (clanId == hall.getOwnerId()) {
                index = 5;
            } else {
                index = firstPhase ? data.flag - FLAG_RED : 6;
            }

            final Location loc = FLAG_COORDS[index];

            data.flagInstance = addSpawn(flagTemplate.getId(), loc);
            data.flagInstance.getSpawn().setRespawnDelay(10000);
            data.flagInstance.getSpawn().startRespawn();

            data.warrior = addSpawn(mahumTemplate.getId(), loc);
            data.warrior.getSpawn().setRespawnDelay(10000);
            data.warrior.getSpawn().startRespawn();

            ((SpecialSiegeGuardAI) data.warrior.getSpawn().getLastSpawn().getAI())
                    .getAlly()
                    .addAll(data.players);
        } catch (Exception e) {
            log.warn("Could not make clan spawns: {}", e.getMessage());
        }
    }

    private void fillPlayerList(ClanData data) {
        for (int objId : data.players) {
            final Player player = World.getPlayer(objId);
            if (player != null) {
                data.playersInstance.add(player);
            }
        }
    }

    private void registerClan(Clan clan) {
        final int clanId = clan.getId();
        final SiegeClan sc = new SiegeClan(clanId, SiegeClanType.ATTACKER);
        addAttacker(sc);

        final ClanData data = new ClanData();
        data.flag = clanId == hall.getOwnerId() ? ROYAL_FLAG : freeFlag();
        data.players.add(clan.getLeaderId());
        BanditStronghold.data.put(clanId, data);
    }

    @Override
    public void removeAttacker(int clanId) {
        WorldPartition.assertOwner();
        super.removeAttacker(clanId);
        final boolean fights = hall.isInSiege() && data.containsKey(clanId);
        removeParticipant(clanId, fights);
        if (fights) {
            goOnWithTheRest();
        }
    }

    @Override
    public void clearAttackers() {
        WorldPartition.assertOwner();
        super.clearAttackers();
        data.clear();
    }

    /** Not by the number of clans: one that was dissolved leaves a gap, and two clans cannot share a flag. */
    private static int freeFlag() {
        final Set<Integer> taken =
                BanditStronghold.data.values().stream().map(clan -> clan.flag).collect(Collectors.toSet());
        int flag = FLAG_RED;
        while (taken.contains(flag)) {
            flag++;
        }
        return flag;
    }

    private void doUnSpawns(ClanData data) {
        if (data.flagInstance != null) {
            data.flagInstance.getSpawn().stopRespawn();
            data.flagInstance.getSpawn().getLastSpawn().deleteMe();
        }

        if (data.warrior != null) {
            data.warrior.getSpawn().stopRespawn();
            data.warrior.getSpawn().getLastSpawn().deleteMe();
        }
    }

    private void removeParticipant(int clanId, boolean teleport) {
        final ClanData dat = data.remove(clanId);
        if (dat != null) {
            if (dat.flagInstance != null) {
                dat.flagInstance.getSpawn().stopRespawn();
                if (dat.flagInstance.getSpawn().getLastSpawn() != null) {
                    dat.flagInstance.getSpawn().getLastSpawn().deleteMe();
                }
            }

            if (dat.warrior != null) {
                dat.warrior.getSpawn().stopRespawn();
                if (dat.warrior.getSpawn().getLastSpawn() != null) {
                    dat.warrior.getSpawn().getLastSpawn().deleteMe();
                }
            }

            dat.players.clear();

            if (teleport) {
                for (Player player : dat.playersInstance) {
                    if (player != null) {
                        player.teleToLocation(TeleportWhereType.TOWN);
                    }
                }
            }

            dat.playersInstance.clear();
        }
    }

    public boolean canPayRegistration() {
        WorldPartition.assertOwner();
        return true;
    }

    private void sendRegistrationPageDate(Player player) {
        final HtmlDialog msg = new HtmlDialog(5);
        msg.setFile(player, "data/scripts/conquerablehalls/BanditStronghold/35437-14.htm");
        msg.replace("%nextSiege%", hall.getSiegeDate().getTime().toString());
        player.showHtml(msg);
    }

    public String getFlagHtml(int flag) {
        WorldPartition.assertOwner();
        String result = "35437-14a.htm";
        switch (flag) {
            case 35423: {
                result = "35437-15.htm";
                break;
            }
            case 35424: {
                result = "35437-16.htm";
                break;
            }
            case 35425: {
                result = "35437-17.htm";
                break;
            }
            case 35426: {
                result = "35437-18.htm";
                break;
            }
            case 35427: {
                result = "35437-19.htm";
                break;
            }
        }

        return result;
    }

    public String getAllyHtml(int ally) {
        WorldPartition.assertOwner();
        String result = null;
        switch (ally) {
            case 35428: {
                result = "35437-15a.htm";
                break;
            }
            case 35429: {
                result = "35437-16a.htm";
                break;
            }
            case 35430: {
                result = "35437-17a.htm";
                break;
            }
            case 35431: {
                result = "35437-18a.htm";
                break;
            }
            case 35432: {
                result = "35437-19a.htm";
                break;
            }
        }

        return result;
    }

    @Override
    public void loadAttackers() {
        WorldPartition.assertOwner();
        for (FlagWarAttacker attacker : CHSiegeManager.getInstance().findFlagWarAttackers(hall.getId())) {
            final int clanId = IdManager.getInstance().handleOf(attacker.id().clanId());
            if (ClanTable.getInstance().getClan(clanId) == null) {
                log.warn("Loaded an unexistent clan as attacker! Clan Id: {}", clanId);
                continue;
            }

            final SiegeClan sc = new SiegeClan(clanId, SiegeClanType.ATTACKER);
            addAttacker(sc);

            final ClanData data = new ClanData();
            data.flag = attacker.flagNpcId();
            data.npc = attacker.allyNpcId() == null ? 0 : attacker.allyNpcId();
            BanditStronghold.data.put(clanId, data);

            data.players.addAll(CHSiegeManager.getInstance().findFlagWarMembers(hall.getId(), clanId));
        }
    }

    @Override
    public List<FlagWarAttacker> flagWarAttackerRows() {
        WorldPartition.assertOwner();
        final List<FlagWarAttacker> rows = new ArrayList<>(data.size());
        data.forEach((clanId, clanData) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .ifPresent(id -> rows.add(FlagWarAttacker.builder()
                        .id(new FlagWarAttacker.Key(hall.getId(), id))
                        .flagNpcId(clanData.flag)
                        .allyNpcId(clanData.npc == 0 ? null : clanData.npc)
                        .build())));
        return rows;
    }

    @Override
    public List<FlagWarAttackerMember> flagWarMemberRows() {
        WorldPartition.assertOwner();
        final List<FlagWarAttackerMember> rows = new ArrayList<>();
        data.forEach((clanId, clanData) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .ifPresent(id -> clanData.players.forEach(objectId -> IdManager.getInstance()
                        .findId(objectId)
                        .ifPresent(characterId -> rows.add(new FlagWarAttackerMember(
                                new FlagWarAttackerMember.Key(hall.getId(), id, characterId)))))));
        return rows;
    }

    protected class ClanData {
        int flag = 0;
        int npc = 0;
        ArrayList<Integer> players = new ArrayList<>(18);
        ArrayList<Player> playersInstance = new ArrayList<>(18);
        Npc warrior = null;
        Npc flagInstance = null;
    }

    @Override
    public Clan getWinner() {
        WorldPartition.assertOwner();
        return winner;
    }

    public static void main(String[] args) {
        WorldPartition.assertOwner();
        new BanditStronghold();
    }
}
