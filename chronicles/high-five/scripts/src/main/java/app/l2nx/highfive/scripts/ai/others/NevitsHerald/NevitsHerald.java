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
package app.l2nx.highfive.scripts.ai.others.NevitsHerald;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.vitality.Nevit;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Whoever defeats Antharas or Valakas is praised across the screens of all, and for four hours a herald in each town gives
 * everybody the blessing of Nevit. A restart of the server ends it.
 *
 * @author Sacrifice, Mobius
 */
@RequiredArgsConstructor
public final class NevitsHerald implements Script {
    private static final int HERALD = 4326;
    private static final int ANTHARAS = 29068;
    private static final int VALAKAS = 29028;
    private static final SkillHolder FALL_OF_THE_DRAGON = new SkillHolder(23312, 1);
    private static final Duration PRAISED_FOR = Duration.ofSeconds(10);
    private static final Duration FIRST_WORDS = Duration.ofSeconds(3);
    private static final Duration BETWEEN_WORDS = Duration.ofMinutes(1);
    private static final Duration THEY_STAY = Duration.ofHours(4);
    private static final List<Location> TOWNS = List.of(
            new Location(86971, -142772, -1336, 20480), // Town of Schuttgart
            new Location(44165, -48494, -792, 32768), // Rune Township
            new Location(148017, -55264, -2728, 49152), // Town of Goddard
            new Location(147919, 26631, -2200, 16384), // Town of Aden
            new Location(82325, 53278, -1488, 16384), // Town of Oren
            new Location(81925, 148302, -3464, 49152), // Town of Giran
            new Location(111678, 219197, -3536, 49152), // Heine
            new Location(16254, 142808, -2696, 16384), // Town of Dion
            new Location(-13865, 122081, -2984, 32768), // Town of Gludio
            new Location(-83248, 150832, -3136, 32768), // Gludin Village
            new Location(116899, 77256, -2688, 49152) // Hunters Village
            );
    private static final List<NpcStringId> WORDS = List.of(
            NpcStringId.SHOW_RESPECT_TO_THE_HEROES_WHO_DEFEATED_THE_EVIL_DRAGON_AND_PROTECTED_THIS_ADEN_WORLD,
            NpcStringId.SHOUT_TO_CELEBRATE_THE_VICTORY_OF_THE_HEROES,
            NpcStringId.PRAISE_THE_ACHIEVEMENT_OF_THE_HEROES_AND_RECEIVE_NEVIT_S_BLESSING);

    private final Speech speech;
    private final Casting casting;
    private final Spawns spawns;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ANTHARAS).kill(_ -> celebrate(NpcStringId.THE_EVIL_LAND_DRAGON_ANTHARAS_HAS_BEEN_DEFEATED));
        on.npc(VALAKAS).kill(_ -> celebrate(NpcStringId.THE_EVIL_FIRE_DRAGON_VALAKAS_HAS_BEEN_DEFEATED));
        on.npc(HERALD).firstTalk("4326.htm").link("buff", this::bless);
        on.requirePage("4326-1.htm");
    }

    private void celebrate(NpcStringId victory) {
        speech.showToEverybody(victory, PRAISED_FOR);
        // Those of the dragon before are still there: they stay their time and no others come.
        if (spawns.find(HERALD) == null) {
            TOWNS.forEach(town -> welcome(spawns.spawn(HERALD, town)));
        }
    }

    private void welcome(Npc herald) {
        timers.with(herald)
                .every(
                        FIRST_WORDS,
                        BETWEEN_WORDS,
                        () -> speech.sayInShoutChat(
                                herald, WORDS.get(ClockBridge.random().nextInt(WORDS.size()))));
        timers.with(herald).after(THEY_STAY, () -> spawns.despawn(herald));
    }

    private void bless(Click click) {
        if (Nevit.hasHourglass(click.player())) {
            click.open("4326-1.htm");
        } else {
            casting.cast(click.npc(), click.player(), FALL_OF_THE_DRAGON);
        }
    }
}
