/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Collection;
import java.util.function.BiConsumer;
import java.util.function.Function;
import lombok.Builder;

/**
 * One channel of the chat, as data: a bean of the module that knows its audience. What all channels have in common (chat
 * ban, jail, ignore lists, delivery) is not here, so no channel can leave it out.
 *
 * @param refusal why the player may not speak on it now; answers {@code null} when he may
 * @param audience who may hear the speaker, himself included; an ignore list or a faction may still keep the line back
 * @param heardByWhoIgnores for a talk the listener asked for himself, which his ignore list must not cut off
 * @param archive takes every line that is said, {@code null} for none
 */
@Builder(toBuilder = true)
public record ChatChannel(
        ChatType type,
        Function<Player, ChatRefusal> refusal,
        Function<Player, Collection<Player>> audience,
        Factions factions,
        boolean heardByWhoIgnores,
        BiConsumer<Player, ChatMessage> archive) {
    public enum Factions {
        /** The channel does not care. */
        ANY,
        /** Only the speaker's own faction hears it. */
        OWN,
        /** The opposing faction hears that something is said, but not what. */
        SCRAMBLED
    }
}
