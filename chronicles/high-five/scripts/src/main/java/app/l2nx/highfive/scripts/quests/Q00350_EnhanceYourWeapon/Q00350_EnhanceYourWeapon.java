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
package app.l2nx.highfive.scripts.quests.Q00350_EnhanceYourWeapon;

import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.AbsorbCrystalType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.LevelingSoulCrystalInfo;
import app.l2nx.highfive.item.SoulCrystal;
import app.l2nx.highfive.item.SoulCrystals;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;

/**
 * Enhance Your Weapon (350)
 * @author Gigiikun, Skache
 */
@RequiredArgsConstructor
public final class Q00350_EnhanceYourWeapon implements Script {
    // NPCs
    private static final int JUREK = 30115;
    private static final int GIDEON = 30194;
    private static final int WINONIN = 30856;

    // Items
    private static final int RED_SOUL_CRYSTAL = 4629;
    private static final int GREEN_SOUL_CRYSTAL = 4640;
    private static final int BLUE_SOUL_CRYSTAL = 4651;
    private static final int[] BROKEN_SOUL_CRYSTALS = {4662, 4663, 4664};

    // Skill
    private static final int SOUL_CRYSTAL = 2096;

    // Misc
    private static final int MIN_LEVEL = 40;
    private static final int PERCENT_OF_ONE_MORE_MEMBER = 33;

    private static final int VERY_SPECIAL_WEAPON = 1;

    private final Quests quests;
    private final Items items;
    private final Parties parties;
    private final SoulCrystals soulCrystals;
    private final ScriptState<Touches> touches = ScriptState.of(Touches.class, Touches::new);

    /** Who has applied a crystal to the monster. */
    private static final class Touches {
        /** What the monster had left at the last touch, by the handle of the player. */
        private final Map<Integer, Double> healthAt = new HashMap<>();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 350);
        for (int npc : new int[] {JUREK, GIDEON, WINONIN}) {
            registerGiver(quest, npc);
        }

        final int[] monsters = soulCrystals.monstersWithASoul().stream()
                .mapToInt(Integer::intValue)
                .toArray();
        on.npc(monsters).skillSeen(this::touch).kill(this::absorb);
    }

    /** All three say the same, each on pages of their own. */
    private void registerGiver(QuestRegistration quest, int npc) {
        quest.start(npc)
                .requires(player -> player.getLevel() >= MIN_LEVEL, npc + "-lvl.htm")
                .offer(npc + "-01.htm")
                .pages(npc + "-02.htm")
                .accept(npc + "-04.htm");
        quest.talk(npc)
                .atStep(VERY_SPECIAL_WEAPON)
                .run(talk -> talk.open(npc + (hasACrystal(talk.player()) ? "-03.htm" : "-21.htm")));
        quest.link(npc, npc + "-05.htm", npc + "-06.htm", npc + "-07.htm", npc + "-08.htm")
                .atStep(VERY_SPECIAL_WEAPON)
                .open();
        quest.link(
                        npc,
                        npc + "-12.htm",
                        npc + "-13.htm",
                        npc + "-14.htm",
                        npc + "-15.htm",
                        npc + "-16.htm",
                        npc + "-17.htm",
                        npc + "-18.htm",
                        npc + "-19.htm",
                        npc + "-20.htm")
                .atStep(VERY_SPECIAL_WEAPON)
                .open();
        registerCrystal(quest, npc, npc + "-09.htm", RED_SOUL_CRYSTAL);
        registerCrystal(quest, npc, npc + "-10.htm", GREEN_SOUL_CRYSTAL);
        registerCrystal(quest, npc, npc + "-11.htm", BLUE_SOUL_CRYSTAL);
        quest.link(npc, "exit.htm").atStep(VERY_SPECIAL_WEAPON).run(click -> {
            click.progress().finishRepeatable();
            click.open("exit.htm", Map.of("npcname", click.npc().getName()));
        });
    }

    private void registerCrystal(QuestRegistration quest, int npc, String page, int crystal) {
        quest.link(npc, page).atStep(VERY_SPECIAL_WEAPON).run(click -> handOver(click, page, crystal));
    }

    private void handOver(QuestClick click, String page, int crystal) {
        final Player player = click.player();
        if (hasACrystal(player)) {
            click.openNothingHere();
            return;
        }

        items.give(player, crystal, 1);
        quests.playMilestone(player);
        click.open(page);
    }

    /** Of any stage, a broken one too. */
    private boolean hasACrystal(Player player) {
        return IntStream.of(BROKEN_SOUL_CRYSTALS).anyMatch(broken -> items.has(player, broken))
                || soulCrystals.all().stream()
                        .anyMatch(crystal ->
                                items.has(player, crystal.itemId()) || items.has(player, crystal.leveledItemId()));
    }

    /** Every monster around sees the crystal, only the one it is applied to takes note. */
    private void touch(SkillSeen seen) {
        final Npc monster = seen.npc();
        if ((seen.skill().getId() == SOUL_CRYSTAL)
                && seen.targets().contains(monster)
                && !monster.isDead()
                && !seen.caster().isDead()) {
            touches.of(monster).healthAt.put(seen.caster().getObjectId(), monster.getCurrentHp());
        }
    }

    private void absorb(Kill kill) {
        final Map<Integer, LevelingSoulCrystalInfo> souls =
                soulCrystals.soulsOf(kill.npc().getId());
        final List<Player> party = isForAParty(souls) ? parties.partyOf(kill.player()) : List.of(kill.player());
        final Map<Player, SoulCrystal> crystals = crystalsOf(party, kill);
        final LevelingSoulCrystalInfo soul = souls.get(highestStage(crystals, souls));
        if ((soul == null) || (soul.skillNeeded() && !hasTouchedTheWeakened(kill))) {
            return;
        }

        for (Player player : drawn(soul.absorbCrystalType(), kill.player(), party)) {
            final SoulCrystal crystal = crystals.get(player);
            if (crystal != null) {
                feed(player, crystal, souls);
            }
        }
    }

    private static boolean isForAParty(Map<Integer, LevelingSoulCrystalInfo> souls) {
        return souls.values().stream().anyMatch(soul -> soul.absorbCrystalType() != AbsorbCrystalType.LAST_HIT);
    }

    private Map<Player, SoulCrystal> crystalsOf(List<Player> party, Kill kill) {
        final Map<Player, SoulCrystal> crystals = new HashMap<>();
        for (Player member : party) {
            if (member.isOnline()
                    && PartyDraw.isInReach(member, kill.player(), kill.npc())
                    && quests.of(member, getClass()).isStarted()) {
                final SoulCrystal crystal = onlyCrystalOf(member);
                if (crystal != null) {
                    crystals.put(member, crystal);
                }
            }
        }
        return crystals;
    }

    /** @return {@code null} for who has none, and for who has several: they hinder each other */
    private SoulCrystal onlyCrystalOf(Player player) {
        SoulCrystal only = null;
        for (SoulCrystal crystal : soulCrystals.all()) {
            final long held = items.count(player, crystal.itemId());
            if ((held > 1) || ((held == 1) && (only != null))) {
                return null;
            }
            if (held == 1) {
                only = crystal;
            }
        }
        return only;
    }

    /** The highest one this monster has a soul for says who of the party tries; 0 when it has none for any. */
    private static int highestStage(Map<Player, SoulCrystal> crystals, Map<Integer, LevelingSoulCrystalInfo> souls) {
        return crystals.values().stream()
                .mapToInt(SoulCrystal::level)
                .filter(souls::containsKey)
                .max()
                .orElse(0);
    }

    private boolean hasTouchedTheWeakened(Kill kill) {
        final Double health = touches.of(kill.npc()).healthAt.get(kill.player().getObjectId());
        return (health != null) && (health <= (kill.npc().getMaxHp() / 2.0));
    }

    /** Who has no crystal may be drawn as well, and the soul is lost. */
    private static List<Player> drawn(AbsorbCrystalType way, Player killer, List<Player> party) {
        if (way == AbsorbCrystalType.FULL_PARTY) {
            return party;
        }
        if (way == AbsorbCrystalType.PARTY_ONE_RANDOM) {
            return List.of(party.get(ClockBridge.random().nextInt(party.size())));
        }
        if (way == AbsorbCrystalType.PARTY_RANDOM) {
            return drawnOneAfterTheOther(party);
        }
        return List.of(killer);
    }

    private static List<Player> drawnOneAfterTheOther(List<Player> party) {
        final List<Player> left = new ArrayList<>(party);
        final List<Player> drawn = new ArrayList<>();
        while (!left.isEmpty() && (ClockBridge.random().nextInt(100) < PERCENT_OF_ONE_MORE_MEMBER)) {
            drawn.add(left.remove(ClockBridge.random().nextInt(left.size())));
        }
        return drawn;
    }

    private void feed(Player player, SoulCrystal crystal, Map<Integer, LevelingSoulCrystalInfo> souls) {
        final LevelingSoulCrystalInfo soul = souls.get(crystal.level());
        if (soul == null) {
            player.tell(MessageKey.THE_SOUL_CRYSTAL_IS_REFUSING_TO_ABSORB_THE_SOUL);
        } else if (ClockBridge.random().nextInt(100) >= soul.chance()) {
            player.tell(MessageKey.THE_SOUL_CRYSTAL_WAS_NOT_ABLE_TO_ABSORB_THE_SOUL);
        } else if (items.exchange(player, item(crystal.itemId(), 1), item(crystal.leveledItemId(), 1))
                .isDone()) {
            player.tell(MessageKey.THE_SOUL_CRYSTAL_SUCCEEDED_IN_ABSORBING_A_SOUL);
        }
    }
}
