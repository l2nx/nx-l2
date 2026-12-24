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
package app.l2nx.highfive.scripts.conquerablehalls.DevastatedCastle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.conquerablehalls.ClanDamage;
import app.l2nx.highfive.world.ai.NpcAi;

/**
 * The siege of the Devastated Castle: the hall goes to the clan that has hurt Gustav most by the time he dies.
 *
 * @author BiggBoss
 */
public final class DevastatedCastle implements Script {
    private static final int GUSTAV = 35410;
    private static final int MIKHAIL = 35409;
    private static final int DIETRICH = 35408;

    /** Fifteen seconds in which he does nothing else. */
    private static final SkillHolder RETREAT = new SkillHolder(4235, 1);

    private final ClanHallSiege<ClanDamage> siege;
    private final Speech speech;
    private final NpcAi ai;

    DevastatedCastle(HallSieges sieges, Speech speech, NpcAi ai) {
        siege = sieges.of(ClanHallSiege.DEVASTATED_CASTLE, ClanDamage::new);
        this.speech = speech;
        this.ai = ai;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MIKHAIL)
                .spawn(npc -> speech.shout(
                        npc, NpcStringId.GLORY_TO_ADEN_THE_KINGDOM_OF_THE_LION_GLORY_TO_SIR_GUSTAV_OUR_IMMORTAL_LORD));
        on.npc(DIETRICH)
                .spawn(npc -> speech.shout(npc, NpcStringId.SOLDIERS_OF_GUSTAV_GO_FORTH_AND_DESTROY_THE_INVADERS));
        on.npc(GUSTAV)
                .attack(blow -> siege.battle().ifPresent(damage -> struck(damage, blow)))
                .kill(_ -> siege.battle().ifPresent(this::gustavFell));
        on.whenLoaded(siege::load);
    }

    private void struck(ClanDamage damage, Attack blow) {
        final Clan clan = blow.player().getClan();
        if (siege.checkIsAttacker(clan)) {
            damage.add(clan, blow.damage());
        }

        final Npc gustav = blow.npc();
        if (!gustav.isCastingNow() && (gustav.getCurrentHp() < (gustav.getMaxHp() / 12))) {
            speech.say(
                    gustav,
                    NpcStringId.THIS_IS_UNBELIEVABLE_HAVE_I_REALLY_BEEN_DEFEATED_I_SHALL_RETURN_AND_TAKE_YOUR_HEAD);
            ai.castOnSelf(gustav, RETREAT);
        }
    }

    private void gustavFell(ClanDamage damage) {
        damage.most().ifPresentOrElse(siege::wonBy, siege::endInADraw);
    }
}
