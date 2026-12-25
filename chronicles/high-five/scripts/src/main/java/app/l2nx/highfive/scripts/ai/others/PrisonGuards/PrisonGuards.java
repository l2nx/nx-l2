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
package app.l2nx.highfive.scripts.ai.others.PrisonGuards;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * The guards of the Isle of Prayer chase whoever runs the race for the stamps, and turn everybody else who strikes them to stone. Their head
 * gives a stamp for a blow now and then.
 *
 * @author St3eT
 */
@RequiredArgsConstructor
public final class PrisonGuards implements Script {
    private static final int HEAD = 18367;
    private static final int GUARD = 18368;
    private static final int STAMP = 10013;
    private static final int STAMPS_OF_A_RACE = 4;
    private static final int CHANCE_OF_A_STAMP = 10;
    private static final int NEAR = 100;
    private static final Duration BETWEEN_STAMPS = Duration.ofMinutes(10);
    private static final int RACE = 5239;
    private static final SkillHolder PETRIFICATION = new SkillHolder(4578, 1);
    private static final SkillHolder SILENCE = new SkillHolder(4098, 9);
    private static final int TERRITORY = 2_000;
    private static final int LEASH = 10;
    private static final Duration BETWEEN_LOOKS = Duration.ofSeconds(30);

    private final Casting casting;
    private final Death death;
    private final Items items;
    private final Movements movements;
    private final NpcAi ai;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Pocket> pockets = ScriptState.of(Pocket.class, Pocket::new);

    private static final class Pocket {
        private boolean isEmpty;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(HEAD).spawn(this::stand).attack(this::answerAsHead).castFinished(this::calmDown);
        on.npc(GUARD)
                .spawn(this::keepThePost)
                .attack(this::answer)
                .skillSeen(this::silence)
                .castFinished(this::calmDown)
                .attacksOnSight(PrisonGuards::isRacing);
    }

    private static boolean isRacing(Player player) {
        return player.isAffectedBySkill(RACE);
    }

    private void stand(Npc head) {
        movements.immobilize(head);
        death.prevent(head);
    }

    private void keepThePost(Npc guard) {
        ai.letWander(guard, false);
        timers.with(guard).every(BETWEEN_LOOKS, () -> {
            if (!guard.isInCombat() && !guard.isDead()) {
                movements.fetchHome(guard, LEASH);
            }
        });
    }

    private void answerAsHead(Attack attack) {
        final Npc head = attack.npc();
        final Player player = attack.player();
        if (isRacing(player)) {
            giveAStamp(head, player);
        } else if (!head.isDead()) {
            petrify(head, player, NpcStringId.IT_S_NOT_EASY_TO_OBTAIN);
        }
    }

    private void giveAStamp(Npc head, Player player) {
        final Pocket pocket = pockets.of(head);
        if ((ClockBridge.random().nextInt(100) < CHANCE_OF_A_STAMP)
                && (head.calculateDistance3D(player) < NEAR)
                && (items.count(player, STAMP) < STAMPS_OF_A_RACE)
                && !pocket.isEmpty) {
            items.collect(player, STAMP, 1);
            pocket.isEmpty = true;
            timers.with(head).after(BETWEEN_STAMPS, () -> pocket.isEmpty = false);
        }
    }

    private void answer(Attack attack) {
        final Npc guard = attack.npc();
        if (!guard.isDead()
                && !isRacing(attack.player())
                && (guard.calculateDistance2D(guard.getSpawn().getLocation()) < TERRITORY)) {
            petrify(guard, attack.player(), NpcStringId.YOU_RE_OUT_OF_YOUR_MIND_COMING_HERE);
        }
    }

    private void petrify(Npc guard, Player player, NpcStringId line) {
        casting.cast(guard, player, PETRIFICATION);
        speech.sayInGeneralChat(guard, line);
    }

    private void silence(SkillSeen seen) {
        if (!isRacing(seen.caster())) {
            casting.cast(seen.npc(), seen.caster(), SILENCE);
        }
    }

    private void calmDown(Cast cast) {
        if ((cast.skill() == SILENCE.getSkill()) || (cast.skill() == PETRIFICATION.getSkill())) {
            ai.forgetHate(cast.npc());
            ai.aimAt(cast.npc(), cast.npc());
        }
    }
}
