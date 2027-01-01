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
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.FestivalGuide;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.util.StatSet;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Festival implements IBypassHandler {
    private static final String[] COMMANDS = {"festival", "festivaldesc"};

    @Override
    public boolean onCommand(String command, Player player, Creature target) {
        if (!(target instanceof FestivalGuide)) {
            return false;
        }

        final FestivalGuide npc = (FestivalGuide) target;
        try {
            final int val;
            if (command.toLowerCase(Locale.ROOT).startsWith(COMMANDS[1])) {
                val = Integer.parseInt(command.substring(13));
                npc.showChatWindow(player, val, null, true);
                return true;
            }

            final Party party;
            val = Integer.parseInt(command.substring(9, 10));
            switch (val) {
                case 1: // Become a Participant
                {
                    if (!maySignUp(player, npc) || !mayTakeThePlace(player, npc)) {
                        return true;
                    }

                    npc.showChatWindow(player, 1, null, false);
                    break;
                }
                case 2: // Seal Stones
                {
                    // The party and the period may have changed since the page of the stones was shown.
                    if (!maySignUp(player, npc) || !mayTakeThePlace(player, npc)) {
                        return true;
                    }

                    final int stoneType = Integer.parseInt(command.substring(11));
                    final int stoneCount = npc.getStoneCount(stoneType);
                    if (stoneCount <= 0) {
                        return false;
                    }

                    // The stones and the bonus they add commit together.
                    final boolean offered = WorldPartition.writeBehind().move(() -> {
                        if (!Items.charge(ItemProcessType.FEE, player, stoneType, stoneCount, npc)) {
                            return false;
                        }
                        SevenSignsFestival.getInstance()
                                .setParticipants(npc.getFestivalOracle(), npc.getFestivalType(), player.getParty());
                        SevenSignsFestival.getInstance()
                                .addAccumulatedBonus(npc.getFestivalType(), stoneType, stoneCount);
                        return true;
                    });
                    if (!offered) {
                        return false;
                    }

                    npc.showChatWindow(player, 2, "e", false);
                    break;
                }
                case 3: // Score Registration
                {
                    // Check if the festival period is active, if not then don't register the score.
                    if (SevenSigns.getInstance().isSealValidationPeriod()) {
                        npc.showChatWindow(player, 3, "a", false);
                        return true;
                    }

                    // Check if a festival is in progress, if it is don't register the score.
                    if (SevenSignsFestival.getInstance().isFestivalInProgress()) {
                        player.tell(ScriptText.FESTIVAL_SCORE_NOT_NOW);
                        return true;
                    }

                    // Check if the player is in a party.
                    if (!player.isInParty()) {
                        npc.showChatWindow(player, 3, "b", false);
                        return true;
                    }

                    final List<Integer> prevParticipants = SevenSignsFestival.getInstance()
                            .getPreviousParticipants(npc.getFestivalOracle(), npc.getFestivalType());

                    // Check if there are any past participants.
                    if ((prevParticipants == null)
                            || prevParticipants.isEmpty()
                            || !prevParticipants.contains(player.getObjectId())) {
                        npc.showChatWindow(player, 3, "b", false);
                        return true;
                    }

                    // Check if this player was the party leader in the festival.
                    if (player.getObjectId() != prevParticipants.get(0)) {
                        npc.showChatWindow(player, 3, "b", false);
                        return true;
                    }

                    final Item bloodOfferings =
                            player.getInventory().getItemByItemId(SevenSignsFestival.FESTIVAL_OFFERING_ID);

                    // Check if the player collected any blood offerings during the festival.
                    if (bloodOfferings == null) {
                        player.tell(ScriptText.NO_BLOOD_OFFERINGS);
                        return true;
                    }

                    final long offeringScore = bloodOfferings.getCount() * SevenSignsFestival.FESTIVAL_OFFERING_VALUE;
                    // The offerings and the score they register commit together.
                    final Optional<Boolean> highestScore = WorldPartition.writeBehind()
                            .move(() -> {
                                if (!ItemTransfers.take(
                                        ItemProcessType.FEE, player, bloodOfferings, bloodOfferings.getCount(), npc)) {
                                    return Optional.<Boolean>empty();
                                }
                                return Optional.of(SevenSignsFestival.getInstance()
                                        .setFinalScore(
                                                player, npc.getFestivalOracle(), npc.getFestivalType(), offeringScore));
                            });
                    if (highestScore.isEmpty()) {
                        return true;
                    }

                    final MessageShownBuilder sm =
                            MessageShown.builder(MessageKey.YOUR_CONTRIBUTION_SCORE_HAS_INCREASED_BY_S1);
                    sm.number(offeringScore);
                    player.tell(sm.build());
                    if (highestScore.get()) {
                        npc.showChatWindow(player, 3, "c", false);
                    } else {
                        npc.showChatWindow(player, 3, "d", false);
                    }
                    break;
                }
                case 4: // Current High Scores
                {
                    final StringBuilder strBuffer = new StringBuilder(500);
                    strBuffer.append("<html><body>Festival Guide:<br>These are the top scores of the week, for the ");
                    final StatSet dawnData = SevenSignsFestival.getInstance()
                            .getHighestScoreData(SevenSigns.CABAL_DAWN, npc.getFestivalType());
                    final StatSet duskData = SevenSignsFestival.getInstance()
                            .getHighestScoreData(SevenSigns.CABAL_DUSK, npc.getFestivalType());
                    final StatSet overallData =
                            SevenSignsFestival.getInstance().getOverallHighestScoreData(npc.getFestivalType());
                    final int dawnScore = dawnData.getInt("score");
                    final int duskScore = duskData.getInt("score");
                    int overallScore = 0;

                    // If no data is returned, assume there is no record, or all scores are 0.
                    if (overallData != null) {
                        overallScore = overallData.getInt("score");
                    }

                    strBuffer.append(SevenSignsFestival.getFestivalName(npc.getFestivalType()) + " festival.<br>");
                    if (dawnScore > 0) {
                        strBuffer.append("Dawn: " + calculateDate(dawnData.getString("date")) + ". Score " + dawnScore
                                + "<br>" + dawnData.getString("members") + "<br>");
                    } else {
                        strBuffer.append("Dawn: No record exists. Score 0<br>");
                    }

                    if (duskScore > 0) {
                        strBuffer.append("Dusk: " + calculateDate(duskData.getString("date")) + ". Score " + duskScore
                                + "<br>" + duskData.getString("members") + "<br>");
                    } else {
                        strBuffer.append("Dusk: No record exists. Score 0<br>");
                    }

                    if ((overallScore > 0) && (overallData != null)) {
                        final String cabalStr;
                        if (overallData.getString("cabal").equals("dawn")) {
                            cabalStr = "Children of Dawn";
                        } else {
                            cabalStr = "Children of Dusk";
                        }

                        strBuffer.append("Consecutive top scores: " + calculateDate(overallData.getString("date"))
                                + ". Score " + overallScore + "<br>Affilated side: " + cabalStr + "<br>"
                                + overallData.getString("members") + "<br>");
                    } else {
                        strBuffer.append("Consecutive top scores: No record exists. Score 0<br>");
                    }
                    strBuffer.append(
                            "<a action=\"bypass -h npc_" + npc.getObjectId() + "_Chat 0\">Go back.</a></body></html>");
                    final HtmlDialog html = new HtmlDialog(npc.getObjectId());
                    html.setHtml(strBuffer.toString());
                    player.showHtml(html);
                    break;
                }
                case 8: // Increase the Festival Challenge
                {
                    if (!player.isInParty()) {
                        return true;
                    }

                    if (!SevenSignsFestival.getInstance().isFestivalInProgress()) {
                        return true;
                    }

                    party = player.getParty();
                    if (!party.isLeader(player)) {
                        npc.showChatWindow(player, 8, "a", false);
                        return true;
                    }

                    if (SevenSignsFestival.getInstance()
                            .increaseChallenge(npc.getFestivalOracle(), npc.getFestivalType())) {
                        npc.showChatWindow(player, 8, "b", false);
                    } else {
                        npc.showChatWindow(player, 8, "c", false);
                    }
                    break;
                }
                case 9: // Leave the Festival
                {
                    if (!player.isInParty()) {
                        return true;
                    }

                    party = player.getParty();
                    if (party.isLeader(player)) {
                        SevenSignsFestival.getInstance().updateParticipants(player, null);
                    } else {
                        if (party.getMemberCount()
                                > GameSettings.SEVEN_SIGNS.get().festival().minParty()) {
                            party.removePartyMember(player, PartyMessageType.EXPELLED);
                        } else {
                            player.tell(ScriptText.FESTIVAL_ONLY_LEADER_LEAVES);
                        }
                    }
                    break;
                }
                case 0: // Distribute Accumulated Bonus
                {
                    if (!SevenSigns.getInstance().isSealValidationPeriod()) {
                        player.tell(ScriptText.FESTIVAL_BONUS_NOT_NOW);
                        return true;
                    }

                    if (SevenSignsFestival.getInstance().distribAccumulatedBonus(player, npc) > 0) {
                        npc.showChatWindow(player, 0, "a", false);
                    } else {
                        npc.showChatWindow(player, 0, "b", false);
                    }
                    break;
                }
                default: {
                    npc.showChatWindow(player, val, null, false);
                }
            }

            return true;
        } catch (Exception e) {
            log.warn("Bypass failed", e);
        }

        return false;
    }

    private String calculateDate(String milliFromEpoch) {
        final long numMillis = Long.parseLong(milliFromEpoch);
        final Calendar calCalc = ClockBridge.calendar();
        calCalc.setTimeInMillis(numMillis);
        return calCalc.get(Calendar.YEAR) + "/" + (calCalc.get(Calendar.MONTH) + 1) + "/"
                + calCalc.get(Calendar.DAY_OF_MONTH);
    }

    /** Whether the player may enter a party for the next festival; the page of the guide says why not. */
    private static boolean maySignUp(Player player, FestivalGuide npc) {
        // Check if the festival period is active, if not then don't allow registration.
        if (SevenSigns.getInstance().isSealValidationPeriod()) {
            npc.showChatWindow(player, 2, "a", false);
            return false;
        }

        // Check if a festival is in progress, then don't allow registration yet.
        if (SevenSignsFestival.getInstance().isFestivalInitialized()) {
            player.tell(ScriptText.FESTIVAL_SIGN_UP_NOT_NOW);
            return false;
        }

        // Check if the player is in a formed party already.
        if (!player.isInParty()) {
            npc.showChatWindow(player, 2, "b", false);
            return false;
        }

        final Party party = player.getParty();

        // Check if the player is the party leader.
        if (!party.isLeader(player)) {
            npc.showChatWindow(player, 2, "c", false);
            return false;
        }

        // Check to see if the party has at least 5 members.
        if (party.getMemberCount() < GameSettings.SEVEN_SIGNS.get().festival().minParty()) {
            npc.showChatWindow(player, 2, "b", false);
            return false;
        }

        // Check if all the party members are in the required level range.
        if (party.getLevel() > SevenSignsFestival.getMaxLevelForFestival(npc.getFestivalType())) {
            npc.showChatWindow(player, 2, "d", false);
            return false;
        }

        return true;
    }

    /**
     * Whether the party may go on to the fee; the page of the guide says why not. A party holds its place as long as
     * one of its members is on the list, and its members of now come onto it without another fee.
     */
    private static boolean mayTakeThePlace(Player player, FestivalGuide npc) {
        final Party party = player.getParty();
        final List<Player> members = party.getMembers();
        final List<Integer> signedUp =
                SevenSignsFestival.getInstance().getParticipants(npc.getFestivalOracle(), npc.getFestivalType());
        if (signedUp == null) {
            if (members.stream().noneMatch(Player::isFestivalParticipant)) {
                return true;
            }
            npc.showChatWindow(player, 2, "h", false);
        } else if (members.stream().anyMatch(member -> signedUp.contains(member.getObjectId()))) {
            SevenSignsFestival.getInstance().setParticipants(npc.getFestivalOracle(), npc.getFestivalType(), party);
            npc.showChatWindow(player, 2, "f", false);
        } else {
            npc.showChatWindow(player, 2, "g", false);
        }
        return false;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
