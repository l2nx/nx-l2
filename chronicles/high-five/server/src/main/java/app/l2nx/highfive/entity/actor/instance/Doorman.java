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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.StringTokenizer;

@SingleWriter
public class Doorman extends Folk {
    public Doorman(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.Doorman);
    }

    @Override
    public void openTalk(Player player, int page) {
        WorldPartition.assertOwner();
        showChatWindow(player);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (command.startsWith("open_doors")) {
            if (isOwnerClan(player)) {
                if (isUnderSiege()) {
                    cannotManageDoors(player);
                } else {
                    openDoors(player, command);
                }
            }
            return;
        } else if (command.startsWith("close_doors")) {
            if (isOwnerClan(player)) {
                if (isUnderSiege()) {
                    cannotManageDoors(player);
                } else {
                    closeDoors(player, command);
                }
            }
            return;
        } else if (command.startsWith("tele")) {
            if (isOwnerClan(player)) {
                final TeleportHolder holder =
                        TeleporterData.getInstance().getHolder(getId(), TeleportType.OTHER.name());
                if (holder != null) {
                    final int locId = Integer.parseInt(command.substring(5).trim());
                    holder.doTeleport(player, this, locId);
                }
            }
            return;
        }

        super.onBypassFeedback(player, command);
    }

    @Override
    public void showChatWindow(Player player) {
        WorldPartition.assertOwner();
        player.sendPacket(ActionFailed.STATIC_PACKET);

        final HtmlDialog html = new HtmlDialog(getObjectId());
        if (!isOwnerClan(player)) {
            html.setFile(player, "data/html/doorman/" + getTemplate().getId() + "-no.htm");
        } else {
            html.setFile(player, "data/html/doorman/" + getTemplate().getId() + ".htm");
        }

        html.replace("%objectId%", String.valueOf(getObjectId()));
        DialogWindows.show(player, html);
    }

    protected void openDoors(Player player, String command) {
        final StringTokenizer st = new StringTokenizer(command.substring(10), ", ");
        st.nextToken();

        while (st.hasMoreTokens()) {
            DoorData.getInstance().getDoor(Integer.parseInt(st.nextToken())).openMe();
        }
    }

    protected void closeDoors(Player player, String command) {
        final StringTokenizer st = new StringTokenizer(command.substring(11), ", ");
        st.nextToken();

        while (st.hasMoreTokens()) {
            DoorData.getInstance().getDoor(Integer.parseInt(st.nextToken())).closeMe();
        }
    }

    protected void cannotManageDoors(Player player) {
        player.sendPacket(ActionFailed.STATIC_PACKET);

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, "data/html/doorman/" + getTemplate().getId() + "-busy.htm");
        DialogWindows.show(player, html);
    }

    protected boolean isOwnerClan(Player player) {
        return true;
    }

    protected boolean isUnderSiege() {
        return false;
    }
}
