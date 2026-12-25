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
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.repository.CastleMercenary;
import app.l2nx.highfive.siege.repository.CastleMercenaryRepository;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * This class is similar to the SiegeGuardManager, except it handles the loading of the mercenary tickets that are dropped on castle floors by the castle lords.<br>
 * These tickets (a.k.a. badges) need to be read after each server reboot except when the server crashed in the middle of an ongoing siege.<br>
 * In addition, this class keeps track of the added tickets, in order to properly limit the number of mercenaries in each castle and the number of mercenaries from each mercenary type.<br>
 * Finally, we provide auxiliary functions to identify the castle in which each item (and its corresponding NPC) belong to, in order to help avoid mixing them up.
 * @author yellowperil, Fulminus
 */
@Slf4j
@Component
@SingleWriter
public class MercTicketManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static MercTicketManager instance;

    private final Set<GroundItem> droppedTickets = new ObjectLinkedOpenHashSet<>();
    private final Set<GroundItem> spentTickets = new ReferenceOpenHashSet<>();
    private final InTurns turns = new InTurns();

    // TODO: move all these values into siege.properties
    // @formatter:off
    private static final int[] MAX_MERC_PER_TYPE = {
        10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
                10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
                10, // Gludio
        15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15,
                15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, 15, // Dion
        10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
                10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, // Giran
        10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
                10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, // Oren
        20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, // Aden
        20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, // Innadril
        20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, // Goddard
        20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, // Rune
        20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20,
                20 // Schuttgart
    };

    // TODO: not retail like: clan level 5 - 30 ticks max, level 7+ - 50 max
    private final int[] mercsMaxPerCastle = {
        100, // Gludio
        150, // Dion
        200, // Giran
        300, // Oren
        400, // Aden
        400, // Innadril
        400, // Goddard
        400, // Rune
        400 // Schuttgart
    };

    private static final int[] ITEM_IDS = {
        3960, 3961, 3962, 3963, 3964, 3965, 3966, 3967, 3968, 3969, 6115, 6116, 6117, 6118, 6119, 6120, 6121, 6122,
                6123, 6124, 6038, 6039, 6040, 6041, 6042, 6043, 6044, 6045, 6046, 6047, 6175, 6176, 6177, 6178, 6179,
                6180, 6181, 6182, 6183, 6184, 6235, 6236, 6237, 6238, 6239, 6240, 6241, 6242, 6243, 6244, 6295,
                6296, // Gludio
        3973, 3974, 3975, 3976, 3977, 3978, 3979, 3980, 3981, 3982, 6125, 6126, 6127, 6128, 6129, 6130, 6131, 6132,
                6133, 6134, 6051, 6052, 6053, 6054, 6055, 6056, 6057, 6058, 6059, 6060, 6185, 6186, 6187, 6188, 6189,
                6190, 6191, 6192, 6193, 6194, 6245, 6246, 6247, 6248, 6249, 6250, 6251, 6252, 6253, 6254, 6297,
                6298, // Dion
        3986, 3987, 3988, 3989, 3990, 3991, 3992, 3993, 3994, 3995, 6135, 6136, 6137, 6138, 6139, 6140, 6141, 6142,
                6143, 6144, 6064, 6065, 6066, 6067, 6068, 6069, 6070, 6071, 6072, 6073, 6195, 6196, 6197, 6198, 6199,
                6200, 6201, 6202, 6203, 6204, 6255, 6256, 6257, 6258, 6259, 6260, 6261, 6262, 6263, 6264, 6299,
                6300, // Giran
        3999, 4000, 4001, 4002, 4003, 4004, 4005, 4006, 4007, 4008, 6145, 6146, 6147, 6148, 6149, 6150, 6151, 6152,
                6153, 6154, 6077, 6078, 6079, 6080, 6081, 6082, 6083, 6084, 6085, 6086, 6205, 6206, 6207, 6208, 6209,
                6210, 6211, 6212, 6213, 6214, 6265, 6266, 6267, 6268, 6269, 6270, 6271, 6272, 6273, 6274, 6301,
                6302, // Oren
        4012, 4013, 4014, 4015, 4016, 4017, 4018, 4019, 4020, 4021, 6155, 6156, 6157, 6158, 6159, 6160, 6161, 6162,
                6163, 6164, 6090, 6091, 6092, 6093, 6094, 6095, 6096, 6097, 6098, 6099, 6215, 6216, 6217, 6218, 6219,
                6220, 6221, 6222, 6223, 6224, 6275, 6276, 6277, 6278, 6279, 6280, 6281, 6282, 6283, 6284, 6303,
                6304, // Aden
        5205, 5206, 5207, 5208, 5209, 5210, 5211, 5212, 5213, 5214, 6165, 6166, 6167, 6168, 6169, 6170, 6171, 6172,
                6173, 6174, 6105, 6106, 6107, 6108, 6109, 6110, 6111, 6112, 6113, 6114, 6225, 6226, 6227, 6228, 6229,
                6230, 6231, 6232, 6233, 6234, 6285, 6286, 6287, 6288, 6289, 6290, 6291, 6292, 6293, 6294, 6305,
                6306, // Innadril
        6779, 6780, 6781, 6782, 6783, 6784, 6785, 6786, 6787, 6788, 6802, 6803, 6804, 6805, 6806, 6807, 6808, 6809,
                6810, 6811, 6792, 6793, 6794, 6795, 6796, 6797, 6798, 6799, 6800, 6801, 6812, 6813, 6814, 6815, 6816,
                6817, 6818, 6819, 6820, 6821, 6822, 6823, 6824, 6825, 6826, 6827, 6828, 6829, 6830, 6831, 6832,
                6833, // Goddard
        7973, 7974, 7975, 7976, 7977, 7978, 7979, 7980, 7981, 7982, 7998, 7999, 8000, 8001, 8002, 8003, 8004, 8005,
                8006, 8007, 7988, 7989, 7990, 7991, 7992, 7993, 7994, 7995, 7996, 7997, 8008, 8009, 8010, 8011, 8012,
                8013, 8014, 8015, 8016, 8017, 8018, 8019, 8020, 8021, 8022, 8023, 8024, 8025, 8026, 8027, 8028,
                8029, // Rune
        7918, 7919, 7920, 7921, 7922, 7923, 7924, 7925, 7926, 7927, 7941, 7942, 7943, 7944, 7945, 7946, 7947, 7948,
                7949, 7950, 7931, 7932, 7933, 7934, 7935, 7936, 7937, 7938, 7939, 7940, 7951, 7952, 7953, 7954, 7955,
                7956, 7957, 7958, 7959, 7960, 7961, 7962, 7963, 7964, 7965, 7966, 7967, 7968, 7969, 7970, 7971,
                7972 // Schuttgart
    };

    private static final int[] NPC_IDS = {
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Gludio
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Dion
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Giran
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Oren
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Aden
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Innadril
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Goddard
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Rune
        35010, 35011, 35012, 35013, 35014, 35015, 35016, 35017, 35018, 35019, 35020, 35021, 35022, 35023, 35024, 35025,
                35026, 35027, 35028, 35029, 35030, 35031, 35032, 35033, 35034, 35035, 35036, 35037, 35038, 35039, 35040,
                35041, 35042, 35043, 35044, 35045, 35046, 35047, 35048, 35049, 35050, 35051, 35052, 35053, 35054, 35055,
                35056, 35057, 35058, 35059, 35060, 35061, // Schuttgart
    };
    // @formatter:on

    private static final int GUARDIAN_TYPES_COUNT = 52;

    // The hired mercenaries per castle in hiring order; a castle without one has no entry.
    private final Int2ObjectMap<List<CastleMercenary>> mercenaries = new Int2ObjectLinkedOpenHashMap<>();

    private final CastleMercenaryRepository mercenaryRepository;
    private final JdbcAggregateOperations template;

    public MercTicketManager(CastleMercenaryRepository mercenaryRepository, JdbcAggregateOperations template) {
        this.mercenaryRepository = mercenaryRepository;
        this.template = template;
        instance = this;
    }

    public int getTicketCastleId(int itemId) {
        WorldPartition.assertOwner();
        for (int i = 0; i < 9; i++) {
            for (int i2 = 0; i2 < 50; i2 += 10) {
                if ((itemId >= ITEM_IDS[i2 + (i * GUARDIAN_TYPES_COUNT)])
                        && (itemId <= ITEM_IDS[i2 + 9 + (i * GUARDIAN_TYPES_COUNT)])) {
                    return i + 1;
                }
            }

            if ((itemId >= ITEM_IDS[50]) && (itemId <= ITEM_IDS[51])) {
                return i + 1;
            }
        }

        return -1;
    }

    /** Reads the hired mercenaries once; the rows read become the first saved-rows of each castle's aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<CastleMercenary> stored = mercenaryRepository.findAllInHiringOrder();
        stored.forEach(mercenary -> hired(mercenary.castleId()).add(mercenary));
        final Map<Integer, List<CastleMercenary>> storedByCastle =
                stored.stream().collect(Collectors.groupingBy(CastleMercenary::castleId));
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            final int castleId = castle.getResidenceId();
            WorldPartition.writeBehind()
                    .register(new CastleMercenariesAggregate(
                            aggregateId(castleId),
                            List.of(AggregatePart.keyed(
                                    "castle_mercenaries",
                                    storedByCastle.getOrDefault(castleId, List.of()),
                                    () -> findMercenaries(castleId),
                                    CastleMercenary::id,
                                    new TemplatePartWriter<>(template),
                                    () -> mercenaryRepository.findAllByCastleId(castleId)))));
        }

        int itemId;
        final int[] mercPlaced = new int[20];

        // Restricts the search to the castle's own tickets: other castles' tickets can spawn the same NPC.
        int startindex = 0;

        for (CastleMercenary mercenary : stored) {
            final int x = mercenary.x();
            final int y = mercenary.y();
            final int z = mercenary.z();
            final Castle castle = CastleManager.getInstance().getCastle(x, y, z);
            if (castle != null) {
                if (mercPlaced[castle.getResidenceId() - 1] >= mercsMaxPerCastle[castle.getResidenceId() - 1]) {
                    continue;
                }

                startindex = GUARDIAN_TYPES_COUNT * (castle.getResidenceId() - 1);
                mercPlaced[castle.getResidenceId() - 1] += 1;
            }

            for (int i = startindex; i < (startindex + GUARDIAN_TYPES_COUNT); i++) {
                if (NPC_IDS[i] == mercenary.npcId()) {
                    if ((castle != null) && !castle.getSiege().isInProgress()) {
                        itemId = ITEM_IDS[i];

                        droppedTickets.add(GroundItem.lay(new Item(itemId), null, x, y, z));
                    }
                    break;
                }
            }
        }

        log.info("Loaded {} Mercenary Tickets", droppedTickets.size());
    }

    public List<CastleMercenary> findMercenaries(int castleId) {
        WorldPartition.assertOwner();
        return List.copyOf(mercenaries.getOrDefault(castleId, List.of()));
    }

    private static UUID aggregateId(int castleId) {
        return AggregateIds.named(CastleMercenariesAggregate.TYPE, castleId);
    }

    private List<CastleMercenary> hired(int castleId) {
        return mercenaries.computeIfAbsent(castleId, id -> new ArrayList<>());
    }

    /** Commits with the ticket the move takes for it. */
    public void saveMercenary(CastleMercenary mercenary) {
        WorldPartition.assertOwner();
        hired(mercenary.castleId()).add(mercenary);
        WorldPartition.writeBehind().join(aggregateId(mercenary.castleId()));
    }

    /**
     * A picked-up ticket knows only its mercenary's npc and spot, so every mercenary hired there goes. Commits with the ticket
     * the move gives back.
     */
    public void deleteMercenary(int npcId, int x, int y, int z) {
        WorldPartition.assertOwner();
        mercenaries.forEach((castleId, hired) -> {
            if (hired.removeIf(mercenary -> (mercenary.npcId() == npcId)
                    && (mercenary.x() == x)
                    && (mercenary.y() == y)
                    && (mercenary.z() == z))) {
                WorldPartition.writeBehind().join(aggregateId(castleId));
            }
        });
    }

    public void deleteMercenaries(int castleId) {
        WorldPartition.assertOwner();
        hired(castleId).clear();
        WorldPartition.writeBehind().join(aggregateId(castleId));
    }

    public boolean isAtTypeLimit(int itemId) {
        WorldPartition.assertOwner();
        int limit = -1;

        for (int i = 0; i < ITEM_IDS.length; i++) {
            if (ITEM_IDS[i] == itemId) {
                limit = MAX_MERC_PER_TYPE[i];
                break;
            }
        }

        if (limit <= 0) {
            return true;
        }

        int count = 0;
        for (GroundItem ticket : droppedTickets) {
            if (ticket.getId() == itemId) {
                count++;
            }
        }

        return count >= limit;
    }

    public boolean isAtCasleLimit(int itemId) {
        WorldPartition.assertOwner();
        final int castleId = getTicketCastleId(itemId);
        if (castleId <= 0) {
            return true;
        }

        final int limit = mercsMaxPerCastle[castleId - 1];
        if (limit <= 0) {
            return true;
        }

        int count = 0;
        for (GroundItem ticket : droppedTickets) {
            if (getTicketCastleId(ticket.getId()) == castleId) {
                count++;
            }
        }

        return count >= limit;
    }

    public int getMaxAllowedMerc(int castleId) {
        WorldPartition.assertOwner();
        return mercsMaxPerCastle[castleId - 1];
    }

    public void setMaxAllowedMerc(int castleId, int max) {
        WorldPartition.assertOwner();
        mercsMaxPerCastle[castleId - 1] = max;
    }

    public boolean isTooCloseToAnotherTicket(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (GroundItem item : droppedTickets) {
            final double dx = x - item.getX();
            final double dy = y - item.getY();
            final double dz = z - item.getZ();
            if (((dx * dx) + (dy * dy) + (dz * dz)) < (25 * 25)) {
                return true;
            }
        }

        return false;
    }

    /** Returns the hired mercenary NPC id, or -1 when the item is not a ticket or the player is outside a castle. */
    public int addTicket(int itemId, Player player) {
        WorldPartition.assertOwner();
        final Castle castle = CastleManager.getInstance().getCastle(player);
        if (castle == null) {
            return -1;
        }

        final int x = player.getX();
        final int y = player.getY();
        final int z = player.getZ();
        final int heading = player.getHeading();
        for (int i = 0; i < ITEM_IDS.length; i++) {
            if (ITEM_IDS[i] == itemId) {
                spawnMercenary(NPC_IDS[i], x, y, z, 3000);

                castle.getSiege().getSiegeGuardManager().hireMerc(x, y, z, heading, NPC_IDS[i]);

                droppedTickets.add(GroundItem.lay(new Item(itemId), null, x, y, z));

                return NPC_IDS[i];
            }
        }

        return -1;
    }

    private void spawnMercenary(int npcId, int x, int y, int z, int despawnDelay) {
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        if (template == null) {
            return;
        }

        final Defender npc = new Defender(template);
        Health.fillHpMp(npc);
        npc.setDecayed(false);
        npc.spawnMe(x, y, z + 20);
        if (despawnDelay > 0) {
            npc.scheduleDespawn(despawnDelay);
        }
    }

    public void deleteTickets(int castleId) {
        WorldPartition.assertOwner();
        final List<GroundItem> ofTheCastle = droppedTickets.stream()
                .filter(ticket -> getTicketCastleId(ticket.getId()) == castleId)
                .toList();
        ofTheCastle.forEach(droppedTickets::remove);
        spentTickets.addAll(ofTheCastle);
        turns.sendAway(ofTheCastle, ticket -> {
            spentTickets.remove(ticket);
            ticket.decayMe();
        });
    }

    /** A ticket that only waits to vanish from the ground: its mercenary fights already. */
    public boolean isSpent(GroundItem item) {
        WorldPartition.assertOwner();
        return spentTickets.contains(item);
    }

    public void removeTicket(GroundItem item) {
        WorldPartition.assertOwner();
        final int itemId = item.getId();
        int npcId = -1;

        for (int i = 0; i < ITEM_IDS.length; i++) {
            if (ITEM_IDS[i] == itemId) {
                npcId = NPC_IDS[i];
                break;
            }
        }

        final Castle castle = CastleManager.getInstance().getCastleById(getTicketCastleId(itemId));
        if ((npcId > 0) && (castle != null)) {
            deleteMercenary(npcId, item.getX(), item.getY(), item.getZ());
        }

        droppedTickets.remove(item);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static MercTicketManager getInstance() {
        WorldPartition.assertOwner();
        final MercTicketManager current = instance;
        if (current == null) {
            throw new IllegalStateException("MercTicketManager is used before the Spring context created it.");
        }
        return current;
    }
}
