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
package app.l2nx.highfive.scripts.ai.areas.CrumaTower.Alarm;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.ai.areas.CrumaTower.Alarm.DeviceAlarm.Ringing;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Alarm AI for quests Art of Persuasion (184) and Nikola's Cooperation (185).
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Alarm implements Script {
    private static final int DIGITS = 3;

    private final Quests quests;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DeviceAlarm.ALARM)
                .spawn(this::count)
                .firstTalk(this::greet)
                .link("2", click -> open(click, "02"))
                .link("3", click -> enter(click, 1, "04"))
                .link("4", click -> enter(click, 2, "06"))
                .link("5", click -> enter(click, 3, "08"))
                .link("6", this::unlock)
                // A wrong digit.
                .link("32367-184_04.html", click -> open(click, "04"))
                .link("32367-184_06.html", click -> open(click, "06"))
                .link("32367-184_08.html", click -> open(click, "08"));
    }

    private void count(Npc alarm) {
        speech.say(alarm, NpcStringId.INTRUDER_ALERT_THE_ALARM_WILL_SELF_DESTRUCT_IN_2_MINUTES);
        final TimerScope countdown = timers.with(alarm);
        countdown.after(
                Duration.ofSeconds(60),
                () -> speech.say(
                        alarm, NpcStringId.THE_ALARM_WILL_SELF_DESTRUCT_IN_60_SECONDS_ENTER_PASSCODE_TO_OVERRIDE));
        countdown.after(
                Duration.ofSeconds(90),
                () -> speech.say(
                        alarm, NpcStringId.THE_ALARM_WILL_SELF_DESTRUCT_IN_30_SECONDS_ENTER_PASSCODE_TO_OVERRIDE));
        countdown.after(
                Duration.ofSeconds(110),
                () -> speech.say(
                        alarm, NpcStringId.THE_ALARM_WILL_SELF_DESTRUCT_IN_10_SECONDS_ENTER_PASSCODE_TO_OVERRIDE));
        countdown.after(Duration.ofSeconds(120), () -> crush(alarm));
    }

    /** A player who has left the world meanwhile may touch the device again. */
    private void crush(Npc alarm) {
        final Ringing ringing = DeviceAlarm.RINGING.of(alarm);
        final Player player = World.getInstance().getPlayer(ringing.playerId);
        if ((player != null) && isSearching(player, ringing)) {
            speech.say(alarm, NpcStringId.RECORDER_CRUSHED);
            progressOf(player, ringing).set(DeviceAlarm.OUTCOME, DeviceAlarm.CRUSHED);
        }
        spawns.despawn(alarm);
    }

    private void greet(Talk talk) {
        talk.open(isTheirs(talk.player(), talk.npc()) ? "32367-01.html" : "32367-02.html");
    }

    private void open(Click click, String page) {
        if (isTheirs(click.player(), click.npc())) {
            click.open(pageOf(click.npc(), page));
        }
    }

    private void enter(Click click, int digit, String page) {
        final Ringing ringing = DeviceAlarm.RINGING.of(click.npc());
        if (isTheirs(click.player(), click.npc())) {
            ringing.rightDigits = digit == 1 ? 1 : ringing.rightDigits + 1;
            click.open(pageOf(click.npc(), page));
        }
    }

    private void unlock(Click click) {
        final Npc alarm = click.npc();
        final Ringing ringing = DeviceAlarm.RINGING.of(alarm);
        if (!isTheirs(click.player(), alarm)) {
            return;
        }

        if (ringing.rightDigits < DIGITS) {
            ringing.rightDigits = 0;
            click.open(pageOf(alarm, "10"));
            return;
        }

        progressOf(click.player(), ringing).set(DeviceAlarm.OUTCOME, DeviceAlarm.OPENED);
        click.open(pageOf(alarm, "09"));
        spawns.despawn(alarm);
    }

    private boolean isTheirs(Player player, Npc alarm) {
        final Ringing ringing = DeviceAlarm.RINGING.of(alarm);
        return (ringing.playerId == player.getObjectId()) && isSearching(player, ringing);
    }

    private boolean isSearching(Player player, Ringing ringing) {
        return progressOf(player, ringing).isAtStep(DeviceAlarm.STEP);
    }

    private QuestProgress progressOf(Player player, Ringing ringing) {
        return quests.of(player, ringing.quest);
    }

    private static String pageOf(Npc alarm, String page) {
        final boolean persuades = DeviceAlarm.RINGING.of(alarm).quest == Q00184_ArtOfPersuasion.class;
        return "32367-" + (persuades ? "184_" : "185_") + page + ".html";
    }
}
