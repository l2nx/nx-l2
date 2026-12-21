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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.entity.zone.ZoneRespawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.form.ZoneCylinder;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.entity.zone.type.ArenaZone;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.entity.zone.type.CastleZone;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.entity.zone.type.ConditionZone;
import app.l2nx.highfive.entity.zone.type.DamageZone;
import app.l2nx.highfive.entity.zone.type.DerbyTrackZone;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.entity.zone.type.FishingZone;
import app.l2nx.highfive.entity.zone.type.FlagPvPZone;
import app.l2nx.highfive.entity.zone.type.FortZone;
import app.l2nx.highfive.entity.zone.type.HqZone;
import app.l2nx.highfive.entity.zone.type.JailZone;
import app.l2nx.highfive.entity.zone.type.LandingZone;
import app.l2nx.highfive.entity.zone.type.MotherTreeZone;
import app.l2nx.highfive.entity.zone.type.NoLandingZone;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.entity.zone.type.NoStoreZone;
import app.l2nx.highfive.entity.zone.type.NoSummonFriendZone;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.entity.zone.type.PeaceZone;
import app.l2nx.highfive.entity.zone.type.ResidenceHallTeleportZone;
import app.l2nx.highfive.entity.zone.type.ResidenceTeleportZone;
import app.l2nx.highfive.entity.zone.type.ResidenceZone;
import app.l2nx.highfive.entity.zone.type.RespawnZone;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.entity.zone.type.SiegableHallZone;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.entity.zone.type.SwampZone;
import app.l2nx.highfive.entity.zone.type.TownZone;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.io.File;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class manages the zones.
 * @author durgus, Mobius
 */
@Slf4j
@SingleWriter
public class ZoneManager implements IXmlReader {

    private final Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replacedZones = new HashMap<>();

    private static final int SHIFT_BY = 15;
    private static final int OFFSET_X = Math.abs(World.WORLD_X_MIN >> SHIFT_BY);
    private static final int OFFSET_Y = Math.abs(World.WORLD_Y_MIN >> SHIFT_BY);

    // Linked, as getZoneById(int) returns the first type holding an id (ids repeat across types).
    private final Map<Class<? extends ZoneType>, Int2ObjectMap<ZoneType>> classZones = new LinkedHashMap<>();
    // Residence id (siege object id for SiegeZone); rebuilt per load, so holders look zones up, never keep them.
    // A clan hall may be drawn as several polygons, each a zone of its own under the same hall id.
    private final Map<Class<? extends ZoneType>, Int2ObjectMap<List<ZoneType>>> residenceZones = new HashMap<>();
    private final Map<String, NpcSpawnTerritory> spawnTerritories = new LinkedHashMap<>();
    private final DynamicZoneIds dynamicIds = new DynamicZoneIds();
    private List<Item> debugItems;

    private final ZoneRegion[][] zoneRegions = new ZoneRegion[(World.WORLD_X_MAX >> SHIFT_BY) + OFFSET_X + 1]
            [(World.WORLD_Y_MAX >> SHIFT_BY) + OFFSET_Y + 1];

    /**
     * Instantiates a new zone manager.
     */
    protected ZoneManager() {
        for (int x = 0; x < zoneRegions.length; x++) {
            for (int y = 0; y < zoneRegions[x].length; y++) {
                zoneRegions[x][y] = new ZoneRegion(x, y);
            }
        }

        log.info("{} by {} Zone Region Grid set up.", zoneRegions.length, zoneRegions[0].length);

        load();
    }

    /**
     * Reload.
     */
    public void reload() {
        WorldPartition.assertOwner();
        // Get the world regions.
        int count = 0;

        try {
            for (Int2ObjectMap<ZoneType> map : classZones.values()) {
                for (ZoneType zone : map.values()) {
                    rememberReplaced(zone, replacedZones);
                }
            }

            for (ZoneRegion[] zoneRegions : this.zoneRegions) {
                for (ZoneRegion zoneRegion : zoneRegions) {
                    zoneRegion.clearZones();
                    count++;
                }
            }

            GrandBossManager.getInstance().clearZones();
            log.info("Removed zones in {} regions.", count);

            load();
            settleCharactersInside(replacedZones.values(), classZones.values());

            for (WorldObject obj : World.getVisibleObjects()) {
                if (obj.isCreature()) {
                    obj.asCreature().revalidateZone(true);
                }
            }
        } finally {
            replacedZones.clear();
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        WorldPartition.assertOwner();
        NamedNodeMap attrs;
        Node attribute;
        String zoneName;
        int[][] coords;
        int zoneId;
        int minZ;
        int maxZ;
        String zoneType;
        String zoneShape;
        final List<int[]> rs = new ArrayList<>();
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                attrs = n.getAttributes();
                attribute = attrs.getNamedItem("enabled");
                if ((attribute != null) && !Boolean.parseBoolean(attribute.getNodeValue())) {
                    continue;
                }

                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("zone".equalsIgnoreCase(d.getNodeName())) {
                        attrs = d.getAttributes();
                        attribute = attrs.getNamedItem("type");
                        if (attribute != null) {
                            zoneType = attribute.getNodeValue();
                        } else {
                            log.warn("ZoneData: Missing type for zone in file: {}", file.getName());
                            continue;
                        }

                        attribute = attrs.getNamedItem("name");
                        if (attribute != null) {
                            zoneName = attribute.getNodeValue();
                        } else {
                            zoneName = null;
                        }

                        attribute = attrs.getNamedItem("id");
                        if (attribute != null) {
                            zoneId = Integer.parseInt(attribute.getNodeValue());
                        } else {
                            zoneId = zoneType.equalsIgnoreCase("NpcSpawnTerritory")
                                    ? 0
                                    : dynamicIds.next(zoneType, zoneName);
                        }

                        // Check zone name for NpcSpawnTerritory. Must exist and to be unique.
                        if (zoneType.equalsIgnoreCase("NpcSpawnTerritory")) {
                            if (zoneName == null) {
                                log.warn(
                                        "ZoneData: Missing name for NpcSpawnTerritory in file: {}, skipping zone",
                                        file.getName());
                                continue;
                            } else if (spawnTerritories.containsKey(zoneName)) {
                                log.warn(
                                        "ZoneData: Name {} already used for another zone, check file: {}. Skipping"
                                                + " zone",
                                        zoneName,
                                        file.getName());
                                continue;
                            }
                        }

                        minZ = parseInteger(attrs, "minZ");
                        maxZ = parseInteger(attrs, "maxZ");
                        zoneType = parseString(attrs, "type");
                        zoneShape = parseString(attrs, "shape");

                        // Get the zone shape from xml.
                        ZoneForm zoneForm = null;
                        try {
                            for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                                if ("node".equalsIgnoreCase(cd.getNodeName())) {
                                    attrs = cd.getAttributes();
                                    final int[] point = new int[2];
                                    point[0] = parseInteger(attrs, "X");
                                    point[1] = parseInteger(attrs, "Y");
                                    rs.add(point);
                                }
                            }

                            coords = rs.toArray(new int[0][2]);
                            rs.clear();

                            if ((coords == null) || (coords.length == 0)) {
                                log.warn("ZoneData: missing data for zone: {} XML file: {}", zoneId, file.getName());
                                continue;
                            }

                            // Create this zone. Parsing for cuboids is a bit different than for other polygons cuboids
                            // need exactly 2 points to be defined.
                            // Other polygons need at least 3 (one per vertex).
                            if (zoneShape.equalsIgnoreCase("Cuboid")) {
                                if (coords.length == 2) {
                                    zoneForm = new ZoneCuboid(
                                            coords[0][0], coords[1][0], coords[0][1], coords[1][1], minZ, maxZ);
                                } else {
                                    log.warn(
                                            "ZoneData: Missing cuboid vertex data for zone: {} in file: {}",
                                            zoneId,
                                            file.getName());
                                    continue;
                                }
                            } else if (zoneShape.equalsIgnoreCase("NPoly")) {
                                // nPoly needs to have at least 3 vertices.
                                if (coords.length > 2) {
                                    final int[] aX = new int[coords.length];
                                    final int[] aY = new int[coords.length];
                                    for (int i = 0; i < coords.length; i++) {
                                        aX[i] = coords[i][0];
                                        aY[i] = coords[i][1];
                                    }

                                    zoneForm = new ZoneNPoly(aX, aY, minZ, maxZ);
                                } else {
                                    log.warn("ZoneData: Bad data for zone: {} in file: {}", zoneId, file.getName());
                                    continue;
                                }
                            } else if (zoneShape.equalsIgnoreCase("Cylinder")) {
                                // A Cylinder zone requires a center point.
                                // at x,y and a radius.
                                attrs = d.getAttributes();
                                final int zoneRad = Integer.parseInt(
                                        attrs.getNamedItem("rad").getNodeValue());
                                if ((coords.length == 1) && (zoneRad > 0)) {
                                    zoneForm = new ZoneCylinder(coords[0][0], coords[0][1], minZ, maxZ, zoneRad);
                                } else {
                                    log.warn("ZoneData: Bad data for zone: {} in file: {}", zoneId, file.getName());
                                    continue;
                                }
                            } else {
                                log.warn(
                                        "ZoneData: Unknown shape: \"{}\"  for zone: {} in file: {}",
                                        zoneShape,
                                        zoneId,
                                        file.getName());
                                continue;
                            }
                        } catch (Exception e) {
                            log.warn("ZoneData: Failed to load zone {} coordinates: {}", zoneId, e.getMessage(), e);
                        }

                        // No further parameters needed, if NpcSpawnTerritory is loading.
                        if (zoneType.equalsIgnoreCase("NpcSpawnTerritory")) {
                            spawnTerritories.put(zoneName, new NpcSpawnTerritory(zoneName, zoneForm));
                            continue;
                        }

                        // Create the zone.
                        Class<?> newZone = null;
                        Constructor<?> zoneConstructor = null;
                        ZoneType temp;
                        try {
                            newZone = Class.forName("app.l2nx.highfive.entity.zone.type." + zoneType);
                            zoneConstructor = newZone.getConstructor(int.class);
                            temp = (ZoneType) zoneConstructor.newInstance(zoneId);
                            temp.setZone(zoneForm);
                        } catch (Exception e) {
                            log.warn("ZoneData: No such zone type: {} in file: {}", zoneType, file.getName());
                            continue;
                        }

                        // Check for additional parameters.
                        for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                            if ("stat".equalsIgnoreCase(cd.getNodeName())) {
                                attrs = cd.getAttributes();
                                final String name = attrs.getNamedItem("name").getNodeValue();
                                final String val = attrs.getNamedItem("val").getNodeValue();
                                temp.setParameter(name, val);
                            } else if ("spawn".equalsIgnoreCase(cd.getNodeName()) && (temp instanceof ZoneRespawn)) {
                                attrs = cd.getAttributes();
                                final int spawnX =
                                        Integer.parseInt(attrs.getNamedItem("X").getNodeValue());
                                final int spawnY =
                                        Integer.parseInt(attrs.getNamedItem("Y").getNodeValue());
                                final int spawnZ =
                                        Integer.parseInt(attrs.getNamedItem("Z").getNodeValue());
                                final Node val = attrs.getNamedItem("type");
                                ((ZoneRespawn) temp)
                                        .parseLoc(spawnX, spawnY, spawnZ, val == null ? null : val.getNodeValue());
                            } else if ("race".equalsIgnoreCase(cd.getNodeName()) && (temp instanceof RespawnZone)) {
                                attrs = cd.getAttributes();
                                final String race = attrs.getNamedItem("name").getNodeValue();
                                final String point = attrs.getNamedItem("point").getNodeValue();
                                ((RespawnZone) temp).addRaceRespawnPoint(race, point);
                            }
                        }

                        if (checkId(zoneId)) {
                            log.info(
                                    "Caution: Zone ({}) from file: {} overrides previous definition.",
                                    zoneId,
                                    file.getName());
                        }

                        if ((zoneName != null) && !zoneName.isEmpty()) {
                            temp.setName(zoneName);
                        }

                        restoreSettings(temp, replacedZones);
                        takeOverRuntimeState(temp, replacedZones);

                        addZone(zoneId, temp);

                        // Register the zone into any world region it
                        // intersects with...
                        // currently 11136 test for each zone :>
                        for (int x = 0; x < zoneRegions.length; x++) {
                            for (int y = 0; y < zoneRegions[x].length; y++) {
                                final int ax = (x - OFFSET_X) << SHIFT_BY;
                                final int bx = ((x + 1) - OFFSET_X) << SHIFT_BY;
                                final int ay = (y - OFFSET_Y) << SHIFT_BY;
                                final int by = ((y + 1) - OFFSET_Y) << SHIFT_BY;
                                if (zoneForm.intersectsRectangle(ax, bx, ay, by)) {
                                    zoneRegions[x][y].addZone(temp);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void load() {
        WorldPartition.assertOwner();
        dynamicIds.startLoad();
        classZones.clear();
        for (Class<? extends ZoneType> type : List.of(
                ArenaZone.class,
                BossZone.class,
                CastleZone.class,
                ClanHallZone.class,
                ConditionZone.class,
                DamageZone.class,
                DerbyTrackZone.class,
                EffectZone.class,
                FishingZone.class,
                FlagPvPZone.class,
                FortZone.class,
                HqZone.class,
                JailZone.class,
                LandingZone.class,
                MotherTreeZone.class,
                NoLandingZone.class,
                NoRestartZone.class,
                NoStoreZone.class,
                NoSummonFriendZone.class,
                OlympiadStadiumZone.class,
                PeaceZone.class,
                ResidenceHallTeleportZone.class,
                ResidenceTeleportZone.class,
                ResidenceZone.class,
                RespawnZone.class,
                ScriptZone.class,
                SiegableHallZone.class,
                SiegeZone.class,
                SwampZone.class,
                TownZone.class,
                WaterZone.class)) {
            classZones.put(type, new Int2ObjectLinkedOpenHashMap<>());
        }

        spawnTerritories.clear();
        parseDatapackDirectory("data/zones", false);
        indexResidences(classZones.values(), residenceZones);
        log.info("Loaded {} zone classes and {} zones.", classZones.size(), getSize());
        final OptionalInt maxId = classZones.values().stream()
                .flatMapToInt(map -> map.keySet().intStream())
                .filter(value -> value <= DynamicZoneIds.LAST_STATIC_ID)
                .max();
        log.info("Last static id {}.", maxId.getAsInt());
    }

    static void indexResidences(
            Collection<Int2ObjectMap<ZoneType>> registry,
            Map<Class<? extends ZoneType>, Int2ObjectMap<List<ZoneType>>> residenceZones) {
        residenceZones.clear();
        for (Int2ObjectMap<ZoneType> zones : registry) {
            for (ZoneType zone : zones.values()) {
                final int residenceId = switch (zone) {
                    case ResidenceZone residence -> residence.getResidenceId();
                    case ResidenceTeleportZone teleport -> teleport.getResidenceId();
                    case SiegeZone siege -> siege.getSiegeObjectId();
                    default -> 0;
                };
                if (residenceId > 0) {
                    residenceZones
                            .computeIfAbsent(zone.getClass(), _ -> new Int2ObjectLinkedOpenHashMap<>())
                            .computeIfAbsent(residenceId, _ -> new ArrayList<>())
                            .add(zone);
                }
            }
        }
    }

    /**
     * Gets the size.
     * @return the size
     */
    public int getSize() {
        WorldPartition.assertOwner();
        int i = 0;
        for (Int2ObjectMap<ZoneType> map : classZones.values()) {
            i += map.size();
        }

        return i;
    }

    /** Matches by id because names repeat (olympiad stadiums); a changed name under that id keeps fresh settings. */
    static void restoreSettings(ZoneType zone, Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced) {
        final ZoneType previous = previous(zone, replaced);
        if ((previous != null) && zone.continues(previous) && (zone.getSettings() != null)) {
            zone.setSettings(previous.getSettings());
        }
    }

    /**
     * Moves what holders set on the replaced zone of this type and id, whatever its name: script listeners, the
     * creatures inside and the instance id (olympiad stadium).
     */
    static void takeOverRuntimeState(ZoneType zone, Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced) {
        final ZoneType previous = previous(zone, replaced);
        if (previous == null) {
            return;
        }

        previous.moveListenersTo(zone);
        previous.moveCharactersTo(zone);
        zone.setInstanceId(previous.getInstanceId());
    }

    /**
     * Creatures still in a replaced zone that no new zone took over leave it, and creatures a new zone took over
     * leave it when its new shape no longer holds them; the revalidation after the reload enters the rest.
     */
    static void settleCharactersInside(
            Collection<Map<Integer, ZoneType>> replaced, Collection<Int2ObjectMap<ZoneType>> registry) {
        for (Map<Integer, ZoneType> ofType : replaced) {
            for (ZoneType gone : ofType.values()) {
                for (Creature creature : gone.getCharactersInside()) {
                    gone.removeCharacter(creature);
                }
            }
        }

        for (Int2ObjectMap<ZoneType> zones : registry) {
            for (ZoneType zone : zones.values()) {
                for (Creature creature : zone.getCharactersInside()) {
                    zone.revalidateInZone(creature);
                }
            }
        }
    }

    private static ZoneType previous(ZoneType zone, Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced) {
        final Map<Integer, ZoneType> ofType = replaced.get(zone.getClass());
        return ofType == null ? null : ofType.get(zone.getId());
    }

    /** Keyed by type as well as id: ids repeat across zone types. */
    static void rememberReplaced(ZoneType zone, Map<Class<? extends ZoneType>, Map<Integer, ZoneType>> replaced) {
        replaced.computeIfAbsent(zone.getClass(), _ -> new HashMap<>()).put(zone.getId(), zone);
    }

    /**
     * Check id.
     * @param id the id
     * @return true, if successful
     */
    private boolean checkId(int id) {
        for (Int2ObjectMap<ZoneType> map : classZones.values()) {
            if (map.containsKey(id)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Add new zone.
     * @param <T> the generic type
     * @param id the id
     * @param zone the zone
     */
    private void addZone(int id, ZoneType zone) {
        classZones
                .computeIfAbsent(zone.getClass(), _ -> new Int2ObjectLinkedOpenHashMap<>())
                .put(id, zone);
    }

    /**
     * Return all zones by class type.
     * @param <T> the generic type
     * @param zoneType Zone class
     * @return Collection of zones
     */
    @SuppressWarnings("unchecked")
    public <T extends ZoneType> Collection<T> getAllZones(Class<T> zoneType) {
        WorldPartition.assertOwner();
        return List.copyOf((Collection<T>) classZones.get(zoneType).values());
    }

    /**
     * Get zone by ID.
     * @param id the id
     * @return the zone by id
     * @see #getZoneById(int, Class)
     */
    public ZoneType getZoneById(int id) {
        WorldPartition.assertOwner();
        for (Int2ObjectMap<ZoneType> map : classZones.values()) {
            final ZoneType zone = map.get(id);
            if (zone != null) {
                return zone;
            }
        }

        return null;
    }

    /**
     * Get zone by name.
     * @param name the zone name
     * @return the zone by name
     */
    public ZoneType getZoneByName(String name) {
        WorldPartition.assertOwner();
        for (Int2ObjectMap<ZoneType> map : classZones.values()) {
            for (ZoneType zone : map.values()) {
                if ((zone.getName() != null) && zone.getName().equals(name)) {
                    return zone;
                }
            }
        }

        return null;
    }

    /**
     * Get zone by ID and zone class.
     * @param <T> the generic type
     * @param id the id
     * @param zoneType the zone type
     * @return zone
     */
    @SuppressWarnings("unchecked")
    public <T extends ZoneType> T getZoneById(int id, Class<T> zoneType) {
        WorldPartition.assertOwner();
        return (T) classZones.get(zoneType).get(id);
    }

    /**
     * The zone of a residence by id (siege object id for a {@link SiegeZone}), matched on the exact class; {@code null}
     * when it has none.
     */
    public <T extends ZoneType> T getZoneByResidenceId(int residenceId, Class<T> zoneType) {
        WorldPartition.assertOwner();
        final List<T> zones = getZonesByResidenceId(residenceId, zoneType);
        return zones.isEmpty() ? null : zones.getFirst();
    }

    /** Every zone of a residence matched on the exact class, in load order; empty when it has none. */
    @SuppressWarnings("unchecked")
    public <T extends ZoneType> List<T> getZonesByResidenceId(int residenceId, Class<T> zoneType) {
        WorldPartition.assertOwner();
        final Int2ObjectMap<List<ZoneType>> zones = residenceZones.get(zoneType);
        return zones == null ? List.of() : (List<T>) List.copyOf(zones.getOrDefault(residenceId, List.of()));
    }

    /**
     * Get zone by name.
     * @param <T> the generic type
     * @param name the zone name
     * @param zoneType the zone type
     * @return
     */
    @SuppressWarnings("unchecked")
    public <T extends ZoneType> T getZoneByName(String name, Class<T> zoneType) {
        WorldPartition.assertOwner();
        final Int2ObjectMap<ZoneType> zones = classZones.get(zoneType);
        if (zones != null) {
            for (ZoneType zone : zones.values()) {
                if ((zone.getName() != null) && zone.getName().equals(name)) {
                    return (T) zone;
                }
            }
        }

        return null;
    }

    /**
     * Returns all zones from where the object is located.
     * @param locational the locational
     * @return zones
     */
    public List<ZoneType> getZones(ILocational locational) {
        WorldPartition.assertOwner();
        return getZones(locational.getX(), locational.getY(), locational.getZ());
    }

    /**
     * Gets the zone.
     * @param <T> the generic type
     * @param locational the locational
     * @param type the type
     * @return zone from where the object is located by type
     */
    public <T extends ZoneType> T getZone(ILocational locational, Class<T> type) {
        WorldPartition.assertOwner();
        if (locational == null) {
            return null;
        }

        return getZone(locational.getX(), locational.getY(), locational.getZ(), type);
    }

    /**
     * Returns all zones from given coordinates (plane).
     * @param x the x
     * @param y the y
     * @return zones
     */
    public List<ZoneType> getZones(int x, int y) {
        WorldPartition.assertOwner();
        final ZoneRegion region = getRegion(x, y);
        if (region == null) {
            return Collections.emptyList();
        }

        final List<ZoneType> result = new ArrayList<>();
        region.collectZones(x, y, result);
        return result;
    }

    /**
     * Returns all zones from given coordinates.
     * @param x the x
     * @param y the y
     * @param z the z
     * @return zones
     */
    public List<ZoneType> getZones(int x, int y, int z) {
        WorldPartition.assertOwner();
        final ZoneRegion region = getRegion(x, y);
        if (region == null) {
            return Collections.emptyList();
        }

        final List<ZoneType> result = new ArrayList<>();
        region.collectZones(x, y, z, result);
        return result;
    }

    /**
     * Gets the zone.
     * @param <T> the generic type
     * @param x the x
     * @param y the y
     * @param z the z
     * @param type the type
     * @return zone from given coordinates
     */
    public <T extends ZoneType> T getZone(int x, int y, int z, Class<T> type) {
        WorldPartition.assertOwner();
        final ZoneRegion region = getRegion(x, y);
        if (region == null) {
            return null;
        }

        return region.getZone(x, y, z, type);
    }

    /**
     * Addition of new spawn territory, if not already exists.
     * @param name name of territory to search.
     * @param zone NpcSpawnTerritory zone of territory.
     */
    public void addSpawnTerritory(String name, NpcSpawnTerritory zone) {
        WorldPartition.assertOwner();
        spawnTerritories.putIfAbsent(name, zone);
    }

    /** Lets a spawn data reload re-declare the banned parts without duplicating them. */
    public void clearBannedTerritories() {
        WorldPartition.assertOwner();
        for (NpcSpawnTerritory territory : spawnTerritories.values()) {
            territory.clearBannedTerritories();
        }
    }

    /**
     * Check if spawn territory exists.
     * @param name name of territory to search.
     * @return true, if spawn territory exists.
     */
    public boolean spawnTerritoryExists(String name) {
        WorldPartition.assertOwner();
        return spawnTerritories.containsKey(name);
    }

    /**
     * Get spawm territory by name
     * @param name name of territory to search
     * @return link to zone form
     */
    public NpcSpawnTerritory getSpawnTerritory(String name) {
        WorldPartition.assertOwner();
        return spawnTerritories.get(name);
    }

    /**
     * Returns all spawm territories from where the object is located
     * @param object
     * @return zones
     */
    public List<NpcSpawnTerritory> getSpawnTerritories(WorldObject object) {
        WorldPartition.assertOwner();
        final List<NpcSpawnTerritory> temp = new ArrayList<>();
        for (NpcSpawnTerritory territory : spawnTerritories.values()) {
            if (territory.isInsideZone(object.getX(), object.getY(), object.getZ())) {
                temp.add(territory);
            }
        }

        return temp;
    }

    /**
     * Gets the arena.
     * @param creature the creature
     * @return the arena
     */
    public ArenaZone getArena(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return null;
        }

        for (ZoneType temp : getInstance().getZones(creature.getX(), creature.getY(), creature.getZ())) {
            if ((temp instanceof ArenaZone) && temp.isCharacterInZone(creature)) {
                return (ArenaZone) temp;
            }
        }

        return null;
    }

    /**
     * Gets the olympiad stadium.
     * @param creature the creature
     * @return the olympiad stadium
     */
    public OlympiadStadiumZone getOlympiadStadium(Creature creature) {
        WorldPartition.assertOwner();
        if (creature == null) {
            return null;
        }

        for (ZoneType zone : getInstance().getZones(creature.getX(), creature.getY(), creature.getZ())) {
            if ((zone instanceof OlympiadStadiumZone) && zone.isCharacterInZone(creature)) {
                return (OlympiadStadiumZone) zone;
            }
        }

        return null;
    }

    /**
     * For testing purposes only.
     * @param <T> the generic type
     * @param obj the obj
     * @param type the type
     * @return the closest zone
     */
    @SuppressWarnings("unchecked")
    public <T extends ZoneType> T getClosestZone(WorldObject obj, Class<T> type) {
        WorldPartition.assertOwner();
        T zone = getZone(obj, type);
        if (zone == null) {
            double closestdis = Double.MAX_VALUE;
            for (ZoneType candidate : classZones.get(type).values()) {
                final T temp = (T) candidate;
                final double distance = temp.getDistanceToZone(obj);
                if (distance < closestdis) {
                    closestdis = distance;
                    zone = temp;
                }
            }
        }

        return zone;
    }

    public void addDebugItem(Item item) {
        WorldPartition.assertOwner();
        if (debugItems == null) {
            debugItems = new ArrayList<>();
        }

        debugItems.add(item);
    }

    /**
     * Remove all debug items from l2world.
     */
    public void clearDebugItems() {
        WorldPartition.assertOwner();
        if (debugItems != null) {
            for (Item item : debugItems) {
                if (item != null) {
                    item.decayMe();
                }
            }

            debugItems.clear();
        }
    }

    public ZoneRegion getRegion(int x, int y) {
        WorldPartition.assertOwner();
        try {
            return zoneRegions[(x >> SHIFT_BY) + OFFSET_X][(y >> SHIFT_BY) + OFFSET_Y];
        } catch (ArrayIndexOutOfBoundsException e) {
            // LOGGER.warning(getClass().getSimpleName() + ": Incorrect zone region X: " + ((x >> SHIFT_BY) + OFFSET_X)
            // + " Y: " + ((y >> SHIFT_BY) + OFFSET_Y) + " for coordinates x: " + x + " y: " + y);
            return null;
        }
    }

    public ZoneRegion getRegion(ILocational point) {
        WorldPartition.assertOwner();
        return getRegion(point.getX(), point.getY());
    }

    /**
     * Gets the single instance of ZoneManager.
     * @return single instance of ZoneManager
     */
    public static ZoneManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ZoneManager INSTANCE = new ZoneManager();
    }

    /**
     * Ids for zones the datapack gives none, keyed by type, name and order among same-named copies (olympiad arena
     * instances), so a reload keeps them even when zones are added; olympiad tasks and listeners hold them.
     */
    static final class DynamicZoneIds {
        static final int LAST_STATIC_ID = 300000;

        private record Key(String type, String name, int namesake) {}

        private final Map<Key, Integer> ids = new HashMap<>();
        private final Map<Key, Integer> namesakes = new HashMap<>();
        private int lastId = LAST_STATIC_ID;

        void startLoad() {
            namesakes.clear();
        }

        int next(String type, String name) {
            final Key sameZones = new Key(type, name, 0);
            final int namesake = namesakes.merge(sameZones, 1, Integer::sum);
            return ids.computeIfAbsent(new Key(type, name, namesake), _ -> ++lastId);
        }
    }
}
