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
package app.l2nx.highfive.scripts.quests.Q00421_LittleWingsBigAdventure;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestSubject;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Little Wing's Big Adventure (421)
 * @author Mobius, jurchiks
 */
@RequiredArgsConstructor
public final class Q00421_LittleWingsBigAdventure implements Script {
    // NPCs
    private static final int CRONOS = 30610;
    private static final int MIMYU = 30747;

    // Items
    private static final int DRAGONFLUTE_OF_WIND = 3500;
    private static final int DRAGONFLUTE_OF_STAR = 3501;
    private static final int DRAGONFLUTE_OF_TWILIGHT = 3502;
    private static final int FAIRY_LEAF = 4325;

    // Rewards
    private static final int DRAGON_BUGLE_OF_WIND = 4422;
    private static final int DRAGON_BUGLE_OF_STAR = 4423;
    private static final int DRAGON_BUGLE_OF_TWILIGHT = 4424;

    /** The bugle of the strider, by the flute of the hatchling. */
    private static final Map<Integer, Integer> BUGLES = Map.of(
            DRAGONFLUTE_OF_WIND, DRAGON_BUGLE_OF_WIND,
            DRAGONFLUTE_OF_STAR, DRAGON_BUGLE_OF_STAR,
            DRAGONFLUTE_OF_TWILIGHT, DRAGON_BUGLE_OF_TWILIGHT);

    // Monsters
    private static final int SOUL_OF_TREE_GUARDIAN = 27189;
    private static final int GUARDIANS_OF_A_TREE = 20;
    private static final Duration STAY_OF_A_GUARDIAN = Duration.ofMinutes(5);

    // The blows are a tenth of those on retail.
    private static final Tree TREE_OF_WIND = Tree.builder()
            .npc(27185)
            .bit(1)
            .leastBlows(27)
            .refusal(NpcStringId.HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_WIND)
            .build();
    private static final Tree TREE_OF_STAR = Tree.builder()
            .npc(27186)
            .bit(2)
            .leastBlows(40)
            .refusal(NpcStringId.HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_A_STAR)
            .build();
    private static final Tree TREE_OF_TWILIGHT = Tree.builder()
            .npc(27187)
            .bit(4)
            .leastBlows(15)
            .refusal(NpcStringId.HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_DUSK)
            .build();
    private static final Tree TREE_OF_ABYSS = Tree.builder()
            .npc(27188)
            .bit(8)
            .leastBlows(27)
            .refusal(NpcStringId.HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_THE_ABYSS)
            .build();
    private static final List<Tree> TREES = List.of(TREE_OF_WIND, TREE_OF_STAR, TREE_OF_TWILIGHT, TREE_OF_ABYSS);
    private static final int ALL_TREES = 15;

    // Skills
    private static final SkillHolder CURSE_OF_MIMYU = new SkillHolder(4167, 1);
    private static final SkillHolder DRYAD_ROOT = new SkillHolder(1201, 33);
    private static final SkillHolder VICIOUS_POISON = new SkillHolder(4243, 1);

    // Misc
    private static final int MIN_PLAYER_LEVEL = 45;
    private static final int MIN_HATCHLING_LEVEL = 55;
    private static final int PERCENT_OF_A_ROOT = 2;
    private static final int PERCENT_OF_A_FULL_HATCHLING = 6;
    private static final int PERCENT_OF_POISON = 30;
    private static final double HEALTH_OF_AN_ANGRY_TREE = 0.67;

    private static final int FIND_MIMYU = 1;
    private static final int DRINK_THE_SAP = 2;
    private static final int RETURN_TO_MIMYU = 3;

    /** The flute Cronos has seen: its hatchling and no other one may grow. */
    private static final QuestSubject FLUTE = QuestSubject.named("fluteId");

    private static final QuestCounter HAS_MET_MIMYU = QuestCounter.named("hasMetMimyu");
    /** The bits of the trees the hatchling has drunk from. */
    private static final QuestCounter DRUNK = QuestCounter.named("drunk");
    /** Blows of the hatchling since the last leaf. */
    private static final QuestCounter BLOWS = QuestCounter.named("hits");
    /** Whether Mimyu has seen the hatchling full of sap, and waits for the flute. */
    private static final QuestCounter IS_READY_TO_GROW = QuestCounter.named("isReadyToGrow");

    private final Quests quests;
    private final Items items;
    private final Timers timers;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;

    /** @param refusal said to a hatchling that has drunk here */
    @Builder(toBuilder = true)
    private record Tree(int npc, int bit, int leastBlows, NpcStringId refusal) {}

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 421).items(FAIRY_LEAF);

        quest.start(CRONOS)
                .onlyFor(player -> countFlutes(player) > 0)
                .requires(player -> player.getLevel() >= MIN_PLAYER_LEVEL, "30610-01.htm")
                .offer(this::pageOfTheOffer)
                .requires(click -> isGrown(onlyFluteOf(click.player())), "30610-06.html")
                .accept("30610-05.htm", click -> {
                    click.progress().remember(FLUTE, onlyFluteOf(click.player()).getPersistentId());
                    click.open("30610-05.htm");
                });
        quest.talk(CRONOS).atAnyStep().open("30610-07.html");

        quest.talk(MIMYU).atStep(FIND_MIMYU).run(this::meetMimyu);
        quest.link(MIMYU, "30747-04.html").atStep(FIND_MIMYU).run(click -> click.open(pageForTheHatchling(click)));
        quest.link(MIMYU, "30747-05.html").atStep(FIND_MIMYU).run(this::takeTheLeaves);
        quest.talk(MIMYU).atStep(DRINK_THE_SAP).run(talk -> {
            fillUpTheLeaves(talk.player(), talk.progress());
            talk.open(talk.progress().get(DRUNK) == 0 ? "30747-07.html" : "30747-11.html");
        });
        quest.link(MIMYU, "30747-07.html", "30747-08.html", "30747-09.html", "30747-10.html")
                .atStep(DRINK_THE_SAP)
                .open();
        quest.talk(MIMYU).atStep(RETURN_TO_MIMYU).run(talk -> {
            if (talk.progress().get(IS_READY_TO_GROW) == 0) {
                lookAtTheHatchling(talk);
            } else {
                takeTheFlute(talk);
            }
        });

        for (Tree tree : TREES) {
            on.npc(tree.npc()).attack(attack -> strike(attack, tree)).kill(this::looseTheGuardians);
        }
    }

    private String pageOfTheOffer(Player player) {
        if (countFlutes(player) > 1) {
            return "30610-02.htm";
        }
        return isGrown(onlyFluteOf(player)) ? "30610-04.htm" : "30610-03.html";
    }

    private long countFlutes(Player player) {
        return BUGLES.keySet().stream()
                .mapToLong(flute -> items.count(player, flute))
                .sum();
    }

    /** @return {@code null} for a player with none or with several */
    private Item onlyFluteOf(Player player) {
        if (countFlutes(player) != 1) {
            return null;
        }
        final int kind = BUGLES.keySet().stream()
                .filter(flute -> items.has(player, flute))
                .findFirst()
                .orElseThrow();
        return items.find(player, kind);
    }

    /** The flute has the level of its hatchling. */
    private static boolean isGrown(Item flute) {
        return (flute != null) && (flute.getEnchantLevel() >= MIN_HATCHLING_LEVEL);
    }

    /** For a player of whom no flute is written down: the one Cronos would accept. */
    private void rememberAnUnknownFlute(Player player, QuestProgress progress) {
        if (!progress.knows(FLUTE)) {
            final Item flute = onlyFluteOf(player);
            if (isGrown(flute)) {
                progress.remember(FLUTE, flute.getPersistentId());
            }
        }
    }

    private boolean hasCalledTheHatchling(Player player, QuestProgress progress) {
        rememberAnUnknownFlute(player, progress);
        if (!(player.getSummon() instanceof Pet pet)) {
            return false;
        }
        final Item flute = pet.getControlItem();
        return (flute != null) && progress.isAbout(FLUTE, flute.getPersistentId());
    }

    private void meetMimyu(QuestTalk talk) {
        if (talk.progress().get(HAS_MET_MIMYU) == 0) {
            talk.progress().set(HAS_MET_MIMYU, 1);
            talk.open("30747-01.html");
        } else {
            talk.open(pageForTheHatchling(talk.player(), talk.progress()));
        }
    }

    private String pageForTheHatchling(QuestClick click) {
        return pageForTheHatchling(click.player(), click.progress());
    }

    private String pageForTheHatchling(Player player, QuestProgress progress) {
        if (!player.hasSummon()) {
            return "30747-02.html";
        }
        return hasCalledTheHatchling(player, progress) ? "30747-04.html" : "30747-03.html";
    }

    private void takeTheLeaves(QuestClick click) {
        if (!hasCalledTheHatchling(click.player(), click.progress())) {
            click.open("30747-06.html");
            return;
        }

        fillUpTheLeaves(click.player(), click.progress());
        click.progress().advanceTo(DRINK_THE_SAP);
        click.open("30747-05.html");
    }

    /** One for each tree that is left. */
    private void fillUpTheLeaves(Player player, QuestProgress progress) {
        final int needed = TREES.size() - Integer.bitCount(progress.get(DRUNK));
        final long missing = needed - items.count(player, FAIRY_LEAF);
        if (missing > 0) {
            items.give(player, FAIRY_LEAF, missing);
        }
    }

    private void lookAtTheHatchling(QuestTalk talk) {
        if (!talk.player().hasSummon()) {
            talk.open("30747-12.html");
        } else if (hasCalledTheHatchling(talk.player(), talk.progress())) {
            talk.progress().set(IS_READY_TO_GROW, 1);
            talk.open("30747-13.html");
        } else {
            talk.open("30747-14.html");
        }
    }

    private void takeTheFlute(QuestTalk talk) {
        final Player player = talk.player();
        if (player.hasSummon()) {
            talk.open("30747-15.html");
            return;
        }
        final long flutes = countFlutes(player);
        if (flutes == 0) {
            talk.openNothingHere();
            return;
        }
        if (flutes > 1) {
            talk.open("30747-17.html");
            return;
        }

        rememberAnUnknownFlute(player, talk.progress());
        final Item flute = onlyFluteOf(player);
        if (!talk.progress().isAbout(FLUTE, flute.getPersistentId())) {
            casting.cast(talk.npc(), player, CURSE_OF_MIMYU);
            talk.open("30747-18.html");
            return;
        }

        final int bugle = BUGLES.get(flute.getId());
        items.take(player, flute);
        items.give(player, bugle, 1);
        talk.progress().finishRepeatable();
        talk.open("30747-16.html");
    }

    private void strike(Attack attack, Tree tree) {
        final Player player = attack.player();
        final Npc npc = attack.npc();
        final QuestProgress progress = quests.of(player, getClass());
        if (!progress.isAtStep(DRINK_THE_SAP)) {
            if (npc.getCurrentHp() < (npc.getMaxHp() * HEALTH_OF_AN_ANGRY_TREE)) {
                poison(npc, player);
            }
        } else if (!attack.bySummon()) {
            poison(npc, player);
        } else if ((progress.get(DRUNK) & tree.bit()) != 0) {
            speech.say(
                    npc,
                    switch (ClockBridge.random().nextInt(3)) {
                        case 0 -> NpcStringId.WHY_DO_YOU_BOTHER_ME_AGAIN;
                        case 1 -> tree.refusal();
                        default -> NpcStringId.LEAVE_NOW_BEFORE_YOU_INCUR_THE_WRATH_OF_THE_GUARDIAN_GHOST;
                    });
        } else if (hasCalledTheHatchling(player, progress)) {
            drink(player, progress, npc, tree);
        }
    }

    private void poison(Npc npc, Player player) {
        if (ClockBridge.random().nextInt(100) < PERCENT_OF_POISON) {
            casting.cast(npc, player, VICIOUS_POISON);
        }
    }

    private void drink(Player player, QuestProgress progress, Npc npc, Tree tree) {
        final int blows = progress.get(BLOWS) + 1;
        progress.set(BLOWS, blows);
        if (blows < tree.leastBlows()) {
            if (tree.equals(TREE_OF_ABYSS) && (ClockBridge.random().nextInt(100) < PERCENT_OF_A_ROOT)) {
                casting.cast(npc, player, DRYAD_ROOT);
            }
            return;
        }
        if ((ClockBridge.random().nextInt(100) >= PERCENT_OF_A_FULL_HATCHLING) || !items.take(player, FAIRY_LEAF, 1)) {
            return;
        }

        speech.say(npc, NpcStringId.GIVE_ME_A_FAIRY_LEAF);
        progress.set(DRUNK, progress.get(DRUNK) | tree.bit());
        progress.set(BLOWS, 0);
        if (progress.get(DRUNK) == ALL_TREES) {
            items.takeAll(player, FAIRY_LEAF);
            progress.advanceTo(RETURN_TO_MIMYU);
        } else {
            quests.playMilestone(player);
        }
    }

    private void looseTheGuardians(Kill kill) {
        final boolean isKillerNear = quests.isNear(kill.player(), kill.npc());
        for (int i = 0; i < GUARDIANS_OF_A_TREE; i++) {
            final Npc guardian = spawns.spawn(SOUL_OF_TREE_GUARDIAN, kill.npc().getLocation());
            timers.with(guardian).after(STAY_OF_A_GUARDIAN, () -> {
                if (!guardian.isDead()) {
                    spawns.despawn(guardian);
                }
            });
            if (isKillerNear) {
                ai.attack(guardian, kill.player());
            }
        }
    }
}
