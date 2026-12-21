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
package app.l2nx.highfive.handler;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.managers.CaptchaManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** Finds the meaning of a link in its text, for the action types without a handler of their own. */
@Slf4j
@Component
class LinkCommandRoute implements UntypedLinks {
    private static final int LOGGED_COMMAND_LENGTH = 100;

    // The hero lists, the arena switch, the manor and the captcha: windows of the client that build their command.
    private static final List<String> BUILT_BY_CLIENT =
            List.of("_match", "_diary", "_olympiad?command", "manor_menu_select", "report");

    @Override
    public boolean isBuiltByClient(String link) {
        return CommunityBoardHandler.TABS.contains(link)
                || BUILT_BY_CLIENT.stream().anyMatch(link::startsWith);
    }

    @Override
    public void refused(Player player, String link) {
        // Only the board: a player who clicks in a window that was replaced meanwhile is a common case.
        if (CommunityBoardHandler.getInstance().isCommunityBoardCommand(link)) {
            log.warn("{} sent a community board bypass the server did not issue: [{}]", player, printable(link));
        }
    }

    @Override
    public void follow(Player player, Npc npc, String command) {
        try {
            if (npc == null) {
                // The class master opens its popup without an NPC and learns of a click in it only here.
                EventDispatcher.getInstance().notifyEventAsync(new OnPlayerBypass(player, command), player);
            }

            if (command.startsWith("admin_")) {
                AdminCommandHandler.getInstance().onCommand(player, command, true);
            } else if (CommunityBoardHandler.getInstance().isCommunityBoardCommand(command)) {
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

                player.getPort().emit(ActionCancelled.INSTANCE);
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

                    player.getPort().emit(ActionCancelled.INSTANCE);
                } catch (NumberFormatException nfe) {
                    log.warn("NFE for command [{}] {}", printable(command), nfe.getMessage());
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
                    handler.onCommand(command, player, npc);
                } else {
                    log.warn("{} followed a link no handler knows: [{}]", player, printable(command));
                }
            }
        } catch (Exception e) {
            final boolean wrongArguments = (e instanceof NumberFormatException)
                    || (e instanceof IndexOutOfBoundsException)
                    || (e instanceof NoSuchElementException);
            if (wrongArguments && isBuiltByClient(command)) {
                // Without the exception: its message repeats the arguments as the client sent them.
                log.warn("{} sent a command with wrong arguments: [{}]", player, printable(command));
            } else {
                log.warn("The link [{}] of {} failed", printable(command), player, e);
            }
        }
    }

    private static void comeHere(Player player) {
        final WorldObject target = player.getTarget();
        if ((target != null) && target.isNpc()) {
            final Npc npc = target.asNpc();
            npc.setTarget(player);
            npc.getAI().setIntentionMoveTo(player.getLocation());
        }
    }

    // Control characters would forge log lines.
    private static String printable(String command) {
        return StringUtils.abbreviate(command.replaceAll("\\p{Cntrl}", "?"), LOGGED_COMMAND_LENGTH);
    }
}
