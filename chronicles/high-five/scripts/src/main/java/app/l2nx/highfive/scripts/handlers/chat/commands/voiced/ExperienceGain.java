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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.scripts.ScriptText;

/**
 * @author xban1x, Mobius
 */
public class ExperienceGain implements IVoicedCommandHandler {
    private static final String[] COMMANDS = {
        "expoff", "expon",
    };

    @Override
    public boolean onCommand(String command, Player player, String params) {
        if (command.equals("expoff")) {
            if (!player.getVariables().getBoolean("EXPOFF", false)) {
                player.disableExpGain();
                player.getVariables().set("EXPOFF", true);
                player.tell(ServerText.EXPERIENCE_GAIN_DISABLED);
            }
        } else if (command.equals("expon")) {
            if (player.getVariables().getBoolean("EXPOFF", false)) {
                player.enableExpGain();
                player.getVariables().set("EXPOFF", false);
                player.tell(ScriptText.EXPERIENCE_GAIN_ENABLED);
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return COMMANDS;
    }
}
