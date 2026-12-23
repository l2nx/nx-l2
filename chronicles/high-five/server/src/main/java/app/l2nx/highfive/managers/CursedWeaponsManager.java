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
package app.l2nx.highfive.managers;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.entity.actor.instance.FeedableBeast;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.actor.instance.FortCommander;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.RiftInvader;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.loot.PickUpRule;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.HeldRows;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.CursedWeaponRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author Micht
 */
@Slf4j
@Component
@SingleWriter
public class CursedWeaponsManager implements CharacterRowHolder, PickUpRule {
    private static final UUID AGGREGATE_ID = AggregateIds.named(CursedWeaponsAggregate.TYPE);

    private static CursedWeaponsManager instance;

    private Int2ObjectMap<CursedWeapon> cursedWeapons = Int2ObjectMaps.emptyMap();

    private final CursedWeaponRepository cursedWeaponRepository;
    private final CharacterRepository characterRepository;
    private final ItemRepository itemRepository;
    private final ItemManager itemManager;
    private final TransactionTemplate transactionTemplate;
    private final JdbcAggregateOperations template;
    private final BackgroundQueries queries;

    public CursedWeaponsManager(
            CursedWeaponRepository cursedWeaponRepository,
            CharacterRepository characterRepository,
            ItemRepository itemRepository,
            ItemManager itemManager,
            TransactionTemplate transactionTemplate,
            JdbcAggregateOperations template,
            BackgroundQueries queries) {
        this.cursedWeaponRepository = cursedWeaponRepository;
        this.characterRepository = characterRepository;
        this.itemRepository = itemRepository;
        this.itemManager = itemManager;
        this.transactionTemplate = transactionTemplate;
        this.template = template;
        this.queries = queries;
        instance = this;
    }

    public void init() {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALLOW_CURSED_WEAPONS) {
            return;
        }

        final Int2ObjectMap<CursedWeapon> loaded = new Int2ObjectLinkedOpenHashMap<>();
        load(loaded);
        restore(loaded);
        controlPlayers();
        log.info("Loaded : {} cursed weapon(s).", cursedWeapons.size());
    }

    private void load(Int2ObjectMap<CursedWeapon> loaded) {
        try {
            final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setValidating(false);
            factory.setIgnoringComments(true);

            final File file = new File(ServerConfig.DATAPACK_ROOT + "/data/CursedWeapons.xml");
            if (!file.exists()) {
                log.warn("Couldn't find data/{}", file.getName());
                return;
            }

            for (Node n = factory.newDocumentBuilder().parse(file).getFirstChild(); n != null; n = n.getNextSibling()) {
                if ("list".equalsIgnoreCase(n.getNodeName())) {
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("item".equalsIgnoreCase(d.getNodeName())) {
                            NamedNodeMap attrs = d.getAttributes();
                            final int id =
                                    Integer.parseInt(attrs.getNamedItem("id").getNodeValue());
                            final int skillId = Integer.parseInt(
                                    attrs.getNamedItem("skillId").getNodeValue());
                            final String name = attrs.getNamedItem("name").getNodeValue();
                            final CursedWeapon cw = new CursedWeapon(id, skillId, name);
                            int val;
                            int durationLost = 0;
                            for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                                if ("dropRate".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDropRate(val);
                                } else if ("duration".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDuration(val);
                                } else if ("durationLost".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDurationLost(val);
                                    durationLost = val;
                                } else if ("disapearChance".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setDisapearChance(val);
                                } else if ("stageKills".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    val = Integer.parseInt(
                                            attrs.getNamedItem("val").getNodeValue());
                                    cw.setStageKills(val);
                                }
                            }

                            if (durationLost <= 0) {
                                log.warn(
                                        "Skipping cursed weapon {}: durationLost must be positive, was {}.",
                                        id,
                                        durationLost);
                                continue;
                            }

                            loaded.put(id, cw);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error parsing cursed weapons file.", e);
        }
    }

    /** Reads the weapons in play once at startup; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    void restore(Int2ObjectMap<CursedWeapon> definitions) {
        cursedWeapons = Int2ObjectMaps.unmodifiable(definitions);
        final List<CursedWeaponRow> stored = cursedWeaponRepository.findAll();
        stored.forEach(this::activate);
        WorldPartition.writeBehind()
                .register(new CursedWeaponsAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "cursed_weapons",
                                stored,
                                this::weaponRows,
                                CursedWeaponRow::itemTemplateId,
                                new TemplatePartWriter<>(template),
                                cursedWeaponRepository::findAll))));
    }

    private void activate(CursedWeaponRow row) {
        final CursedWeapon cw = cursedWeapons.get(row.itemTemplateId());
        if (cw == null) {
            log.warn("Stored cursed weapon {} is not in CursedWeapons.xml.", row.itemTemplateId());
            return;
        }

        cw.setPlayerId(IdManager.getInstance().handleOf(row.characterId()));
        cw.setPlayerKarma(row.holderKarma());
        cw.setPlayerPkKills(row.holderPkKills());
        cw.setNbKills(row.killCount());
        cw.setEndTime(epochMillisOrZero(row.endsAt()));
        cw.reActivate();
    }

    public List<CursedWeaponRow> weaponRows() {
        WorldPartition.assertOwner();
        final List<CursedWeaponRow> rows = new ArrayList<>();
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (!cw.isActivated()) {
                continue;
            }

            IdManager.getInstance()
                    .findId(cw.getPlayerId())
                    .ifPresent(characterId -> rows.add(CursedWeaponRow.builder()
                            .itemTemplateId(cw.getItemId())
                            .characterId(characterId)
                            .holderKarma(cw.getPlayerKarma())
                            .holderPkKills(cw.getPlayerPkKills())
                            .killCount(cw.getNbKills())
                            .endsAt(instantOrNull(cw.getEndTime()))
                            .build()));
        }
        return rows;
    }

    /** The weapon leaves a deleted holder without touching it: its rows are gone already. */
    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated() && (cw.getPlayerId() == handle)) {
                cw.release();
            }
        }
    }

    private void controlPlayers() {
        // TODO: remove this loop when CursedWeapon.endOfLife() is shown to clean up inactive weapons on its own.
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated()) {
                continue;
            }

            final int itemId = cw.getItemId();
            itemManager.findAnyOwner(itemId).ifPresent(playerId -> {
                log.info("PROBLEM : Player {} owns the cursed weapon {} but he shouldn't.", playerId, itemId);
                removeFromOfflinePlayer(cw, playerId);
            });
        }
    }

    /**
     * Its row, the item and the curse of the holder go in one commit, and nobody saves any of them meanwhile. The
     * weapon stays in play until then: a refused commit leaves everything as it was, and its timer comes again.
     */
    public void endWithoutHolder(CursedWeapon cw, int playerId) {
        WorldPartition.assertOwner();
        final UUID characterId = IdManager.getInstance().findId(playerId).orElseThrow();
        HeldRows.change(
                queries,
                "End of the cursed weapon " + cw.getItemId(),
                Set.of(AGGREGATE_ID, characterId),
                () -> {
                    if (!isHeldBy(cw, playerId)) {
                        return null;
                    }
                    if (OfflineRows.isLoaded(playerId)) {
                        endWithHolder(cw, playerId);
                        return null;
                    }
                    final int itemId = cw.getItemId();
                    final int karma = cw.getPlayerKarma();
                    final int pkKills = cw.getPlayerPkKills();
                    return () -> takeFrom(itemId, characterId, karma, pkKills);
                },
                committed -> {
                    if (!committed || !isHeldBy(cw, playerId)) {
                        return;
                    }
                    if (OfflineRows.isLoaded(playerId)) {
                        // Offline play is restored at the start without waiting for this commit.
                        endWithHolder(cw, playerId);
                        return;
                    }
                    log.info("{} taken from a holder who is not in the world.", cw.getName());
                    cw.vanish();
                });
    }

    /** The holder has come meanwhile. */
    private static void endWithHolder(CursedWeapon cw, int playerId) {
        WorldPartition.loop().execute(() -> {
            if (isHeldBy(cw, playerId)) {
                cw.endOfLife();
            }
        });
    }

    private static boolean isHeldBy(CursedWeapon cw, int playerId) {
        return cw.isActivated() && (cw.getPlayerId() == playerId);
    }

    /**
     * Takes the weapon from a holder that is not online and gives back its karma and PK count: in memory once it is
     * in the world, else in one transaction with the weapon's row, as a write of that character.
     */
    public void removeFromOfflinePlayer(CursedWeapon cw, int playerId) {
        WorldPartition.assertOwner();
        final int itemId = cw.getItemId();
        final int karma = cw.getPlayerKarma();
        final int pkKills = cw.getPlayerPkKills();
        PlayerPersistenceManager.getInstance()
                .applyToCharacter(
                        playerId,
                        player -> {
                            player.setKarma(karma);
                            player.setPkKills(pkKills);
                            ItemTransfers.take(ItemProcessType.NONE, player, itemId, 1, null);
                        },
                        characterId -> takeFrom(itemId, characterId, karma, pkKills));
    }

    // A write repeated after a lost commit finds the weapon gone already.
    private void takeFrom(int itemId, UUID characterId, int karma, int pkKills) {
        transactionTemplate.executeWithoutResult(status -> {
            cursedWeaponRepository.deleteById(itemId);
            itemRepository.deleteByOwner(characterId, itemId);
            if (!characterRepository.updateKarmaAndPkKills(characterId, karma, pkKills)) {
                log.warn("Error while updating karma & pkkills for {}", characterId);
            }
        });
    }

    public void checkDrop(Attackable attackable, Player player) {
        WorldPartition.assertOwner();
        if ((attackable instanceof Defender)
                || (attackable instanceof RiftInvader)
                || (attackable instanceof FestivalMonster)
                || (attackable instanceof Guard)
                || (attackable instanceof GrandBoss)
                || (attackable instanceof FeedableBeast)
                || (attackable instanceof FortCommander)) {
            return;
        }

        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActive()) {
                continue;
            }

            if (cw.checkDrop(attackable, player)) {
                break;
            }
        }
    }

    @Override
    public boolean covers(int itemTemplateId) {
        WorldPartition.assertOwner();
        return isCursed(itemTemplateId);
    }

    /** The curse takes its holder off the mount, where that is possible. */
    @Override
    public ViewEvent refusal(Player player, Item weapon) {
        WorldPartition.assertOwner();
        return player.isMounted() && !player.dismount()
                ? MessageShown.builder(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S1)
                        .item(weapon.getId())
                        .build()
                : null;
    }

    @Override
    public void pickedUp(Player player, Item weapon) {
        WorldPartition.assertOwner();
        activate(player, weapon);
    }

    public void activate(Player player, Item item) {
        WorldPartition.assertOwner();
        final CursedWeapon cw = cursedWeapons.get(item.getId());
        if (player.isCursedWeaponEquipped()) {
            final CursedWeapon cw2 = cursedWeapons.get(player.getCursedWeaponEquippedId());

            // TODO: compute the bonus level properly when the intended pk-count and stage-kills behaviour is known.
            cw2.setNbKills(cw2.getStageKills() - 1);
            cw2.increaseKills();

            // endOfLife finds the weapon's inventory through the player.
            cw.setPlayer(player);
            cw.endOfLife();
        } else {
            cw.activate(player, item);
        }
    }

    public void drop(int itemId, Creature killer) {
        WorldPartition.assertOwner();
        cursedWeapons.get(itemId).dropIt(killer);
    }

    public void increaseKills(int itemId) {
        WorldPartition.assertOwner();
        cursedWeapons.get(itemId).increaseKills();
    }

    public int getLevel(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.get(itemId).getLevel();
    }

    public static void announce(MessageShown sm) {
        WorldPartition.assertOwner();
        World.broadcastToAllOnlinePlayers(sm);
    }

    public void checkPlayer(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return;
        }

        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated() && (player.getObjectId() == cw.getPlayerId())) {
                cw.setPlayer(player);
                cw.giveSkill();
                player.setCursedWeaponEquippedId(cw.getItemId());

                final MessageShownBuilder sm =
                        MessageShown.builder(MessageKey.S1_HAS_S2_MINUTE_S_OF_USAGE_TIME_REMAINING);
                sm.text(cw.getName());
                sm.number((int) ((cw.getEndTime() - ClockBridge.wallMillis()) / 60000));
                player.tell(sm.build());
            }
        }
    }

    public int checkOwnsWeaponId(int ownerId) {
        WorldPartition.assertOwner();
        for (CursedWeapon cw : cursedWeapons.values()) {
            if (cw.isActivated() && (ownerId == cw.getPlayerId())) {
                return cw.getItemId();
            }
        }

        return -1;
    }

    /** Inside a move the weapons commit with the weapon's holder. */
    public void joinMove() {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    public boolean isCursed(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.containsKey(itemId);
    }

    public Collection<CursedWeapon> getCursedWeapons() {
        WorldPartition.assertOwner();
        return cursedWeapons.values();
    }

    public Set<Integer> getCursedWeaponsIds() {
        WorldPartition.assertOwner();
        return cursedWeapons.keySet();
    }

    public CursedWeapon getCursedWeapon(int itemId) {
        WorldPartition.assertOwner();
        return cursedWeapons.get(itemId);
    }

    public void givePassive(int itemId) {
        WorldPartition.assertOwner();
        try {
            cursedWeapons.get(itemId).giveSkill();
        } catch (Exception e) {
        }
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CursedWeaponsManager getInstance() {
        WorldPartition.assertOwner();
        final CursedWeaponsManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CursedWeaponsManager is used before the Spring context created it.");
        }
        return current;
    }
}
