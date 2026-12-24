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
package app.l2nx.highfive.scripts.instances.MithrilMine;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Mithril Mine instance zone.
 * @author Adry_85
 */
public final class MithrilMine implements Script {
    // NPCs
    private static final int KEGOR = 18846;
    private static final int MITHRIL_MILLIPEDE = 22766;
    private static final int KRUN = 32653;
    private static final int TARUN = 32654;

    private static final int COLD_RESISTANCE_POTION = 15514;
    private static final SkillHolder BLESS_OF_SWORD = new SkillHolder(6286, 1);

    private static final Location START = new Location(186852, -173492, -3763, 0, 0);
    private static final Location EXIT = new Location(178823, -184303, -347, 0, 0);
    private static final List<Location> RAIDERS = List.of(
            new Location(185216, -184112, -3308, -15396),
            new Location(185456, -184240, -3308, -19668),
            new Location(185712, -184384, -3308, -26696),
            new Location(185920, -184544, -3308, -32544),
            new Location(185664, -184720, -3308, 27892));

    // Steps of Q10284
    private static final int FIND_KEGOR = 3;
    private static final int ENTER_THE_MINE = 4;
    private static final int PROTECT_KEGOR = 5;
    private static final int KEGOR_IS_SAFE = 6;

    // Q10284 itself still asks for this number instead of the step.
    private static final QuestCounter MEMO_STATE = QuestCounter.named("memoState");
    private static final int MEMO_KEGOR_IS_SAFE = 3;

    // Misc
    private static final int TEMPLATE_ID = 138;
    private static final int BLESSING_RANGE = 1_000;
    private static final int UNSHAKABLE_HATE = 999_999;

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Movements movements;
    private final Casting casting;
    private final Speech speech;

    private final ReflectionScope<Run> mine;

    /** One player's visit to the mine. */
    private static final class Run {
        /** The handles of those still alive. */
        private final Set<Integer> raiders = new HashSet<>();

        private boolean potionGiven;
        /** {@code null} until the potion is given. */
        private TimerScope blessings;
    }

    MithrilMine(
            Reflections reflections,
            Quests quests,
            Items items,
            Timers timers,
            Spawns spawns,
            NpcAi ai,
            Movements movements,
            Casting casting,
            Speech speech) {
        mine = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.quests = quests;
        this.items = items;
        this.timers = timers;
        this.spawns = spawns;
        this.ai = ai;
        this.movements = movements;
        this.casting = casting;
        this.speech = speech;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TARUN, KRUN).talk(this::enter);
        mine.npc(on, KEGOR).firstTalk(this::greet).talk(this::handOverThePotion).kill(this::kegorDied);
        mine.npc(on, MITHRIL_MILLIPEDE).kill(this::millipedeDied);
    }

    private void enter(Talk talk) {
        final Player player = talk.player();
        final QuestProgress sword = swordOf(player);
        if (!isLookingForKegor(sword)) {
            return;
        }

        if (!items.has(player, COLD_RESISTANCE_POTION)) {
            items.give(player, COLD_RESISTANCE_POTION, 1);
        }
        sword.advanceTo(ENTER_THE_MINE);
        mine.enter(player, START);
    }

    private void greet(Talk talk) {
        final Player player = talk.player();
        final QuestProgress sword = swordOf(player);
        if (isLookingForKegor(sword)) {
            talk.open(mine.of(talk.npc()).potionGiven ? "18846-01.html" : "18846.html");
        } else if (sword.isAtStep(KEGOR_IS_SAFE)) {
            mine.leave(player, EXIT);
            items.rewardAdena(player, 296_425);
            quests.rewardExperience(player, 921_805, 82_230);
            sword.finish();
            talk.open("18846-03.html");
        }
    }

    private void handOverThePotion(Talk talk) {
        final Player player = talk.player();
        final Npc kegor = talk.npc();
        final Run run = mine.of(kegor);
        final QuestProgress sword = swordOf(player);
        if (run.potionGiven || !isLookingForKegor(sword) || !items.take(player, COLD_RESISTANCE_POTION, 1)) {
            return;
        }

        run.potionGiven = true;
        sword.advanceTo(PROTECT_KEGOR);
        timers.with(kegor).after(Duration.ofSeconds(3), () -> sendRaiders(kegor));
        run.blessings = timers.with(kegor, player);
        run.blessings.every(Duration.ofMillis(3_500), Duration.ofSeconds(30), () -> bless(kegor, player));
        talk.open("18846-02.html");
    }

    private void sendRaiders(Npc kegor) {
        for (Location place : RAIDERS) {
            final Npc raider = spawns.spawn(MITHRIL_MILLIPEDE, place, kegor.getInstanceId());
            mine.of(kegor).raiders.add(raider.getObjectId());
            ai.attack(raider, kegor, UNSHAKABLE_HATE);
        }
    }

    private void bless(Npc kegor, Player player) {
        if (kegor.isInsideRadius3D(player, BLESSING_RANGE) && !player.isDead()) {
            casting.cast(kegor, player, BLESS_OF_SWORD);
        }
    }

    private void millipedeDied(Kill kill) {
        final Run run = mine.of(kill.npc());
        // The other millipedes of the mine do not count.
        if (!run.raiders.remove(kill.npc().getObjectId()) || !run.raiders.isEmpty()) {
            return;
        }

        final QuestProgress sword = swordOf(kill.player());
        if (isLookingForKegor(sword)) {
            run.blessings.cancelAll();
            sword.set(MEMO_STATE, MEMO_KEGOR_IS_SAFE);
            sword.advanceTo(KEGOR_IS_SAFE);
            final Player player = kill.player();
            final Npc kegor = mine.find(kill.npc(), KEGOR);
            timers.with(kegor, player).after(Duration.ofSeconds(3), () -> thank(kegor, player));
        }
    }

    private void thank(Npc kegor, Player player) {
        movements.walk(kegor);
        movements.follow(kegor, player);
        speech.say(
                kegor,
                NpcStringId.I_CAN_FINALLY_TAKE_A_BREATHER_BY_THE_WAY_WHO_ARE_YOU_HMM_I_THINK_I_KNOW_WHO_SENT_YOU);
        mine.endIn(kegor, Duration.ofSeconds(3));
    }

    private void kegorDied(Kill kill) {
        speech.say(kill.npc(), NpcStringId.HOW_COULD_I_FALL_IN_A_PLACE_LIKE_THIS);
        mine.endIn(kill.npc(), Duration.ofSeconds(1));
    }

    private QuestProgress swordOf(Player player) {
        return quests.of(player, Q10284_AcquisitionOfDivineSword.class);
    }

    private static boolean isLookingForKegor(QuestProgress sword) {
        return sword.isAtStep(FIND_KEGOR, ENTER_THE_MINE, PROTECT_KEGOR);
    }
}
