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
package app.l2nx.highfive.scripts.events.WatermelonNinja;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Watermelon Ninja: a seed drinks nectar, grows, and is cracked open for a prize.
 *
 * @URL https://eu.4gameforum.com/threads/653089/
 * @author Mobius, vGodFather, Galagard
 */
@RequiredArgsConstructor
public final class WatermelonNinja implements Script {
    private static final int BUZZ_THE_CAT = 31860;

    /** What a seed grows into; the better one is the rarer one. */
    private record Kind(int seed, int defective, int prime, int large) {}

    private static final List<Kind> KINDS =
            List.of(new Kind(13271, 13272, 13273, 13274), new Kind(13275, 13276, 13277, 13278));

    /** Any weapon opens these, only an instrument the others. */
    private static final int[] SOFT_ONES = {13272, 13273};

    private static final int[] HARD_ONES = {13274, 13276, 13277, 13278};

    private static final Set<Integer> INSTRUMENTS = Set.of(4202, 5133, 5817, 7058, 8350);

    private static final int NECTAR = 2005;

    private static final int LARGE_PERCENT = 5;
    private static final int PRIME_PERCENT = 5;
    private static final int DEFECTIVE_PERCENT = 20;

    private static final int LINE_PERCENT = 80;
    private static final int HP_OF_A_BLOW = 30;

    private static final Duration OF_A_LARGE_ONE = Duration.ofSeconds(30);
    private static final Duration OF_A_SMALL_ONE = Duration.ofMinutes(3);

    private static final List<NpcStringId> INITIAL_SPAWN_TEXT = List.of(
            NpcStringId.WHAT_S_THIS_WHY_AM_I_BEING_DISTURBED,
            NpcStringId.TA_DA_HERE_I_AM,
            NpcStringId.WHAT_ARE_YOU_LOOKING_AT,
            NpcStringId.ARE_YOU_MY_MOMMY,
            NpcStringId.FANCY_MEETING_YOU_HERE,
            NpcStringId.IMPRESSIVE_AREN_T_I,
            NpcStringId.OBEY_ME,
            NpcStringId.PLEASE_GIVE_ME_SOME_NECTAR_I_M_HUNGRY,
            NpcStringId.IF_YOU_RAISE_ME_WELL_YOU_LL_GET_PRIZES_OR_NOT);

    private static final List<NpcStringId> EVOLVE_SPAWN_TEXT = List.of(
            NpcStringId.I_FEEL_DIFFERENT,
            NpcStringId.I_M_BIGGER_NOW_BRING_IT_ON,
            NpcStringId.I_M_NOT_A_KID_ANYMORE,
            NpcStringId.I_M_ALL_GROWN_UP_NOW,
            NpcStringId.GOOD_JOB_NOW_WHAT_ARE_YOU_GOING_TO_DO);

    private static final List<NpcStringId> DIE_TEXT = List.of(
            NpcStringId.YOU_GOT_ME,
            NpcStringId.NOW_LOOK_AT_WHAT_YOU_VE_DONE,
            NpcStringId.YOU_WIN,
            NpcStringId.GROSS_MY_GUTS_ARE_COMING_OUT,
            NpcStringId.NOW_LOOK_WHAT_YOU_HAVE_DONE,
            NpcStringId.BETTER_LUCK_NEXT_TIME,
            NpcStringId.I_M_NOT_AFRAID_OF_YOU);

    private static final List<NpcStringId> NOCHRONO_TEXT = List.of(
            NpcStringId.YOU_CAN_T_HURT_ME_LIKE_THAT,
            NpcStringId.I_M_STRONGER_THAN_YOU_ARE,
            NpcStringId.YOU_CAN_ONLY_HURT_ME_THROUGH_MUSIC,
            NpcStringId.ONLY_MUSICAL_INSTRUMENTS_CAN_HURT_ME_NOTHING_ELSE,
            NpcStringId.YOUR_SKILLS_ARE_IMPRESSIVE_BUT_SADLY_USELESS,
            NpcStringId.I_M_TOUGHER_THAN_I_LOOK);

    private static final List<NpcStringId> CHRONO_TEXT = List.of(
            NpcStringId.THE_END_IS_NEAR,
            NpcStringId.MY_HEART_YEARNS_FOR_MORE_MUSIC,
            NpcStringId.I_THINK_I_BROKE_SOMETHING,
            NpcStringId.GOOD_STRIKE,
            NpcStringId.WHY_ME);

    private static final List<NpcStringId> INITIAL_WATERMELONS_TEXT = List.of(
            NpcStringId.WHY_ARE_YOU_HITTING_ME_OUCH_STOP_IT_GIVE_ME_NECTAR,
            NpcStringId.STOP_OR_I_LL_WILT,
            NpcStringId.I_M_NOT_FULLY_GROWN_YET_HOW_ABOUT_SOME_NECTAR_TO_EASE_MY_PAIN,
            NpcStringId.PRETTY_PLEASE_WITH_SUGAR_ON_TOP_GIVE_ME_SOME_NECTAR,
            NpcStringId.IF_I_DIE_WITHOUT_NECTAR_YOU_LL_GET_NOTHING,
            NpcStringId.I_MUST_HAVE_NECTAR_TO_GROW);

    private static final List<NpcStringId> WATERMELON_TEXT = List.of(
            NpcStringId.THE_END_IS_NEAR,
            NpcStringId.NICE_SHOT,
            NpcStringId.GOOD_STRIKE,
            NpcStringId.OH_MY_GOURD,
            NpcStringId.WHY_ME);

    private static final List<NpcStringId> NECTAR_TEXT = List.of(
            NpcStringId.KEEP_IT_COMING,
            NpcStringId.THAT_S_WHAT_I_M_TALKING_ABOUT,
            NpcStringId.MAY_I_HAVE_SOME_MORE,
            NpcStringId.THAT_HIT_THE_SPOT,
            NpcStringId.I_THINK_IT_S_WORKING,
            NpcStringId.NECTAR_IS_SUBLIME);

    private record Drop(int itemId, int percent, int count) {}

    private static final Map<Integer, List<Drop>> DROPS = Map.of(
            // Defective Watermelon
            13272,
            List.of(
                    new Drop(1539, 70, 1), // Top-grade HP Replenishing Potion
                    new Drop(1870, 50, 1), // Coal
                    new Drop(1872, 50, 1), // Animal Bone
                    new Drop(1865, 50, 1), // Varnish
                    new Drop(2287, 50, 1), // Recipe: Atuba Hammer (100%)
                    new Drop(2267, 50, 1), // Recipe: Gastraphetes (100%)
                    new Drop(2276, 50, 1), // Recipe: Maingauche (100%)
                    new Drop(2289, 50, 1), // Recipe: Staff of Life (100%)
                    new Drop(2272, 50, 1), // Recipe: Sword of Revolution (100%)
                    new Drop(2049, 50, 1), // Atuba Hammer Head
                    new Drop(2029, 50, 1), // Gastraphetes Shaft
                    new Drop(2038, 50, 1), // Maingauche Edge
                    new Drop(2051, 50, 1), // Staff of Life Shaft
                    new Drop(2034, 50, 1) // Sword of Revolution Blade
                    ),
            // Prime Watermelon
            13273,
            List.of(
                    new Drop(1539, 70, 1), // Top-grade HP Replenishing Potion
                    new Drop(1880, 50, 1), // Steel
                    new Drop(1877, 50, 1), // Adamantite Nugget
                    new Drop(1876, 50, 1), // Mithril Ore
                    new Drop(1882, 50, 1), // Leather
                    new Drop(1879, 50, 1), // Cokes
                    new Drop(1881, 50, 1), // Coarse Bone Powder
                    new Drop(1875, 50, 1), // Stone of Purity
                    new Drop(2060, 50, 1), // Stormbringer Blade
                    new Drop(2068, 50, 1), // Stick of Faith Shaft
                    new Drop(4096, 50, 1), // Sealed Blue Wolf Glove Fabric
                    new Drop(4090, 50, 1), // Sealed Blue Wolf Boot Design
                    new Drop(4073, 50, 1), // Sealed Avadon Glove Fragment
                    new Drop(4098, 50, 1), // Sealed Avadon Boots Design
                    new Drop(2075, 50, 1), // Orcish Glaive Blade
                    new Drop(2059, 50, 1), // Flamberge Blade
                    new Drop(2074, 50, 1), // Frozen Bow Shaft
                    new Drop(2067, 50, 1), // Crystal Staff Head
                    new Drop(4080, 50, 1), // Blue Wolf Gaiter Material
                    new Drop(2063, 50, 1), // Battle Axe Head
                    new Drop(2301, 50, 1), // Recipe: Battle Axe (100%)
                    new Drop(4982, 50, 1), // Recipe: Blue Wolf Gaiters (60%)
                    new Drop(2305, 50, 1), // Recipe: Crystal Staff (100%)
                    new Drop(2312, 50, 1), // Recipe: Frozen Bow (100%)
                    new Drop(3017, 50, 1), // Recipe: Divine Gloves (100%)
                    new Drop(2234, 50, 1), // Recipe: Divine Stockings (100%)
                    new Drop(2297, 50, 1), // Recipe: Flamberge (100%)
                    new Drop(3012, 50, 1), // Recipe: Full Plate Helmet (100%)
                    new Drop(3019, 50, 1), // Recipe: Full Plate Shield (100%)
                    new Drop(2317, 50, 1), // Recipe: Bec de Corbin (100%)
                    new Drop(4959, 50, 1), // Recipe: Sealed Avadon Boots (60%)
                    new Drop(4953, 50, 1), // Recipe: Sealed Avadon Gloves (60%)
                    new Drop(4992, 50, 1), // Recipe: Sealed Blue Wolf Boots (60%)
                    new Drop(4998, 50, 1), // Recipe: Sealed Blue Wolf Gloves (60%)
                    new Drop(2306, 50, 1), // Recipe: Stick of Faith (100%)
                    new Drop(2298, 50, 1) // Recipe: Stormbringer (100%)
                    ),
            // Large Prime Watermelon
            13274,
            List.of(
                    new Drop(160, 5, 1), // Battle Axe
                    new Drop(192, 5, 1), // Crystal Staff
                    new Drop(281, 5, 1), // Frozen Bow
                    new Drop(71, 5, 1), // Flamberge
                    new Drop(298, 5, 1), // Orcish Glaive
                    new Drop(193, 5, 1), // Stick of Faith
                    new Drop(72, 5, 1), // Stormbringer
                    new Drop(2463, 5, 1), // Divine Gloves
                    new Drop(473, 5, 1), // Divine Stockings
                    new Drop(442, 5, 1), // Divine Tunic
                    new Drop(401, 5, 1), // Drake Leather Armor
                    new Drop(2437, 5, 1), // Drake Leather Boots
                    new Drop(356, 5, 1), // Full Plate Armor
                    new Drop(2414, 5, 1), // Full Plate Helmet
                    new Drop(2497, 5, 1), // Full Plate Shield
                    new Drop(1538, 50, 1), // Improved Scroll of Escape
                    new Drop(3936, 50, 1), // Blessed Scroll of Resurrection
                    new Drop(5592, 50, 1), // Greater CP Potion
                    new Drop(1540, 50, 1), // High-grade HP Recovery Potion
                    new Drop(1459, 50, 1), // C-grade Crystal
                    new Drop(952, 50, 1), // Scroll: Enchant C-grade Armor
                    new Drop(951, 50, 1), // Scroll: Enchant C-grade Weapon
                    new Drop(1890, 50, 1), // Mithril Alloy
                    new Drop(4041, 50, 1), // Mold Hardener
                    new Drop(1893, 50, 1), // Oriharukon
                    new Drop(1886, 50, 1) // Silver Mold
                    ),
            // Defective Honey Watermelon
            13276,
            List.of(
                    new Drop(187, 20, 1), // Atuba Hammer
                    new Drop(278, 20, 1), // Gastraphetes
                    new Drop(224, 20, 1), // Maingauche
                    new Drop(189, 20, 1), // Staff of Life
                    new Drop(129, 20, 1), // Sword of Revolution
                    new Drop(294, 20, 1), // War Pick
                    new Drop(5592, 50, 1), // Greater CP Potion
                    new Drop(1458, 50, 1), // D-grade Crystal
                    new Drop(956, 50, 1), // Scroll: Enchant D-grade Armor
                    new Drop(955, 50, 1), // Scroll: Enchant D-grade Weapon
                    new Drop(3929, 70, 1), // Scroll: Acumen
                    new Drop(3927, 70, 1), // Scroll: Death Whisper
                    new Drop(3926, 70, 1), // Scroll: Guidance
                    new Drop(3930, 70, 1), // Scroll: Haste
                    new Drop(4218, 70, 1), // Scroll: Mana Regeneration
                    new Drop(4042, 50, 1), // Enria
                    new Drop(1890, 50, 1), // Mithril Alloy
                    new Drop(4041, 50, 1), // Mold Hardener
                    new Drop(4040, 50, 1), // Mold Lubricant
                    new Drop(1886, 50, 1), // Silver Mold
                    new Drop(1887, 50, 1) // Varnish of Purity
                    ),
            // Rain Honey Watermelon
            13277,
            List.of(
                    new Drop(5592, 60, 1), // Greater CP Potion
                    new Drop(1540, 60, 1), // High-grade HP Recovery Potion
                    new Drop(1877, 50, 1), // Adamantite Nugget
                    new Drop(4043, 50, 1), // Asofe
                    new Drop(1881, 50, 1), // Coarse Bone Powder
                    new Drop(1879, 50, 1), // Cokes
                    new Drop(1885, 50, 1), // High-grade Suede
                    new Drop(1876, 50, 1), // Mithril Ore
                    new Drop(4039, 50, 1), // Mold Glue
                    new Drop(1874, 50, 1), // Oriharukon Ore
                    new Drop(1880, 50, 1), // Steel
                    new Drop(1883, 50, 1), // Steel Mold
                    new Drop(1875, 50, 1), // Stone of Purity
                    new Drop(1889, 50, 1), // Synthetic Braid
                    new Drop(1888, 50, 1), // Synthetic Cokes
                    new Drop(1887, 50, 1), // Varnish of Purity
                    new Drop(4071, 50, 1), // Avadon Robe Fabric
                    new Drop(5530, 50, 1), // Berserker Blade Edge
                    new Drop(4078, 50, 1), // Blue Wolf Breastplate Part
                    new Drop(2107, 50, 1), // Dark Screamer Edge
                    new Drop(1988, 50, 1), // Divine Tunic Fabric
                    new Drop(2121, 50, 1), // Eminence Bow Shaft
                    new Drop(2108, 50, 1), // Fisted Blade Piece
                    new Drop(1986, 50, 1), // Full Plate Armor Temper
                    new Drop(2093, 50, 1), // Poleaxe Blade
                    new Drop(2109, 50, 1), // Akat Longbow Shaft
                    new Drop(4072, 50, 1), // Sealed Avadon Circlet Pattern
                    new Drop(4088, 50, 1), // Sealed Blue Wolf Helmet Design
                    new Drop(4089, 50, 1), // Sealed Doom Helmet Pattern
                    new Drop(2095, 50, 1), // Sword of Nightmare Blade
                    new Drop(4951, 50, 1), // Recipe: Avadon Robe (60%)
                    new Drop(5436, 50, 1), // Recipe: Berserker Blade (100%)
                    new Drop(4981, 50, 1), // Recipe: Blue Wolf Breastplate (60%)
                    new Drop(2345, 50, 1), // Recipe: Dark Screamer (100%)
                    new Drop(2233, 50, 1), // Recipe: Divine Tunic (100%)
                    new Drop(2359, 50, 1), // Recipe: Eminence Bow (100%)
                    new Drop(2346, 50, 1), // Recipe: Fisted Blade (100%)
                    new Drop(2231, 50, 1), // Recipe: Full Plate Armor (100%)
                    new Drop(2330, 50, 1), // Recipe: Homunkulus' Sword (100%)
                    new Drop(4985, 50, 1), // Recipe: Doom Leather Armor (60%)
                    new Drop(2331, 50, 1), // Recipe: Poleaxe (100%)
                    new Drop(2341, 50, 1), // Recipe: Sage's Staff (100%)
                    new Drop(4952, 50, 1), // Recipe: Sealed Avadon Circlet (60%)
                    new Drop(4990, 50, 1), // Recipe: Sealed Blue Wolf Helmet (60%)
                    new Drop(4991, 50, 1), // Recipe: Sealed Doom Helmet (60%)
                    new Drop(2333, 50, 1) // Recipe: Sword of Nightmare (100%)
                    ),
            // Large Rain Honey Watermelon
            13278,
            List.of(
                    new Drop(5286, 5, 1), // Berserker Blade
                    new Drop(233, 5, 1), // Dark Screamer
                    new Drop(286, 5, 1), // Eminence Bow
                    new Drop(265, 5, 1), // Fisted Blade
                    new Drop(84, 5, 1), // Homunkulus' Sword
                    new Drop(95, 5, 1), // Poleaxe
                    new Drop(200, 5, 1), // Sage's Staff
                    new Drop(134, 5, 1), // Sword of Nightmare
                    new Drop(2406, 5, 1), // Avadon Robe
                    new Drop(358, 5, 1), // Blue Wolf Breastplate
                    new Drop(2380, 5, 1), // Blue Wolf Gaiters
                    new Drop(2392, 5, 1), // Doom Leather Armor
                    new Drop(600, 10, 1), // Sealed Avadon Boots
                    new Drop(2415, 10, 1), // Sealed Avadon Circlet
                    new Drop(2464, 10, 1), // Sealed Avadon Gloves
                    new Drop(2439, 10, 1), // Sealed Blue Wolf Boots
                    new Drop(2487, 10, 1), // Sealed Blue Wolf Gloves
                    new Drop(2416, 10, 1), // Sealed Blue Wolf Helmet
                    new Drop(601, 10, 1), // Sealed Doom Boots
                    new Drop(2475, 10, 1), // Sealed Doom Gloves
                    new Drop(2417, 10, 1), // Sealed Doom Helmet
                    new Drop(1538, 50, 1), // Improved Scroll of Escape
                    new Drop(3936, 50, 1), // Blessed Scroll of Resurrection
                    new Drop(1460, 50, 1), // B-grade Crystal
                    new Drop(1459, 50, 1), // C-grade Crystal
                    new Drop(5592, 50, 1), // Greater CP Potion
                    new Drop(1539, 50, 1), // Top-grade HP Replenishing Potion
                    new Drop(1540, 70, 1), // High-grade HP Recovery Potion
                    new Drop(952, 50, 1), // Scroll: Enchant C-grade Armor
                    new Drop(951, 40, 1) // Scroll: Enchant C-grade Weapon
                    ));

    private final Events events;
    private final Movements movements;
    private final NpcAi ai;
    private final Death death;
    private final Spawns spawns;
    private final Drops drops;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        events.define(on).npc(BUZZ_THE_CAT).firstTalk("31860.htm").pages("31860-1.htm");

        // Not at the event: one that was planted before its end grows and is cracked open after it too.
        for (Kind kind : KINDS) {
            on.npc(kind.seed())
                    .spawn(seed -> appear(seed, INITIAL_SPAWN_TEXT))
                    .skillSeen(seen -> drink(seen, kind))
                    .attack(blow -> sayMaybe(blow.npc(), INITIAL_WATERMELONS_TEXT));
        }
        on.npc(SOFT_ONES).attack(this::strikeASoftOne);
        on.npc(HARD_ONES).attack(this::strikeAHardOne);
        for (int[] melons : List.of(SOFT_ONES, HARD_ONES)) {
            on.npc(melons).spawn(melon -> appear(melon, EVOLVE_SPAWN_TEXT)).kill(this::crackOpen);
        }
    }

    private void appear(Npc melon, List<NpcStringId> lines) {
        movements.immobilize(melon);
        ai.pause(melon);
        death.prevent(melon);
        say(melon, lines);
    }

    private void say(Npc melon, List<NpcStringId> lines) {
        speech.say(melon, lines.get(ClockBridge.random().nextInt(lines.size())));
    }

    private void sayMaybe(Npc melon, List<NpcStringId> lines) {
        if (ClockBridge.random().nextInt(100) < LINE_PERCENT) {
            say(melon, lines);
        }
    }

    private void drink(SkillSeen seen, Kind kind) {
        final Npc seed = seen.npc();
        sayMaybe(seed, NECTAR_TEXT);
        if ((seen.skill().getId() != NECTAR) || (seen.caster().getTarget() != seed)) {
            return;
        }

        final int roll = ClockBridge.random().nextInt(100);
        if (roll < LARGE_PERCENT) {
            grow(seen, kind.large(), OF_A_LARGE_ONE);
        } else if (roll < LARGE_PERCENT + PRIME_PERCENT) {
            grow(seen, kind.prime(), OF_A_SMALL_ONE);
        } else if (roll < LARGE_PERCENT + PRIME_PERCENT + DEFECTIVE_PERCENT) {
            grow(seen, kind.defective(), OF_A_SMALL_ONE);
        }
    }

    private void grow(SkillSeen nectar, int melonId, Duration time) {
        final Npc melon = spawns.spawn(melonId, nectar.npc().getLocation());
        timers.with(melon).after(time, () -> spawns.despawn(melon));
        spawns.despawn(nectar.npc());
        nectar.caster().tell(new SoundPlayed("ItemSound3.sys_sow_success"));
    }

    private void strikeAHardOne(Attack blow) {
        final Npc melon = blow.npc();
        if (blow.bySummon() || !holdsAnInstrument(blow.player())) {
            sayMaybe(melon, NOCHRONO_TEXT);
            return;
        }
        sayMaybe(melon, CHRONO_TEXT);
        // Nothing else hurts it all the while, or any weapon could finish what an instrument has begun.
        final double left = melon.getCurrentHp() - HP_OF_A_BLOW;
        if (left < 1) {
            death.kill(melon, blow.player());
        } else {
            Health.setHp(melon, left);
        }
    }

    private static boolean holdsAnInstrument(Player player) {
        final Weapon weapon = player.getActiveWeaponItem();
        return (weapon != null) && INSTRUMENTS.contains(weapon.getId());
    }

    private void strikeASoftOne(Attack blow) {
        final Npc melon = blow.npc();
        final boolean armed = blow.player().getActiveWeaponItem() != null;
        sayMaybe(melon, armed ? WATERMELON_TEXT : NOCHRONO_TEXT);
        if (armed) {
            death.allow(melon);
        }
        Health.setHp(melon, Math.max(melon.getCurrentHp() - HP_OF_A_BLOW, armed ? 1 : 0));
    }

    /** One thing at most: the first of the list that hits, from a place by chance on. */
    private void crackOpen(Kill kill) {
        final RandomGenerator random = ClockBridge.random();
        final List<Drop> list = DROPS.get(kill.npc().getId());
        final int start = random.nextInt(list.size());
        for (int i = 0; i < list.size(); i++) {
            final Drop drop = list.get((start + i) % list.size());
            if (random.nextInt(100) < drop.percent()) {
                drops.drop(kill.npc(), kill.player(), drop.itemId(), drop.count());
                break;
            }
        }
        say(kill.npc(), DIE_TEXT);
    }
}
