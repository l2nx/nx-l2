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
package app.l2nx.highfive.scripts.custom.events.Wedding;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.couple.Couples;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.List;

/**
 * Wedding AI.
 * @author Zoey76
 */
public class Wedding extends Script {
    // NPC
    private static final int MANAGER_ID = 50007;

    // Item
    private static final int FORMAL_WEAR = 6408;

    public Wedding() {
        addFirstTalkId(MANAGER_ID);
        addTalkId(MANAGER_ID);
        addStartNpc(MANAGER_ID);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (!Couples.isInCouple(player)) {
            return "NoPartner.html";
        }

        final Player partner = World.getPlayer(Couples.partnerOf(player));
        if ((partner == null) || !partner.isOnline()) {
            return "NotFound.html";
        }

        if (Couples.isMarried(player)) {
            return "Already.html";
        }

        if (Couples.hasGivenVow(player)) {
            return "WaitForPartner.html";
        }

        String htmltext = null;
        switch (event) {
            case "ask": {
                if (!isWearingFormalWear(player) || !isWearingFormalWear(partner)) {
                    htmltext = sendHtml(partner, "NoFormal.html", null, null);
                } else if (Couples.hasGivenVow(partner)) {
                    htmltext = getHtm(player, "Ask.html").replace("%player%", partner.getName());
                } else {
                    Couples.giveVow(player);

                    sendHtml(partner, "Ask.html", "%player%", player.getName());
                    htmltext = getHtm(player, "Requested.html");
                    htmltext = htmltext.replace("%player%", partner.getName());
                }
                break;
            }
            case "accept": {
                if (!Couples.hasGivenVow(partner)) {
                    player.tell(ScriptText.PARTNER_HAS_TO_ASK_AGAIN);
                    return null;
                }

                if (!isWearingFormalWear(player) || !isWearingFormalWear(partner)) {
                    htmltext = sendHtml(partner, "NoFormal.html", null, null);
                } else if (!WorldPartition.writeBehind().move(() -> marry(player, partner))) {
                    htmltext = sendHtml(
                            partner,
                            "Adena.html",
                            "%fee%",
                            String.valueOf(GameSettings.COUPLE.get().price()));
                } else {
                    player.tell(ScriptText.MARRIED);
                    partner.tell(ScriptText.MARRIED);

                    // Wedding march
                    Replication.emit(player, SkillAnimationPlayed.of(player, 2230, 1, 1));
                    Replication.emit(partner, SkillAnimationPlayed.of(partner, 2230, 1, 1));

                    // Fireworks
                    final Skill skill = CommonSkill.LARGE_FIREWORK.getSkill();
                    if (skill != null) {
                        player.doCast(skill);
                        partner.doCast(skill);
                    }

                    World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.WEDDING_CONGRATULATIONS)
                            .player(player.getName())
                            .player(partner.getName())
                            .build());
                    htmltext = sendHtml(partner, "Accepted.html", null, null);
                }
                break;
            }
            case "decline": {
                Couples.refuseToMarry(player, partner);

                player.tell(ScriptText.MARRIAGE_DECLINED);
                partner.tell(ScriptText.MARRIAGE_DECLINED_BY_PARTNER);
                htmltext = sendHtml(partner, "Declined.html", null, null);
                break;
            }
        }

        return htmltext;
    }

    /** One move: they are married in the commit that takes the price. */
    private static boolean marry(Player player, Player partner) {
        if (!payForTheWedding(player, partner)) {
            return false;
        }
        Couples.marry(player, partner);
        return true;
    }

    /** Both pay the price, or nobody does. */
    private static boolean payForTheWedding(Player player, Player partner) {
        if (GameSettings.COUPLE.get().price() == 0) {
            return true;
        }

        final List<Transfer> price = List.of(
                Transfer.take(Inventory.ADENA_ID, GameSettings.COUPLE.get().price(), player.getInventory()),
                Transfer.take(Inventory.ADENA_ID, GameSettings.COUPLE.get().price(), partner.getInventory()));
        if (ItemTransfers.transfer(ItemProcessType.FEE, price, player, partner) != null) {
            return false;
        }

        Items.tell(player, price);
        Items.tell(partner, price);
        return true;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final String htmltext = getHtm(player, "Start.html");
        return htmltext.replace(
                "%fee%", String.valueOf(GameSettings.COUPLE.get().price()));
    }

    private String sendHtml(Player player, String fileName, String regex, String replacement) {
        String html = getHtm(player, fileName);
        if ((regex != null) && (replacement != null)) {
            html = html.replaceAll(regex, replacement);
        }

        player.showHtml(new HtmlDialog(html));
        return html;
    }

    private static boolean isWearingFormalWear(Player player) {
        if (GameSettings.COUPLE.get().formalWear()) {
            final Item formalWear = player.getChestArmorInstance();
            return (formalWear != null) && (formalWear.getId() == FORMAL_WEAR);
        }

        return true;
    }

    public static void main(String[] args) {
        new Wedding();
    }
}
