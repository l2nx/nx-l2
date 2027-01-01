/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.Vitality;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What a player holds of all a game master's command can give or take, at one moment. The warehouse is out of reach. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class Holdings {
    private final Map<String, Object> values;

    static Holdings of(Player player) {
        final Map<String, Object> values = new LinkedHashMap<>();
        values.put("access level", player.getAccessLevel().getLevel());
        values.put("class", player.getPlayerClass());
        values.put("level", player.getLevel());
        values.put("exp", player.getExp());
        values.put("sp", player.getSp());
        values.put("mall points", player.getGamePoints());
        values.put("PC cafe points", PcCafePoints.of(player));
        values.put("fame", Fame.of(player));
        values.put("karma", Karma.of(player));
        values.put("PK kills", Kills.murders(player));
        values.put("PvP kills", Kills.won(player));
        values.put("recommendations", Recommendations.receivedBy(player));
        values.put("vitality", Vitality.pointsOf(player));
        values.put("noble", Ranks.isNoble(player));
        values.put("hero", Ranks.isHero(player));
        for (SkillSource source : List.of(SkillSource.LEARNED, SkillSource.GAME_MASTER)) {
            Skills.from(player, source).forEach((id, skill) -> values.put(source + " skill " + id, skill.getLevel()));
        }
        final Summon summon = player.getSummon();
        if ((summon != null) && summon.isPet()) {
            values.put("pet level", summon.getLevel());
            values.put("pet exp", summon.getStat().getExp());
        }
        final Clan clan = player.getClan();
        if (clan != null) {
            values.put("clan", clan.getName());
            if (clan.getAllyId() > 0) {
                values.put("alliance", clan.getAllyId());
            }
            values.put("clan is dissolved at", clan.getDissolvingExpiryTime());
            values.put("clan level", clan.getLevel());
            values.put("clan reputation", clan.getReputationScore());
            values.put("clan castle", clan.getCastleId());
            values.put("clan fort", clan.getFortId());
            values.put("clan hall", clan.getHideoutId());
            clan.getSkills().getAll().forEach(skill -> values.put("clan skill " + skill.getId(), skill.getLevel()));
        }
        final List<Item> items = new ArrayList<>();
        // A stack that a write holds takes in more meanwhile.
        player.getInventory().collectItemsIncludingPending(items, _ -> true);
        for (Item item : items) {
            values.put("item " + item.getId() + " #" + item.getObjectId(), Piece.of(item));
        }
        return new Holdings(values);
    }

    /** @return each value that is another one now, {@code -} for one that is not there */
    List<String> changesTo(Holdings after) {
        final Set<String> names = new LinkedHashSet<>(values.keySet());
        names.addAll(after.values.keySet());
        final List<String> changes = new ArrayList<>();
        for (String name : names) {
            final Object was = values.getOrDefault(name, "-");
            final Object is = after.values.getOrDefault(name, "-");
            if (!was.equals(is)) {
                changes.add(name + ": " + was + " -> " + is);
            }
        }
        return changes;
    }

    /** @param elements type and power of each, in the order of the item */
    private record Piece(long count, int enchant, int augmentation, List<Integer> elements) {
        private static Piece of(Item item) {
            final List<Integer> elements = new ArrayList<>();
            if (item.getElementals() != null) {
                for (Elementals element : item.getElementals()) {
                    elements.add((int) element.getElement());
                    elements.add(element.getValue());
                }
            }
            return new Piece(
                    item.getCount(),
                    item.getEnchantLevel(),
                    item.isAugmented() ? item.getAugmentation().getAugmentationId() : 0,
                    elements);
        }

        @Override
        public String toString() {
            return count
                    + (enchant == 0 ? "" : " +" + enchant)
                    + (augmentation == 0 ? "" : " augmented " + augmentation)
                    + (elements.isEmpty() ? "" : " elements " + elements);
        }
    }
}
