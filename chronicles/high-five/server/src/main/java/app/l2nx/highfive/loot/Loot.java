/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyLoot;
import app.l2nx.highfive.party.PartyLoot.Share;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/** What a monster leaves goes straight to those who earned it; what a bag has no room for falls at the feet. */
@Slf4j
public final class Loot {
    private Loot() {}

    /** The drop of a killed monster, shared by the party of the looter. */
    public static void autoLoot(Player looter, int itemTemplateId, long count, WorldObject monster) {
        share(ItemProcessType.LOOT, looter, itemTemplateId, count, monster);
    }

    /** The spoil of a swept corpse, shared when the party shares spoil. */
    public static void takeSpoil(Player sweeper, int itemTemplateId, long count, WorldObject corpse) {
        share(ItemProcessType.SWEEP, sweeper, itemTemplateId, count, corpse);
    }

    private static void share(
            ItemProcessType process, Player looter, int itemTemplateId, long count, WorldObject monster) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemTemplateId);
        if (template == null) {
            log.error("There is no item {} to loot for {}", itemTemplateId, looter);
            return;
        }
        final Party party = isHerb(template) ? null : looter.getParty();
        final boolean ofAnEpic = (monster instanceof GrandBoss) && !isHerb(template);
        if (party == null) {
            give(process, looter, template, count, monster);
            if (ofAnEpic) {
                storeAtOnce(looter);
            }
            return;
        }
        final boolean spoil = process == ItemProcessType.SWEEP;
        final List<Share> shares = PartyLoot.shares(party, looter, itemTemplateId, count, spoil, monster);
        if (shares.isEmpty()) {
            GroundItems.createAtTheFeet(looter, template, count, monster);
            return;
        }
        for (Share share : shares) {
            give(process, share.player(), template, share.count(), monster);
            if (ofAnEpic) {
                storeAtOnce(share.player());
            }
            PartyLoot.tellTheOthers(party, share, itemTemplateId, spoil);
        }
    }

    /**
     * The death of an epic is stored at once, and what a player has got of it must not wait for the window of the write-behind.
     * All that one pass gives a player is one save.
     */
    static void storeAtOnce(Player receiver) {
        WorldPartition.writeBehind().link(List.of(receiver.getItemHolding().characterId()), List.of());
    }

    private static void give(
            ItemProcessType process, Player looter, ItemTemplate template, long count, WorldObject monster) {
        if (count <= 0) {
            return;
        }
        if (isHerb(template)) {
            useHerb(looter, template, count);
            return;
        }
        if (template.getId() == Inventory.ADENA_ID) {
            if (!looter.getInventory().hasRoomForAdena(count)) {
                looter.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
                GroundItems.createAtTheFeet(looter, template, count, monster);
                return;
            }
            Items.grant(process, looter, template.getId(), count, monster);
            return;
        }

        looter.getPort().emit(obtained(process, template.getId(), count));
        final long kept = Math.min(count, room(looter, template));
        ItemTransfers.give(process, looter, template.getId(), kept, monster);
        if (kept < count) {
            GroundItems.createAtTheFeet(looter, template, count - kept, monster);
        }
    }

    private static boolean isHerb(ItemTemplate template) {
        return template.hasExImmediateEffect() && template.isEtcItem();
    }

    private static void useHerb(Player looter, ItemTemplate herb, long count) {
        if (!looter.isCastingNow()) {
            looter.getPort().emit(obtained(herb.getId(), count));
        }
        for (SkillHolder skill : herb.getSkills()) {
            looter.doSimultaneousCast(skill.getSkill());
        }
        looter.broadcastCharInfo();
    }

    private static long room(Player looter, ItemTemplate template) {
        // What may not be dropped stays in the bag, above its limit.
        if (!PlayerConfig.AUTO_LOOT_SLOT_LIMIT || looter.isGM() || !template.isDropable()) {
            return Long.MAX_VALUE;
        }
        final PlayerInventory bag = looter.getInventory();
        if (!template.isStackable()) {
            return bag.freeSlots(template.isQuestItem());
        }
        return bag.validateCapacityByItemId(template.getId()) ? Long.MAX_VALUE : 0;
    }

    private static MessageShown obtained(ItemProcessType process, int itemTemplateId, long count) {
        return process == ItemProcessType.SWEEP ? Items.earned(itemTemplateId, count) : obtained(itemTemplateId, count);
    }

    static MessageShown obtained(int itemTemplateId, long count) {
        final MessageParam item = new MessageParam.ItemTemplate(itemTemplateId);
        return count > 1
                ? MessageShown.of(MessageKey.YOU_HAVE_OBTAINED_S2_S1, item, new MessageParam.Numeric(count))
                : MessageShown.of(MessageKey.YOU_HAVE_OBTAINED_S1, item);
    }
}
