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
package app.l2nx.highfive.handler;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.ClientCommand;
import app.l2nx.highfive.html.ClientCommand.AnswerCaptcha;
import app.l2nx.highfive.html.ClientCommand.OpenBoard;
import app.l2nx.highfive.html.ClientCommand.OpenCaptcha;
import app.l2nx.highfive.html.ClientCommand.SelectManorMenu;
import app.l2nx.highfive.html.ClientCommand.ShowHeroDiary;
import app.l2nx.highfive.html.ClientCommand.ShowHeroFights;
import app.l2nx.highfive.html.ClientCommand.WatchOlympiadArena;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.html.UntypedLinks;
import app.l2nx.highfive.managers.CaptchaManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.script.QuestState;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** Finds the meaning of a link in its text, for the action types without a handler of their own. */
@Slf4j
@Component
class LinkCommandRoute implements UntypedLinks {
    private static final int LOGGED_COMMAND_LENGTH = 100;
    private static final String PAGE_LINK = "link ";

    @Override
    public boolean followBuiltByClient(Player player, String link) {
        try {
            return run(player, link);
        } catch (Exception e) {
            log.warn("The command [{}] of {} failed", printable(link), player, e);
            return true;
        }
    }

    /** @return {@code false} when the client builds no such command */
    private static boolean run(Player player, String link) {
        switch (ClientCommand.parse(link)) {
            case null -> {
                return false;
            }
            case ShowHeroFights(int classId, int page) -> {
                final int hero = Hero.getInstance().getHeroByClass(classId);
                if (hero > 0) {
                    Hero.getInstance().showHeroFights(player, classId, hero, page);
                }
            }
            case ShowHeroDiary(int classId, int page) -> {
                final int hero = Hero.getInstance().getHeroByClass(classId);
                if (hero > 0) {
                    Hero.getInstance().showHeroDiary(player, classId, hero, page);
                }
            }
            case WatchOlympiadArena(int arena) -> {
                final IBypassHandler handler = BypassHandler.getInstance().getHandler("arenachange");
                if (handler != null) {
                    handler.onCommand("arenachange " + (arena - 1), player, null);
                }
            }
            case SelectManorMenu menu -> selectManorMenu(player, menu);
            case OpenBoard(String board) -> CommunityBoardHandler.getInstance().handleParseCommand(board, player);
            case OpenCaptcha() -> CaptchaManager.getInstance().open(player);
            case AnswerCaptcha(String code) -> CaptchaManager.getInstance().answer(player, code);
        }
        return true;
    }

    private static void selectManorMenu(Player player, SelectManorMenu menu) {
        final Npc manager = Talks.npcOf(player);
        if (GeneralConfig.ALLOW_MANOR
                && (manager != null)
                && manager.canInteract(player)
                && EventDispatcher.getInstance().hasListener(EventType.ON_NPC_MANOR_BYPASS, manager)) {
            EventDispatcher.getInstance()
                    .notifyEventAsync(
                            OnNpcManorBypass.builder()
                                    .player(player)
                                    .target(manager)
                                    .request(menu.request())
                                    .manorId(menu.castleId())
                                    .nextPeriod(menu.nextPeriod())
                                    .build(),
                            manager);
        }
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
            if (command.equals("come_here") && player.isGM()) {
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
            } else {
                final IBypassHandler handler = BypassHandler.getInstance().getHandler(command);
                if (handler != null) {
                    handler.onCommand(command, player, npc);
                } else {
                    log.warn("{} followed a link no handler knows: [{}]", player, printable(command));
                }
            }
        } catch (Exception e) {
            log.warn("The link [{}] of {} failed", printable(command), player, e);
        }
    }

    @Override
    public void followTutorial(Player player, String link) {
        final boolean toPage = link.startsWith(PAGE_LINK);
        final String command = toPage ? link.substring(PAGE_LINK.length()) : link;
        final IBypassHandler handler = BypassHandler.getInstance().getHandler(command);
        if (handler != null) {
            handler.onCommand(command, player, null);
        } else {
            final QuestState tutorial = player.getQuestState("Q00255_Tutorial");
            if (tutorial != null) {
                tutorial.getQuest().notifyEvent((toPage ? "TL:" : "TC:") + command, null, player);
            }
        }

        if (!toPage && EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_BYPASS, player)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnPlayerBypass(player, command), player);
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
