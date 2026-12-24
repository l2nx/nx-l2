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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import java.util.Calendar;
import java.util.StringTokenizer;

public class AdminGraciaSeeds implements IAdminCommandHandler {
    private static final SeedOfInfinity SEED_OF_INFINITY = new SeedOfInfinity();

    private static final String[] ADMIN_COMMANDS = {
        "admin_gracia_seeds", "admin_kill_tiat", "admin_set_sodstate", "admin_set_soistage"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken(); // Get actual command
        String val = "";
        if (st.countTokens() >= 1) {
            val = st.nextToken();
        }

        if (actualCommand.equalsIgnoreCase("admin_kill_tiat")) {
            SeedOfDestructionManager.getInstance().increaseSoDTiatKilled();
        } else if (actualCommand.equalsIgnoreCase("admin_set_sodstate") && isStage(val)) {
            SeedOfDestructionManager.getInstance().setSoDState(Integer.parseInt(val), true);
        } else if (actualCommand.equalsIgnoreCase("admin_set_soistage") && isStage(val)) {
            SEED_OF_INFINITY.begin(Integer.parseInt(val));
        }

        showMenu(activeChar);
        return true;
    }

    /** Another number would fail every later save of the seeds. */
    private static boolean isStage(String text) {
        return text.matches("[1-9]");
    }

    private void showMenu(Player activeChar) {
        final HtmlDialog html = new HtmlDialog();
        html.setFile(activeChar, "data/html/admin/graciaseeds.htm");

        // Seed of destruction
        html.replace(
                "%sodstage%",
                String.valueOf(SeedOfDestructionManager.getInstance().getSoDState()));
        html.replace(
                "%sodtiatkill%",
                String.valueOf(SeedOfDestructionManager.getInstance().getSoDTiatKilled()));
        if (SeedOfDestructionManager.getInstance().getSoDTimeForNextStateChange() > 0) {
            final Calendar nextChangeDate = ClockBridge.calendar();
            nextChangeDate.setTimeInMillis(ClockBridge.wallMillis()
                    + SeedOfDestructionManager.getInstance().getSoDTimeForNextStateChange());
            html.replace("%sodtime%", nextChangeDate.getTime().toString());
        } else {
            html.replace("%sodtime%", "-1");
        }

        // Seed of infinity
        html.replace("%soistage%", SEED_OF_INFINITY.stage());
        html.replace("%twinkills%", "N/A");
        html.replace("%cohemeneskills%", SEED_OF_INFINITY.cohemenesKills());
        html.replace("%ekimuskills%", SEED_OF_INFINITY.ekimusKills());
        html.replace("%soitime%", "N/A");
        activeChar.showHtml(html);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
