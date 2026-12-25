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
package app.l2nx.highfive.scripts.events.CharacterBirthday;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * @author Nyaran, Mobius
 */
@RequiredArgsConstructor
public final class CharacterBirthday implements Script {
    private static final int ALEGRIA = 32600;
    private static final int[] GATEKEEPERS = {
        30006, 30059, 30080, 30134, 30146, 30177, 30233, 30256, 30320, 30540, 30576, 30836, 30848, 30878, 30899, 31275,
        31320, 31964, 32163
    };

    private static final int EXPLORER_HAT = 10250;
    private static final int BIRTHDAY_HAT = 21594;

    private static final int TOO_CLOSE = 10;
    private static final Duration ALEGRIA_STAYS = Duration.ofMinutes(3);

    /** At most three in the whole world. */
    private final List<CalledNpc> alegrias = List.of(new CalledNpc(), new CalledNpc(), new CalledNpc());

    private final Items items;
    private final Spawns spawns;
    private final Timers timers;
    private final Death death;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(GATEKEEPERS).talk(this::call);
        on.npc(ALEGRIA).pages("32600-yes.htm", "32600-no.htm").link("change", this::changeTheHat);
    }

    private void call(Talk talk) {
        final Optional<CalledNpc> free =
                alegrias.stream().filter(alegria -> !alegria.isThere()).findFirst();
        if (free.isEmpty()) {
            talk.open("busy.htm");
        } else if (LocationUtil.checkIfInRange(TOO_CLOSE, talk.npc(), talk.player(), true)) {
            talk.open("tooclose.htm");
        } else {
            comeTo(talk.player(), free.get());
        }
    }

    private void comeTo(Player player, CalledNpc called) {
        final Location place = new Location(player.getX() + 10, player.getY() + 10, player.getZ() + 20);
        final Npc alegria = spawns.spawn(ALEGRIA, place, 0, false, true);
        called.set(alegria, player);
        timers.with(alegria).after(ALEGRIA_STAYS, () -> death.kill(alegria, null));
    }

    private void changeTheHat(Click click) {
        switch (items.exchange(click.player(), item(EXPLORER_HAT, 1), item(BIRTHDAY_HAT, 1))) {
            case DONE -> death.kill(click.npc(), click.player());
            case NOT_ENOUGH -> click.open("32600-nohat.htm");
            case REFUSED -> {
                // The player has read why, and Alegria waits.
            }
        }
    }
}
