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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.admin.ForgedBody;
import app.l2nx.highfive.admin.view.PacketForged;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.replication.Replication;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.extern.slf4j.Slf4j;

/** A game master puts a packet together field by field and sends it to clients of its own protocol. */
@Slf4j
public class AdminPForge implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_forge", "admin_forge_values", "admin_forge_send"};

    private static final String VALUES_USAGE = "Usage: //forge_values opcode1[ opcode2[ opcode3]] ;[ format]";
    private static final String SEND_USAGE =
            "Usage: //forge_send sc|sb opcode1[;opcode2[;opcode3]][ format value1 ... valueN]";

    /** The fields of up to three opcodes. */
    private static final String OPCODES = "chd";

    @Override
    public boolean onCommand(String command, Player player) {
        final List<String> words = List.of(command.trim().split(" +"));
        final List<String> arguments = words.subList(1, words.size());
        try {
            switch (words.getFirst()) {
                case "admin_forge_values" -> askForValues(player, arguments);
                case "admin_forge_send" -> send(player, arguments);
                default -> showMainPage(player);
            }
            return true;
        } catch (IllegalArgumentException e) {
            player.sendSysMessage(e.getMessage());
            showMainPage(player);
            return false;
        }
    }

    private static void askForValues(Player player, List<String> arguments) {
        final int end = arguments.indexOf(";");
        final List<String> opcodes = end < 0 ? arguments : arguments.subList(0, end);
        require(!opcodes.isEmpty() && (opcodes.size() <= OPCODES.length()), VALUES_USAGE);
        showValuesPage(player, opcodes, (end < 0) || (end + 1 == arguments.size()) ? "" : arguments.get(end + 1));
    }

    private static void send(Player player, List<String> arguments) {
        require(arguments.size() >= 2, SEND_USAGE);
        final boolean toViewers = arguments.getFirst().equals("sb");
        require(toViewers || arguments.getFirst().equals("sc"), SEND_USAGE);
        final List<String> opcodes = List.of(arguments.get(1).split(";"));
        require(!opcodes.isEmpty() && (opcodes.size() <= OPCODES.length()), SEND_USAGE);
        final String format = arguments.size() > 2 ? arguments.get(2) : "";
        final List<String> values = arguments.subList(Math.min(3, arguments.size()), arguments.size());
        require(values.size() >= format.length(), "Not enough values!");

        final ForgedBody body = new ForgedBody();
        for (int i = 0; i < opcodes.size(); i++) {
            body.put(OPCODES.charAt(i), opcodes.get(i));
        }
        for (int i = 0; i < format.length(); i++) {
            body.put(format.charAt(i), valueOf(player, values.get(i)));
        }

        final PacketForged packet = new PacketForged(player.getClient().protocol(), body.toBytes());
        log.info(
                "{} sends a forged packet of {} to {}: {}",
                player,
                packet.protocol(),
                toViewers ? "everybody around" : "itself",
                HexFormat.of().formatHex(packet.body()));
        if (toViewers) {
            Replication.emit(player, packet);
        } else {
            player.tell(packet);
        }
        showValuesPage(player, opcodes, format);
    }

    private static void require(boolean condition, String otherwise) {
        if (!condition) {
            throw new IllegalArgumentException(otherwise);
        }
    }

    /** @return {@code null} for a text there is none of */
    private static String valueOf(Player player, String word) {
        final WorldObject target = player.getTarget();
        return switch (word) {
            case "$oid" -> String.valueOf(player.getObjectId());
            case "$boid" -> vehicleOf(player);
            case "$title" -> player.getTitle();
            case "$name" -> player.getName();
            case "$x" -> String.valueOf(player.getX());
            case "$y" -> String.valueOf(player.getY());
            case "$z" -> String.valueOf(player.getZ());
            case "$heading" -> String.valueOf(player.getHeading());
            case "$toid" -> String.valueOf(player.getTargetId());
            case "$tboid" ->
                (target != null) && target.isPlayable()
                        ? vehicleOf(target.asPlayable().asPlayer())
                        : "0";
            case "$ttitle" ->
                (target != null) && target.isCreature() ? target.asCreature().getTitle() : null;
            case "$tname" -> target == null ? null : target.getName();
            case "$tx" -> target == null ? "0" : String.valueOf(target.getX());
            case "$ty" -> target == null ? "0" : String.valueOf(target.getY());
            case "$tz" -> target == null ? "0" : String.valueOf(target.getZ());
            case "$theading" -> target == null ? "0" : String.valueOf(target.getHeading());
            default -> word;
        };
    }

    private static String vehicleOf(Player player) {
        final Vehicle vehicle = Vehicle.of(player);
        return vehicle == null ? "0" : String.valueOf(vehicle.getObjectId());
    }

    private static void showMainPage(Player player) {
        AdminHtml.showAdminHtml(player, "pforge/main.htm");
    }

    private static void showValuesPage(Player player, List<String> opcodes, String format) {
        final HtmCache pages = HtmCache.getInstance();
        final String editor = pages.getHtm(player, "data/html/admin/pforge/inc/editor.htm");
        final String editors = IntStream.range(0, format.length())
                .mapToObj(i -> editor.replace("%format%", format.substring(i, i + 1))
                        .replace("%editor_index%", String.valueOf(i)))
                .collect(Collectors.joining());
        final String values =
                IntStream.range(0, format.length()).mapToObj(i -> " $v" + i).collect(Collectors.joining());
        final String joined = String.join(";", opcodes);
        player.showHtml(new HtmlDialog(pages.getHtm(player, "data/html/admin/pforge/values.htm")
                .replace("%opformat%", OPCODES.substring(0, opcodes.size()))
                .replace("%opcodes%", joined)
                .replace("%format%", format)
                .replace("%editors%", editors)
                .replace("%send_bypass%", (joined + " " + format + values).trim())));
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
