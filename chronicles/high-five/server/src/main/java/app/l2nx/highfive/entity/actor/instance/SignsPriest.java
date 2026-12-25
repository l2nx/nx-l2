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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import java.util.List;
import java.util.OptionalLong;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Tempy
 */
@Slf4j
@SingleWriter
public class SignsPriest extends Npc {
    public SignsPriest(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.SignsPriest);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (Talks.npcOf(player) != this) {
            return;
        }

        if (command.startsWith("SevenSignsDesc")) {
            final int val = Integer.parseInt(command.substring(15));
            showChatWindow(player, val, null, true);
        } else if (command.startsWith("SevenSigns")) {
            MessageShownBuilder sm;
            String path;
            int cabal = SevenSigns.CABAL_NULL;
            int stoneType = 0;

            int val = Integer.parseInt(command.substring(11, 12).trim());
            if (command.length() > 12) {
                val = Integer.parseInt(command.substring(11, 13).trim());
            }

            if (command.length() > 13) {
                try {
                    cabal = Integer.parseInt(command.substring(14, 15).trim());
                } catch (Exception e) {
                    try {
                        cabal = Integer.parseInt(command.substring(13, 14).trim());
                    } catch (Exception e2) {
                        try {
                            final StringTokenizer st = new StringTokenizer(command.trim());
                            st.nextToken();
                            cabal = Integer.parseInt(st.nextToken());
                        } catch (Exception e3) {
                            log.warn(
                                    "Failed to retrieve cabal from bypass command. NpcId: {}; Command: {}",
                                    getId(),
                                    command);
                        }
                    }
                }
            }

            switch (val) {
                case 2: // Purchase Record of the Seven Signs
                {
                    final PlayerInventory inventory = player.getInventory();
                    final List<Transfer> purchase = List.of(
                            Transfer.take(Inventory.ADENA_ID, SevenSigns.RECORD_SEVEN_SIGNS_COST, inventory),
                            Transfer.give(SevenSigns.RECORD_SEVEN_SIGNS_ID, 1, inventory));
                    final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, purchase, player, this);
                    if (refusal != null) {
                        player.tell(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
                        break;
                    }
                    Items.tell(player, purchase);

                    if (this instanceof DawnPriest) {
                        showChatWindow(player, val, "dawn", false);
                    } else {
                        showChatWindow(player, val, "dusk", false);
                    }
                    break;
                }
                case 33: // "I want to participate" request
                {
                    final int oldCabal = SevenSigns.getInstance().getPlayerCabal(player.getObjectId());
                    if (oldCabal != SevenSigns.CABAL_NULL) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, val, "dawn_member", false);
                        } else {
                            showChatWindow(player, val, "dusk_member", false);
                        }
                        return;
                    } else if (player.getPlayerClass().level() == 0) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, val, "dawn_firstclass", false);
                        } else {
                            showChatWindow(player, val, "dusk_firstclass", false);
                        }
                        return;
                    } else if ((cabal == SevenSigns.CABAL_DUSK)
                            && GameSettings.SEVEN_SIGNS.get().duskClosedToLords()) {
                        // castle owners cannot participate with dusk side
                        final Clan clan = player.getClan();
                        if ((clan != null) && (clan.getCastleId() > 0)) {
                            showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dusk_no.htm");
                            break;
                        }
                    } else if ((cabal == SevenSigns.CABAL_DAWN)
                            && (GameSettings.SEVEN_SIGNS.get().dawnFee() > 0)
                            && (player.getPlayerClass().level() >= 2)) {
                        final Clan clan = player.getClan();
                        if ((clan == null) || (clan.getCastleId() == 0)) {
                            showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dawn_fee.htm");
                            break;
                        }
                    }

                    if (this instanceof DawnPriest) {
                        showChatWindow(player, val, "dawn", false);
                    } else {
                        showChatWindow(player, val, "dusk", false);
                    }
                    break;
                }
                case 34: // Pay the participation fee request
                {
                    if ((player.getPlayerClass().level() > 0)
                            && ((player.getAdena()
                                            >= GameSettings.SEVEN_SIGNS.get().dawnFee())
                                    || (player.getInventory()
                                                    .getInventoryItemCount(
                                                            GameSettings.SEVEN_SIGNS
                                                                    .get()
                                                                    .certificate()
                                                                    .item(),
                                                            -1)
                                            > 0))) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dawn.htm");
                    } else {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dawn_no.htm");
                    }
                    break;
                }
                case 3: // Join Cabal Intro 1
                case 8: // Festival of Darkness Intro
                {
                    showChatWindow(player, val, SevenSigns.getCabalShortName(cabal), false);
                    break;
                }
                case 4: // Join a Cabal
                {
                    final int newSeal = Integer.parseInt(command.substring(15));

                    // A direct bypass must refuse characters without a class transfer, as the join dialog does.
                    if (player.getPlayerClass().level() == 0) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 33, "dawn_firstclass", false);
                        } else {
                            showChatWindow(player, 33, "dusk_firstclass", false);
                        }
                        return;
                    }

                    // A crafted join has to match what the priest offers, its own side and one of the three seals.
                    if ((newSeal < SevenSigns.SEAL_AVARICE)
                            || (newSeal > SevenSigns.SEAL_STRIFE)
                            || (cabal
                                    != ((this instanceof DawnPriest)
                                            ? SevenSigns.CABAL_DAWN
                                            : SevenSigns.CABAL_DUSK))) {
                        return;
                    }

                    if (!SevenSigns.getInstance().isCompetitionPeriod()) {
                        showChatWindow(player);
                        return;
                    }

                    // A member rejoining would switch sides and keep the contribution score.
                    if (SevenSigns.getInstance().getPlayerCabal(player.getObjectId()) != SevenSigns.CABAL_NULL) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 33, "dawn_member", false);
                        } else {
                            showChatWindow(player, 33, "dusk_member", false);
                        }
                        return;
                    }

                    if (player.getPlayerClass().level() >= 1) {
                        // even if in htmls is said that ally can have castle too, but it is not
                        final Clan clan = player.getClan();
                        if ((cabal == SevenSigns.CABAL_DUSK)
                                && GameSettings.SEVEN_SIGNS.get().duskClosedToLords()
                                && (clan != null)
                                && (clan.getCastleId() > 0)) {
                            showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dusk_no.htm");
                            return;
                        }
                    }

                    // The fee and the membership it buys commit together.
                    final int chosenCabal = cabal;
                    final boolean joined = WorldPartition.writeBehind().move(() -> {
                        if (!payJoinFee(player, chosenCabal)) {
                            return false;
                        }
                        SevenSigns.getInstance().setPlayerInfo(player.getObjectId(), chosenCabal, newSeal);
                        return true;
                    });
                    if (!joined) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_33_dawn_fee.htm");
                        return;
                    }
                    if (cabal == SevenSigns.CABAL_DAWN) {
                        player.tell(
                                MessageKey.YOU_WILL_PARTICIPATE_IN_THE_SEVEN_SIGNS_AS_A_MEMBER_OF_THE_LORDS_OF_DAWN);
                    } else {
                        player.tell(
                                MessageKey
                                        .YOU_WILL_PARTICIPATE_IN_THE_SEVEN_SIGNS_AS_A_MEMBER_OF_THE_REVOLUTIONARIES_OF_DUSK);
                    }

                    switch (newSeal) {
                        case SevenSigns.SEAL_AVARICE: {
                            player.tell(
                                    MessageKey
                                            .YOU_VE_CHOSEN_TO_FIGHT_FOR_THE_SEAL_OF_AVARICE_DURING_THIS_QUEST_EVENT_PERIOD);
                            break;
                        }
                        case SevenSigns.SEAL_GNOSIS: {
                            player.tell(
                                    MessageKey
                                            .YOU_VE_CHOSEN_TO_FIGHT_FOR_THE_SEAL_OF_GNOSIS_DURING_THIS_QUEST_EVENT_PERIOD);
                            break;
                        }
                        case SevenSigns.SEAL_STRIFE: {
                            player.tell(
                                    MessageKey
                                            .YOU_VE_CHOSEN_TO_FIGHT_FOR_THE_SEAL_OF_STRIFE_DURING_THIS_QUEST_EVENT_PERIOD);
                            break;
                        }
                    }

                    showChatWindow(player, 4, SevenSigns.getCabalShortName(cabal), false);
                    break;
                }
                case 5: {
                    if (this instanceof DawnPriest) {
                        if (SevenSigns.getInstance().getPlayerCabal(player.getObjectId()) == SevenSigns.CABAL_NULL) {
                            showChatWindow(player, val, "dawn_no", false);
                        } else {
                            showChatWindow(player, val, "dawn", false);
                        }
                    } else {
                        if (SevenSigns.getInstance().getPlayerCabal(player.getObjectId()) == SevenSigns.CABAL_NULL) {
                            showChatWindow(player, val, "dusk_no", false);
                        } else {
                            showChatWindow(player, val, "dusk", false);
                        }
                    }
                    break;
                }
                case 21: {
                    if (!SevenSigns.getInstance().isCompetitionPeriod()) {
                        showChatWindow(player);
                        return;
                    }

                    final int contribStoneId = Integer.parseInt(command.substring(14, 18));
                    long score = SevenSigns.getInstance().getPlayerContribScore(player.getObjectId());
                    long contributionCount = 0;
                    long redContrib = 0;
                    long greenContrib = 0;
                    long blueContrib = 0;

                    try {
                        contributionCount = Long.parseLong(command.substring(19).trim());
                    } catch (Exception nfe) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 6, "dawn_failure", false);
                        } else {
                            showChatWindow(player, 6, "dusk_failure", false);
                        }
                        break;
                    }

                    switch (contribStoneId) {
                        case SevenSigns.SEAL_STONE_BLUE_ID: {
                            blueContrib = Math.min(
                                    contributionCount,
                                    (GameSettings.SEVEN_SIGNS.get().maxContribution() - score)
                                            / SevenSigns.BLUE_CONTRIB_POINTS);
                            break;
                        }
                        case SevenSigns.SEAL_STONE_GREEN_ID: {
                            greenContrib = Math.min(
                                    contributionCount,
                                    (GameSettings.SEVEN_SIGNS.get().maxContribution() - score)
                                            / SevenSigns.GREEN_CONTRIB_POINTS);
                            break;
                        }
                        case SevenSigns.SEAL_STONE_RED_ID: {
                            redContrib = Math.min(
                                    contributionCount,
                                    (GameSettings.SEVEN_SIGNS.get().maxContribution() - score)
                                            / SevenSigns.RED_CONTRIB_POINTS);
                            break;
                        }
                    }

                    final OptionalLong added = contributeStones(player, redContrib, greenContrib, blueContrib);
                    if ((contributionCount > 0) && ((redContrib + greenContrib + blueContrib) <= 0)) {
                        player.tell(MessageKey.CONTRIBUTION_LEVEL_HAS_EXCEEDED_THE_LIMIT_YOU_MAY_NOT_CONTINUE);
                    } else if (added.isEmpty()) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 6, "dawn_low_stones", false);
                        } else {
                            showChatWindow(player, 6, "dusk_low_stones", false);
                        }
                    } else {
                        score = added.getAsLong();
                        sm = MessageShown.builder(MessageKey.YOUR_CONTRIBUTION_SCORE_HAS_INCREASED_BY_S1);
                        sm.number(score);
                        player.tell(sm.build());

                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 6, "dawn", false);
                        } else {
                            showChatWindow(player, 6, "dusk", false);
                        }
                    }
                    break;
                }
                case 6: // Contribute Seal Stones
                {
                    if (!SevenSigns.getInstance().isCompetitionPeriod()) {
                        showChatWindow(player);
                        return;
                    }

                    stoneType = Integer.parseInt(command.substring(13));

                    final Item blueStones = player.getInventory().getItemByItemId(SevenSigns.SEAL_STONE_BLUE_ID);
                    final Item greenStones = player.getInventory().getItemByItemId(SevenSigns.SEAL_STONE_GREEN_ID);
                    final Item redStones = player.getInventory().getItemByItemId(SevenSigns.SEAL_STONE_RED_ID);
                    final long blueStoneCount = blueStones == null ? 0 : blueStones.getCount();
                    final long greenStoneCount = greenStones == null ? 0 : greenStones.getCount();
                    final long redStoneCount = redStones == null ? 0 : redStones.getCount();
                    long contribScore = SevenSigns.getInstance().getPlayerContribScore(player.getObjectId());
                    if (contribScore >= GameSettings.SEVEN_SIGNS.get().maxContribution()) {
                        player.tell(MessageKey.CONTRIBUTION_LEVEL_HAS_EXCEEDED_THE_LIMIT_YOU_MAY_NOT_CONTINUE);
                    } else {
                        long redContribCount = 0;
                        long greenContribCount = 0;
                        long blueContribCount = 0;
                        String contribStoneColor = null;
                        String stoneColorContr = null;
                        long stoneCountContr = 0;
                        int stoneIdContr = 0;

                        switch (stoneType) {
                            case 1: {
                                contribStoneColor = "Blue";
                                stoneColorContr = "blue";
                                stoneIdContr = SevenSigns.SEAL_STONE_BLUE_ID;
                                stoneCountContr = blueStoneCount;
                                break;
                            }
                            case 2: {
                                contribStoneColor = "Green";
                                stoneColorContr = "green";
                                stoneIdContr = SevenSigns.SEAL_STONE_GREEN_ID;
                                stoneCountContr = greenStoneCount;
                                break;
                            }
                            case 3: {
                                contribStoneColor = "Red";
                                stoneColorContr = "red";
                                stoneIdContr = SevenSigns.SEAL_STONE_RED_ID;
                                stoneCountContr = redStoneCount;
                                break;
                            }
                            case 4: {
                                long tempContribScore = contribScore;
                                redContribCount =
                                        (GameSettings.SEVEN_SIGNS.get().maxContribution() - tempContribScore)
                                                / SevenSigns.RED_CONTRIB_POINTS;
                                if (redContribCount > redStoneCount) {
                                    redContribCount = redStoneCount;
                                }

                                tempContribScore += redContribCount * SevenSigns.RED_CONTRIB_POINTS;
                                greenContribCount =
                                        (GameSettings.SEVEN_SIGNS.get().maxContribution() - tempContribScore)
                                                / SevenSigns.GREEN_CONTRIB_POINTS;
                                if (greenContribCount > greenStoneCount) {
                                    greenContribCount = greenStoneCount;
                                }

                                tempContribScore += greenContribCount * SevenSigns.GREEN_CONTRIB_POINTS;
                                blueContribCount =
                                        (GameSettings.SEVEN_SIGNS.get().maxContribution() - tempContribScore)
                                                / SevenSigns.BLUE_CONTRIB_POINTS;
                                if (blueContribCount > blueStoneCount) {
                                    blueContribCount = blueStoneCount;
                                }

                                final OptionalLong added =
                                        contributeStones(player, redContribCount, greenContribCount, blueContribCount);
                                if (added.isEmpty() && ((redStoneCount + greenStoneCount + blueStoneCount) > 0)) {
                                    player.tell(
                                            MessageKey.CONTRIBUTION_LEVEL_HAS_EXCEEDED_THE_LIMIT_YOU_MAY_NOT_CONTINUE);
                                } else if (added.isEmpty()) {
                                    if (this instanceof DawnPriest) {
                                        showChatWindow(player, val, "dawn_no_stones", false);
                                    } else {
                                        showChatWindow(player, val, "dusk_no_stones", false);
                                    }
                                } else {
                                    contribScore = added.getAsLong();
                                    sm = MessageShown.builder(MessageKey.YOUR_CONTRIBUTION_SCORE_HAS_INCREASED_BY_S1);
                                    sm.number(contribScore);
                                    player.tell(sm.build());

                                    if (this instanceof DawnPriest) {
                                        showChatWindow(player, 6, "dawn", false);
                                    } else {
                                        showChatWindow(player, 6, "dusk", false);
                                    }
                                }
                                return;
                            }
                        }

                        if (this instanceof DawnPriest) {
                            path = SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_6_dawn_contribute.htm";
                        } else {
                            path = SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_6_dusk_contribute.htm";
                        }

                        String contentContr = HtmCache.getInstance().getHtm(player, path);
                        if (contentContr != null) {
                            contentContr = contentContr.replace("%contribStoneColor%", contribStoneColor);
                            contentContr = contentContr.replace("%stoneColor%", stoneColorContr);
                            contentContr = contentContr.replace("%stoneCount%", String.valueOf(stoneCountContr));
                            contentContr = contentContr.replace("%stoneItemId%", String.valueOf(stoneIdContr));
                            contentContr = contentContr.replace("%objectId%", String.valueOf(getObjectId()));

                            final HtmlDialog html = new HtmlDialog(getObjectId());
                            html.setHtml(contentContr);
                            player.showHtml(html);
                        } else {
                            log.warn("Problem with HTML text {}", path);
                        }
                    }
                    break;
                }
                case 7: // Exchange Ancient Adena for Adena
                {
                    long ancientAdenaConvert = 0;

                    try {
                        ancientAdenaConvert =
                                Long.parseLong(command.substring(13).trim());
                    } catch (NumberFormatException e) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "blkmrkt_3.htm");
                        break;
                    } catch (StringIndexOutOfBoundsException e) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "blkmrkt_3.htm");
                        break;
                    }

                    if (ancientAdenaConvert < 1) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "blkmrkt_3.htm");
                        break;
                    }

                    final Refusal refusal = ItemTransfers.transfer(
                            ItemProcessType.SELL,
                            List.of(
                                    Transfer.take(
                                            Inventory.ANCIENT_ADENA_ID, ancientAdenaConvert, player.getInventory()),
                                    Transfer.give(Inventory.ADENA_ID, ancientAdenaConvert, player.getInventory())),
                            player,
                            this);
                    if (refusal == Refusal.NOT_HELD) {
                        showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "blkmrkt_4.htm");
                        break;
                    }
                    if (refusal != null) {
                        player.getPort().emit(MessageShown.of(refusal.message()));
                        break;
                    }

                    player.getPort().emit(Items.lost(Inventory.ANCIENT_ADENA_ID, ancientAdenaConvert));
                    player.getPort().emit(Items.earned(Inventory.ADENA_ID, ancientAdenaConvert));
                    showChatWindow(player, SevenSigns.SEVEN_SIGNS_HTML_PATH + "blkmrkt_5.htm");
                    break;
                }
                case 9: // Receive Contribution Rewards
                {
                    final int playerCabal = SevenSigns.getInstance().getPlayerCabal(player.getObjectId());
                    final int winningCabal = SevenSigns.getInstance().getCabalHighestScore();
                    if (SevenSigns.getInstance().isSealValidationPeriod() && (playerCabal == winningCabal)) {
                        // The reward taken and the ancient adena it pays commit together.
                        final int ancientAdenaReward = WorldPartition.writeBehind()
                                .move(() -> {
                                    final int reward =
                                            SevenSigns.getInstance().getAncientAdenaReward(player.getObjectId(), true);
                                    if (reward >= 3) {
                                        Items.grant(
                                                ItemProcessType.REWARD,
                                                player,
                                                Inventory.ANCIENT_ADENA_ID,
                                                reward,
                                                this);
                                    }
                                    return reward;
                                });
                        if (ancientAdenaReward < 3) {
                            if (this instanceof DawnPriest) {
                                showChatWindow(player, 9, "dawn_b", false);
                            } else {
                                showChatWindow(player, 9, "dusk_b", false);
                            }
                            break;
                        }

                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 9, "dawn_a", false);
                        } else {
                            showChatWindow(player, 9, "dusk_a", false);
                        }
                    }
                    break;
                }
                case 11: // Teleport to Hunting Grounds
                {
                    try {
                        final String portInfo = command.substring(14).trim();
                        final StringTokenizer st = new StringTokenizer(portInfo);
                        final int x = Integer.parseInt(st.nextToken());
                        final int y = Integer.parseInt(st.nextToken());
                        final int z = Integer.parseInt(st.nextToken());
                        final long ancientAdenaCost = Long.parseLong(st.nextToken());
                        final List<ItemHolder> fee =
                                List.of(new ItemHolder(Inventory.ANCIENT_ADENA_ID, ancientAdenaCost));
                        if (!Items.chargeAll(ItemProcessType.FEE, player, fee, this)) {
                            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
                            break;
                        }

                        player.teleToLocation(x, y, z);
                    } catch (Exception e) {
                        log.warn("SevenSigns: Error occurred while teleporting player: {}", e.getMessage(), e);
                    }
                    break;
                }
                case 16: {
                    if (this instanceof DawnPriest) {
                        showChatWindow(player, val, "dawn", false);
                    } else {
                        showChatWindow(player, val, "dusk", false);
                    }
                    break;
                }
                case 17: // Exchange Seal Stones for Ancient Adena (Type Choice)
                {
                    stoneType = Integer.parseInt(command.substring(14));
                    int stoneId = 0;
                    long stoneCount = 0;
                    int stoneValue = 0;
                    String stoneColor = null;

                    switch (stoneType) {
                        case 1: {
                            stoneColor = "blue";
                            stoneId = SevenSigns.SEAL_STONE_BLUE_ID;
                            stoneValue = SevenSigns.SEAL_STONE_BLUE_VALUE;
                            break;
                        }
                        case 2: {
                            stoneColor = "green";
                            stoneId = SevenSigns.SEAL_STONE_GREEN_ID;
                            stoneValue = SevenSigns.SEAL_STONE_GREEN_VALUE;
                            break;
                        }
                        case 3: {
                            stoneColor = "red";
                            stoneId = SevenSigns.SEAL_STONE_RED_ID;
                            stoneValue = SevenSigns.SEAL_STONE_RED_VALUE;
                            break;
                        }
                        case 4: {
                            final long blueStoneCountAll =
                                    player.getInventory().getInventoryItemCount(SevenSigns.SEAL_STONE_BLUE_ID, -1);
                            final long greenStoneCountAll =
                                    player.getInventory().getInventoryItemCount(SevenSigns.SEAL_STONE_GREEN_ID, -1);
                            final long redStoneCountAll =
                                    player.getInventory().getInventoryItemCount(SevenSigns.SEAL_STONE_RED_ID, -1);
                            if (SevenSigns.calcAncientAdenaReward(
                                            blueStoneCountAll, greenStoneCountAll, redStoneCountAll)
                                    == 0) {
                                if (this instanceof DawnPriest) {
                                    showChatWindow(player, 18, "dawn_no_stones", false);
                                } else {
                                    showChatWindow(player, 18, "dusk_no_stones", false);
                                }
                                return;
                            }

                            final long ancientAdenaRewardAll = SevenSigns.calcAncientAdenaReward(
                                    takeStones(player, SevenSigns.SEAL_STONE_BLUE_ID, blueStoneCountAll),
                                    takeStones(player, SevenSigns.SEAL_STONE_GREEN_ID, greenStoneCountAll),
                                    takeStones(player, SevenSigns.SEAL_STONE_RED_ID, redStoneCountAll));
                            Items.grant(
                                    ItemProcessType.REWARD,
                                    player,
                                    Inventory.ANCIENT_ADENA_ID,
                                    ancientAdenaRewardAll,
                                    this);
                            if (this instanceof DawnPriest) {
                                showChatWindow(player, 18, "dawn", false);
                            } else {
                                showChatWindow(player, 18, "dusk", false);
                            }
                            return;
                        }
                    }

                    final Item stoneInstance = player.getInventory().getItemByItemId(stoneId);
                    if (stoneInstance != null) {
                        stoneCount = stoneInstance.getCount();
                    }

                    if (this instanceof DawnPriest) {
                        path = SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_17_dawn.htm";
                    } else {
                        path = SevenSigns.SEVEN_SIGNS_HTML_PATH + "signs_17_dusk.htm";
                    }

                    String content = HtmCache.getInstance().getHtm(player, path);
                    if (content != null) {
                        content = content.replace("%stoneColor%", stoneColor);
                        content = content.replace("%stoneValue%", String.valueOf(stoneValue));
                        content = content.replace("%stoneCount%", String.valueOf(stoneCount));
                        content = content.replace("%stoneItemId%", String.valueOf(stoneId));
                        content = content.replace("%objectId%", String.valueOf(getObjectId()));

                        final HtmlDialog html = new HtmlDialog(getObjectId());
                        html.setHtml(content);
                        player.showHtml(html);
                    } else {
                        log.warn("Problem with HTML text {}signs_17.htm: {}", SevenSigns.SEVEN_SIGNS_HTML_PATH, path);
                    }
                    break;
                }
                case 18: // Exchange Seal Stones for Ancient Adena
                {
                    final int convertStoneId = Integer.parseInt(command.substring(14, 18));
                    long convertCount = 0;

                    try {
                        convertCount = Long.parseLong(command.substring(19).trim());
                    } catch (Exception nfe) {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 18, "dawn_failed", false);
                        } else {
                            showChatWindow(player, 18, "dusk_failed", false);
                        }
                        break;
                    }

                    final Item convertItem = player.getInventory().getItemByItemId(convertStoneId);
                    if (convertItem != null) {
                        long ancientAdenaReward = 0;
                        final long totalCount = convertItem.getCount();
                        if ((convertCount <= totalCount) && (convertCount > 0)) {
                            switch (convertStoneId) {
                                case SevenSigns.SEAL_STONE_BLUE_ID: {
                                    ancientAdenaReward = SevenSigns.calcAncientAdenaReward(convertCount, 0, 0);
                                    break;
                                }
                                case SevenSigns.SEAL_STONE_GREEN_ID: {
                                    ancientAdenaReward = SevenSigns.calcAncientAdenaReward(0, convertCount, 0);
                                    break;
                                }
                                case SevenSigns.SEAL_STONE_RED_ID: {
                                    ancientAdenaReward = SevenSigns.calcAncientAdenaReward(0, 0, convertCount);
                                    break;
                                }
                            }

                            if (Items.charge(ItemProcessType.FEE, player, convertStoneId, convertCount, this)) {
                                Items.grant(
                                        ItemProcessType.REWARD,
                                        player,
                                        Inventory.ANCIENT_ADENA_ID,
                                        ancientAdenaReward,
                                        this);
                                if (this instanceof DawnPriest) {
                                    showChatWindow(player, 18, "dawn", false);
                                } else {
                                    showChatWindow(player, 18, "dusk", false);
                                }
                            }
                        } else {
                            if (this instanceof DawnPriest) {
                                showChatWindow(player, 18, "dawn_low_stones", false);
                            } else {
                                showChatWindow(player, 18, "dusk_low_stones", false);
                            }
                            break;
                        }
                    } else {
                        if (this instanceof DawnPriest) {
                            showChatWindow(player, 18, "dawn_no_stones", false);
                        } else {
                            showChatWindow(player, 18, "dusk_no_stones", false);
                        }
                        break;
                    }
                    break;
                }
                case 19: // Seal Information (for when joining a cabal)
                {
                    final int chosenSeal = Integer.parseInt(command.substring(16));
                    final String fileSuffix =
                            SevenSigns.getSealName(chosenSeal, true) + "_" + SevenSigns.getCabalShortName(cabal);
                    showChatWindow(player, val, fileSuffix, false);
                    break;
                }
                case 20: // Seal Status (for when joining a cabal)
                {
                    final StringBuilder contentBuffer = new StringBuilder();
                    if (this instanceof DawnPriest) {
                        contentBuffer.append(
                                "<html><body>Priest of Dawn:<br><font color=\"LEVEL\">[ Seal Status ]</font><br>");
                    } else {
                        contentBuffer.append(
                                "<html><body>Dusk Priestess:<br><font color=\"LEVEL\">[ Status of the Seals"
                                        + " ]</font><br>");
                    }

                    for (int i = 1; i < 4; i++) {
                        final int sealOwner = SevenSigns.getInstance().getSealOwner(i);
                        if (sealOwner != SevenSigns.CABAL_NULL) {
                            contentBuffer.append("[" + SevenSigns.getSealName(i, false) + ": "
                                    + SevenSigns.getCabalName(sealOwner) + "]<br>");
                        } else {
                            contentBuffer.append("[" + SevenSigns.getSealName(i, false) + ": Nothingness]<br>");
                        }
                    }

                    contentBuffer.append(
                            "<a action=\"bypass -h npc_" + getObjectId() + "_Chat 0\">Go back.</a></body></html>");

                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setHtml(contentBuffer.toString());
                    player.showHtml(html);
                    break;
                }
                default: {
                    showChatWindow(player, val, null, false);
                    break;
                }
            }
        } else {
            super.onBypassFeedback(player, command);
        }
    }

    private long takeStones(Player player, int stoneId, long count) {
        return (count > 0) && Items.charge(ItemProcessType.FEE, player, stoneId, count, this) ? count : 0;
    }

    /** The fee applies only after the second class transfer, and not to a castle owner (retail). */
    private boolean payJoinFee(Player player, int cabal) {
        final SevenSignsSettings settings = GameSettings.SEVEN_SIGNS.get();
        if ((settings.dawnFee() == 0)
                || (cabal != SevenSigns.CABAL_DAWN)
                || (player.getPlayerClass().level() < 2)) {
            return true;
        }

        final Clan clan = player.getClan();
        return ((clan != null) && (clan.getCastleId() > 0))
                || Items.charge(
                        ItemProcessType.FEE, player, settings.certificate().item(), 1, this)
                || Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, settings.dawnFee(), this);
    }

    /**
     * The stones and the contribution they buy commit together.
     *
     * @return the contribution score the stones added, empty when none was taken
     */
    private OptionalLong contributeStones(Player player, long red, long green, long blue) {
        return WorldPartition.writeBehind().move(() -> {
            final boolean asksForAny = (Math.min(red, Math.min(green, blue)) >= 0) && ((red + green + blue) > 0);
            final List<ItemHolder> stones = List.of(
                    new ItemHolder(SevenSigns.SEAL_STONE_RED_ID, red),
                    new ItemHolder(SevenSigns.SEAL_STONE_GREEN_ID, green),
                    new ItemHolder(SevenSigns.SEAL_STONE_BLUE_ID, blue));
            return asksForAny && Items.chargeAll(ItemProcessType.FEE, player, stones, this)
                    ? OptionalLong.of(
                            SevenSigns.getInstance().addPlayerStoneContrib(player.getObjectId(), blue, green, red))
                    : OptionalLong.empty();
        });
    }

    private void showChatWindow(Player player, int value, String suffix, boolean isDescription) {
        String filename = SevenSigns.SEVEN_SIGNS_HTML_PATH;
        filename += (isDescription) ? "desc_" + value : "signs_" + value;
        filename += (suffix != null) ? "_" + suffix + ".htm" : ".htm";
        showChatWindow(player, filename);
    }
}
