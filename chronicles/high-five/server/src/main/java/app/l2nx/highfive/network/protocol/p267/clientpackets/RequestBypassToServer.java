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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.BypassHandler;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.handler.IBypassHandler;
import app.l2nx.highfive.managers.CaptchaManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NpcHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import app.l2nx.highfive.util.LocationUtil;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;

/**
 * @version $Revision: 1.12.4.5 $ $Date: 2005/04/11 10:06:11 $
 */
@Slf4j
public class RequestBypassToServer extends ClientPacket {
    private static final int LOGGED_COMMAND_LENGTH = 100;

    private static final String[] possibleNonHtmlCommands = {
        "item_", "_match", "_diary", "_olympiad?command", "manor_menu_select", "report"
    };

    // S
    private String command;

    @Override
    protected void readImpl() {
        command = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (command.isEmpty()) {
            log.warn("{} sent empty bypass!", player);
            Disconnection.of(getClient(), player).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
            return;
        }

        // Before the cache check, so a flood of forged bypasses is throttled before it is logged.
        if (!getClient().getFloodProtectors().canUseServerBypass()) {
            return;
        }

        // The board handlers trust their arguments, so a board command runs only as the server issued it.
        final boolean boardCommand = CommunityBoardHandler.getInstance().isCommunityBoardCommand(command);
        boolean requiresBypassValidation = !ShowBoard.TABS.contains(command);
        if (requiresBypassValidation && !boardCommand) {
            for (String possibleNonHtmlCommand : possibleNonHtmlCommands) {
                if (command.startsWith(possibleNonHtmlCommand)) {
                    requiresBypassValidation = false;
                    break;
                }
            }
        }

        int bypassOriginId = 0;
        if (requiresBypassValidation) {
            bypassOriginId = player.validateHtmlAction(command);
            if (bypassOriginId == -1) {
                if (boardCommand) {
                    log.warn(
                            "{} sent a community board bypass the server did not issue: [{}]",
                            player,
                            command.length() > LOGGED_COMMAND_LENGTH
                                    ? command.substring(0, LOGGED_COMMAND_LENGTH) + "..."
                                    : command);
                }
                return;
            }

            if ((bypassOriginId > 0)
                    && !LocationUtil.isInsideRangeOfObjectId(player, bypassOriginId, Npc.INTERACTION_DISTANCE)) {
                // No logging here, this could be a common case where the player has the html still open and run too far
                // away and then clicks a html action.
                return;
            }
        }

        try {
            if (command.startsWith("admin_")) {
                AdminCommandHandler.getInstance().onCommand(player, command, true);
            } else if (boardCommand) {
                CommunityBoardHandler.getInstance().handleParseCommand(command, player);
            } else if (command.equals("come_here") && player.isGM()) {
                comeHere(player);
            } else if (command.startsWith("npc_")) {
                final int endOfId = command.indexOf('_', 5);
                String id;
                if (endOfId > 0) {
                    id = command.substring(4, endOfId);
                } else {
                    id = command.substring(4);
                }

                if (StringUtils.isNumeric(id)) {
                    final WorldObject object = World.findObject(Integer.parseInt(id));
                    if ((object != null)
                            && object.isNpc()
                            && (endOfId > 0)
                            && player.isInsideRadius2D(object, Npc.INTERACTION_DISTANCE)) {
                        object.asNpc().onBypassFeedback(player, command.substring(endOfId + 1));
                    }
                }

                player.sendPacket(ActionFailed.STATIC_PACKET);
            } else if (command.startsWith("item_")) {
                final int endOfId = command.indexOf('_', 5);
                String id;
                if (endOfId > 0) {
                    id = command.substring(5, endOfId);
                } else {
                    id = command.substring(5);
                }

                try {
                    final Item item = player.getInventory().getItemByObjectId(Integer.parseInt(id));
                    if ((item != null) && (endOfId > 0)) {
                        item.onBypassFeedback(player, command.substring(endOfId + 1));
                    }

                    player.sendPacket(ActionFailed.STATIC_PACKET);
                } catch (NumberFormatException nfe) {
                    log.warn("NFE for command [{}] {}", command, nfe.getMessage());
                }
            } else if (command.startsWith("_match")) {
                final String params = command.substring(command.indexOf('?') + 1);
                final StringTokenizer st = new StringTokenizer(params, "&");
                final int heroclass = Integer.parseInt(st.nextToken().split("=")[1]);
                final int heropage = Integer.parseInt(st.nextToken().split("=")[1]);
                final int heroid = Hero.getInstance().getHeroByClass(heroclass);
                if (heroid > 0) {
                    Hero.getInstance().showHeroFights(player, heroclass, heroid, heropage);
                }
            } else if (command.startsWith("_diary")) {
                final String params = command.substring(command.indexOf('?') + 1);
                final StringTokenizer st = new StringTokenizer(params, "&");
                final int heroclass = Integer.parseInt(st.nextToken().split("=")[1]);
                final int heropage = Integer.parseInt(st.nextToken().split("=")[1]);
                final int heroid = Hero.getInstance().getHeroByClass(heroclass);
                if (heroid > 0) {
                    Hero.getInstance().showHeroDiary(player, heroclass, heroid, heropage);
                }
            } else if (command.startsWith("_olympiad?command")) {
                final int arenaId = Integer.parseInt(command.split("=")[2]);
                final IBypassHandler handler = BypassHandler.getInstance().getHandler("arenachange");
                if (handler != null) {
                    handler.onCommand("arenachange " + (arenaId - 1), player, null);
                }
            } else if (command.startsWith("manor_menu_select")) {
                final Npc lastNpc = player.getLastFolkNPC();
                if (GeneralConfig.ALLOW_MANOR
                        && (lastNpc != null)
                        && lastNpc.canInteract(player)
                        && EventDispatcher.getInstance().hasListener(EventType.ON_NPC_MANOR_BYPASS, lastNpc)) {
                    final String[] split =
                            command.substring(command.indexOf('?') + 1).split("&");
                    final int ask = Integer.parseInt(split[0].split("=")[1]);
                    final int state = Integer.parseInt(split[1].split("=")[1]);
                    final boolean time = split[2].split("=")[1].equals("1");
                    EventDispatcher.getInstance()
                            .notifyEventAsync(
                                    OnNpcManorBypass.builder()
                                            .player(player)
                                            .target(lastNpc)
                                            .request(ask)
                                            .manorId(state)
                                            .nextPeriod(time)
                                            .build(),
                                    lastNpc);
                }
            } else if (command.startsWith("report")) {
                CaptchaManager.getInstance().analyseBypass(command, player);
            } else {
                final IBypassHandler handler = BypassHandler.getInstance().getHandler(command);
                if (handler != null) {
                    if (bypassOriginId > 0) {
                        final WorldObject bypassOrigin = World.findObject(bypassOriginId);
                        if ((bypassOrigin != null) && bypassOrigin.isCreature()) {
                            handler.onCommand(command, player, bypassOrigin.asCreature());
                        } else {
                            handler.onCommand(command, player, null);
                        }
                    } else {
                        handler.onCommand(command, player, null);
                    }
                } else {
                    log.warn("{} sent not handled RequestBypassToServer: [{}]", getClient(), command);
                }
            }
        } catch (Exception e) {
            log.warn("Exception processing bypass from {}: {} {}", player, command, e.getMessage());
            log.warn(ExceptionUtils.getStackTrace(e));
            if (player.isGM()) {
                final StringBuilder sb = new StringBuilder(200);
                sb.append("<html><body>");
                sb.append("Bypass error: " + e + "<br1>");
                sb.append("Bypass command: " + command + "<br1>");
                sb.append("StackTrace:<br1>");
                for (StackTraceElement ste : e.getStackTrace()) {
                    sb.append(ste + "<br1>");
                }
                sb.append("</body></html>");

                // item html
                final NpcHtmlMessage msg = new NpcHtmlMessage(0, 1, sb.toString());
                msg.disableValidation();
                player.sendPacket(msg);
            }
        }

        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_BYPASS, player)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnPlayerBypass(player, command), player);
        }
    }

    /**
     * @param player
     */
    private void comeHere(Player player) {
        final WorldObject obj = player.getTarget();
        if (obj == null) {
            return;
        }

        if (obj instanceof Npc) {
            final Npc temp = obj.asNpc();
            temp.setTarget(player);
            temp.getAI().setIntentionMoveTo(player.getLocation());
        }
    }
}
