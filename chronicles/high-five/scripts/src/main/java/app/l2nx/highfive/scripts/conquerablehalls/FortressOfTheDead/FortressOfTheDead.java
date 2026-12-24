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
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfTheDead;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSiegeKind;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.mechanics.siege.clanhalls.PlainRegistrations;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.conquerablehalls.ClanDamage;

/**
 * The siege of the Fortress of the Dead: it begins at night, and the hall goes to the clan that has hurt Lidia most by the
 * time she dies.
 *
 * @author BiggBoss
 */
public final class FortressOfTheDead implements Script {
    private static final int LIDIA = 35629;
    private static final int ALFRED = 35630;
    private static final int GISELLE = 35631;

    private final ClanHallSiege<ClanDamage> siege;
    private final Speech speech;

    FortressOfTheDead(HallSieges sieges, Speech speech) {
        siege = sieges.of(
                ClanHallSiege.FORTRESS_OF_DEAD,
                HallSiegeKind.STORM.toBuilder().onlyAtNight(true).build(),
                new PlainRegistrations(ClanHallSiege.FORTRESS_OF_DEAD),
                ClanDamage::new);
        this.speech = speech;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(LIDIA)
                .spawn(
                        npc -> speech.shout(
                                npc,
                                NpcStringId
                                        .HMM_THOSE_WHO_ARE_NOT_OF_THE_BLOODLINE_ARE_COMING_THIS_WAY_TO_TAKE_OVER_THE_CASTLE_HUMPH_THE_BITTER_GRUDGES_OF_THE_DEAD_YOU_MUST_NOT_MAKE_LIGHT_OF_THEIR_POWER))
                .attack(blow -> siege.battle().ifPresent(damage -> struck(damage, blow)))
                .kill(kill -> siege.battle().ifPresent(damage -> lidiaFell(damage, kill)));
        on.npc(ALFRED)
                .spawn(
                        npc -> speech.shout(
                                npc,
                                NpcStringId
                                        .HEH_HEH_I_SEE_THAT_THE_FEAST_HAS_BEGUN_BE_WARY_THE_CURSE_OF_THE_HELLMANN_FAMILY_HAS_POISONED_THIS_LAND));
        on.npc(GISELLE)
                .spawn(
                        npc -> speech.shout(
                                npc,
                                NpcStringId
                                        .ARISE_MY_FAITHFUL_SERVANTS_YOU_MY_PEOPLE_WHO_HAVE_INHERITED_THE_BLOOD_IT_IS_THE_CALLING_OF_MY_DAUGHTER_THE_FEAST_OF_BLOOD_WILL_NOW_BEGIN));
        on.npc(ALFRED, GISELLE)
                .kill(kill -> siege.battle()
                        .ifPresent(_ -> speech.shout(
                                kill.npc(), NpcStringId.AARGH_IF_I_DIE_THEN_THE_MAGIC_FORCE_FIELD_OF_BLOOD_WILL)));
        on.whenLoaded(siege::load);
    }

    private void struck(ClanDamage damage, Attack blow) {
        final Clan clan = blow.player().getClan();
        if (siege.checkIsAttacker(clan)) {
            damage.add(clan, blow.damage());
        }
    }

    private void lidiaFell(ClanDamage damage, Kill kill) {
        speech.shout(
                kill.npc(),
                NpcStringId
                        .GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW);
        damage.most().ifPresentOrElse(siege::wonBy, siege::endInADraw);
    }
}
