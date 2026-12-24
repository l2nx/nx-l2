/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.CabaleBuffer;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The Orators of Revelations bless the players of the cabal that leads the Seven Signs, the Preachers of Doom curse
 * those of the other one.
 *
 * @author UnAfraid, malyelfik
 */
@RequiredArgsConstructor
public final class CabaleBuffer implements Script {
    private static final int RADIUS = 900;
    private static final Duration LOOKS_AROUND = Duration.ofSeconds(3);
    private static final Duration PREACHES = Duration.ofMinutes(1);

    private static final int PERCENT = 100;
    private static final int CHANCE_OF_THE_SECOND_LEVEL = 5;

    private static final int SHOUTS = 10_000;
    private static final int SHOUTS_AT_THE_FIRST_LEVEL = 1;
    private static final int SHOUTS_AT_THE_SECOND_LEVEL = 500;

    private static final Prophet ORATOR = new Prophet(
            new Prophecy(
                    4364,
                    NpcStringId.I_BESTOW_UPON_YOU_A_BLESSING,
                    false,
                    NpcStringId.S1_I_GIVE_YOU_THE_BLESSING_OF_PROPHECY),
            new Prophecy(
                    4365,
                    NpcStringId.HERALD_OF_THE_NEW_ERA_OPEN_YOUR_EYES,
                    false,
                    NpcStringId.S1_I_BESTOW_UPON_YOU_THE_AUTHORITY_OF_THE_ABYSS),
            List.of(
                    NpcStringId.THE_DAY_OF_JUDGMENT_IS_NEAR,
                    NpcStringId.THE_PROPHECY_OF_DARKNESS_HAS_BEEN_FULFILLED,
                    NpcStringId.AS_FORETOLD_IN_THE_PROPHECY_OF_DARKNESS_THE_ERA_OF_CHAOS_HAS_BEGUN,
                    NpcStringId.THE_PROPHECY_OF_DARKNESS_HAS_COME_TO_PASS));
    private static final Prophet PREACHER = new Prophet(
            new Prophecy(
                    4361, NpcStringId.YOU_DON_T_HAVE_ANY_HOPE_YOUR_END_HAS_COME, false, NpcStringId.A_CURSE_UPON_YOU),
            new Prophecy(4362, NpcStringId.S1_YOU_BRING_AN_ILL_WIND, true, NpcStringId.S1_YOU_MIGHT_AS_WELL_GIVE_UP),
            List.of(
                    NpcStringId.THIS_WORLD_WILL_SOON_BE_ANNIHILATED,
                    NpcStringId.ALL_IS_LOST_PREPARE_TO_MEET_THE_GODDESS_OF_DEATH,
                    NpcStringId.ALL_IS_LOST_THE_PROPHECY_OF_DESTRUCTION_HAS_BEEN_FULFILLED,
                    NpcStringId.THE_END_OF_TIME_HAS_COME_THE_PROPHECY_OF_DESTRUCTION_HAS_BEEN_FULFILLED));

    private final Timers timers;
    private final Neighbours neighbours;
    private final Casting casting;
    private final Speech speech;
    private final SevenSigns sevenSigns;

    private record Prophet(Prophecy toFighters, Prophecy toMystics, List<NpcStringId> sermon) {}

    /** @param named whether the shout at the first level names the player; that at the second one always does */
    private record Prophecy(int skillId, NpcStringId atTheFirstLevel, boolean named, NpcStringId atTheSecondLevel) {}

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SevenSigns.ORATOR_NPC_ID).firstTalk(_ -> {}).spawn(npc -> begin(npc, ORATOR));
        on.npc(SevenSigns.PREACHER_NPC_ID).firstTalk(_ -> {}).spawn(npc -> begin(npc, PREACHER));
    }

    private void begin(Npc npc, Prophet prophet) {
        final TimerScope scope = timers.with(npc);
        scope.every(PREACHES, () -> preach(npc, prophet.sermon()));
        scope.every(LOOKS_AROUND, () -> lookAround(npc, prophet));
    }

    private void preach(Npc npc, List<NpcStringId> sermon) {
        speech.say(npc, sermon.get(ClockBridge.random().nextInt(sermon.size())));
    }

    private void lookAround(Npc npc, Prophet prophet) {
        final int leading = sevenSigns.getCabalHighestScore();
        if (leading == SevenSigns.CABAL_NULL) {
            return;
        }
        final int trailing = leading == SevenSigns.CABAL_DAWN ? SevenSigns.CABAL_DUSK : SevenSigns.CABAL_DAWN;
        final int cabal = prophet == ORATOR ? leading : trailing;
        neighbours.forEach(npc, RADIUS, Player.class, player -> {
            if (!player.isInvul() && !player.isDead() && (sevenSigns.getPlayerCabal(player.getObjectId()) == cabal)) {
                prophesy(npc, player, player.isMageClass() ? prophet.toMystics() : prophet.toFighters());
            }
        });
    }

    private void prophesy(Npc npc, Player player, Prophecy prophecy) {
        final int level = casting.levelOn(player, prophecy.skillId());
        final boolean isRaised = (level == 1) && (ClockBridge.random().nextInt(PERCENT) < CHANCE_OF_THE_SECOND_LEVEL);
        if ((level != 0) && !isRaised) {
            return;
        }

        casting.cast(npc, player, new SkillHolder(prophecy.skillId(), level + 1));
        // The skills work at once, unless something wards them off.
        if (casting.levelOn(player, prophecy.skillId()) == 2) {
            if (isShouted(SHOUTS_AT_THE_SECOND_LEVEL)) {
                speech.say(npc, prophecy.atTheSecondLevel(), player.getName());
            }
        } else if (isShouted(SHOUTS_AT_THE_FIRST_LEVEL)) {
            if (prophecy.named()) {
                speech.say(npc, prophecy.atTheFirstLevel(), player.getName());
            } else {
                speech.say(npc, prophecy.atTheFirstLevel());
            }
        }
    }

    private static boolean isShouted(int times) {
        return ClockBridge.random().nextInt(SHOUTS) < times;
    }
}
