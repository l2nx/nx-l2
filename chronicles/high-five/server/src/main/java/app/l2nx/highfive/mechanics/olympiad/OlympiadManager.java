/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;

/**
 * @author DS
 */
@SingleWriter
public class OlympiadManager {
    private final List<Integer> registeredNonClassBased = new ArrayList<>();
    private final Int2ObjectMap<List<Integer>> registeredClassBased = new Int2ObjectLinkedOpenHashMap<>();
    private final List<List<Integer>> registeredTeamsBased = new ArrayList<>();

    protected OlympiadManager() {}

    public static OlympiadManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    public int getRegisteredNonClassedCount() {
        WorldPartition.assertOwner();
        return registeredNonClassBased.size();
    }

    public int getRegisteredClassedCount() {
        WorldPartition.assertOwner();
        int count = 0;
        for (List<Integer> classed : registeredClassBased.values()) {
            count += classed.size();
        }

        return count;
    }

    public int getRegisteredTeamCount() {
        WorldPartition.assertOwner();
        return registeredTeamsBased.size();
    }

    IntList getReadyClassIds() {
        WorldPartition.assertOwner();
        final IntList result = new IntArrayList();
        for (Int2ObjectMap.Entry<List<Integer>> classed : registeredClassBased.int2ObjectEntrySet()) {
            if (classed.getValue().size()
                    >= GameSettings.OLYMPIAD.get().participants().classed()) {
                result.add(classed.getIntKey());
            }
        }

        return result;
    }

    Participant[] takeClassedOpponents(int classId) {
        WorldPartition.assertOwner();
        final List<Integer> classed = registeredClassBased.get(classId);
        return classed == null ? null : takeOpponents(classed);
    }

    Participant[] takeNonClassedOpponents() {
        WorldPartition.assertOwner();
        return takeOpponents(registeredNonClassBased);
    }

    private Participant[] takeOpponents(List<Integer> list) {
        int playerOneObjectId = 0;
        int playerTwoObjectId = 0;
        Player playerOne = null;
        Player playerTwo = null;

        while (list.size() > 1) {
            playerOneObjectId = list.remove(ClockBridge.random().nextInt(list.size()));
            playerOne = World.getPlayer(playerOneObjectId);
            if ((playerOne == null) || !playerOne.isOnline()) {
                giveBackThePlace(playerOneObjectId);
                continue;
            }

            playerTwoObjectId = list.remove(ClockBridge.random().nextInt(list.size()));
            playerTwo = World.getPlayer(playerTwoObjectId);
            if ((playerTwo == null) || !playerTwo.isOnline()) {
                giveBackThePlace(playerTwoObjectId);
                list.add(playerOneObjectId);
                continue;
            }

            final Participant[] result = new Participant[2];
            result[0] = new Participant(playerOne, 1);
            result[1] = new Participant(playerTwo, 2);

            return result;
        }

        return null;
    }

    Participant[][] takeTeamOpponents() {
        WorldPartition.assertOwner();
        List<Integer> teamOne = null;
        List<Integer> teamTwo = null;
        Player player;
        final List<Player> teamOnePlayers = new ArrayList<>(OlympiadGameTeams.MAX_TEAM_SIZE);
        final List<Player> teamTwoPlayers = new ArrayList<>(OlympiadGameTeams.MAX_TEAM_SIZE);

        while (registeredTeamsBased.size() > 1) {
            teamOne = registeredTeamsBased.remove(ClockBridge.random().nextInt(registeredTeamsBased.size()));

            if ((teamOne == null) || teamOne.isEmpty()) {
                continue;
            }

            for (int objectId : teamOne) {
                player = World.getPlayer(objectId);
                if ((player == null) || !player.isOnline()) {
                    teamOnePlayers.clear();
                    break;
                }

                teamOnePlayers.add(player);
            }

            if (teamOnePlayers.isEmpty()) {
                teamOne.forEach(this::giveBackThePlace);
                continue;
            }

            teamTwo = registeredTeamsBased.remove(ClockBridge.random().nextInt(registeredTeamsBased.size()));
            if ((teamTwo == null) || teamTwo.isEmpty()) {
                registeredTeamsBased.add(teamOne);
                teamOnePlayers.clear();
                continue;
            }

            for (int objectId : teamTwo) {
                player = World.getPlayer(objectId);
                if ((player == null) || !player.isOnline()) {
                    teamTwoPlayers.clear();
                    break;
                }

                teamTwoPlayers.add(player);
            }

            if (teamTwoPlayers.isEmpty()) {
                teamTwo.forEach(this::giveBackThePlace);
                registeredTeamsBased.add(teamOne);
                teamOnePlayers.clear();
                continue;
            }

            final Participant[] t1 = new Participant[teamOnePlayers.size()];
            final Participant[] t2 = new Participant[teamTwoPlayers.size()];
            final Participant[][] result = new Participant[2][];

            for (int i = 0; i < t1.length; i++) {
                t1[i] = new Participant(teamOnePlayers.get(i), 1);
            }

            for (int i = 0; i < t2.length; i++) {
                t2[i] = new Participant(teamTwoPlayers.get(i), 2);
            }

            result[0] = t1;
            result[1] = t2;
            return result;
        }

        return null;
    }

    protected boolean hasEnoughRegisteredNonClassed() {
        return registeredNonClassBased.size()
                >= GameSettings.OLYMPIAD.get().participants().nonClassed();
    }

    protected boolean hasEnoughRegisteredTeams() {
        return registeredTeamsBased.size()
                >= GameSettings.OLYMPIAD.get().participants().teams();
    }

    protected void clearRegistered() {
        registeredNonClassBased.clear();
        registeredClassBased.clear();
        registeredTeamsBased.clear();
        AntiFeedManager.getInstance().clear(AntiFeedManager.OLYMPIAD_ID);
    }

    public boolean isRegistered(Player noble) {
        WorldPartition.assertOwner();
        return isRegistered(noble, noble, false);
    }

    private boolean isRegistered(Player noble, Player player, boolean showMessage) {
        final Integer objId = noble.getObjectId();

        // party may be already dispersed
        for (List<Integer> team : registeredTeamsBased) {
            if ((team != null) && team.contains(objId)) {
                if (showMessage) {
                    final MessageShownBuilder sm = MessageShown.builder(
                            MessageKey
                                    .C1_IS_ALREADY_REGISTERED_ON_THE_WAITING_LIST_FOR_THE_3_VS_3_CLASS_IRRELEVANT_TEAM_MATCH);
                    sm.player(noble.getAppearance().getVisibleName());
                    player.tell(sm.build());
                }

                return true;
            }
        }

        if (registeredNonClassBased.contains(objId)) {
            if (showMessage) {
                final MessageShownBuilder sm = MessageShown.builder(
                        MessageKey
                                .C1_IS_ALREADY_REGISTERED_ON_THE_WAITING_LIST_FOR_THE_CLASS_IRRELEVANT_INDIVIDUAL_MATCH);
                sm.player(noble.getAppearance().getVisibleName());
                player.tell(sm.build());
            }

            return true;
        }

        final List<Integer> classed =
                registeredClassBased.get(PlayerClasses.of(noble).getBase());
        if ((classed != null) && classed.contains(objId)) {
            if (showMessage) {
                final MessageShownBuilder sm =
                        MessageShown.builder(MessageKey.C1_IS_ALREADY_REGISTERED_ON_THE_CLASS_MATCH_WAITING_LIST);
                sm.player(noble.getAppearance().getVisibleName());
                player.tell(sm.build());
            }

            return true;
        }

        return false;
    }

    public boolean isRegisteredInComp(Player noble) {
        WorldPartition.assertOwner();
        return isRegistered(noble, noble, false) || isInCompetition(noble, noble, false);
    }

    private boolean isInCompetition(Player noble, Player player, boolean showMessage) {
        if (!Olympiad.getInstance().inCompPeriod()) {
            return false;
        }

        AbstractOlympiadGame game;
        for (int i = OlympiadGameManager.getInstance().getNumberOfStadiums(); --i >= 0; ) {
            game = OlympiadGameManager.getInstance().getOlympiadTask(i).getGame();
            if (game == null) {
                continue;
            }

            if (game.containsParticipant(noble.getObjectId())) {
                if (!showMessage) {
                    return true;
                }

                switch (game.getType()) {
                    case CLASSED: {
                        final MessageShownBuilder sm = MessageShown.builder(
                                MessageKey.C1_IS_ALREADY_REGISTERED_ON_THE_CLASS_MATCH_WAITING_LIST);
                        sm.player(noble.getAppearance().getVisibleName());
                        player.tell(sm.build());
                        break;
                    }
                    case NON_CLASSED: {
                        final MessageShownBuilder sm = MessageShown.builder(
                                MessageKey
                                        .C1_IS_ALREADY_REGISTERED_ON_THE_WAITING_LIST_FOR_THE_CLASS_IRRELEVANT_INDIVIDUAL_MATCH);
                        sm.player(noble.getAppearance().getVisibleName());
                        player.tell(sm.build());
                        break;
                    }
                    case TEAMS: {
                        final MessageShownBuilder sm = MessageShown.builder(
                                MessageKey
                                        .C1_IS_ALREADY_REGISTERED_ON_THE_WAITING_LIST_FOR_THE_3_VS_3_CLASS_IRRELEVANT_TEAM_MATCH);
                        sm.player(noble.getAppearance().getVisibleName());
                        player.tell(sm.build());
                        break;
                    }
                }

                return true;
            }
        }

        return false;
    }

    /** The place at the address goes back once the noble neither waits nor takes part in a match. */
    void giveBackThePlace(int noble) {
        if (!isWaiting(noble) && !OlympiadGameManager.getInstance().isInAMatch(noble)) {
            AntiFeedManager.getInstance().removeCharacter(AntiFeedManager.OLYMPIAD_ID, noble);
        }
    }

    private boolean isWaiting(Integer noble) {
        return registeredNonClassBased.contains(noble)
                || registeredClassBased.values().stream().anyMatch(classed -> classed.contains(noble))
                || registeredTeamsBased.stream().anyMatch(team -> team.contains(noble));
    }

    public boolean registerNoble(Player player, CompetitionType type) {
        WorldPartition.assertOwner();
        if (register(player, type)) {
            return true;
        }

        // Taken before the last checks.
        giveBackThePlace(player.getObjectId());
        final Party party = player.getParty();
        if ((type == CompetitionType.TEAMS) && (party != null)) {
            party.forEachMember(member -> {
                giveBackThePlace(member.getObjectId());
                return true;
            });
        }
        return false;
    }

    private boolean register(Player player, CompetitionType type) {
        if (!Olympiad.getInstance().inCompPeriod()) {
            player.tell(MessageKey.THE_GRAND_OLYMPIAD_GAMES_ARE_NOT_CURRENTLY_IN_PROGRESS);
            return false;
        }

        if (Olympiad.getInstance().getMillisToCompEnd() < 600000) {
            player.tell(MessageKey.PARTICIPATION_REQUESTS_ARE_NO_LONGER_BEING_ACCEPTED);
            return false;
        }

        final int charId = player.getObjectId();
        if (Olympiad.getInstance().getRemainingWeeklyMatches(charId) < 1) {
            player.tell(MessageKey.THE_MAXIMUM_MATCHES_YOU_CAN_PARTICIPATE_IN_1_WEEK_IS_70);
            return false;
        }

        switch (type) {
            case CLASSED: {
                if (!checkNoble(player, player)) {
                    return false;
                }

                if (Olympiad.getInstance().getRemainingWeeklyMatchesClassed(charId) < 1) {
                    player.tell(
                            MessageKey
                                    .THE_TOTAL_NUMBER_OF_MATCHES_THAT_CAN_BE_ENTERED_IN_1_WEEK_IS_60_CLASS_IRRELEVANT_INDIVIDUAL_MATCHES_30_SPECIFIC_MATCHES_AND_10_TEAM_MATCHES);
                    return false;
                }

                List<Integer> classed =
                        registeredClassBased.get(PlayerClasses.of(player).getBase());
                if (classed != null) {
                    classed.add(charId);
                } else {
                    classed = new ArrayList<>();
                    classed.add(charId);
                    registeredClassBased.put(PlayerClasses.of(player).getBase(), classed);
                }

                player.tell(
                        MessageKey
                                .YOU_HAVE_BEEN_REGISTERED_FOR_THE_GRAND_OLYMPIAD_WAITING_LIST_FOR_A_CLASS_SPECIFIC_MATCH);
                break;
            }
            case NON_CLASSED: {
                if (!checkNoble(player, player)) {
                    return false;
                }

                if (Olympiad.getInstance().getRemainingWeeklyMatchesNonClassed(charId) < 1) {
                    player.tell(
                            MessageKey
                                    .THE_TOTAL_NUMBER_OF_MATCHES_THAT_CAN_BE_ENTERED_IN_1_WEEK_IS_60_CLASS_IRRELEVANT_INDIVIDUAL_MATCHES_30_SPECIFIC_MATCHES_AND_10_TEAM_MATCHES);
                    return false;
                }

                registeredNonClassBased.add(charId);
                player.tell(MessageKey.YOU_ARE_CURRENTLY_REGISTERED_FOR_A_1V1_CLASS_IRRELEVANT_MATCH);
                break;
            }
            case TEAMS: {
                final Party party = player.getParty();
                if ((party == null) || (party.getMemberCount() != 3)) {
                    player.tell(
                            MessageKey
                                    .THE_REQUEST_CANNOT_BE_MADE_BECAUSE_THE_REQUIREMENTS_HAVE_NOT_BEEN_MET_TO_PARTICIPATE_IN_A_TEAM_MATCH_YOU_MUST_FIRST_FORM_A_3_MEMBER_PARTY);
                    return false;
                }

                if (!party.isLeader(player)) {
                    player.tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_REQUEST_A_TEAM_MATCH);
                    return false;
                }

                int teamPoints = 0;
                final List<Integer> team = new ArrayList<>(party.getMemberCount());
                try (ScratchBuffers.Snapshot<Player> groupMembers = ScratchBuffers.empty()) {
                    party.collectMembers(groupMembers);
                    for (Player noble : groupMembers) {
                        if (!checkNoble(noble, player)) {
                            return false;
                        }

                        if (Olympiad.getInstance().getRemainingWeeklyMatchesTeam(noble.getObjectId()) < 1) {
                            player.tell(
                                    MessageKey
                                            .THE_TOTAL_NUMBER_OF_MATCHES_THAT_CAN_BE_ENTERED_IN_1_WEEK_IS_60_CLASS_IRRELEVANT_INDIVIDUAL_MATCHES_30_SPECIFIC_MATCHES_AND_10_TEAM_MATCHES);
                            return false;
                        }

                        team.add(noble.getObjectId());
                        teamPoints += Olympiad.getInstance().getNoblePoints(noble.getObjectId());
                    }
                }

                if (teamPoints < 10) {
                    // TODO: replace with retail message
                    player.tell(ServerText.OLYMPIAD_TEAM_POINTS_NEEDED);

                    return false;
                }

                party.tell(MessageShown.of(
                        MessageKey.YOU_ARE_CURRENTLY_REGISTERED_FOR_A_3_VS_3_CLASS_IRRELEVANT_TEAM_MATCH));
                registeredTeamsBased.add(team);
                break;
            }
        }

        return true;
    }

    public boolean unRegisterNoble(Player noble) {
        WorldPartition.assertOwner();
        if (!Olympiad.getInstance().inCompPeriod()) {
            noble.tell(MessageKey.THE_GRAND_OLYMPIAD_GAMES_ARE_NOT_CURRENTLY_IN_PROGRESS);
            return false;
        }

        if (!Ranks.isNoble(noble)) {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_ONLY_NOBLESSE_CHARACTERS_CAN_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.text(noble.getName());
            noble.tell(sm.build());
            return false;
        }

        if (!isRegistered(noble, noble, false)) {
            noble.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_REGISTERED_FOR_THE_GRAND_OLYMPIAD);
            return false;
        }

        if (isInCompetition(noble, noble, false)) {
            return false;
        }

        final Integer objId = noble.getObjectId();
        if (registeredNonClassBased.remove(objId)) {
            giveBackThePlace(objId);

            noble.tell(MessageKey.YOU_HAVE_BEEN_REMOVED_FROM_THE_GRAND_OLYMPIAD_WAITING_LIST);
            return true;
        }

        final List<Integer> classed =
                registeredClassBased.get(PlayerClasses.of(noble).getBase());
        if ((classed != null) && classed.remove(objId)) {
            registeredClassBased.put(PlayerClasses.of(noble).getBase(), classed);

            giveBackThePlace(objId);

            noble.tell(MessageKey.YOU_HAVE_BEEN_REMOVED_FROM_THE_GRAND_OLYMPIAD_WAITING_LIST);
            return true;
        }

        for (List<Integer> team : registeredTeamsBased) {
            if ((team != null) && team.contains(objId)) {
                registeredTeamsBased.remove(team);
                WorldPartition.loop().execute(new AnnounceUnregToTeam(team));
                return true;
            }
        }

        return false;
    }

    public void removeDisconnectedCompetitor(Player player) {
        WorldPartition.assertOwner();
        final OlympiadGameTask task = OlympiadGameManager.getInstance().getOlympiadTask(OlympiadMatches.idOf(player));
        if ((task != null) && task.isGameStarted()) {
            task.getGame().handleDisconnect(player);
        }

        final Integer objId = player.getObjectId();
        if (registeredNonClassBased.remove(objId)) {
            giveBackThePlace(objId);
            return;
        }

        final List<Integer> classed =
                registeredClassBased.get(PlayerClasses.of(player).getBase());
        if ((classed != null) && classed.remove(objId)) {
            giveBackThePlace(objId);
            return;
        }

        for (List<Integer> team : registeredTeamsBased) {
            if ((team != null) && team.contains(objId)) {
                registeredTeamsBased.remove(team);
                WorldPartition.loop().execute(new AnnounceUnregToTeam(team));
                return;
            }
        }
    }

    /**
     * @param noble - checked noble
     * @param player - messages will be sent to this Player
     * @return true if all requirements are met
     */
    // TODO: move to the bypass handler after reworking points system
    private boolean checkNoble(Player noble, Player player) {
        MessageShownBuilder sm;
        if (!Ranks.isNoble(noble)) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_ONLY_NOBLESSE_CHARACTERS_CAN_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(noble.getAppearance().getVisibleName());
            player.tell(sm.build());
            return false;
        }

        if (PlayerClasses.of(noble).isSubclassInPlay()) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_A_SUBCLASS_CHARACTER_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(noble.getAppearance().getVisibleName());
            player.tell(sm.build());
            return false;
        }

        if (CursedHolders.isHolder(noble)) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_THE_OWNER_OF_S2_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD);
            sm.player(noble.getAppearance().getVisibleName());
            sm.item(CursedHolders.weaponOf(noble));
            player.tell(sm.build());
            return false;
        }

        if (!noble.isInventoryUnder90(true)) {
            sm = MessageShown.builder(
                    MessageKey
                            .C1_DOES_NOT_MEET_THE_PARTICIPATION_REQUIREMENTS_YOU_CANNOT_PARTICIPATE_IN_THE_OLYMPIAD_BECAUSE_YOUR_INVENTORY_SLOT_EXCEEDS_80);
            sm.player(noble.getAppearance().getVisibleName());
            player.tell(sm.build());
            return false;
        }

        if (EventPlayers.isRegistered(noble)) {
            player.tell(ServerText.CANNOT_JOIN_OLYMPIAD_IN_EVENT);
            return false;
        }

        if (isRegistered(noble, player, true) || isInCompetition(noble, player, true)) {
            return false;
        }

        final int charId = noble.getObjectId();
        StatSet statDat = Olympiad.getInstance().getNobleStats(charId);
        if (statDat == null) {
            statDat = new StatSet();
            statDat.set(Olympiad.CLASS_ID, PlayerClasses.of(noble).getBase());
            statDat.set(Olympiad.CHAR_NAME, noble.getName());
            statDat.set(Olympiad.POINTS, GameSettings.OLYMPIAD.get().points().start());
            statDat.set(Olympiad.COMP_DONE, 0);
            statDat.set(Olympiad.COMP_WON, 0);
            statDat.set(Olympiad.COMP_LOST, 0);
            statDat.set(Olympiad.COMP_DRAWN, 0);
            statDat.set(Olympiad.COMP_DONE_WEEK, 0);
            statDat.set(Olympiad.COMP_DONE_WEEK_CLASSED, 0);
            statDat.set(Olympiad.COMP_DONE_WEEK_NON_CLASSED, 0);
            statDat.set(Olympiad.COMP_DONE_WEEK_TEAM, 0);
            Olympiad.getInstance().addNobleStats(charId, statDat);
        }

        final int points = Olympiad.getInstance().getNoblePoints(charId);
        if (points <= 0) {
            final HtmlDialog message = new HtmlDialog(DialogWindows.lastNpcHandle(player));
            message.setFile(player, "data/html/olympiad/noble_nopoints1.htm");
            message.replace("%objectId%", String.valueOf(DialogWindows.lastNpcHandle(noble)));
            player.showHtml(message);
            return false;
        }

        if ((GameSettings.PLAYERS_PER_ADDRESS.get().olympiad() > 0)
                && !AntiFeedManager.getInstance()
                        .tryAddPlayer(
                                AntiFeedManager.OLYMPIAD_ID,
                                noble,
                                GameSettings.PLAYERS_PER_ADDRESS.get().olympiad())) {
            final HtmlDialog message = new HtmlDialog(DialogWindows.lastNpcHandle(player));
            message.setFile(player, "data/html/mods/OlympiadIPRestriction.htm");
            message.replace(
                    "%max%",
                    String.valueOf(AntiFeedManager.getInstance()
                            .getLimit(
                                    player,
                                    GameSettings.PLAYERS_PER_ADDRESS.get().olympiad())));
            player.showHtml(message);
            return false;
        }

        return true;
    }

    private class AnnounceUnregToTeam implements Runnable {
        private final List<Integer> team;

        public AnnounceUnregToTeam(List<Integer> t) {
            team = t;
        }

        @Override
        public void run() {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.YOU_HAVE_BEEN_REMOVED_FROM_THE_GRAND_OLYMPIAD_WAITING_LIST);
            for (int objectId : team) {
                final Player teamMember = World.getPlayer(objectId);
                if (teamMember != null) {
                    teamMember.tell(sm.build());
                }
                giveBackThePlace(objectId);
            }
        }
    }

    public int getCountOpponents() {
        WorldPartition.assertOwner();
        return registeredNonClassBased.size() + getRegisteredClassedCount() + registeredTeamsBased.size();
    }

    private static class SingletonHolder {
        protected static final OlympiadManager INSTANCE = new OlympiadManager();
    }
}
