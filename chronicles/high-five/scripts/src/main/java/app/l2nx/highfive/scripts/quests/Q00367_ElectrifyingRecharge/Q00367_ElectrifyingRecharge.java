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
package app.l2nx.highfive.scripts.quests.Q00367_ElectrifyingRecharge;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;

/**
 * Electrifying Recharge! (367)
 * @author Adry_85, jurchiks
 */
@RequiredArgsConstructor
public final class Q00367_ElectrifyingRecharge implements Script {
    // NPC
    private static final int LORAIN = 30673;

    // Monster
    private static final int CATHEROK = 21035;

    // Items
    private static final int TITAN_LAMP1 = 5875;
    private static final int TITAN_LAMP2 = 5876;
    private static final int TITAN_LAMP3 = 5877;
    private static final int TITAN_LAMP4 = 5878;
    private static final int TITAN_LAMP5 = 5879;
    /** Each shines brighter than the one before; the last one is what Lorain wants. */
    private static final int[] LAMPS = {TITAN_LAMP1, TITAN_LAMP2, TITAN_LAMP3, TITAN_LAMP4, TITAN_LAMP5};

    private static final int BRIGHTEST = LAMPS.length - 1;
    private static final int NO_LAMP = -1;
    private static final int BROKEN_TITAN_LAMP = 5880;

    // Rewards, one of them at random
    private static final int[] DYES = {
        4553, // Greater Dye of STR <Str+1 Con-1>
        4554, // Greater Dye of STR <Str+1 Dex-1>
        4555, // Greater Dye of CON <Con+1 Str-1>
        4556, // Greater Dye of CON <Con+1 Dex-1>
        4557, // Greater Dye of DEX <Dex+1 Str-1>
        4558, // Greater Dye of DEX <Dex+1 Con-1>
        4559, // Greater Dye of INT <Int+1 Men-1>
        4560, // Greater Dye of INT <Int+1 Wit-1>
        4561, // Greater Dye of MEN <Men+1 Int-1>
        4562, // Greater Dye of MEN <Men+1 Wit-1>
        4563, // Greater Dye of WIT <Wit+1 Int-1>
        4564, // Greater Dye of WIT <Wit+1 Men-1>
        4445, // Dye of STR <Str+1 Con-3>
        4445 // twice as likely as each other one
    };

    // Misc
    private static final int MIN_LEVEL = 37;
    private static final int SHOCKS = 37;
    private static final int SHOCK_THAT_CHARGES = 0;
    private static final int SHOCK_THAT_BREAKS = 1;

    // Skill
    private static final SkillHolder NPC_THUNDER_STORM = new SkillHolder(4072, 4);

    /** After the first reward the quest stays at the second step, and every further lamp is charged there. */
    private static final int CHARGE_THE_LAMP = 1;

    private static final int RETURN_THE_LAMP = 2;

    private final Quests quests;
    private final Items items;
    private final Casting casting;

    private final ScriptState<Sting> stings = ScriptState.of(Sting.class, Sting::new);

    /** A catherok charges a lamp once in its life. */
    private static final class Sting {
        private boolean used;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 367)
                .items(TITAN_LAMP1, TITAN_LAMP2, TITAN_LAMP3, TITAN_LAMP4, TITAN_LAMP5, BROKEN_TITAN_LAMP);

        quest.start(LORAIN)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30673-03.html")
                .offer("30673-01.htm")
                .accept("30673-02.htm", this::begin);
        quest.talk(LORAIN).atStep(CHARGE_THE_LAMP, RETURN_THE_LAMP).run(this::showTheLamp);
        quest.link(LORAIN, "30673-05.html", "30673-09.html")
                .atStep(CHARGE_THE_LAMP, RETURN_THE_LAMP)
                .open();
        quest.link(LORAIN, "30673-06.html")
                .atStep(CHARGE_THE_LAMP, RETURN_THE_LAMP)
                .run(click -> {
                    click.progress().finishRepeatable();
                    click.open("30673-06.html");
                });
        on.npc(CATHEROK).attack(this::sting);
    }

    private void begin(QuestClick click) {
        items.give(click.player(), TITAN_LAMP1, 1);
        click.open("30673-02.htm");
    }

    private void showTheLamp(QuestTalk talk) {
        final Player player = talk.player();
        if (items.has(player, BROKEN_TITAN_LAMP)) {
            items.takeAll(player, BROKEN_TITAN_LAMP);
            items.give(player, TITAN_LAMP1, 1);
            talk.open("30673-07.html");
        } else if (items.has(player, TITAN_LAMP5)) {
            items.reward(player, DYES[ClockBridge.random().nextInt(DYES.length)], 1);
            items.takeAll(player, TITAN_LAMP5);
            items.give(player, TITAN_LAMP1, 1);
            talk.open("30673-08.html");
        } else {
            if (brightnessOfTheLamp(player) == NO_LAMP) {
                items.give(player, TITAN_LAMP1, 1);
            }
            talk.open("30673-04.html");
        }
    }

    private void sting(Attack hit) {
        final Npc catherok = hit.npc();
        final Sting sting = stings.of(catherok);
        if (sting.used || !quests.of(hit.player(), getClass()).isStarted()) {
            return;
        }

        sting.used = true;
        casting.cast(catherok, NPC_THUNDER_STORM);
        final Player struck = PartyDraw.draw(hit.player(), catherok, this::isChargingALamp);
        if (struck != null) {
            switch (ClockBridge.random().nextInt(SHOCKS)) {
                case SHOCK_THAT_CHARGES -> charge(struck);
                case SHOCK_THAT_BREAKS -> breakTheLamp(struck);
                default -> {
                    // The lamp stays as it is.
                }
            }
        }
    }

    private boolean isChargingALamp(Player player) {
        final int brightness = brightnessOfTheLamp(player);
        return quests.of(player, getClass()).isStarted() && (brightness != NO_LAMP) && (brightness != BRIGHTEST);
    }

    /** @return the place in {@link #LAMPS}, {@link #NO_LAMP} for none */
    private int brightnessOfTheLamp(Player player) {
        for (int brightness = 0; brightness < LAMPS.length; brightness++) {
            if (items.has(player, LAMPS[brightness])) {
                return brightness;
            }
        }
        return NO_LAMP;
    }

    private void charge(Player player) {
        final int brighter = brightnessOfTheLamp(player) + 1;
        items.takeAll(player, LAMPS[brighter - 1]);
        items.give(player, LAMPS[brighter], 1);
        if (brighter == BRIGHTEST) {
            quests.of(player, getClass()).advanceTo(RETURN_THE_LAMP);
        } else {
            quests.playMilestone(player);
        }
    }

    private void breakTheLamp(Player player) {
        items.takeAll(player, LAMPS);
        items.give(player, BROKEN_TITAN_LAMP, 1);
        quests.playFound(player);
    }
}
