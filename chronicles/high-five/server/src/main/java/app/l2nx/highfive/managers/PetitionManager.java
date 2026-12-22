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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.petition.Petition;
import app.l2nx.highfive.mechanics.petition.PetitionState;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.HtmlUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

/**
 * Petition Manager
 * @author Tempy
 */
@Slf4j
@SingleWriter
public class PetitionManager {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // By petition id, in the order they were submitted, which the pending list shows.
    private final Int2ObjectMap<Petition> pendingPetitions = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<Petition> completedPetitions = new Int2ObjectLinkedOpenHashMap<>();

    protected PetitionManager() {}

    public void clearCompletedPetitions() {
        WorldPartition.assertOwner();
        final int numPetitions = completedPetitions.size();
        completedPetitions.clear();
        log.info("Completed petition data cleared. {} petitions removed.", numPetitions);
    }

    public void clearPendingPetitions() {
        WorldPartition.assertOwner();
        final int numPetitions = pendingPetitions.size();
        pendingPetitions.clear();
        log.info("Pending petition queue cleared. {} petitions removed.", numPetitions);
    }

    public boolean acceptPetition(Player respondingAdmin, int petitionId) {
        WorldPartition.assertOwner();
        if (!isValidPetition(petitionId)) {
            return false;
        }

        final Petition currPetition = pendingPetitions.get(petitionId);
        if (currPetition.getResponder() != null) {
            return false;
        }

        currPetition.setResponder(respondingAdmin);
        currPetition.setState(PetitionState.IN_PROCESS);

        currPetition.sendPetitionerPacket(new SystemMessage(SystemMessageId.PETITION_APPLICATION_ACCEPTED));

        SystemMessage sm =
                new SystemMessage(SystemMessageId.YOUR_PETITION_APPLICATION_HAS_BEEN_ACCEPTED_N_RECEIPT_NO_IS_S1);
        sm.addInt(currPetition.getId());
        currPetition.sendResponderPacket(sm);

        sm = new SystemMessage(SystemMessageId.STARTING_PETITION_CONSULTATION_WITH_C1);
        sm.addString(currPetition.getPetitioner().getName());
        currPetition.sendResponderPacket(sm);

        currPetition
                .getPetitioner()
                .setLastPetitionGmId(currPetition.getResponder().getObjectId());
        return true;
    }

    public boolean cancelActivePetition(Player player) {
        WorldPartition.assertOwner();
        final Petition petition = findPending(p -> isPetitioner(p, player) || isResponder(p, player));
        if (petition == null) {
            return false;
        }

        return petition.endPetitionConsultation(
                isPetitioner(petition, player) ? PetitionState.PETITIONER_CANCEL : PetitionState.RESPONDER_CANCEL);
    }

    /** The player answers petitions no more, without the right or out of the world: who asked him may ask again. */
    public void leaveConsultation(Player responder) {
        WorldPartition.assertOwner();
        for (Petition petition : allPending(p -> isResponder(p, responder))) {
            petition.endPetitionConsultation(PetitionState.RESPONDER_CANCEL);
        }
    }

    public void checkPetitionMessages(Player petitioner) {
        WorldPartition.assertOwner();
        if (petitioner == null) {
            return;
        }

        for (Petition petition : allPending(p -> isPetitioner(p, petitioner))) {
            petition.setPetitioner(petitioner);
            if (petition.getResponder() != null) {
                petitioner.setLastPetitionGmId(petition.getResponder().getObjectId());
            }
            for (ChatMessage message : petition.getLogMessages()) {
                ChatService.getInstance().deliver(petitioner, message);
            }
        }
    }

    public boolean endActivePetition(Player player) {
        WorldPartition.assertOwner();
        if (!player.isGM()) {
            return false;
        }

        final Petition petition = findPending(p -> isResponder(p, player));
        return (petition != null) && petition.endPetitionConsultation(PetitionState.COMPLETED);
    }

    /** @return whether the petition was pending */
    public boolean completePetition(int petitionId) {
        WorldPartition.assertOwner();
        final Petition petition = pendingPetitions.remove(petitionId);
        if (petition == null) {
            return false;
        }

        completedPetitions.put(petitionId, petition);
        return true;
    }

    public int getPendingPetitionCount() {
        WorldPartition.assertOwner();
        return pendingPetitions.size();
    }

    public int getPlayerTotalPetitionCount(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return 0;
        }

        int petitionCount = 0;
        for (Petition currPetition : pendingPetitions.values()) {
            if (isPetitioner(currPetition, player)) {
                petitionCount++;
            }
        }

        for (Petition currPetition : completedPetitions.values()) {
            if (isPetitioner(currPetition, player)) {
                petitionCount++;
            }
        }

        return petitionCount;
    }

    public boolean isPetitionInProcess() {
        WorldPartition.assertOwner();
        return findPending(p -> p.getState() == PetitionState.IN_PROCESS) != null;
    }

    public boolean isPetitionInProcess(int petitionId) {
        WorldPartition.assertOwner();
        return isValidPetition(petitionId) && (pendingPetitions.get(petitionId).getState() == PetitionState.IN_PROCESS);
    }

    public boolean isPlayerInConsultation(Player player) {
        WorldPartition.assertOwner();
        return consultationWith(player) != null;
    }

    /** @return whether the player is the one who answers, {@code false} also for one in no consultation */
    public boolean isAnswering(Player player) {
        WorldPartition.assertOwner();
        final Petition petition = consultationWith(player);
        return (petition != null) && isResponder(petition, player);
    }

    /** The two of the consultation, whoever of them is online. */
    public List<Player> consultationOf(Player player) {
        WorldPartition.assertOwner();
        final Petition petition = consultationWith(player);
        return Stream.of(petition.getPetitioner(), petition.getResponder())
                .filter(Player::isOnline)
                .toList();
    }

    public void archive(Player speaker, ChatMessage message) {
        WorldPartition.assertOwner();
        consultationWith(speaker).archive(message);
    }

    private Petition consultationWith(Player player) {
        return findPending(
                p -> (p.getState() == PetitionState.IN_PROCESS) && (isPetitioner(p, player) || isResponder(p, player)));
    }

    public boolean isPetitioningAllowed() {
        WorldPartition.assertOwner();
        return PlayerConfig.PETITIONING_ALLOWED;
    }

    public boolean isPlayerPetitionPending(Player petitioner) {
        WorldPartition.assertOwner();
        return (petitioner != null) && (findPending(p -> isPetitioner(p, petitioner)) != null);
    }

    private boolean isValidPetition(int petitionId) {
        return pendingPetitions.containsKey(petitionId);
    }

    public boolean rejectPetition(Player respondingAdmin, int petitionId) {
        WorldPartition.assertOwner();
        if (!isValidPetition(petitionId)) {
            return false;
        }

        final Petition currPetition = pendingPetitions.get(petitionId);
        if (currPetition.getResponder() != null) {
            return false;
        }

        currPetition.setResponder(respondingAdmin);
        return currPetition.endPetitionConsultation(PetitionState.RESPONDER_REJECT);
    }

    // A pure filter over the live map: callers act on the petition found only after the walk.
    private Petition findPending(Predicate<Petition> filter) {
        for (Petition petition : pendingPetitions.values()) {
            if (filter.test(petition)) {
                return petition;
            }
        }

        return null;
    }

    /** {@code //force_peti} gives a player a second petition and a game master a second consultation. */
    private List<Petition> allPending(Predicate<Petition> filter) {
        return pendingPetitions.values().stream().filter(filter).toList();
    }

    private static boolean isPetitioner(Petition petition, Player player) {
        return (petition.getPetitioner() != null) && (petition.getPetitioner().getObjectId() == player.getObjectId());
    }

    private static boolean isResponder(Petition petition, Player player) {
        return (petition.getResponder() != null) && (petition.getResponder().getObjectId() == player.getObjectId());
    }

    public void sendPendingPetitionList(Player player) {
        WorldPartition.assertOwner();
        final StringBuilder htmlContent = new StringBuilder(600 + (pendingPetitions.size() * 300));
        htmlContent.append(
                "<html><body><center><table width=270><tr><td width=45><button value=\"Main\" action=\"bypass admin_admin\" width=45 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td width=180><center>Petition Menu</center></td><td width=45><button value=\"Back\" action=\"bypass admin_admin7\" width=45 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr></table><br><table width=\"270\"><tr><td><table width=\"270\"><tr><td><button value=\"Reset\" action=\"bypass -h admin_reset_petitions\" width=\"80\" height=\"21\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td align=right><button value=\"Refresh\" action=\"bypass -h admin_view_petitions\" width=\"80\" height=\"21\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr></table><br></td></tr>");

        if (pendingPetitions.isEmpty()) {
            htmlContent.append("<tr><td>There are no currently pending petitions.</td></tr>");
        } else {
            htmlContent.append("<tr><td><font color=\"LEVEL\">Current Petitions:</font><br></td></tr>");
        }

        boolean color = true;
        int petcount = 0;
        for (Petition currPetition : pendingPetitions.values()) {
            if (currPetition == null) {
                continue;
            }

            htmlContent.append("<tr><td width=\"270\"><table width=\"270\" cellpadding=\"2\" bgcolor="
                    + (color ? "131210" : "444444") + "><tr><td width=\"130\">"
                    + DATE_FORMAT.format(Instant.ofEpochMilli(currPetition.getSubmitTime())
                            .atZone(ClockBridge.wallClock().getZone())));
            htmlContent.append("</td><td width=\"140\" align=right><font color=\""
                    + (currPetition.getPetitioner().isOnline() ? "00FF00" : "999999") + "\">"
                    + currPetition.getPetitioner().getName() + "</font></td></tr>");
            htmlContent.append("<tr><td width=\"130\">");
            if (currPetition.getState() != PetitionState.IN_PROCESS) {
                htmlContent.append(
                        "<table width=\"130\" cellpadding=\"2\"><tr><td><button value=\"View\" action=\"bypass -h admin_view_petition "
                                + currPetition.getId()
                                + "\" width=\"50\" height=\"21\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td><button value=\"Reject\" action=\"bypass -h admin_reject_petition "
                                + currPetition.getId()
                                + "\" width=\"50\" height=\"21\" back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr></table>");
            } else {
                htmlContent.append(
                        "<font color=\"" + (currPetition.getResponder().isOnline() ? "00FF00" : "999999") + "\">"
                                + currPetition.getResponder().getName() + "</font>");
            }
            htmlContent.append("</td>" + currPetition.getTypeAsString() + "<td width=\"140\" align=right>"
                    + currPetition.getTypeAsString() + "</td></tr></table></td></tr>");
            color = !color;
            petcount++;
            if (petcount > 10) {
                htmlContent.append(
                        "<tr><td><font color=\"LEVEL\">There is more pending petition...</font><br></td></tr>");
                break;
            }
        }

        htmlContent.append("</table></center></body></html>");

        final HtmlDialog htmlMsg = new HtmlDialog();
        htmlMsg.setHtml(htmlContent.toString());
        DialogWindows.show(player, htmlMsg);
    }

    public int submitPetition(Player petitioner, String petitionText, int petitionType) {
        WorldPartition.assertOwner();
        final Petition newPetition = new Petition(petitioner, petitionText, petitionType);
        final int newPetitionId = newPetition.getId();
        pendingPetitions.put(newPetitionId, newPetition);

        final String msgContent = petitioner.getName() + " has submitted a new petition.";
        GmListTable.getInstance()
                .getAllGms(true)
                .forEach(gm -> ChatService.notice(gm, ChatType.HERO_VOICE, "Petition System", msgContent));
        return newPetitionId;
    }

    public void viewPetition(Player player, int petitionId) {
        WorldPartition.assertOwner();
        if (!player.isGM() || !isValidPetition(petitionId)) {
            return;
        }

        final Petition currPetition = pendingPetitions.get(petitionId);
        final HtmlDialog html = new HtmlDialog();
        html.setFile(player, "data/html/admin/petition.htm");
        html.replace("%petition%", String.valueOf(currPetition.getId()));
        html.replace(
                "%time%",
                DATE_FORMAT.format(Instant.ofEpochMilli(currPetition.getSubmitTime())
                        .atZone(ClockBridge.wallClock().getZone())));
        html.replace("%type%", currPetition.getTypeAsString());
        html.replace("%petitioner%", currPetition.getPetitioner().getName());
        html.replace("%online%", currPetition.getPetitioner().isOnline() ? "00FF00" : "999999");
        html.replace("%text%", HtmlUtil.playerText(currPetition.getContent()));
        DialogWindows.show(player, html);
    }

    public static PetitionManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final PetitionManager INSTANCE = new PetitionManager();
    }
}
