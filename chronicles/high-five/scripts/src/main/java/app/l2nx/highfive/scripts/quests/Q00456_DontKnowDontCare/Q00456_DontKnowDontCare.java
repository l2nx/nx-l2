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
package app.l2nx.highfive.scripts.quests.Q00456_DontKnowDontCare;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.AggroInfo;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Don't Know, Don't Care (456)
 * @author lion, ivantotov, jurchiks
 */
@RequiredArgsConstructor
public final class Q00456_DontKnowDontCare implements Script {
    // NPCs
    private static final int[] SEPARATED_SOULS = {32864, 32865, 32866, 32867, 32868, 32869, 32870, 32891};

    // Items
    private static final int DRAKE_LORD_ESSENCE = 17251;
    private static final int BEHEMOTH_LEADER_ESSENCE = 17252;
    private static final int DRAGON_BEAST_ESSENCE = 17253;

    // Raid bosses with their corpses
    private static final List<Raid> RAIDS = List.of(
            raid(25725, 32884, DRAKE_LORD_ESSENCE),
            raid(25726, 32885, BEHEMOTH_LEADER_ESSENCE),
            raid(25727, 32886, DRAGON_BEAST_ESSENCE));

    // Rewards, each under the draw of 10000 it ends before
    private static final NavigableMap<Integer, Reward> REWARDS = rewards();
    private static final int DRAWS = 10_000;

    // Misc
    private static final int MIN_PLAYERS = 18;
    private static final int MIN_LEVEL = 80;
    private static final Duration CORPSE_STAYS = Duration.ofMinutes(5);

    private static final int BOUND_BY_REVENGE = 1;
    private static final int RETURN_TO_THE_SOUL = 2;

    @Builder(toBuilder = true)
    private record Raid(int boss, int corpse, int essence) {}

    @Builder(toBuilder = true)
    private record Reward(List<Integer> anyOf, int count) {}

    private final ScriptState<Corpse> corpses = ScriptState.of(Corpse.class, Corpse::new);

    private static final class Corpse {
        /** Who of the raid has not yet taken the essence. */
        private final Set<Integer> mayTake = new HashSet<>();
    }

    private final Quests quests;
    private final Items items;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private static Raid raid(int boss, int corpse, int essence) {
        return Raid.builder().boss(boss).corpse(corpse).essence(essence).build();
    }

    private static NavigableMap<Integer, Reward> rewards() {
        return new TreeMap<>(Map.of(
                170, // Sealed Vorpal armor
                oneOf(
                        1, 15743, 15746, 15749, 15752, 15755, 15758, 15744, 15747, 15750, 15753, 15756, 15745, 15748,
                        15751, 15754, 15757, 15759),
                200, // Sealed Vorpal accessories
                oneOf(1, 15763, 15764, 15765),
                270, // Weapons of the S84 grade
                oneOf(
                        1, 15558, 15559, 15560, 15561, 15562, 15563, 15564, 15565, 15566, 15567, 15568, 15569, 15570,
                        15571),
                325, // Blessed Scroll: Enchant Weapon (S)
                oneOf(1, 6577),
                425, // Blessed Scroll: Enchant Armor (S)
                oneOf(1, 6578),
                925, // Attribute crystals
                oneOf(1, 9552, 9553, 9554, 9555, 9556, 9557),
                1_100, // Scroll: Enchant Weapon (S)
                oneOf(1, 959),
                DRAWS, // Gemstone S
                oneOf(3, 2134)));
    }

    private static Reward oneOf(int count, Integer... itemIds) {
        return Reward.builder().anyOf(List.of(itemIds)).count(count).build();
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest =
                quests.define(on, 456).items(DRAKE_LORD_ESSENCE, BEHEMOTH_LEADER_ESSENCE, DRAGON_BEAST_ESSENCE);

        for (int soul : SEPARATED_SOULS) {
            quest.start(soul)
                    .daily("32864-02.html")
                    .requires(player -> player.getLevel() >= MIN_LEVEL, "32864-03.html")
                    .offer("32864-01.htm")
                    .pages("32864-04.htm", "32864-05.htm", "32864-06.htm")
                    .accept("32864-07.htm");
            quest.talk(soul).atStep(BOUND_BY_REVENGE).run(this::askForTheEssences);
            quest.talk(soul).atStep(RETURN_TO_THE_SOUL).run(this::reward);
        }

        for (Raid raid : RAIDS) {
            on.npc(raid.boss()).kill(kill -> leaveTheCorpse(kill, raid));
            on.npc(raid.corpse()).firstTalk(talk -> search(talk, raid));
        }
    }

    /** Only for the command channel that has killed, and of it for who fought near the boss. */
    private void leaveTheCorpse(Kill kill, Raid raid) {
        final Player killer = kill.player();
        if (!killer.isInParty() || !killer.getParty().isInCommandChannel()) {
            return;
        }

        final CommandChannel channel = killer.getParty().getCommandChannel();
        if ((channel.getMemberCount() < MIN_PLAYERS) || !(kill.npc() instanceof Attackable boss)) {
            return;
        }

        final Predicate<Player> fought = player -> player.isInParty()
                && player.getParty().isInCommandChannel()
                && player.getParty().getCommandChannel().equals(channel)
                && LocationUtil.checkIfInRange(PlayerConfig.ALT_PARTY_RANGE, boss, player, true);
        final Set<Integer> raiders = boss.getAggroList().values().stream()
                .map(AggroInfo::getAttacker)
                .filter(attacker -> attacker instanceof Player player && fought.test(player))
                .map(WorldObject::getObjectId)
                .collect(Collectors.toSet());

        if (!raiders.isEmpty()) {
            final Npc corpse = spawns.spawnNear(raid.corpse(), boss.getLocation());
            corpses.of(corpse).mayTake.addAll(raiders);
            timers.with(corpse).after(CORPSE_STAYS, () -> spawns.despawn(corpse));
        }
    }

    private void search(Talk talk, Raid raid) {
        final Player player = talk.player();
        final QuestProgress progress = quests.of(player, getClass());
        final boolean has = items.has(player, raid.essence());
        final String page;
        // A lost essence is taken again from a corpse of a later raid.
        if (!progress.isAtStep(BOUND_BY_REVENGE) && !(progress.isAtStep(RETURN_TO_THE_SOUL) && !has)) {
            page = "-02.html";
        } else if (has) {
            page = "-03.html";
        } else if (!corpses.of(talk.npc()).mayTake.remove(player.getObjectId())) {
            // One essence for one raid, whatever has become of it since.
            page = "-02.html";
        } else {
            take(player, progress, raid.essence());
            page = "-01.html";
        }
        talk.open(raid.corpse() + page);
    }

    private void take(Player player, QuestProgress progress, int essence) {
        items.give(player, essence, 1);
        if (progress.isAtStep(BOUND_BY_REVENGE) && hasAllEssences(player)) {
            progress.advanceTo(RETURN_TO_THE_SOUL);
        } else {
            quests.playFound(player);
        }
    }

    private boolean hasAllEssences(Player player) {
        return RAIDS.stream().allMatch(raid -> items.has(player, raid.essence()));
    }

    private void askForTheEssences(QuestTalk talk) {
        final boolean any = RAIDS.stream().anyMatch(raid -> items.has(talk.player(), raid.essence()));
        talk.open(any ? "32864-09.html" : "32864-08.html");
    }

    private void reward(QuestTalk talk) {
        final Player player = talk.player();
        if (!hasAllEssences(player)) {
            talk.open("32864-09.html");
            return;
        }

        final Reward reward =
                REWARDS.higherEntry(ClockBridge.random().nextInt(DRAWS)).getValue();
        final int itemId =
                reward.anyOf().get(ClockBridge.random().nextInt(reward.anyOf().size()));
        final Item item = items.give(player, itemId, reward.count());
        if (item != null) {
            speech.say(
                    talk.npc(),
                    NpcStringId.S1_RECEIVED_A_S2_ITEM_AS_A_REWARD_FROM_THE_SEPARATED_SOUL,
                    player.getName(),
                    item.getName());
        }
        talk.progress().finish();
        talk.open("32864-10.html");
    }
}
