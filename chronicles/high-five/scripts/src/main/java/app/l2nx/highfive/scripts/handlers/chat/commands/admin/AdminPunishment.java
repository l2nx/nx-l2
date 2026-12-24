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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.GMAudit;
import java.net.InetAddress;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.StringTokenizer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * @author UnAfraid, Skache
 */
@Slf4j
public class AdminPunishment implements IAdminCommandHandler {
    // Stands where the page of a player has the MAC address.
    private static final String NO_HARDWARE = "Unknown";

    private static final String PUNISHMENT = "data/html/admin/punishments/punishment.htm";
    private static final String PUNISHMENT_INFO = "data/html/admin/punishments/punishment-info.htm";
    private static final String PUNISHMENT_PLAYER = "data/html/admin/punishments/punishment-player.htm";

    private static final String[] ADMIN_COMMANDS = {
        "admin_punishment",
        "admin_punishment_add",
        "admin_punishment_remove",
        "admin_ban_acc",
        "admin_unban_acc",
        "admin_ban_hwid",
        "admin_unban_hwid",
        "admin_ban_chat",
        "admin_unban_chat",
        "admin_ban_char",
        "admin_unban_char",
        "admin_jail",
        "admin_unjail"
    };

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        if (!st.hasMoreTokens()) {
            return false;
        }

        final String cmd = st.nextToken();
        switch (cmd) {
            case "admin_punishment": {
                if (!st.hasMoreTokens()) {
                    String content = HtmCache.getInstance().getHtm(activeChar, PUNISHMENT);
                    if (content != null) {
                        content = content.replace(
                                "%punishments%",
                                Arrays.stream(PunishmentType.values())
                                        .map(Object::toString)
                                        .collect(Collectors.joining(";")));
                        content = content.replace(
                                "%affects%",
                                Arrays.stream(PunishmentAffect.values())
                                        .map(Object::toString)
                                        .collect(Collectors.joining(";")));
                        activeChar.showHtml(HtmlDialog.ofItem(1, content));
                    } else {
                        log.warn("{} is missing.", PUNISHMENT);
                    }
                } else {
                    final String subcmd = st.nextToken();
                    switch (subcmd) {
                        case "info": {
                            String key = st.hasMoreTokens() ? st.nextToken() : null;
                            final String af = st.hasMoreTokens() ? st.nextToken() : null;
                            final String name = key;
                            if ((key == null) || (af == null)) {
                                activeChar.sendSysMessage("Not enough data specified!");
                                break;
                            }

                            final PunishmentAffect affect = PunishmentAffect.getByName(af);
                            if (affect == null) {
                                activeChar.sendSysMessage("Incorrect value specified for affect type!");
                                break;
                            }

                            if (affect == PunishmentAffect.CHARACTER) {
                                // Check if the character name exists.
                                if (!CharInfoTable.getInstance().doesCharNameExist(name)) {
                                    final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST);
                                    sm.text(name);
                                    activeChar.tell(sm.build());
                                    break;
                                }

                                showInfo(activeChar, name, affect, findCharId(key));
                            } else if (affect == PunishmentAffect.ACCOUNT) {
                                withAccountKey(
                                        activeChar, name, accountKey -> showInfo(activeChar, name, affect, accountKey));
                            } else {
                                showInfo(activeChar, name, affect, key);
                            }
                            break;
                        }
                        case "player": {
                            Player target = null;
                            if (st.hasMoreTokens()) {
                                final String playerName = st.nextToken();
                                if (playerName.isEmpty()
                                        && ((activeChar.getTarget() == null)
                                                || !activeChar.getTarget().isPlayer())) {
                                    return onCommand("admin_punishment", activeChar);
                                }

                                target = World.getPlayer(playerName);
                            }

                            if ((target == null)
                                    && ((activeChar.getTarget() == null)
                                            || !activeChar.getTarget().isPlayer())) {
                                activeChar.sendSysMessage("You must target player!");
                                break;
                            }

                            if (target == null) {
                                target = activeChar.getTarget().asPlayer();
                            }

                            String content = HtmCache.getInstance().getHtm(activeChar, PUNISHMENT_PLAYER);
                            if (content != null) {
                                content = content.replace("%player_name%", target.getName());
                                content = content.replace(
                                        "%punishments%",
                                        Arrays.stream(PunishmentType.values())
                                                .map(Object::toString)
                                                .collect(Collectors.joining(";")));
                                content = content.replace("%acc%", target.getName());
                                content = content.replace("%char%", target.getName());
                                content = content.replace("%ip%", target.getIPAddress());
                                content = content.replace(
                                        "%hwid%",
                                        (target.getClient() == null)
                                                        || (target.getClient().getMacAddress() == null)
                                                ? NO_HARDWARE
                                                : target.getClient().getMacAddress());
                                activeChar.showHtml(HtmlDialog.ofItem(1, content));
                            } else {
                                log.warn("{} is missing.", PUNISHMENT_PLAYER);
                            }
                            break;
                        }
                    }
                }
                break;
            }
            case "admin_punishment_add": {
                // Add new punishment
                String key = st.hasMoreTokens() ? st.nextToken() : null;
                final String af = st.hasMoreTokens() ? st.nextToken() : null;
                final String t = st.hasMoreTokens() ? st.nextToken() : null;
                final String exp = st.hasMoreTokens() ? st.nextToken() : null;
                String reason = st.hasMoreTokens() ? st.nextToken() : null;

                // Let's grab the other part of the reason if there is..
                if (reason != null) {
                    while (st.hasMoreTokens()) {
                        reason += " " + st.nextToken();
                    }

                    if (!reason.isEmpty()) {
                        reason = reason.replaceAll("\\$", "\\\\\\$");
                        reason = reason.replace("\r\n", "<br1>");
                        reason = reason.replace("<", "&lt;");
                        reason = reason.replace(">", "&gt;");
                    }
                }

                final String name = key;
                if ((key == null) || (af == null) || (t == null) || (exp == null) || (reason == null)) {
                    activeChar.sendSysMessage("Please fill all the fields!");
                    break;
                }

                if (!StringUtils.isNumeric(exp) && !exp.equals("-1")) {
                    activeChar.sendSysMessage("Incorrect value specified for expiration time!");
                    break;
                }

                long expirationTime = Integer.parseInt(exp);
                if (expirationTime > 0) {
                    expirationTime = ClockBridge.wallMillis() + (expirationTime * 60 * 1000);
                }

                final PunishmentAffect affect = PunishmentAffect.getByName(af);
                final PunishmentType type = PunishmentType.getByName(t);
                if ((affect == null) || (type == null)) {
                    activeChar.sendSysMessage("Incorrect value specified for affect/punishment type!");
                    break;
                }

                if (affect == PunishmentAffect.CHARACTER) {
                    // Check if the character name exists.
                    if (!CharInfoTable.getInstance().doesCharNameExist(name)) {
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST);
                        sm.text(name);
                        activeChar.tell(sm.build());
                        break;
                    }

                    key = findCharId(key); // Swap the name of the character with it's id.
                } else if (affect == PunishmentAffect.ACCOUNT) {
                    final long expiration = expirationTime;
                    final String accountReason = reason;
                    withAccountKey(
                            activeChar,
                            name,
                            accountKey -> addPunishment(
                                    activeChar, cmd, name, accountKey, affect, type, expiration, accountReason));
                    break;
                } else if (affect == PunishmentAffect.IP) {
                    // A literal only: a host name would make the loop wait for a DNS lookup.
                    final InetAddress addr;
                    try {
                        addr = InetAddress.ofLiteral(key);
                    } catch (IllegalArgumentException e) {
                        activeChar.sendSysMessage("You've entered an incorrect IP address!");
                        break;
                    }

                    if (addr.isLoopbackAddress()) {
                        activeChar.sendSysMessage("You cannot ban any local address!");
                        break;
                    }

                    if (ServerConfig.GAME_SERVER_HOSTS.contains(addr.getHostAddress())) {
                        activeChar.sendSysMessage("You cannot ban your gameserver's address!");
                        break;
                    }
                }

                addPunishment(activeChar, cmd, name, key, affect, type, expirationTime, reason);
                break;
            }
            case "admin_punishment_remove": {
                // Remove punishment.
                String key = st.hasMoreTokens() ? st.nextToken() : null;
                final String af = st.hasMoreTokens() ? st.nextToken() : null;
                final String t = st.hasMoreTokens() ? st.nextToken() : null;
                final String name = key;
                if ((key == null) || (af == null) || (t == null)) {
                    activeChar.sendSysMessage("Not enough data specified!");
                    break;
                }

                final PunishmentAffect affect = PunishmentAffect.getByName(af);
                final PunishmentType type = PunishmentType.getByName(t);
                if ((affect == null) || (type == null)) {
                    activeChar.sendSysMessage("Incorrect value specified for affect/punishment type!");
                    break;
                }

                if (affect == PunishmentAffect.CHARACTER) {
                    // Check if the character name exists.
                    if (!CharInfoTable.getInstance().doesCharNameExist(name)) {
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST);
                        sm.text(name);
                        activeChar.tell(sm.build());
                        break;
                    }

                    removePunishment(activeChar, cmd, name, findCharId(key), affect, type);
                } else if (affect == PunishmentAffect.ACCOUNT) {
                    withAccountKey(
                            activeChar,
                            name,
                            accountKey -> removePunishment(activeChar, cmd, name, accountKey, affect, type));
                } else {
                    removePunishment(activeChar, cmd, name, key, affect, type);
                }
                break;
            }
            case "admin_ban_char": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_add %s %s %s %s %s",
                                    st.nextToken(),
                                    PunishmentAffect.CHARACTER,
                                    PunishmentType.BAN,
                                    0,
                                    "Banned by admin"),
                            activeChar);
                }
                break;
            }
            case "admin_unban_char": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_remove %s %s %s",
                                    st.nextToken(), PunishmentAffect.CHARACTER, PunishmentType.BAN),
                            activeChar);
                }
                break;
            }
            case "admin_ban_acc": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_add %s %s %s %s %s",
                                    st.nextToken(), PunishmentAffect.ACCOUNT, PunishmentType.BAN, 0, "Banned by admin"),
                            activeChar);
                }
                break;
            }
            case "admin_unban_acc": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_remove %s %s %s",
                                    st.nextToken(), PunishmentAffect.ACCOUNT, PunishmentType.BAN),
                            activeChar);
                }
                break;
            }
            case "admin_ban_hwid": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_add %s %s %s %s %s",
                                    st.nextToken(), PunishmentAffect.HWID, PunishmentType.BAN, 0, "Banned by admin"),
                            activeChar);
                }
                break;
            }
            case "admin_unban_hwid": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_remove %s %s %s",
                                    st.nextToken(), PunishmentAffect.HWID, PunishmentType.BAN),
                            activeChar);
                }
                break;
            }
            case "admin_ban_chat": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_add %s %s %s %s %s",
                                    st.nextToken(),
                                    PunishmentAffect.CHARACTER,
                                    PunishmentType.CHAT_BAN,
                                    0,
                                    "Chat banned by admin"),
                            activeChar);
                }
                break;
            }
            case "admin_unban_chat": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_remove %s %s %s",
                                    st.nextToken(), PunishmentAffect.CHARACTER, PunishmentType.CHAT_BAN),
                            activeChar);
                }
                break;
            }
            case "admin_jail": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_add %s %s %s %s %s",
                                    st.nextToken(),
                                    PunishmentAffect.CHARACTER,
                                    PunishmentType.JAIL,
                                    0,
                                    "Jailed by admin"),
                            activeChar);
                }
                break;
            }
            case "admin_unjail": {
                if (st.hasMoreTokens()) {
                    return onCommand(
                            String.format(
                                    "admin_punishment_remove %s %s %s",
                                    st.nextToken(), PunishmentAffect.CHARACTER, PunishmentType.JAIL),
                            activeChar);
                }
                break;
            }
        }

        return true;
    }

    /**
     * @param withKey on the world loop: the account id as the punishment key, not run after telling the admin the
     *     character does not exist, nor when the admin left the world meanwhile
     */
    private static void withAccountKey(Player admin, String characterName, Consumer<String> withKey) {
        final Player online = World.getPlayer(characterName);
        if (online != null) {
            withKey.accept(online.getAccountId().toString());
            return;
        }

        final int adminHandle = admin.getObjectId();
        PunishmentManager.getInstance()
                .findAccountId(CharInfoTable.getInstance().getIdByName(characterName), accountId -> {
                    if (World.getPlayer(adminHandle) != admin) {
                        return;
                    }
                    if (accountId.isEmpty()) {
                        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_DOES_NOT_EXIST);
                        sm.text(characterName);
                        admin.tell(sm.build());
                        return;
                    }
                    withKey.accept(accountId.get().toString());
                });
    }

    private static void showInfo(Player activeChar, String name, PunishmentAffect affect, String key) {
        String content = HtmCache.getInstance().getHtm(activeChar, PUNISHMENT_INFO);
        if (content != null) {
            final StringBuilder sb = new StringBuilder();
            for (PunishmentType type : PunishmentType.values()) {
                if (PunishmentManager.getInstance().hasPunishment(key, affect, type)) {
                    final long expiration = PunishmentManager.getInstance().getPunishmentExpiration(key, affect, type);
                    String expire = "never";
                    if (expiration > 0) {
                        expire = DATE_FORMATTER.format(Instant.ofEpochMilli(expiration)
                                .atZone(ClockBridge.wallClock().getZone()));
                    }

                    sb.append("<tr><td><font color=\"LEVEL\">" + type + "</font></td><td>" + expire
                            + "</td><td><a action=\"bypass -h admin_punishment_remove " + name + " "
                            + affect + " " + type + "\">Remove</a></td></tr>");
                }
            }

            content = content.replace("%player_name%", name);
            content = content.replace("%punishments%", sb.toString());
            content = content.replace(
                    "%affects%",
                    Arrays.stream(PunishmentAffect.values())
                            .map(Object::toString)
                            .collect(Collectors.joining(";")));
            content = content.replace("%affect_type%", affect.name());
            activeChar.showHtml(HtmlDialog.ofItem(1, content));
        } else {
            log.warn("{} is missing.", PUNISHMENT_INFO);
        }
    }

    private void addPunishment(
            Player activeChar,
            String cmd,
            String name,
            String key,
            PunishmentAffect affect,
            PunishmentType type,
            long expirationTime,
            String reason) {
        if ((affect == PunishmentAffect.HWID) && key.equals(NO_HARDWARE)) {
            activeChar.sendSysMessage("The player reported no hardware, there is nothing to punish it by.");
            return;
        }

        final PunishmentTask task = new PunishmentTask(key, affect, type, expirationTime, reason, activeChar.getName());
        if (!PunishmentManager.getInstance().startPunishment(task)) {
            activeChar.sendSysMessage("Target is already affected by that punishment for as long or longer.");
            return;
        }

        activeChar.sendSysMessage("Punishment " + type.name() + " have been applied to: " + affect + " " + name + "!");
        GMAudit.logAction(
                activeChar.getName() + " [" + activeChar.getObjectId() + "]",
                cmd,
                affect.name(),
                name + " " + type.name());
        onCommand("admin_punishment info " + name + " " + affect.name(), activeChar);
    }

    private void removePunishment(
            Player activeChar, String cmd, String name, String key, PunishmentAffect affect, PunishmentType type) {
        if (!PunishmentManager.getInstance().hasPunishment(key, affect, type)) {
            activeChar.sendSysMessage("Target is not affected by that punishment!");
            return;
        }

        PunishmentManager.getInstance().stopPunishment(key, affect, type);
        activeChar.sendSysMessage("Punishment " + type.name() + " have been stopped to: " + affect + " " + name + "!");
        GMAudit.logAction(
                activeChar.getName() + " [" + activeChar.getObjectId() + "]",
                cmd,
                affect.name(),
                name + " " + type.name());
        onCommand("admin_punishment info " + name + " " + affect.name(), activeChar);
    }

    private static String findCharId(String key) {
        final int charId = CharInfoTable.getInstance().getIdByName(key);
        if (charId > 0) // Yeah it's a char name!
        {
            return Integer.toString(charId);
        }

        return key;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
