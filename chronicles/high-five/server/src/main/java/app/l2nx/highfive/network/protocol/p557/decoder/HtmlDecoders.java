/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.html.command.FollowTutorialLink;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.clientpackets.CPassCmdToServer;
import app.l2nx.protocol.game.p557.wire.CLinkHtml;
import app.l2nx.protocol.game.p557.wire.CTutorialLinkHtml;
import app.l2nx.protocol.game.p557.wire.CTutorialPassCmdToServer;
import io.netty.buffer.ByteBuf;

public final class HtmlDecoders {
    private HtmlDecoders() {}

    public static Object passCmdToServer(ByteBuf frame, GameConnection connection) {
        return new FollowLink(CPassCmdToServer.decode(frame).command());
    }

    /** The client leaves out the word a page writes before the path. */
    public static Object linkHtml(ByteBuf frame, GameConnection connection) {
        return new FollowLink("link " + CLinkHtml.decode(frame).path());
    }

    public static Object tutorialLink(ByteBuf frame, GameConnection connection) {
        return new FollowTutorialLink("link " + CTutorialLinkHtml.decode(frame).link());
    }

    public static Object tutorialPassCmdToServer(ByteBuf frame, GameConnection connection) {
        return new FollowTutorialLink(CTutorialPassCmdToServer.decode(frame).command());
    }
}
