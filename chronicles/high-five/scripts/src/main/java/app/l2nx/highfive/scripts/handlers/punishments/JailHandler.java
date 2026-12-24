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
package app.l2nx.highfive.scripts.handlers.punishments;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.tasks.player.TeleportTask;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.handler.IPunishmentHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.teleport.EntryPlace;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * This class handles jail punishment.
 * @author UnAfraid, Skache
 */
public class JailHandler implements IPunishmentHandler {
    public JailHandler() {
        // Register global listener.
        Containers.Global()
                .addListener(new ConsumerEventListener(
                        Containers.Global(),
                        EventType.ON_PLAYER_LOGIN,
                        (OnPlayerLogin event) -> onPlayerLogin(event),
                        this));
    }

    private void onPlayerLogin(OnPlayerLogin event) {
        final Player player = event.player();

        final EntryPlace.Reason reason = EntryPlace.reasonOf(player);
        if (reason == EntryPlace.Reason.JAILED) {
            tellOfTheJail(null, player);
        } else if (reason == EntryPlace.Reason.RELEASED) {
            tellOfTheRelease(player);
        } else if (player.isJailed()) {
            // Notify about remaining jail time.
            PunishmentTask task = PunishmentManager.getInstance()
                    .getPunishment(player.getObjectId(), PunishmentAffect.CHARACTER, PunishmentType.JAIL);
            if (task != null) {
                long timeRemaining = task.getExpirationTime() - ClockBridge.wallMillis();
                if (timeRemaining > 0) {
                    player.tell(durationOf(ScriptText.JAIL_TIME_LEFT, timeRemaining));
                } else {
                    player.tell(ScriptText.JAILED_FOREVER);
                }
            }
        }
    }

    @Override
    public void onStart(PunishmentTask task) {
        task.forEachOnlinePlayer(player -> applyToPlayer(task, player));
    }

    @Override
    public void onEnd(PunishmentTask task) {
        task.forEachOnlinePlayer(this::removeFromPlayer);
    }

    /**
     * Applies all punishment effects from the player.
     * @param task
     * @param player
     */
    private void applyToPlayer(PunishmentTask task, Player player) {
        player.setInstanceId(0);

        if (OlympiadManager.getInstance().isRegisteredInComp(player)) {
            OlympiadManager.getInstance().removeDisconnectedCompetitor(player);
        }

        WorldPartition.loop().schedule(new TeleportTask(player, JailZone.getLocationIn()), 2000, TimeUnit.MILLISECONDS);
        tellOfTheJail(task, player);
    }

    private static void tellOfTheJail(PunishmentTask task, Player player) {
        final HtmlDialog msg = new HtmlDialog();
        String content = HtmCache.getInstance().getHtm(player, "data/html/jail_in.htm");
        if (content != null) {
            content = content.replace("%reason%", text(task == null ? null : task.getReason()));
            content = content.replace("%punishedBy%", text(task == null ? null : task.getPunishedBy()));
            msg.setHtml(content);
        } else {
            msg.setHtml("<html><body>You have been put in jail by an admin.</body></html>");
        }

        player.showHtml(msg);

        // Inform the player about jail duration.
        if (task != null) {
            long jailDuration = task.getExpirationTime() - ClockBridge.wallMillis();
            if (jailDuration > 0) {
                player.tell(durationOf(ScriptText.JAILED_FOR, jailDuration));
            } else {
                player.tell(ScriptText.SENT_TO_JAIL_FOREVER);
            }
        }
    }

    /** A page shows a missing value as nothing. */
    private static String text(String value) {
        return value == null ? "" : value;
    }

    /**
     * Removes any punishment effects from the player.
     * @param player
     */
    private void removeFromPlayer(Player player) {
        WorldPartition.loop()
                .schedule(new TeleportTask(player, JailZone.getLocationOut()), 2000, TimeUnit.MILLISECONDS);
        tellOfTheRelease(player);
    }

    private static void tellOfTheRelease(Player player) {
        final HtmlDialog msg = new HtmlDialog();
        final String content = HtmCache.getInstance().getHtm(player, "data/html/jail_out.htm");
        if (content != null) {
            msg.setHtml(content);
        } else {
            msg.setHtml("<html><body>You are free for now, respect server rules!</body></html>");
        }

        player.showHtml(msg);
    }

    @Override
    public PunishmentType getType() {
        return PunishmentType.JAIL;
    }

    private static ServerTextShown durationOf(ScriptText text, long millis) {
        // Rounded up, so that the first second is not missing.
        final Duration duration = Duration.ofSeconds((millis + 999) / 1_000);
        return ServerTextShown.builder(text)
                .number(duration.toHours())
                .number(duration.toMinutesPart())
                .number(duration.toSecondsPart())
                .build();
    }
}
