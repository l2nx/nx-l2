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
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.util.concurrent.TimeUnit;

/**
 * Unstuck user command.
 */
public class Unstuck implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {52};

    @Override
    public boolean onCommand(int id, Player player) {
        if (player.isRegisteredOnEvent()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        } else if (player.isJailed()) {
            player.tell(ScriptText.UNSTUCK_IN_JAIL);
            return false;
        }

        if (FactionSystemConfig.FACTION_SYSTEM_ENABLED && !player.isGood() && !player.isEvil()) {
            player.tell(ScriptText.UNSTUCK_NEUTRAL);
            return false;
        }

        final int unstuckTimer = (player.getAccessLevel().isGm() ? 1000 : PlayerConfig.UNSTUCK_INTERVAL * 1000);
        if (player.isInOlympiadMode()) {
            player.tell(MessageKey.YOU_CANNOT_USE_THAT_SKILL_IN_A_GRAND_OLYMPIAD_MATCH);
            return false;
        }

        if (player.isCastingNow()
                || player.isMovementDisabled()
                || player.isMuted()
                || player.isAlikeDead()
                || player.inObserverMode()
                || player.isCombatFlagEquipped()) {
            return false;
        }

        player.forceIsCasting(GameTime.ticks() + (unstuckTimer / GameTime.MILLIS_IN_TICK));

        final Skill escape = SkillData.getInstance().getSkill(2099, 1); // 5 minutes escape
        final Skill gmEscape = SkillData.getInstance().getSkill(2100, 1); // 1 second escape
        if (player.getAccessLevel().isGm()) {
            if (gmEscape != null) {
                player.doCast(gmEscape);
                return true;
            }

            player.tell(ScriptText.ESCAPE_IN_A_SECOND);
        } else if ((PlayerConfig.UNSTUCK_INTERVAL == 300) && (escape != null)) {
            // If unstuck is default (5min), send retail system message.
            player.tell(MessageKey.YOU_ARE_STUCK_YOU_WILL_BE_TRANSPORTED_TO_THE_NEAREST_VILLAGE_IN_FIVE_MINUTES);
            player.stopMove(null);
            player.abortCast();
            player.doCast(escape);
            return true;
        } else {
            if (PlayerConfig.UNSTUCK_INTERVAL > 100) {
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
        Cooldowns.turnSkillsOff(player);

        Replication.emit(player, SkillAnimationPlayed.of(player, 1050, 1, unstuckTimer));
        player.tell(GaugeShown.full(player, Gauge.CAST, unstuckTimer));
        // End SoE Animation section

        // continue execution later
        player.setSkillCast(
                WorldPartition.loop().schedule(new EscapeFinalizer(player), unstuckTimer, TimeUnit.MILLISECONDS));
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

            player.setIn7sDungeon(false);
            Cooldowns.turnSkillsOn(player);
            player.setCastingNow(false);
            player.setInstanceId(0);
            player.teleToLocation(TeleportWhereType.TOWN);
        }
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
