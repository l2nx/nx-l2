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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.config.custom.ServerTimeConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.taskmanagers.GameTimeTaskManager;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Time user command.
 */
public class Time implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {77};

    private static final DateTimeFormatter SDF = DateTimeFormatter.ofPattern("H:mm.");

    @Override
    public boolean onCommand(int id, Player player) {
        if (COMMAND_IDS[0] != id) {
            return false;
        }

        final int t = GameTime.minutesOfDay();
        final String h = Integer.toString(((t / 60) % 24));
        String m;
        if ((t % 60) < 10) {
            m = "0" + (t % 60);
        } else {
            m = Integer.toString((t % 60));
        }

        MessageShownBuilder sm;
        if (GameTimeTaskManager.getInstance().isNight()) {
            sm = MessageShown.builder(MessageKey.THE_CURRENT_TIME_IS_S1_S2_2);
            sm.text(h);
            sm.text(m);
        } else {
            sm = MessageShown.builder(MessageKey.THE_CURRENT_TIME_IS_S1_S2);
            sm.text(h);
            sm.text(m);
        }

        player.tell(sm.build());
        if (ServerTimeConfig.DISPLAY_SERVER_TIME) {
            player.tell(ServerTextShown.builder(ScriptText.SERVER_TIME)
                    .text(SDF.format(LocalDateTime.now(ClockBridge.wallClock())))
                    .build());
        }

        return true;
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
