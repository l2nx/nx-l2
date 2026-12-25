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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.Rates;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.PremiumManager;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

public class Premium implements IVoicedCommandHandler {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final String[] VOICED_COMMANDS = {"premium"};

    @Override
    public boolean onCommand(String command, Player activeChar, String target) {
        if (command.startsWith("premium") && GameSettings.PREMIUM.get().enabled()) {
            final long endDate = PremiumManager.getInstance().getPremiumExpiration(activeChar);
            final HtmlDialog msg = new HtmlDialog(5);
            final StringBuilder html = new StringBuilder();
            final String entityType = GameSettings.PREMIUM.get().accountWide() ? "Account" : "Player";
            final RatesSettings.Drop drop = GameSettings.RATES.get().drop();
            if (endDate == 0) {
                html.append("<html><body><title>");
                html.append(entityType);
                html.append("</title><center>");
                html.append("<table>");
                html.append("<tr><td><center>");
                html.append(entityType);
                html.append(" Status: <font color=\"LEVEL\">Normal<br></font></td></tr>");
                html.append("<tr><td>Rate XP: <font color=\"LEVEL\"> x" + Rates.xp() + "<br1></font></td></tr>");
                html.append("<tr><td>Rate SP: <font color=\"LEVEL\"> x" + Rates.sp() + "<br1></font></td></tr>");
                html.append("<tr><td>Drop Chance: <font color=\"LEVEL\"> x"
                        + drop.chance().monster() + "<br1></font></td></tr><br>");
                html.append("<tr><td>Drop Amount: <font color=\"LEVEL\"> x"
                        + drop.amount().monster() + "<br1></font></td></tr><br>");
                html.append("<tr><td>Spoil Chance: <font color=\"LEVEL\"> x" + Rates.spoilChance()
                        + "<br1></font></td></tr><br>");
                html.append("<tr><td>Spoil Amount: <font color=\"LEVEL\"> x"
                        + drop.amount().spoil() + "<br><br></font></td></tr><br>");
                html.append("<tr><td><center>Premium Info & Rules<br></td></tr>");
                html.append("<tr><td>Rate XP: <font color=\"LEVEL\"> x"
                        + (Rates.xp() * GameSettings.PREMIUM_RATES.get().xp()) + "<br1></font></td></tr>");
                html.append("<tr><td>Rate SP: <font color=\"LEVEL\"> x"
                        + (Rates.sp() * GameSettings.PREMIUM_RATES.get().sp()) + "<br1></font></td></tr>");
                html.append("<tr><td>Drop Chance: <font color=\"LEVEL\"> x"
                        + (drop.chance().monster()
                                * GameSettings.PREMIUM_RATES.get().drop().chance())
                        + "<br1></font></td></tr>");
                html.append("<tr><td>Drop Amount: <font color=\"LEVEL\"> x"
                        + (drop.amount().monster()
                                * GameSettings.PREMIUM_RATES.get().drop().amount())
                        + "<br1></font></td></tr>");
                html.append("<tr><td>Spoil Chance: <font color=\"LEVEL\"> x"
                        + (Rates.spoilChance()
                                * GameSettings.PREMIUM_RATES.get().spoil().chance())
                        + "<br1></font></td></tr>");
                html.append("<tr><td>Spoil Amount: <font color=\"LEVEL\"> x"
                        + (drop.amount().spoil()
                                * GameSettings.PREMIUM_RATES.get().spoil().amount())
                        + "<br1></font></td></tr>");
                html.append(
                        "<tr><td> <font color=\"70FFCA\">1. Premium benefits CAN NOT BE TRANSFERED.<br1></font></td></tr>");
                html.append(
                        "<tr><td> <font color=\"70FFCA\">2. Premium does not effect party members.<br1></font></td></tr>");
                html.append(
                        GameSettings.PREMIUM.get().accountWide()
                                ? "<tr><td> <font color=\"70FFCA\">3. Premium benefits effect ALL characters in same account.</font></td></tr>"
                                : "<tr><td> <font color=\"70FFCA\">3. Premium benefits effect one character in your account.</font></td></tr>");
            } else {
                html.append("<html><body><title>Premium ");
                html.append(entityType);
                html.append("Details</title><center>");
                html.append("<table>");
                html.append("<tr><td><center>");
                html.append(entityType);
                html.append(" Status: <font color=\"LEVEL\">Premium<br></font></td></tr>");
                html.append("<tr><td>Rate XP: <font color=\"LEVEL\">x"
                        + (Rates.xp() * GameSettings.PREMIUM_RATES.get().xp()) + " <br1></font></td></tr>");
                html.append("<tr><td>Rate SP: <font color=\"LEVEL\">x"
                        + (Rates.sp() * GameSettings.PREMIUM_RATES.get().sp()) + "  <br1></font></td></tr>");
                html.append("<tr><td>Drop Chance: <font color=\"LEVEL\">x"
                        + (drop.chance().monster()
                                * GameSettings.PREMIUM_RATES.get().drop().chance())
                        + " <br1></font></td></tr>");
                html.append("<tr><td>Drop Amount: <font color=\"LEVEL\">x"
                        + (drop.amount().monster()
                                * GameSettings.PREMIUM_RATES.get().drop().amount())
                        + " <br1></font></td></tr>");
                html.append("<tr><td>Spoil Chance: <font color=\"LEVEL\">x"
                        + (Rates.spoilChance()
                                * GameSettings.PREMIUM_RATES.get().spoil().chance())
                        + " <br1></font></td></tr>");
                html.append("<tr><td>Spoil Amount: <font color=\"LEVEL\">x"
                        + (drop.amount().spoil()
                                * GameSettings.PREMIUM_RATES.get().spoil().amount())
                        + " <br1></font></td></tr>");
                html.append("<tr><td>Expires: <font color=\"00A5FF\">"
                        + DATE_FORMAT.format(Instant.ofEpochMilli(endDate)
                                .atZone(ClockBridge.wallClock().getZone()))
                        + "</font></td></tr>");
                html.append("<tr><td>Current Date: <font color=\"70FFCA\">"
                        + DATE_FORMAT.format(Instant.ofEpochMilli(ClockBridge.wallMillis())
                                .atZone(ClockBridge.wallClock().getZone()))
                        + "<br><br></font></td></tr>");
                html.append("<tr><td><center>Premium Info & Rules<br></center></td></tr>");
                html.append(
                        "<tr><td><font color=\"70FFCA\">1. Premium status CAN NOT BE TRANSFERED.<br1></font></td></tr>");
                html.append(
                        "<tr><td><font color=\"70FFCA\">2. Premium does not effect party members.<br1></font></td></tr>");
                html.append(
                        GameSettings.PREMIUM.get().accountWide()
                                ? "<tr><td><font color=\"70FFCA\">3. Premium account effects ALL characters in same account.<br><br><br></font></td></tr>"
                                : "<tr><td><font color=\"70FFCA\">3. Premium account effect one character in your account.<br><br><br></font></td></tr>");
                html.append("<tr><td><center>Thank you for supporting our server.</td></tr>");
            }
            html.append("</table>");
            html.append("</center></body></html>");
            msg.setHtml(html.toString());
            activeChar.showHtml(msg);
        } else {
            return false;
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
