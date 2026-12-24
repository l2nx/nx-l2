/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.message;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.message.view.MovieStarted;

/** The movie a player watches. They stand still until the client reports its end. */
public final class Movies {
    private static final ComponentKey<Watched> WATCHED = ComponentKey.of(Watched.class);

    private Movies() {}

    private record Watched(Movie movie) {}

    /** Nothing happens to who watches another one. */
    public static void play(Player player, Movie movie) {
        if (isWatching(player)) {
            return;
        }
        player.abortAttack();
        // A cast goes on: confirmed in retail.
        player.stopMove(null);
        WATCHED.attach(player, new Watched(movie));
        if (!player.isTeleporting()) {
            show(player, movie);
        }
    }

    /** The client can show it only now. */
    public static void arrived(Player player) {
        final Watched watched = WATCHED.get(player);
        if (watched != null) {
            show(player, watched.movie());
        }
    }

    private static void show(Player player, Movie movie) {
        player.tell(new MovieStarted(movie.getClientId()));
    }

    public static boolean isWatching(Player player) {
        return WATCHED.get(player) != null;
    }

    /**
     * @param clientId the movie as the client numbers it
     * @return {@code false} for a movie the player does not watch
     */
    public static boolean end(Player player, int clientId) {
        final Watched watched = WATCHED.get(player);
        if ((watched == null) || (watched.movie().getClientId() != clientId)) {
            return false;
        }
        WATCHED.detach(player);
        return true;
    }
}
