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
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.type.ResidenceHallTeleportZone;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeEngine;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegeStatus;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.model.FlagWarAttacker;
import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * The siege of a clan hall in which every clan has a flag and a warrior beside it, and is out when its warrior dies. The
 * challengers fight each other first, the last of them meets the owner. In a hall without an owner the last one gets it.
 *
 * @author LordWinter
 */
@Slf4j
@SingleWriter
public abstract class FlagWar extends ClanHallSiegeEngine {
    static final int MOST_CHALLENGERS = 5;

    private static final int MOST_MEMBERS = 18;
    private static final int LEAST_CLAN_LEVEL = 4;
    private static final int FEE = 200_000;
    private static final long GATHERING_MS = Duration.ofMinutes(5).toMillis();

    /** Two times to gather, the war of the challengers and that with the owner. */
    private static final Duration LEAST_TIME_TO_GO_ON = Duration.ofMinutes(20);

    private final FlagWarHall war;
    /** By the handle of the clan. */
    private final Map<Integer, Participant> participants = new LinkedHashMap<>();

    private Clan winner;
    private boolean firstPhase;

    protected FlagWar(FlagWarHall war) {
        super(war.hallId());
        this.war = war;
        addStartNpc(war.messenger());
        addFirstTalkId(war.messenger());
        addTalkId(war.messenger());
        for (int i = 0; i <= MOST_CHALLENGERS; i++) {
            addFirstTalkId(war.firstTeleporter() + i);
        }
        for (int i = 0; i < MOST_CHALLENGERS; i++) {
            addKillId(war.firstWarrior() + i);
            addSpawnId(war.firstWarrior() + i);
        }
    }

    private static final class Participant {
        private int flag;
        /** The kind its leader has chosen, 0 before that. */
        private int warrior;

        private final Set<Integer> members = new LinkedHashSet<>();
        private Npc plantedFlag;
        private Npc fighter;

        private void leaveTheField() {
            if (plantedFlag != null) {
                plantedFlag.deleteMe();
                plantedFlag = null;
            }
            if (fighter != null) {
                fighter.deleteMe();
                fighter = null;
            }
        }
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        WorldPartition.assertOwner();
        final String[] words = event.split(" ");
        return switch (words[0]) {
            case "Register" -> words.length < 2 ? event : register(player, words[1]);
            case "RegisterMember" -> registerMember(player);
            case "Select_NPC" -> words.length < 2 ? event : chooseWarrior(player, words[1]);
            case "View" -> warriorOf(player);
            case "Attackers" -> listOfChallengers(player);
            case "CheckQuest" -> certificatePage(player);
            default -> event;
        };
    }

    private String register(Player player, String payment) {
        final Clan clan = player.getClan();
        if (!hall.isRegistering()) {
            return hall.isInSiege() ? page("02") : showDateOfTheNextSiege(player);
        }
        if ((clan == null) || !player.isClanLeader()) {
            return page("03");
        }
        if (clan.getDissolvingExpiryTime() > ClockBridge.wallMillis()) {
            player.tell(
                    MessageKey
                            .YOUR_CLAN_MAY_NOT_REGISTER_TO_PARTICIPATE_IN_A_SIEGE_WHILE_UNDER_A_GRACE_PERIOD_OF_THE_CLAN_S_DISSOLUTION);
            return null;
        }
        if (hall.getOwnerId() == clan.getId()) {
            return page("06");
        }
        if (checkIsAttacker(clan)) {
            return page("05");
        }
        if (ownsAResidence(clan)) {
            return page("25");
        }
        if (getAttackerCount() >= MOST_CHALLENGERS) {
            return page("04");
        }
        final boolean withCertificate = payment.equals("wQuest");
        if (!WorldPartition.writeBehind().move(() -> payAndRegister(player, clan, withCertificate))) {
            return page(withCertificate ? "07" : "08");
        }
        return page(String.valueOf(16 + participants.get(clan.getId()).flag - war.firstFlag()));
    }

    private static boolean ownsAResidence(Clan clan) {
        return (clan.getHideoutId() > 0) || (clan.getFortId() > 0) || (clan.getCastleId() > 0);
    }

    private boolean payAndRegister(Player leader, Clan clan, boolean withCertificate) {
        final boolean paid = withCertificate
                ? Items.charge(ItemProcessType.QUEST, leader, war.certificate(), 1, leader)
                : Items.charge(ItemProcessType.FEE, leader, Inventory.ADENA_ID, FEE, leader);
        if (paid) {
            registerClan(clan);
            WorldPartition.writeBehind().join(hall.getPersistentId());
        }
        return paid;
    }

    private String registerMember(Player player) {
        final Clan clan = player.getClan();
        final Participant participant = clan == null ? null : participants.get(clan.getId());
        if (clan == null) {
            return page("10");
        }
        if (!hall.isRegistering()) {
            return page("02");
        }
        if (participant == null) {
            return page("03");
        }
        if (!participant.members.contains(player.getObjectId()) && (participant.members.size() >= MOST_MEMBERS)) {
            return page("12");
        }
        participant.members.add(player.getObjectId());
        return page(participant.warrior == 0 ? "11" : "13");
    }

    private String chooseWarrior(Player player, String kind) {
        final Clan clan = player.getClan();
        if ((clan == null) || !player.isClanLeader()) {
            return page("09");
        }
        final Participant participant = participants.get(clan.getId());
        if (participant == null) {
            return page("10");
        }
        for (int i = 0; i < MOST_CHALLENGERS; i++) {
            if (String.valueOf(war.firstWarrior() + i).equals(kind)) {
                participant.warrior = war.firstWarrior() + i;
                return pageOf(participant.warrior);
            }
        }
        return null;
    }

    private String warriorOf(Player player) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return page("10");
        }
        final Participant participant = participants.get(clan.getId());
        if (participant == null) {
            return page("03");
        }
        return participant.warrior == 0 ? page("11") : pageOf(participant.warrior);
    }

    private String listOfChallengers(Player player) {
        if (hall.isRegistering()) {
            return showDateOfTheNextSiege(player);
        }
        String page = HtmCache.getInstance().getHtm(player, folder() + page("14"));
        final List<Integer> clanIds = List.copyOf(participants.keySet());
        for (int i = 0; i < MOST_CHALLENGERS; i++) {
            final Clan clan = i < clanIds.size() ? ClanTable.getInstance().getClan(clanIds.get(i)) : null;
            page = page.replace("%clan" + (i + 1) + "%", clan == null ? "Empty pos." : clan.getName())
                    .replace(
                            "%clanMem" + (i + 1) + "%",
                            clan == null
                                    ? "0"
                                    : String.valueOf(participants
                                            .get(clan.getId())
                                            .members
                                            .size()));
        }
        return page;
    }

    private String certificatePage(Player player) {
        final Clan clan = player.getClan();
        if ((clan == null) || (clan.getLevel() < LEAST_CLAN_LEVEL)) {
            return page("23");
        }
        if (!player.isClanLeader()) {
            return page("24");
        }
        if (ownsAResidence(clan)) {
            return page("25");
        }
        if (!hall.isWaitingBattle()) {
            return showDateOfTheNextSiege(player);
        }
        if (player.getInventory().getItemByItemId(war.certificate()) != null) {
            return page("26");
        }
        return page(player.getInventory().getInventoryItemCount(war.proof(), -1) >= war.proofsNeeded() ? "22a" : "22");
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        WorldPartition.assertOwner();
        if (npc.getId() == war.messenger()) {
            if (checkIsAttacker(player.getClan())) {
                return page("01");
            }
            final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
            final HtmlDialog html = new HtmlDialog(npc.getObjectId());
            html.setFile(player, folder() + page("00"));
            html.replace("%clanName%", owner == null ? "no owner" : owner.getName());
            player.showHtml(html);
            return "";
        }

        final int camp = npc.getId() - war.firstTeleporter();
        if ((camp == 0) && firstPhase) {
            return war.firstTeleporter() + "-00.htm";
        }
        for (ResidenceHallTeleportZone zone : ZoneManager.getInstance().getAllZones(ResidenceHallTeleportZone.class)) {
            if ((zone.getResidenceId() == war.hallId()) && (zone.getResidenceZoneId() == camp)) {
                zone.checkTeleportTask();
                break;
            }
        }
        return war.firstTeleporter() + "-01.htm";
    }

    private String page(String number) {
        return war.messenger() + "-" + number + ".htm";
    }

    private String pageOf(int warrior) {
        return page(16 + warrior - war.firstWarrior() + "a");
    }

    private String folder() {
        return "data/scripts/conquerablehalls/" + getClass().getSimpleName() + "/";
    }

    private String showDateOfTheNextSiege(Player player) {
        final HtmlDialog window = new HtmlDialog(5);
        window.setFile(player, folder() + page("15"));
        window.replace("%nextSiege%", hall.getSiegeDate().getTime().toString());
        player.showHtml(window);
        return null;
    }

    /** It keeps the hall until the war is over, and is not one of the five challengers. */
    @Override
    public void enlistOwner() {
        WorldPartition.assertOwner();
        final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
        if (owner != null) {
            registerClan(owner);
        }
    }

    @Override
    protected Duration leastTimeToGoOn() {
        return LEAST_TIME_TO_GO_ON;
    }

    /** Of the clans that are not out yet, the owner with them. */
    @Override
    protected void beginAnew() {
        enlistOwner();
        hall.updateSiegeStatus(SiegeStatus.WAITING_BATTLE);
        startSiege();
    }

    /** The gates are open for a while, then the war begins. */
    @Override
    public void startSiege() {
        WorldPartition.assertOwner();
        if (hall.isInSiege()) {
            return;
        }
        // A game master may start it early, while its own hour is still to come.
        cancelSiegeTask();
        if (getAttackerCount() < 2) {
            cancelSiege();
            return;
        }

        openDoors(war.outerDoors(), true);
        final Clan owner = ClanTable.getInstance().getClan(hall.getOwnerId());
        if (owner != null) {
            final Location inside = hall.getZone().getSpawns().getFirst();
            for (Player member : owner.getOnlineMembers(0)) {
                member.teleToLocation(inside, false);
            }
        }
        WorldPartition.loop().schedule(this::beginTheWar, GATHERING_MS, TimeUnit.MILLISECONDS);
    }

    private void beginTheWar() {
        openDoors(war.outerDoors(), false);
        // A game master may have started the siege twice.
        if (hall.isInSiege()) {
            return;
        }
        // One of two clans may have been dissolved while the gates were open.
        if (getAttackerCount() < 2) {
            cancelSiege();
            return;
        }
        hall.getZone().banishNonParticipants(siege());
        MassWork.run(Kind.CROWD, () -> {
            if (!hall.isInSiege()) {
                super.startSiege();
            }
        });
    }

    @Override
    protected void onSiegeStarts() {
        firstPhase = participants.size() > (ownerTakesPart() ? 2 : 1);
        takeTheField();
    }

    /** The owner waits for the last of the challengers. */
    private void takeTheField() {
        participants.forEach((clanId, participant) -> {
            if (firstPhase && isOwner(participant)) {
                return;
            }
            participant.plantedFlag = addSpawn(participant.flag, placeOf(participant));
            participant.fighter =
                    addSpawn(participant.warrior == 0 ? war.firstWarrior() : participant.warrior, placeOf(participant));
            ((Defender) participant.fighter).serve(servedBy(clanId, participant));
        });
    }

    /** By its flag: a game master can take the hall from it before the war. */
    private boolean isOwner(Participant participant) {
        return participant.flag == war.flagOfTheOwner();
    }

    private boolean ownerTakesPart() {
        return participants.values().stream().anyMatch(this::isOwner);
    }

    private Location placeOf(Participant participant) {
        if (isOwner(participant)) {
            return war.placeOfTheOwner();
        }
        return firstPhase ? war.placesOfTheChallengers().get(participant.flag - war.firstFlag()) : war.placeOfTheLast();
    }

    /** The whole clan of the owner, whose members do not register, and of a challenger those who have. */
    private Collection<Integer> servedBy(int clanId, Participant participant) {
        if (!isOwner(participant)) {
            return participant.members;
        }
        final List<Integer> clan = new ArrayList<>();
        try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
            ClanTable.getInstance().getClan(clanId).collectMembers(members);
            for (ClanMember member : members) {
                clan.add(member.getObjectId());
            }
        }
        return clan;
    }

    @Override
    public void onSpawn(Npc npc) {
        WorldPartition.assertOwner();
        npc.getAI().setIntentionMoveTo(war.center());
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        WorldPartition.assertOwner();
        if (!hall.isInSiege()) {
            return;
        }
        // By the warrior itself: two clans may have chosen the same kind.
        participants.entrySet().stream()
                .filter(entry -> entry.getValue().fighter == npc)
                .findFirst()
                .ifPresent(entry -> {
                    sendAway(entry.getKey());
                    goOnWithTheRest();
                });
    }

    /** A clan is out: the last one wins, and the last challenger meets the owner. */
    private void goOnWithTheRest() {
        if (participants.size() == 1) {
            winner = ClanTable.getInstance()
                    .getClan(participants.keySet().iterator().next());
            missionAccomplished = true;
            cancelSiegeTask();
            endSiege();
        } else if (firstPhase && (participants.size() == 2) && ownerTakesPart()) {
            letTheLastTwoMeet();
        }
    }

    private void letTheLastTwoMeet() {
        firstPhase = false;
        hall.updateSiegeZone(false);
        openDoors(war.innerDoors(), true);
        participants.values().forEach(Participant::leaveTheField);
        WorldPartition.loop()
                .schedule(
                        () -> {
                            openDoors(war.innerDoors(), false);
                            // Without a fight the war can end between the phases: a clan is dissolved, or its time is
                            // over.
                            if (hall.isInSiege()) {
                                takeTheField();
                                hall.updateSiegeZone(true);
                            }
                        },
                        GATHERING_MS,
                        TimeUnit.MILLISECONDS);
    }

    @Override
    public void endSiege() {
        WorldPartition.assertOwner();
        if (hall.getOwnerId() > 0) {
            hall.free();
        }
        super.endSiege();
    }

    @Override
    protected void onSiegeEnds() {
        firstPhase = false;
        for (int clanId : List.copyOf(participants.keySet())) {
            if (clanId == hall.getOwnerId()) {
                participants.remove(clanId).leaveTheField();
            } else {
                sendAway(clanId);
            }
        }
    }

    /** Its flag, its warrior, and those of its members who are here. */
    private void sendAway(int clanId) {
        final Participant participant = participants.remove(clanId);
        participant.leaveTheField();
        for (int member : servedBy(clanId, participant)) {
            final Player player = World.getPlayer(member);
            if ((player != null) && hall.getSiegeZone().isInsideZone(player)) {
                player.teleToLocation(TeleportWhereType.TOWN);
            }
        }
    }

    private void openDoors(List<Integer> doors, boolean open) {
        doors.forEach(door -> hall.openCloseDoor(door, open));
    }

    @Override
    public Location getInnerSpawnLoc(Player player) {
        WorldPartition.assertOwner();
        final Participant participant = participants.get(player.getClanId());
        // Its clan is out, and counts as an attacker until the siege has ended.
        if (participant == null) {
            return null;
        }
        return isOwner(participant)
                ? hall.getZone().getSpawns().getFirst()
                : hall.getZone().getChallengerSpawns().get(participant.flag - war.firstFlag());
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

    private void registerClan(Clan clan) {
        addAttacker(new SiegeClan(clan.getId(), SiegeClanType.ATTACKER));
        participants.get(clan.getId()).members.add(clan.getLeaderId());
    }

    /** A sixth challenger, whom only a game master can bring, has no flag to fight under and stays out. */
    @Override
    public void addAttacker(SiegeClan clan) {
        WorldPartition.assertOwner();
        final boolean owner = clan.getClanId() == hall.getOwnerId();
        final int flag = owner ? war.flagOfTheOwner() : freeFlag();
        if (!participants.containsKey(clan.getClanId())) {
            if (!owner && (flag >= (war.firstFlag() + MOST_CHALLENGERS))) {
                return;
            }
            final Participant participant = new Participant();
            participant.flag = flag;
            participants.put(clan.getClanId(), participant);
        }
        super.addAttacker(clan);
    }

    @Override
    public void removeAttacker(int clanId) {
        WorldPartition.assertOwner();
        super.removeAttacker(clanId);
        if (!participants.containsKey(clanId)) {
            return;
        }
        if (hall.isInSiege()) {
            sendAway(clanId);
            goOnWithTheRest();
        } else {
            participants.remove(clanId);
        }
    }

    @Override
    public void clearAttackers() {
        WorldPartition.assertOwner();
        super.clearAttackers();
        participants.clear();
    }

    /** Not by the number of clans: one that was dissolved leaves a gap, and two clans cannot share a flag. */
    private int freeFlag() {
        final Set<Integer> taken = participants.values().stream()
                .map(participant -> participant.flag)
                .collect(Collectors.toSet());
        int flag = war.firstFlag();
        while (taken.contains(flag)) {
            flag++;
        }
        return flag;
    }

    @Override
    public void loadAttackers() {
        WorldPartition.assertOwner();
        for (FlagWarAttacker attacker : CHSiegeManager.getInstance().findFlagWarAttackers(hall.getId())) {
            final int clanId = IdManager.getInstance().handleOf(attacker.id().clanId());
            // It is enlisted again when the registration ends.
            if (clanId == hall.getOwnerId()) {
                continue;
            }
            if (ClanTable.getInstance().getClan(clanId) == null) {
                log.warn("Clan {} attacks {} and does not exist", clanId, hall.getName());
                continue;
            }

            addAttacker(new SiegeClan(clanId, SiegeClanType.ATTACKER));
            final Participant participant = participants.get(clanId);
            participant.flag = attacker.flagNpcId();
            participant.warrior = attacker.allyNpcId() == null ? 0 : attacker.allyNpcId();
            participant.members.addAll(CHSiegeManager.getInstance().findFlagWarMembers(hall.getId(), clanId));
        }
    }

    @Override
    public List<FlagWarAttacker> flagWarAttackerRows() {
        WorldPartition.assertOwner();
        final List<FlagWarAttacker> rows = new ArrayList<>(participants.size());
        participants.forEach((clanId, participant) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .ifPresent(id -> rows.add(FlagWarAttacker.builder()
                        .id(new FlagWarAttacker.Key(hall.getId(), id))
                        .flagNpcId(participant.flag)
                        .allyNpcId(participant.warrior == 0 ? null : participant.warrior)
                        .build())));
        return rows;
    }

    @Override
    public List<FlagWarAttackerMember> flagWarMemberRows() {
        WorldPartition.assertOwner();
        final List<FlagWarAttackerMember> rows = new ArrayList<>();
        participants.forEach((clanId, participant) -> ClanTable.getInstance()
                .findPersistentId(clanId)
                .ifPresent(id -> participant.members.forEach(member -> IdManager.getInstance()
                        .findId(member)
                        .ifPresent(characterId -> rows.add(new FlagWarAttackerMember(
                                new FlagWarAttackerMember.Key(hall.getId(), id, characterId)))))));
        return rows;
    }

    @Override
    public Clan getWinner() {
        WorldPartition.assertOwner();
        return winner;
    }
}
