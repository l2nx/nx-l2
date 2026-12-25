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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Keltas;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Garrisons;
import app.l2nx.highfive.world.spawn.Garrisons.Post;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * Comes to Hellbound with fifty men who hold their posts, and retreats with them after half an hour.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Keltas implements Script {
    private static final int KELTAS = 22341;
    private static final int ENFORCER = 22342;
    private static final int EXECUTIONER = 22343;
    private static final Duration AN_ENFORCER_RETURNS = Duration.ofSeconds(60);
    private static final Duration AN_EXECUTIONER_RETURNS = Duration.ofSeconds(80);
    private static final Duration UNTIL_THE_RETREAT = Duration.ofMinutes(30);
    private static final List<Location> PLACES_OF_ENFORCERS = List.of(
            new Location(-24540, 251404, -3320),
            new Location(-24100, 252578, -3060),
            new Location(-24607, 252443, -3074),
            new Location(-23962, 252041, -3275),
            new Location(-24381, 252132, -3090),
            new Location(-23652, 251838, -3370),
            new Location(-23838, 252603, -3095),
            new Location(-23257, 251671, -3360),
            new Location(-27127, 251106, -3523),
            new Location(-27118, 251203, -3523),
            new Location(-27052, 251205, -3523),
            new Location(-26999, 250818, -3523),
            new Location(-29613, 252888, -3523),
            new Location(-29765, 253009, -3523),
            new Location(-29594, 252570, -3523),
            new Location(-29770, 252658, -3523),
            new Location(-27816, 252008, -3527),
            new Location(-27930, 252011, -3523),
            new Location(-28702, 251986, -3523),
            new Location(-27357, 251987, -3527),
            new Location(-28859, 251081, -3527),
            new Location(-28607, 250397, -3523),
            new Location(-28801, 250462, -3523),
            new Location(-29123, 250387, -3472),
            new Location(-25376, 252368, -3257),
            new Location(-25376, 252208, -3257));
    private static final List<Location> PLACES_OF_EXECUTIONERS = List.of(
            new Location(-24419, 251395, -3340),
            new Location(-24912, 252160, -3310),
            new Location(-25027, 251941, -3300),
            new Location(-24127, 252657, -3058),
            new Location(-25120, 252372, -3270),
            new Location(-24456, 252651, -3060),
            new Location(-24844, 251614, -3295),
            new Location(-28675, 252008, -3523),
            new Location(-27943, 251238, -3523),
            new Location(-27827, 251984, -3523),
            new Location(-27276, 251995, -3523),
            new Location(-28769, 251955, -3523),
            new Location(-27969, 251073, -3523),
            new Location(-27233, 250938, -3523),
            new Location(-26835, 250914, -3523),
            new Location(-26802, 251276, -3523),
            new Location(-29671, 252781, -3527),
            new Location(-29536, 252831, -3523),
            new Location(-29419, 253214, -3523),
            new Location(-27923, 251965, -3523),
            new Location(-28499, 251882, -3527),
            new Location(-28194, 251915, -3523),
            new Location(-28358, 251078, -3527),
            new Location(-28580, 251071, -3527),
            new Location(-28492, 250704, -3523));
    private static final List<Post> POSTS = Stream.concat(
                    posts(ENFORCER, PLACES_OF_ENFORCERS, AN_ENFORCER_RETURNS),
                    posts(EXECUTIONER, PLACES_OF_EXECUTIONERS, AN_EXECUTIONER_RETURNS))
            .toList();

    private final Speech speech;
    private final Garrisons garrisons;
    private final Spawns spawns;
    private final Timers timers;

    private static Stream<Post> posts(int npcId, List<Location> places, Duration returnsAfter) {
        return places.stream()
                .map(place -> Post.builder()
                        .npcId(npcId)
                        .place(place)
                        .returnsAfter(returnsAfter)
                        .build());
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KELTAS).spawn(this::takeTheOutpost).kill(kill -> garrisons.dismiss(kill.npc()));
    }

    private void takeTheOutpost(Npc keltas) {
        speech.shout(keltas, NpcStringId.GUYS_SHOW_THEM_OUR_POWER);
        garrisons.post(keltas, POSTS);
        timers.with(keltas).after(UNTIL_THE_RETREAT, () -> retreat(keltas));
    }

    private void retreat(Npc keltas) {
        if (!keltas.isDead()) {
            speech.shout(keltas, NpcStringId.THAT_IS_IT_FOR_TODAY_LET_S_RETREAT_EVERYONE_PULL_BACK);
            spawns.despawn(keltas);
        }
    }
}
