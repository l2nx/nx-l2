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
package app.l2nx.highfive.scripts.handlers.chat.commands.user;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Duration;

/**
 * Unstuck user command.
 */
public class Unstuck implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {52};

    /** The client has a message and a skill for it. */
    private static final Duration RETAIL_ESCAPE = Duration.ofMinutes(5);

    @Override
    public boolean onCommand(int id, Player player) {
        if (EventPlayers.isRegistered(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        } else if (player.isJailed()) {
            player.tell(ScriptText.UNSTUCK_IN_JAIL);
            return false;
        }

        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED
                && !FactionSides.isGood(player)
                && !FactionSides.isEvil(player)) {
            player.tell(ScriptText.UNSTUCK_NEUTRAL);
            return false;
        }

        final Duration escapeAfter = GameSettings.TELEPORT.get().escapeAfter();
        final int unstuckTimer = player.getAccessLevel().isGm() ? 1000 : (int) escapeAfter.toMillis();
        if (OlympiadMatches.isInArena(player)) {
            player.tell(MessageKey.YOU_CANNOT_USE_THAT_SKILL_IN_A_GRAND_OLYMPIAD_MATCH);
            return false;
        }

        if (player.isCastingNow()
                || player.isMovementDisabled()
                || player.isMuted()
                || player.isAlikeDead()
                || Observers.isObserver(player)
                || CombatFlags.isHeldBy(player)) {
            return false;
        }

        final Skill escape = SkillData.getInstance().getSkill(2099, 1); // 5 minutes escape
        final Skill gmEscape = SkillData.getInstance().getSkill(2100, 1); // 1 second escape
        if (player.getAccessLevel().isGm()) {
            if (gmEscape != null) {
                player.doCast(gmEscape);
                return true;
            }

            player.tell(ScriptText.ESCAPE_IN_A_SECOND);
        } else if (escapeAfter.equals(RETAIL_ESCAPE) && (escape != null)) {
            // If unstuck is default (5min), send retail system message.
            player.tell(MessageKey.YOU_ARE_STUCK_YOU_WILL_BE_TRANSPORTED_TO_THE_NEAREST_VILLAGE_IN_FIVE_MINUTES);
            player.stopMove(null);
            player.abortCast();
            player.doCast(escape);
            return true;
        } else {
            if (escapeAfter.toSeconds() > 100) {
                player.tell(ServerTextShown.builder(ScriptText.ESCAPE_IN_MINUTES)
                        .number(unstuckTimer / 60000)
                        .build());
            } else {
                player.tell(ServerTextShown.builder(ScriptText.ESCAPE_IN_SECONDS)
                        .number(unstuckTimer / 1000)
                        .build());
            }
        }

        player.getAI().setIntentionIdle();

        // SoE Animation section
        player.setTarget(player);

        Replication.emit(player, SkillAnimationPlayed.of(player, 1050, 1, unstuckTimer));
        player.tell(GaugeShown.full(player, Gauge.CAST, unstuckTimer));
        // End SoE Animation section

        Casts.hold(player, unstuckTimer, new EscapeFinalizer(player));
        return true;
    }

    private static class EscapeFinalizer implements Runnable {
        private final Player player;

        protected EscapeFinalizer(Player player) {
            this.player = player;
        }

        @Override
        public void run() {
            if (player.isDead()) {
                return;
            }

            SevenSignsDungeon.setInside(player, false);
            player.setInstanceId(0);
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
