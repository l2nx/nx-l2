/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.handleOrZero;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.mechanics.variables.ItemVariables;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.repository.character.model.CharacterSubclass;
import app.l2nx.highfive.repository.character.model.Faction;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The character list entry of a stored slot, built on the loop from the rows the slot read. */
@Component
@RequiredArgsConstructor
public class CharacterSummaries {
    private static final CharacterSummary.PaperdollSlot EMPTY = CharacterSummary.PaperdollSlot.builder()
            .objectId(0)
            .itemId(0)
            .enchantLevel(0)
            .build();

    private final IdentityRegistry registry;
    private final PunishmentManager punishments;

    public CharacterSummary summarize(StoredCharacterSlot slot) {
        WorldPartition.assertOwner();
        final CharacterSlotRow row = slot.character();
        final int activeClassId = row.classId();
        final List<CharacterSummary.PaperdollSlot> paperdoll =
                new ArrayList<>(Collections.nCopies(Inventory.PAPERDOLL_TOTALSLOTS, EMPTY));
        int augmentationId = 0;
        for (ItemEntity item : slot.paperdoll()) {
            final int objectId = registry.handleOf(item.id());
            paperdoll.set(
                    item.locationSlot(),
                    CharacterSummary.PaperdollSlot.builder()
                            .objectId(objectId)
                            .itemId(displayId(item))
                            .enchantLevel(item.enchantLevel())
                            .build());
            if ((item.locationSlot() == Inventory.PAPERDOLL_RHAND) && (item.augmentation() != null)) {
                augmentationId = item.augmentation().augmentationId();
            }
        }
        final int handle = registry.handleOf(row.id());
        final CharacterSummary.CharacterSummaryBuilder summary = CharacterSummary.builder()
                .objectId(handle)
                .name(row.name())
                .accessLevel(row.accessLevel())
                .banned((row.accessLevel() < 0)
                        || punishments.hasPunishment(handle, PunishmentAffect.CHARACTER, PunishmentType.BAN))
                .level(row.level())
                .exp(row.exp())
                .sp(row.sp())
                .maxHp(row.maxHp())
                .currentHp(row.currentHp())
                .maxMp(row.maxMp())
                .currentMp(row.currentMp())
                .karma(row.karma())
                .pkKills(row.pkKills())
                .pvpKills(row.pvpKills())
                .face(row.face())
                .hairStyle(row.hairStyle())
                .hairColor(row.hairColor())
                .sex(row.sex())
                .race(row.race())
                .clanId(handleOrZero(registry, row.clanId()))
                .classId(activeClassId)
                // Characters created before base classes existed have 0 there; the client needs the class shown.
                .baseClassId(((row.baseClassId() == 0) && (activeClassId > 0)) ? activeClassId : row.baseClassId())
                .x(row.x())
                .y(row.y())
                .z(row.z())
                .good(row.faction() == Faction.GOOD)
                .evil(row.faction() == Faction.EVIL)
                .vitalityPoints(row.vitalityPoints())
                .augmentationId(augmentationId)
                .deleteTimer(epochMillisOrZero(row.deleteAt()))
                .lastAccess(epochMillisOrZero(row.lastAccessAt()))
                .paperdoll(paperdoll);
        final CharacterSubclass active = slot.activeSubclass();
        if (active != null) {
            summary.exp(active.exp()).sp(active.sp()).level(active.level());
        }
        return summary.build();
    }

    private static int displayId(ItemEntity item) {
        if (TransmogConfig.ENABLE_TRANSMOG) {
            return new ItemVariables(item.variables()).getInt(ItemVariables.TRANSMOG_ID, item.itemTemplateId());
        }
        final ItemTemplate template = ItemData.getInstance().getTemplate(item.itemTemplateId());
        return template == null ? item.itemTemplateId() : template.getDisplayId();
    }
}
