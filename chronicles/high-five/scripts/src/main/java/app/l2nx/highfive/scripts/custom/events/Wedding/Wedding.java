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

import app.l2nx.highfive.config.custom.WeddingConfig;
import app.l2nx.highfive.couple.Couple;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CoupleManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillUse;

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
        if (player.getPartnerId() == 0) {
            return "NoPartner.html";
        }

        final Player partner = World.getPlayer(player.getPartnerId());
        if ((partner == null) || !partner.isOnline()) {
            return "NotFound.html";
        }

        if (player.isMarried()) {
            return "Already.html";
        }

        if (player.isMarryAccepted()) {
            return "WaitForPartner.html";
        }

        String htmltext = null;
        if (player.isMarryRequest()) {
            if (!isWearingFormalWear(player) || !isWearingFormalWear(partner)) {
                htmltext = sendHtml(partner, "NoFormal.html", null, null);
            } else {
                player.setMarryRequest(false);
                partner.setMarryRequest(false);
                htmltext = getHtm(player, "Ask.html");
                htmltext = htmltext.replace("%player%", partner.getName());
            }

            return htmltext;
        }

        switch (event) {
            case "ask": {
                if (!isWearingFormalWear(player) || !isWearingFormalWear(partner)) {
                    htmltext = sendHtml(partner, "NoFormal.html", null, null);
                } else {
                    player.setMarryAccepted(true);
                    partner.setMarryRequest(true);

                    sendHtml(partner, "Ask.html", "%player%", player.getName());
                    htmltext = getHtm(player, "Requested.html");
                    htmltext = htmltext.replace("%player%", partner.getName());
                }
                break;
            }
            case "accept": {
                if (!partner.isMarryAccepted()) {
                    player.sendMessage("Your partner has to ask you again.");
                    return null;
                }

                if (!isWearingFormalWear(player) || !isWearingFormalWear(partner)) {
                    htmltext = sendHtml(partner, "NoFormal.html", null, null);
                } else if ((player.getAdena() < WeddingConfig.WEDDING_PRICE)
                        || (partner.getAdena() < WeddingConfig.WEDDING_PRICE)) {
                    htmltext = sendHtml(partner, "Adena.html", "%fee%", String.valueOf(WeddingConfig.WEDDING_PRICE));
                } else if (!player.reduceAdena(
                        ItemProcessType.FEE, WeddingConfig.WEDDING_PRICE, Talks.npcOf(player), true)) {
                    htmltext = sendHtml(partner, "Adena.html", "%fee%", String.valueOf(WeddingConfig.WEDDING_PRICE));
                } else if (!partner.reduceAdena(
                        ItemProcessType.FEE, WeddingConfig.WEDDING_PRICE, Talks.npcOf(player), true)) {
                    player.addAdena(ItemProcessType.REFUND, WeddingConfig.WEDDING_PRICE, Talks.npcOf(player), true);
                    htmltext = sendHtml(partner, "Adena.html", "%fee%", String.valueOf(WeddingConfig.WEDDING_PRICE));
                } else {
                    // Accept the wedding request.
                    player.setMarryAccepted(true);
                    final Couple couple = CoupleManager.getInstance().getCouple(player.getCoupleId());
                    couple.marry();

                    // Messages to the couple
                    player.sendMessage("Congratulations you are married!");
                    player.setMarried(true);
                    player.setMarryRequest(false);
                    partner.sendMessage("Congratulations you are married!");
                    partner.setMarried(true);
                    partner.setMarryRequest(false);

                    // Wedding march
                    player.broadcastPacket(new MagicSkillUse(player, player, 2230, 1, 1, 0));
                    partner.broadcastPacket(new MagicSkillUse(partner, partner, 2230, 1, 1, 0));

                    // Fireworks
                    final Skill skill = CommonSkill.LARGE_FIREWORK.getSkill();
                    if (skill != null) {
                        player.doCast(skill);
                        partner.doCast(skill);
                    }

                    World.broadcastToAllOnlinePlayers("Congratulations to " + player.getName() + " and "
                            + partner.getName() + "! They have been married.");
                    htmltext = sendHtml(partner, "Accepted.html", null, null);
                }
                break;
            }
            case "decline": {
                player.setMarryRequest(false);
                partner.setMarryRequest(false);
                player.setMarryAccepted(false);
                partner.setMarryAccepted(false);

                player.sendMessage("You declined your partner's marriage request.");
                partner.sendMessage("Your partner declined your marriage request.");
                htmltext = sendHtml(partner, "Declined.html", null, null);
                break;
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final String htmltext = getHtm(player, "Start.html");
        return htmltext.replace("%fee%", String.valueOf(WeddingConfig.WEDDING_PRICE));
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
        if (WeddingConfig.WEDDING_FORMALWEAR) {
            final Item formalWear = player.getChestArmorInstance();
            return (formalWear != null) && (formalWear.getId() == FORMAL_WEAR);
        }

        return true;
    }

    public static void main(String[] args) {
        new Wedding();
    }
}
