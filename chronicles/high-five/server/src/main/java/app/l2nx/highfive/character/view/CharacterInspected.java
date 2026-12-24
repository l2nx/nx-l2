/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.trade.PrivateStores;

/**
 * The state of a player a game master looks at.
 *
 * @param name its own one, whatever it shows to others
 * @param title {@code null} for none, its own one too
 * @param hero without the aura a game master may have
 */
public record CharacterInspected(String name, String title, boolean hero, PrivateStoreType store, OwnStateShown state)
        implements ViewEvent {
    public static CharacterInspected of(Player player) {
        return new CharacterInspected(
                player.getName(),
                player.getTitle(),
                Ranks.isHero(player),
                PrivateStores.kindOf(player),
                OwnStateShown.of(player));
    }
}
