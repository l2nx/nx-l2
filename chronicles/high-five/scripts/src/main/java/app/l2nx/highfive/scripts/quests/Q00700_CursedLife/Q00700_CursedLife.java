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
package app.l2nx.highfive.scripts.quests.Q00700_CursedLife;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Cursed Life (700)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00700_CursedLife implements Script {
    // NPC
    private static final int ORBYU = 32560;

    // Monster
    private static final int ROK = 25624;

    // Items
    private static final int SWALLOWED_BONES = 13874;
    private static final int SWALLOWED_STERNUM = 13873;
    private static final int SWALLOWED_SKULL = 13872;

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final int BONES_ADENA = 500;
    private static final int STERNUM_ADENA = 5000;
    private static final int SKULL_ADENA = 50000;
    private static final int BONUS = 16670;
    private static final int BONUS_FROM = 10;
    private static final int NO_LIMIT = 0;

    private static final int HUNT = 1;

    /** One roll of 1000 for a monster: each bound is where the next trophy begins. */
    @Builder(toBuilder = true)
    private record Prey(int npc, int bones, int sternum, int skull) {}

    private static final List<Prey> PREY = List.of(
            // Mutant Bird lvl 1
            Prey.builder().npc(22602).bones(15).sternum(139).skull(965).build(),
            // Mutant Bird lvl 2
            Prey.builder().npc(22603).bones(15).sternum(143).skull(999).build(),
            // Mutant Bird lvl 3
            Prey.builder().npc(25627).bones(14).sternum(125).skull(993).build(),
            // Dra Hawk lvl 1
            Prey.builder().npc(22604).bones(5).sternum(94).skull(994).build(),
            // Dra Hawk lvl 2
            Prey.builder().npc(22605).bones(5).sternum(99).skull(993).build(),
            // Dra Hawk lvl 3
            Prey.builder().npc(25628).bones(3).sternum(73).skull(991).build());

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 700).items(SWALLOWED_BONES, SWALLOWED_STERNUM, SWALLOWED_SKULL);

        quest.start(ORBYU)
                .offer("32560-01.htm")
                .link("32560-02.htm", player -> isReady(player) ? "32560-02.htm" : "32560-03.htm")
                .pages("32560-04.htm")
                .accept("32560-05.htm");
        quest.talk(ORBYU).atStep(HUNT).run(this::pay);
        quest.link(ORBYU, "32560-09.html").atStep(HUNT).open();
        quest.link(ORBYU, "32560-10.html").atStep(HUNT).run(click -> {
            click.progress().finishRepeatable();
            click.open("32560-10.html");
        });

        quest.kill(ROK).atStep(HUNT).byKiller().run(this::collectFromRok);
        PREY.forEach(prey -> quest.kill(prey.npc()).atStep(HUNT).byKiller().run(kill -> collect(kill, prey)));
    }

    private boolean isReady(Player player) {
        return (player.getLevel() >= MIN_LEVEL)
                && quests.of(player, Q10273_GoodDayToFly.class).isCompleted();
    }

    private void collect(QuestKill kill, Prey prey) {
        // Each trophy is asked only after the earlier ones gave nothing, so its chance is a part of what is left.
        if (!collect(kill, SWALLOWED_BONES, prey.bones() / 1000.0)
                && !collect(kill, SWALLOWED_STERNUM, (prey.sternum() - prey.bones()) / (1000.0 - prey.bones()))) {
            collect(kill, SWALLOWED_SKULL, (prey.skull() - prey.sternum()) / (1000.0 - prey.sternum()));
        }
    }

    private boolean collect(QuestKill kill, int item, double chance) {
        return items.collect(kill.player(), kill.npc(), item, 1, NO_LIMIT, chance);
    }

    private void collectFromRok(QuestKill kill) {
        collectQuietly(kill, SWALLOWED_BONES, rollBones());
        collectQuietly(kill, SWALLOWED_STERNUM, rollSternums());
        items.collect(kill.player(), kill.npc(), SWALLOWED_SKULL, rollSkulls(), NO_LIMIT);
    }

    private void collectQuietly(QuestKill kill, int item, int count) {
        items.collect(kill.player(), kill.npc(), item, count, count, NO_LIMIT, 1, false);
    }

    private static int rollBones() {
        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < 700) {
            return 1;
        } else if (roll < 885) {
            return 2;
        } else if (roll < 949) {
            return 3;
        } else if (roll < 966) {
            return 4 + ClockBridge.random().nextInt(5);
        } else if (roll < 985) {
            return 4 + ClockBridge.random().nextInt(9);
        } else if (roll < 993) {
            return 13 + ClockBridge.random().nextInt(7);
        } else if (roll < 997) {
            return 9 + ClockBridge.random().nextInt(15);
        } else if (roll < 999) {
            return 53 + ClockBridge.random().nextInt(23);
        }
        return 76 + ClockBridge.random().nextInt(49);
    }

    private static int rollSternums() {
        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < 520) {
            return 1;
        } else if (roll < 771) {
            return 2;
        } else if (roll < 836) {
            return 3;
        } else if (roll < 985) {
            return 4 + ClockBridge.random().nextInt(2);
        } else if (roll < 995) {
            return 5 + ClockBridge.random().nextInt(4);
        }
        return 6 + ClockBridge.random().nextInt(8);
    }

    private static int rollSkulls() {
        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < 185) {
            return 1 + ClockBridge.random().nextInt(2);
        } else if (roll < 370) {
            return 2 + ClockBridge.random().nextInt(6);
        } else if (roll < 570) {
            return 7 + ClockBridge.random().nextInt(6);
        } else if (roll < 850) {
            return 12 + ClockBridge.random().nextInt(6);
        }
        return 17 + ClockBridge.random().nextInt(6);
    }

    private void pay(QuestTalk talk) {
        final long bones = items.count(talk.player(), SWALLOWED_BONES);
        final long sternums = items.count(talk.player(), SWALLOWED_STERNUM);
        final long skulls = items.count(talk.player(), SWALLOWED_SKULL);
        final long sum = bones + sternums + skulls;
        if (sum == 0) {
            talk.open("32560-06.html");
            return;
        }

        final boolean bonus = sum >= BONUS_FROM;
        items.rewardAdena(
                talk.player(),
                (bones * BONES_ADENA) + (sternums * STERNUM_ADENA) + (skulls * SKULL_ADENA) + (bonus ? BONUS : 0));
        items.takeAll(talk.player(), SWALLOWED_BONES, SWALLOWED_STERNUM, SWALLOWED_SKULL);
        talk.open(bonus ? "32560-08.html" : "32560-07.html");
    }
}
