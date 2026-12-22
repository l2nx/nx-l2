/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.html.command.FollowTutorialLink;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** Every packet is one string. */
public final class HtmlDecoders {
    private HtmlDecoders() {}

    public static Object bypass(ByteBuf frame, GameConnection connection) {
        return new FollowLink(Wire.readString(frame));
    }

    /** The client leaves out the word a page writes before the path. */
    public static Object link(ByteBuf frame, GameConnection connection) {
        return new FollowLink("link " + Wire.readString(frame));
    }

    public static Object tutorialBypass(ByteBuf frame, GameConnection connection) {
        return new FollowTutorialLink(Wire.readString(frame));
    }

    public static Object tutorialLink(ByteBuf frame, GameConnection connection) {
        return new FollowTutorialLink("link " + Wire.readString(frame));
    }
}
