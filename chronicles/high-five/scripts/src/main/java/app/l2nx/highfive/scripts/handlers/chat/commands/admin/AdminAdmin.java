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

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.block.Silence;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.penalty.LoadPenalty;
import app.l2nx.highfive.rank.Ranks;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.time.DateFormatUtils;
import org.apache.commons.lang3.time.DurationFormatUtils;

/**
 * This class handles following admin commands: - admin|admin1/admin2/admin3/admin4/admin5 = slots for the 5 starting admin menus - gmliston/gmlistoff = includes/excludes active character from /gmlist results - silence = toggles private messages acceptance mode - diet = toggles weight penalty mode -
 * tradeoff = toggles trade acceptance mode - reload = reloads specified component from access|buylist|config|htm|localisations|multisell - set/set_menu/set_mod = alters specified server setting - manualhero = cycles olympiad and calculate new heroes.
 * @version $Revision: 1.3.2.1.2.4 $ $Date: 2007/07/28 10:06:06 $
 */
@Slf4j
public class AdminAdmin implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {
        "admin_admin",
        "admin_admin1",
        "admin_admin2",
        "admin_admin3",
        "admin_admin4",
        "admin_admin5",
        "admin_admin6",
        "admin_admin7",
        "admin_gmliston",
        "admin_gmlistoff",
        "admin_silence",
        "admin_diet",
        "admin_tradeoff",
        "admin_set_mod",
        "admin_checkolympiad",
        "admin_sethero",
        "admin_givehero",
        "admin_endolympiad",
        "admin_setconfig",
        "admin_config_server",
        "admin_gmon"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_admin")) {
            showMainPage(activeChar, command);
        } else if (command.equals("admin_config_server")) {
            showConfigPage(activeChar);
        } else if (command.startsWith("admin_gmliston")) {
            GmListTable.getInstance().addGm(activeChar, false);
            activeChar.sendSysMessage("Registered into GM list.");
            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_gmlistoff")) {
            GmListTable.getInstance().addGm(activeChar, true);
            activeChar.sendSysMessage("Removed from GM list.");
            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_silence")) {
            if (Silence.isKeptBy(activeChar)) // already in message refusal mode
            {
                Silence.keep(activeChar, false);
                activeChar.tell(MessageKey.MESSAGE_ACCEPTANCE_MODE);
            } else {
                Silence.keep(activeChar, true);
                activeChar.tell(MessageKey.IN_MESSAGE_REFUSAL_MODE);
            }

            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_checkolympiad")) {
            final long currentTimeMillis = ClockBridge.wallMillis();
            final long olympiadEndMillis = Olympiad.getInstance().getMillisToOlympiadEnd();
            final long weeklyChangeMillis = Olympiad.getInstance().getMillisToWeekChange();

            final String currentServerTime = DateFormatUtils.format(currentTimeMillis, "dd/MM/yyyy HH:mm:ss");
            final String olympiadEndTime =
                    DateFormatUtils.format(currentTimeMillis + olympiadEndMillis, "dd/MM/yyyy HH:mm:ss");
            final String weeklyChangeTime =
                    DateFormatUtils.format(currentTimeMillis + weeklyChangeMillis, "dd/MM/yyyy HH:mm:ss");

            final String olympiadTimeLeft = DurationFormatUtils.formatDurationWords(olympiadEndMillis, true, true)
                    .replaceAll(" \\d+ seconds?", "");
            final String weeklyChangeTimeLeft = DurationFormatUtils.formatDurationWords(weeklyChangeMillis, true, true)
                    .replaceAll(" \\d+ seconds?", "");

            final HtmlDialog html = new HtmlDialog();
            final StringBuilder sb = new StringBuilder();

            sb.append("<html><title>Olympiad Period</title><body>");
            sb.append("<center><table width=280>");
            sb.append("<tr><td width=60><button value=\"Main\" action=\"bypass admin_admin\" width=60 height=15"
                    + " back=\"sek.cbui94\" fore=\"sek.cbui92\"></td>");
            sb.append("<td width=150><center>Olympiad Info</center></td>");
            sb.append("<td width=60><button value=\"Back\" action=\"bypass admin_admin2\" width=60 height=15"
                    + " back=\"sek.cbui94\" fore=\"sek.cbui92\"></td></tr>");
            sb.append("</table></center><br>");

            // Current Server Time.
            sb.append("<center><table width=280 bgcolor=\"000000\">");
            sb.append("<tr><td width=120>Current Time:</td><td width=140><font color=\"LEVEL\">");
            sb.append(currentServerTime);
            sb.append("</font></td></tr></table></center><br><br>");

            // Olympiad End Time.
            sb.append("<center><table width=280 bgcolor=\"000000\">");
            sb.append("<tr><td width=120>Olympiad Period Ends:</td><td width=120><font color=\"LEVEL\">");
            sb.append(olympiadEndTime);
            sb.append("</font></td></tr>");
            sb.append("<tr><td width=120>Time Left:</td><td width=120><font color=\"LEVEL\">");
            sb.append(olympiadTimeLeft);
            sb.append("</font></td></tr></table></center><br>");

            // Weekly Change.
            sb.append("<center><table width=280 bgcolor=\"000000\">");
            sb.append("<tr><td width=120>Next Weekly Change:</td><td width=120><font color=\"LEVEL\">");
            sb.append(weeklyChangeTime);
            sb.append("</font></td></tr>");
            sb.append("<tr><td width=120>Time Left:</td><td width=120><font color=\"LEVEL\">");
            sb.append(weeklyChangeTimeLeft);
            sb.append("</font></td></tr></table></center><br>");

            sb.append("</body></html>");

            html.setHtml(sb.toString());
            activeChar.showHtml(html);
        } else if (command.startsWith("admin_endolympiad")) {
            boolean ended = false;
            try {
                ended = Olympiad.getInstance().manualSelectHeroes();
            } catch (Exception e) {
                log.warn("An error occurred while ending olympiad", e);
            }

            if (ended) {
                final Consumer<String> audit = ValueDeed.answerLater();
                // After the end itself, which has just been put on the same loop.
                WorldPartition.loop()
                        .schedule(
                                () -> audit.accept(
                                        Olympiad.getInstance().isOlympiadEnd()
                                                ? heroes()
                                                : "the end has failed, see the log of the server"),
                                0,
                                TimeUnit.MILLISECONDS);
            }
            activeChar.sendSysMessage(ended ? "Heroes formed." : "No cycle was ended.");
        } else if (command.startsWith("admin_sethero")) {
            if (activeChar.getTarget() == null) {
                activeChar.tell(MessageKey.INVALID_TARGET);
                return false;
            }

            final Player target =
                    activeChar.getTarget().isPlayer() ? activeChar.getTarget().asPlayer() : activeChar;
            ValueDeed.changes(target);
            RankChanges.setHero(target, !Ranks.isHero(target));
            target.broadcastUserInfo();
        } else if (command.startsWith("admin_givehero")) {
            if (activeChar.getTarget() == null) {
                activeChar.tell(MessageKey.INVALID_TARGET);
                return false;
            }

            final Player target =
                    activeChar.getTarget().isPlayer() ? activeChar.getTarget().asPlayer() : activeChar;
            ValueDeed.changes(target);
            if (Hero.getInstance().isHero(target.getObjectId())) {
                activeChar.sendSysMessage("This player has already claimed the hero status.");
                return false;
            }

            if (!Hero.getInstance().isUnclaimedHero(target.getObjectId())) {
                activeChar.sendSysMessage("This player cannot claim the hero status.");
                return false;
            }

            Hero.getInstance().claimHero(target);
        } else if (command.startsWith("admin_diet")) {
            try {
                final StringTokenizer st = new StringTokenizer(command);
                st.nextToken();
                if (st.nextToken().equalsIgnoreCase("on")) {
                    GameMasterStates.setDiet(activeChar, true);
                    activeChar.sendSysMessage("Diet mode on");
                } else if (st.nextToken().equalsIgnoreCase("off")) {
                    GameMasterStates.setDiet(activeChar, false);
                    activeChar.sendSysMessage("Diet mode off");
                }
            } catch (Exception ex) {
                if (GameMasterStates.isOnDiet(activeChar)) {
                    GameMasterStates.setDiet(activeChar, false);
                    activeChar.sendSysMessage("Diet mode off");
                } else {
                    GameMasterStates.setDiet(activeChar, true);
                    activeChar.sendSysMessage("Diet mode on");
                }
            } finally {
                LoadPenalty.refresh(activeChar);
            }

            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_tradeoff")) {
            try {
                final String mode = command.substring(15);
                if (mode.equalsIgnoreCase("on")) {
                    Exchanges.refuse(activeChar, true);
                    activeChar.sendSysMessage("Trade refusal enabled");
                } else if (mode.equalsIgnoreCase("off")) {
                    Exchanges.refuse(activeChar, false);
                    activeChar.sendSysMessage("Trade refusal disabled");
                }
            } catch (Exception ex) {
                if (Exchanges.isRefusing(activeChar)) {
                    Exchanges.refuse(activeChar, false);
                    activeChar.sendSysMessage("Trade refusal disabled");
                } else {
                    Exchanges.refuse(activeChar, true);
                    activeChar.sendSysMessage("Trade refusal enabled");
                }
            }

            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_setconfig")) {
            final StringTokenizer st = new StringTokenizer(command);
            st.nextToken();
            try {
                final String pName = st.nextToken();
                final String pValue = st.nextToken();
                if (Float.valueOf(pValue) == null) {
                    activeChar.sendSysMessage("Invalid parameter!");
                    return false;
                }

                final double configBefore = rateOf(pName);
                switch (pName) {
                    case "RateXp": {
                        RatesConfig.RATE_XP = Float.parseFloat(pValue);
                        break;
                    }
                    case "RateSp": {
                        RatesConfig.RATE_SP = Float.parseFloat(pValue);
                        break;
                    }
                    case "RateDropSpoil": {
                        RatesConfig.RATE_SPOIL_DROP_CHANCE_MULTIPLIER = Float.parseFloat(pValue);
                        break;
                    }
                    case "EnchantChanceElementStone": {
                        PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE = Float.parseFloat(pValue);
                        break;
                    }
                    case "EnchantChanceElementCrystal": {
                        PlayerConfig.ENCHANT_CHANCE_ELEMENT_CRYSTAL = Float.parseFloat(pValue);
                        break;
                    }
                    case "EnchantChanceElementJewel": {
                        PlayerConfig.ENCHANT_CHANCE_ELEMENT_JEWEL = Float.parseFloat(pValue);
                        break;
                    }
                    case "EnchantChanceElementEnergy": {
                        PlayerConfig.ENCHANT_CHANCE_ELEMENT_ENERGY = Float.parseFloat(pValue);
                        break;
                    }
                }

                ValueDeed.add("%s of the server: %s -> %s".formatted(pName, configBefore, rateOf(pName)));
                activeChar.sendSysMessage("Config parameter " + pName + " set to " + pValue);
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //setconfig <parameter> <value>");
            } finally {
                showConfigPage(activeChar);
            }
        } else if (command.startsWith("admin_set")) {
            // nothing
        } else if (command.startsWith("admin_gmon")) {
            // nothing
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_sethero", "admin_givehero", "admin_setconfig", "admin_endolympiad");
    }

    /** Those of the cycle that has just ended; each has to claim it. */
    private static String heroes() {
        return "may claim to be a hero: "
                + Hero.getInstance().getHeroes().keySet().stream()
                        .map(handle -> CharInfoTable.getInstance().getNameById(handle) + " [" + handle + "]")
                        .toList();
    }

    /** Of those that the command can set. */
    private static double rateOf(String parameter) {
        return switch (parameter) {
            case "RateXp" -> RatesConfig.RATE_XP;
            case "RateSp" -> RatesConfig.RATE_SP;
            case "RateDropSpoil" -> RatesConfig.RATE_SPOIL_DROP_CHANCE_MULTIPLIER;
            case "EnchantChanceElementStone" -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE;
            case "EnchantChanceElementCrystal" -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_CRYSTAL;
            case "EnchantChanceElementJewel" -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_JEWEL;
            case "EnchantChanceElementEnergy" -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_ENERGY;
            default -> Double.NaN;
        };
    }

    private void showMainPage(Player activeChar, String command) {
        int mode = 0;
        String filename = null;
        try {
            mode = Integer.parseInt(command.substring(11));
        } catch (Exception e) {
            // Not important.
        }

        switch (mode) {
            case 1: {
                filename = "main";
                break;
            }
            case 2: {
                filename = "game";
                break;
            }
            case 3: {
                filename = "effects";
                break;
            }
            case 4: {
                filename = "server";
                break;
            }
            case 5: {
                filename = "mods";
                break;
            }
            case 6: {
                filename = "char";
                break;
            }
            case 7: {
                filename = "gm";
                break;
            }
            default: {
                filename = "main";
                break;
            }
        }

        AdminHtml.showAdminHtml(activeChar, filename + "_menu.htm");
    }

    private void showConfigPage(Player activeChar) {
        final HtmlDialog adminReply = new HtmlDialog();
        final StringBuilder replyMSG = new StringBuilder("<html><title>L2J :: Config</title><body>");
        replyMSG.append("<center><table width=270><tr><td width=60><button value=\"Main\" action=\"bypass admin_admin\""
                + " width=60 height=25 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td"
                + " width=150>Config Server Panel</td><td width=60><button value=\"Back\" action=\"bypass"
                + " admin_admin4\" width=60 height=25 back=\"L2UI_ct1.button_df\""
                + " fore=\"L2UI_ct1.button_df\"></td></tr></table></center><br>");
        replyMSG.append("<center><table width=260><tr><td width=140></td><td width=40></td><td width=40></td></tr>");
        replyMSG.append("<tr><td><font color=\"00AA00\">Drop:</font></td><td></td><td></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Rate EXP</font> = " + RatesConfig.RATE_XP
                + "</td><td><edit var=\"param1\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig RateXp $param1\" width=40 height=25"
                + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Rate SP</font> = " + RatesConfig.RATE_SP
                + "</td><td><edit var=\"param2\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig RateSp $param2\" width=40 height=25"
                + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Rate Drop Spoil</font> = "
                + RatesConfig.RATE_SPOIL_DROP_CHANCE_MULTIPLIER
                + "</td><td><edit var=\"param4\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig RateDropSpoil $param4\" width=40 height=25"
                + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td width=140></td><td width=40></td><td width=40></td></tr>");
        replyMSG.append("<tr><td><font color=\"00AA00\">Enchant:</font></td><td></td><td></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Enchant Element Stone</font> = "
                + PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE
                + "</td><td><edit var=\"param8\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig EnchantChanceElementStone $param8\" width=40 height=25"
                + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Enchant Element Crystal</font> = "
                + PlayerConfig.ENCHANT_CHANCE_ELEMENT_CRYSTAL
                + "</td><td><edit var=\"param9\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig EnchantChanceElementCrystal $param9\" width=40"
                + " height=25 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Enchant Element Jewel</font> = "
                + PlayerConfig.ENCHANT_CHANCE_ELEMENT_JEWEL
                + "</td><td><edit var=\"param10\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig EnchantChanceElementJewel $param10\" width=40 height=25"
                + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><font color=\"LEVEL\">Enchant Element Energy</font> = "
                + PlayerConfig.ENCHANT_CHANCE_ELEMENT_ENERGY
                + "</td><td><edit var=\"param11\" width=40 height=15></td><td><button value=\"Set\""
                + " action=\"bypass -h admin_setconfig EnchantChanceElementEnergy $param11\" width=40"
                + " height=25 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("</table></body></html>");
        adminReply.setHtml(replyMSG.toString());
        activeChar.showHtml(adminReply);
    }
}
