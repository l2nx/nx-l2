/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.SpawnGroupTable;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.DayNightSpawnManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.util.MapUtil;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * This class handles following admin commands: - show_spawns = shows menu - spawn_index lvl = shows menu for monsters with respective level - spawn_monster id = spawns monster id on target
 * @version $Revision: 1.2.2.5.2.5 $ $Date: 2005/04/11 10:06:06 $
 */
@Slf4j
public class AdminSpawn implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {
        "admin_show_spawns",
        "admin_spawnat",
        "admin_spawn",
        "admin_spawn_monster",
        "admin_spawn_index",
        "admin_spawn_misc",
        "admin_spawnmisc",
        "admin_npc_index",
        "admin_spawn_once",
        "admin_show_npcs",
        "admin_spawnnight",
        "admin_spawnday",
        "admin_instance_spawns",
        "admin_list_spawns",
        "admin_list_positions",
        "admin_list_pools",
        "admin_spawn_debug_menu",
        "admin_spawn_debug_print",
        "admin_spawn_debug_print_menu",
        "admin_topspawncount",
        "admin_top_spawn_count",
        "admin_circlespawn"
    };

    /** The whole count is spawned in one pass of the world loop. */
    private static final int MOST_AT_ONCE = 50;

    @Override
    public boolean onCommand(String command, Player activeChar) {
        // These take no argument: with one they do nothing.
        switch (command) {
            case "admin_show_spawns" -> AdminHtml.showAdminHtml(activeChar, "spawns.htm");
            case "admin_show_npcs" -> AdminHtml.showAdminHtml(activeChar, "npcs.htm");
            case "admin_list_pools" -> listPools(activeChar);
            case "admin_spawn_debug_menu" -> AdminHtml.showAdminHtml(activeChar, "spawns_debug.htm");
            case "admin_spawn_misc", "admin_spawnmisc" -> spawnMiscRoom(activeChar);
            default -> onCommandWithArguments(command, activeChar);
        }

        return true;
    }

    private void onCommandWithArguments(String command, Player activeChar) {
        final StringTokenizer arguments = new StringTokenizer(command, " ");
        final String name = arguments.nextToken();
        switch (name) {
            case "admin_spawn_debug_print", "admin_spawn_debug_print_menu" ->
                printTargetSpawn(activeChar, arguments, command.contains("_menu"));
            case "admin_spawn_index" -> showMonstersOfLevel(activeChar, arguments);
            case "admin_npc_index" -> showNpcsOfLetter(activeChar, arguments);
            case "admin_instance_spawns" -> showInstanceSpawns(activeChar, arguments);
            case "admin_spawnday" -> DayNightSpawnManager.getInstance().spawnDayCreatures();
            case "admin_spawnnight" -> DayNightSpawnManager.getInstance().spawnNightCreatures();
            case "admin_spawnat" -> spawnAt(activeChar, arguments);
            case "admin_spawn", "admin_spawn_monster", "admin_spawn_once" ->
                spawnByIdOrName(activeChar, command, arguments, !name.equals("admin_spawn_once"));
            case "admin_list_spawns", "admin_list_positions" ->
                listSpawns(activeChar, command.split(" +"), name.equals("admin_list_positions"));
            case "admin_topspawncount", "admin_top_spawn_count" -> showTopSpawnCount(activeChar, arguments);
            case "admin_circlespawn" -> spawnCircle(activeChar, arguments);
        }
    }

    private static int nextIntOr(int missing, StringTokenizer arguments) {
        return arguments.hasMoreTokens() ? Integer.parseInt(arguments.nextToken()) : missing;
    }

    private void printTargetSpawn(Player activeChar, StringTokenizer arguments, boolean fromMenu) {
        final WorldObject target = activeChar.getTarget();
        if (!(target instanceof Npc)) {
            activeChar.tell(MessageKey.INVALID_TARGET);
            return;
        }

        try {
            printSpawn(target.asNpc(), Integer.parseInt(arguments.nextToken()));
            if (fromMenu) {
                AdminHtml.showAdminHtml(activeChar, "spawns_debug.htm");
            }
        } catch (Exception _) {
            // Silent on purpose: no format number, or an NPC without a spawn.
        }
    }

    private void showMonstersOfLevel(Player activeChar, StringTokenizer arguments) {
        try {
            final int level = Integer.parseInt(arguments.nextToken());
            showMonsters(activeChar, level, nextIntOr(0, arguments));
        } catch (Exception _) {
            AdminHtml.showAdminHtml(activeChar, "spawns.htm");
        }
    }

    private void showNpcsOfLetter(Player activeChar, StringTokenizer arguments) {
        try {
            final String letter = arguments.nextToken();
            showNpcs(activeChar, letter, nextIntOr(0, arguments));
        } catch (Exception _) {
            AdminHtml.showAdminHtml(activeChar, "npcs.htm");
        }
    }

    private void showInstanceSpawns(Player activeChar, StringTokenizer arguments) {
        try {
            final int instanceId = Integer.parseInt(arguments.nextToken());
            if (instanceId < 300000) {
                activeChar.sendSysMessage("Invalid instance number.");
                return;
            }

            final Instance instance = InstanceManager.getInstance().getInstance(instanceId);
            if (instance == null) {
                activeChar.sendSysMessage("Cannot find instance " + instanceId);
                return;
            }

            activeChar.showHtml(new HtmlDialog(instanceSpawnsPage(instanceId, instance)));
        } catch (Exception _) {
            activeChar.sendSysMessage("Usage //instance_spawns <instance_number>");
        }
    }

    private static String instanceSpawnsPage(int instanceId, Instance instance) {
        final StringBuilder html = new StringBuilder(1500);
        html.append("<html><table width=\"100%\"><tr><td width=45><button value=\"Main\" action=\"bypass admin_admin\""
                + " width=45 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td"
                + " width=180><center><font color=\"LEVEL\">Spawns for "
                + instanceId
                + "</font></td><td width=45><button value=\"Back\" action=\"bypass -h admin_current_player\""
                + " width=45 height=21 back=\"L2UI_ct1.button_df\""
                + " fore=\"L2UI_ct1.button_df\"></td></tr></table><br><table width=\"100%\"><tr><td"
                + " width=200>NpcName</td><td width=70>Action</td></tr>");
        int counter = 0;
        int skipped = 0;
        for (Npc npc : instance.getNpcs()) {
            if (npc.isDead()) {
                continue;
            }

            // Only 50 because of client html limitation.
            if (counter < 50) {
                html.append("<tr><td>" + npc.getName() + "</td><td><a action=\"bypass -h admin_move_to " + npc.getX()
                        + " " + npc.getY() + " " + npc.getZ() + "\">Go</a></td></tr>");
                counter++;
            } else {
                skipped++;
            }
        }

        html.append("<tr><td>Skipped:</td><td>" + skipped + "</td></tr></table></body></html>");
        return html.toString();
    }

    private void spawnMiscRoom(Player activeChar) {
        log.info("{} is spawning GM misc room...", activeChar);
        activeChar.sendSysMessage(
                "WARNING: There are several known issues regarding this feature. Spawning all NPCs during runtime is"
                        + " STRONGLY NOT RECOMMENDED for live servers, just for developing environments.");

        final int npcCount = 100000;
        final int startX = -128670;
        final int startY = -230115;
        final int spawnZ = -15536;
        final int endX = -100432;
        final int distance = 200;

        int currentX = startX;
        int currentY = startY;
        for (int i = 1; i <= npcCount; i++) {
            final NpcTemplate template = NpcData.getInstance().getTemplate(i);
            if ((template == null)
                    || (template.getId() != template.getDisplayId())
                    || template.isType("GrandBoss")
                    // The death of a second one would count for the boss in the world.
                    || RaidBossSpawnManager.getInstance().isDefined(i)
                    || template.isFakePlayer()) {
                continue;
            }

            final Location place = new Location(currentX, currentY, spawnZ);
            MassWork.run(Kind.CROWD, () -> spawnForShow(template, place));
            currentX += distance;

            if (currentX > endX) {
                currentX = startX;
                currentY -= distance;
            }
        }

        activeChar.teleToLocation(new Location(currentX, currentY, spawnZ));
        MassWork.run(
                Kind.CROWD,
                () -> log.info(
                        "{} spawned all NPCs at GM misc room.{}WARNING: There are several known issues regarding this"
                                + " feature. Spawning all NPCs during runtime is STRONGLY NOT RECOMMENDED for live"
                                + " servers, just for developing environments.",
                        activeChar,
                        System.lineSeparator()));
    }

    private static void spawnForShow(NpcTemplate template, Location place) {
        try {
            final Spawn spawn = new Spawn(template);
            spawn.setXYZ(place);
            spawn.setAmount(1);
            spawn.setHeading(0);
            spawn.setRespawnDelay(60);
            if (!bring(spawn)) {
                return;
            }

            spawn.stopRespawn();

            final Npc npc = spawn.getLastSpawn();
            npc.setImmobilized(true);
            npc.disableCoreAI(true);
            npc.broadcastInfo();

            if (npc.isMonster()) {
                final Monster monster = npc.asMonster();
                if (monster.hasMinions()) {
                    monster.getMinionList().getSpawnedMinions().forEach(Monster::decayMe);
                }
            }
        } catch (Exception _) {
            // Some templates cannot be spawned by themselves: their place in the room stays empty.
        }
    }

    /**
     * A raid boss comes once, whatever respawn its spawn has.
     * @return {@code false} when nobody came, as for the template of a pet, a decoy or a trap; the spawn is not in the table then
     */
    private static boolean bring(Spawn spawn) {
        spawn.init();
        if (spawn.getLastSpawn() == null) {
            return false;
        }

        if (spawn.getTemplate().isType("RaidBoss")) {
            spawn.stopRespawn();
            // The NPC info windows promise a respawn by the delay alone.
            spawn.setRespawnDelay(0);
        }

        SpawnTable.getInstance().addSpawn(spawn);
        return true;
    }

    private static boolean refusesCount(Player activeChar, long count) {
        if ((count >= 1) && (count <= MOST_AT_ONCE)) {
            return false;
        }

        activeChar.sendSysMessage("The count must be from 1 to " + MOST_AT_ONCE + ".");
        return true;
    }

    private static boolean refusesRaidBoss(Player activeChar, NpcTemplate template, int count) {
        // TODO: check GrandBossManager too when a game master spawns a GrandBoss
        if (RaidBossSpawnManager.getInstance().isDefined(template.getId())) {
            activeChar.sendSysMessage("You cannot spawn another instance of " + template.getName() + ".");
            return true;
        }

        if (template.isType("RaidBoss") && (count > 1)) {
            activeChar.sendSysMessage("There can be only one " + template.getName() + ": the count must be 1.");
            return true;
        }

        return false;
    }

    private void spawnAt(Player activeChar, StringTokenizer arguments) {
        try {
            final int id = Integer.parseInt(arguments.nextToken());
            final int x = Integer.parseInt(arguments.nextToken());
            final int y = Integer.parseInt(arguments.nextToken());
            final int z = Integer.parseInt(arguments.nextToken());
            spawnMonster(activeChar, id, x, y, z, nextIntOr(activeChar.getHeading(), arguments));
        } catch (Exception _) {
            AdminHtml.showAdminHtml(activeChar, "spawns.htm");
        }
    }

    private void spawnByIdOrName(Player activeChar, String command, StringTokenizer arguments, boolean permanent) {
        try {
            final String idOrName = arguments.nextToken();
            NpcTemplate template = findTemplate(idOrName);
            if (!StringUtils.isNumeric(idOrName)) {
                final String[] params = command.split(" +");
                int lastWordOfName = 1;

                // The longest run of words that is a name wins: what follows it are the numbers.
                final StringBuilder name = new StringBuilder();
                for (int i = 1; i < params.length; i++) {
                    name.append(params[i]).append(' ');
                    final NpcTemplate found = NpcData.getInstance()
                            .getTemplateByName(name.toString().trim());
                    if (found != null) {
                        template = found;
                        lastWordOfName = i;
                    }
                }

                for (int i = 1; i < lastWordOfName; i++) {
                    arguments.nextToken();
                }
            }

            final long mobCount = arguments.hasMoreTokens() ? Long.parseLong(arguments.nextToken()) : 1;
            final int respawnTime = nextIntOr(60, arguments);
            if (refusesCount(activeChar, mobCount)) {
                return;
            }

            spawnMonster(activeChar, template, respawnTime, (int) mobCount, permanent);
        } catch (Exception _) {
            AdminHtml.showAdminHtml(activeChar, "spawns.htm");
        }
    }

    private void listSpawns(Player activeChar, String[] params, boolean showPosition) {
        // The last word is a teleport index only when a search parameter precedes it.
        final String lastWord = params[params.length - 1];
        final boolean hasTeleportIndex = (params.length > 2) && StringUtils.isNumeric(lastWord);
        final int searchEnd = hasTeleportIndex ? (params.length - 1) : params.length;
        final String search =
                String.join(" ", Arrays.copyOfRange(params, 1, searchEnd)).trim();
        final int teleportIndex = hasTeleportIndex ? NumberUtils.toInt(lastWord, -1) : -1;
        findNpcs(activeChar, findNpcId(search), teleportIndex, showPosition);
    }

    private static int findNpcId(String idOrName) {
        if (StringUtils.isNumeric(idOrName)) {
            return NumberUtils.toInt(idOrName, 0);
        }

        final NpcTemplate template = NpcData.getInstance().getTemplateByName(idOrName);
        return template == null ? 0 : template.getId();
    }

    private void showTopSpawnCount(Player activeChar, StringTokenizer arguments) {
        final int count = arguments.hasMoreTokens() ? NumberUtils.toInt(arguments.nextToken(), 0) : 5;
        if (count < 1) {
            activeChar.sendSysMessage("Usage: //topspawncount [count]");
            return;
        }

        activeChar.sendSysMessage("Top " + count + " spawn count.");
        MapUtil.sortByValue(World.npcCounts(), true).entrySet().stream()
                .limit(count)
                .forEach(entry -> activeChar.sendSysMessage(
                        NpcData.getInstance().getTemplate(entry.getKey()).getName() + " (" + entry.getKey() + "): "
                                + entry.getValue()));
    }

    private void spawnCircle(Player activeChar, StringTokenizer arguments) {
        try {
            final String npcId = arguments.nextToken();
            final long count = Long.parseLong(arguments.nextToken());
            final int radius = Integer.parseInt(arguments.nextToken());
            final int respawn = nextIntOr(60, arguments);
            final boolean permanent = !arguments.hasMoreTokens() || Boolean.parseBoolean(arguments.nextToken());
            if (refusesCount(activeChar, count)) {
                return;
            }

            final NpcTemplate template = findTemplate(npcId);
            if (template == null) {
                activeChar.sendMessage("NPC not found.");
                return;
            }

            if (refusesRaidBoss(activeChar, template, (int) count)) {
                return;
            }

            for (int i = 0; i < count; i++) {
                final double angle = (2 * Math.PI * i) / count;
                final int x = activeChar.getX() + (int) (radius * Math.cos(angle));
                final int y = activeChar.getY() + (int) (radius * Math.sin(angle));

                final Spawn spawn = new Spawn(template);
                spawn.setXYZ(x, y, activeChar.getZ());
                spawn.setAmount(1);
                spawn.setHeading(activeChar.getHeading());
                spawn.setRespawnDelay(respawn);

                if (activeChar.isInInstance()) {
                    spawn.setInstanceId(activeChar.getInstanceId());
                }

                if (!bring(spawn)) {
                    activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
                    return;
                }

                if (!permanent || activeChar.isInInstance() || (respawn <= 0)) {
                    spawn.stopRespawn();
                }
            }

            activeChar.sendMessage("Spawn circle created: " + count + " " + template.getName());
        } catch (Exception _) {
            activeChar.sendMessage("Us: //circlespawn <npcId|name> <quantity> <radio> [respawn] [permanent]");
        }
    }

    private static NpcTemplate findTemplate(String idOrName) {
        return StringUtils.isNumeric(idOrName)
                ? NpcData.getInstance().getTemplate(Integer.parseInt(idOrName))
                : NpcData.getInstance().getTemplateByName(idOrName.replace('_', ' '));
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    private String getPoolInfo(Spawn spawn) {
        final SpawnGroup group = spawn.getGroup();
        if (group == null) {
            return "";
        }

        final SpawnGroupEntry entry = group.getEntryBySlot(spawn);
        final String liveMark = spawn.getLastSpawn() != null ? " HERE" : "";
        return " [pool " + group.getName()
                + (entry != null ? " " + entry.getAliveOrReserved() + "/" + entry.getTotal() : "") + liveMark + "]";
    }

    private void listPools(Player activeChar) {
        if (SpawnGroupTable.getInstance().getGroups().isEmpty()) {
            activeChar.sendSysMessage("There are no spawn groups.");
            return;
        }

        for (SpawnGroup group : SpawnGroupTable.getInstance().getGroups()) {
            activeChar.sendSysMessage(group.getName() + " [" + group.getSelection()
                    + (group.getMaximumNpc() > 0 ? " cap " + group.getMaximumNpc() : "") + "] alive "
                    + group.getAliveOrReserved());
            for (SpawnGroupEntry entry : group.getEntries()) {
                final List<Spawn> slots = entry.getSlots();
                final Spawn slot = slots.get(0);
                activeChar.sendSysMessage("- " + slot.getTemplate().getName() + " (" + slot.getId() + ") "
                        + entry.getAliveOrReserved() + "/" + entry.getTotal() + " in " + slots.size() + " territories");
            }
        }
    }

    private void findNpcs(Player activeChar, int npcId, int teleportIndex, boolean showposition) {
        int index = 0;
        for (Spawn spawn : SpawnTable.getInstance().getSpawns(npcId)) {
            index++;
            final Npc npc = spawn.getLastSpawn();
            if (teleportIndex > -1) {
                if (teleportIndex == index) {
                    if (showposition && (npc != null)) {
                        activeChar.teleToLocation(npc.getLocation(), true);
                    } else {
                        activeChar.teleToLocation(spawn.getLocation(), true);
                    }

                    activeChar.sendSysMessage("You have been teleported.");
                }
            } else if (showposition && (npc != null)) {
                activeChar.sendMessage(index + " - " + spawn.getTemplate().getName() + " (" + spawn + "): " + npc.getX()
                        + " " + npc.getY() + " " + npc.getZ() + getPoolInfo(spawn));
            } else {
                activeChar.sendMessage(index + " - " + spawn.getTemplate().getName() + " (" + spawn + "): "
                        + spawn.getX() + " " + spawn.getY() + " " + spawn.getZ() + getPoolInfo(spawn));
            }
        }

        if (index == 0) {
            final Npc npc = World.getNpc(npcId);
            if (npc != null) {
                activeChar.teleToLocation(
                        npc.getLocation(),
                        npc.getInstanceId(),
                        GameSettings.TELEPORT.get().spread());
                activeChar.sendMessage("The current spawn is not stored.");
            } else {
                activeChar.sendMessage("The specified teleport target does not exist.");
            }
        }
    }

    private void printSpawn(Npc target, int type) {
        final int i = target.getId();
        final int x = target.getSpawn().getX();
        final int y = target.getSpawn().getY();
        final int z = target.getSpawn().getZ();
        final int h = target.getSpawn().getHeading();
        switch (type) {
            default:
            case 0: {
                log.info("('',1,{},{},{},{},0,0,{},60,0,0),", i, x, y, z, h);
                break;
            }
            case 1: {
                log.info(
                        "<spawn npcId=\"{}\" x=\"{}\" y=\"{}\" z=\"{}\" heading=\"{}\" respawn=\"0\" />",
                        i,
                        x,
                        y,
                        z,
                        h);
                break;
            }
            case 2: {
                log.info("{ {}, {}, {}, {}, {} },", i, x, y, z, h);
                break;
            }
        }
    }

    private void spawnMonster(
            Player activeChar, NpcTemplate template, int respawnTime, int mobCount, boolean permanentValue) {
        WorldObject target = activeChar.getTarget();
        if (target == null) {
            target = activeChar;
        }

        if (!FakePlayersConfig.FAKE_PLAYERS_ENABLED && template.isFakePlayer()) {
            activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
            return;
        }

        try {
            final Spawn spawn = new Spawn(template);
            spawn.setXYZ(target);
            spawn.setAmount(mobCount);
            spawn.setHeading(activeChar.getHeading());
            spawn.setRespawnDelay(respawnTime);

            boolean permanent = permanentValue;
            if (activeChar.isInInstance()) {
                spawn.setInstanceId(activeChar.getInstanceId());
                permanent = false;
            } else {
                spawn.setInstanceId(0);
            }

            if (refusesRaidBoss(activeChar, template, mobCount)) {
                return;
            }

            if (!bring(spawn)) {
                activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
                return;
            }

            if (!permanent || (respawnTime <= 0)) {
                spawn.stopRespawn();
            }

            activeChar.sendSysMessage("Created " + template.getName() + " on " + target.getObjectId());
        } catch (Exception e) {
            activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        }
    }

    private void spawnMonster(Player activeChar, int id, int x, int y, int z, int h) {
        WorldObject target = activeChar.getTarget();
        if (target == null) {
            target = activeChar;
        }

        final NpcTemplate template1 = NpcData.getInstance().getTemplate(id);
        if (!FakePlayersConfig.FAKE_PLAYERS_ENABLED && template1.isFakePlayer()) {
            activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
            return;
        }

        try {
            if (refusesRaidBoss(activeChar, template1, 1)) {
                return;
            }

            final Spawn spawn = new Spawn(template1);
            spawn.setXYZ(x, y, z);
            spawn.setAmount(1);
            spawn.setHeading(h);
            spawn.setRespawnDelay(60);
            if (activeChar.isInInstance()) {
                spawn.setInstanceId(activeChar.getInstanceId());
            }

            if (!bring(spawn)) {
                activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
                return;
            }

            if (activeChar.isInInstance()) {
                spawn.stopRespawn();
            }

            spawn.getLastSpawn().broadcastInfo();
            activeChar.sendSysMessage("Created " + template1.getName() + " on " + target.getObjectId());
        } catch (Exception e) {
            activeChar.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        }
    }

    private void showMonsters(Player activeChar, int level, int from) {
        final List<NpcTemplate> mobs = NpcData.getInstance().getAllMonstersOfLevel(level);
        final int mobsCount = mobs.size();
        final StringBuilder tb = new StringBuilder(500 + (mobsCount * 80));
        tb.append("<html><title>Spawn Monster:</title><body><p> Level : " + level + "<br>Total NPCs : " + mobsCount
                + "<br>");

        int i = from;
        for (int j = 0; (i < mobsCount) && (j < 50); i++, j++) {
            tb.append("<a action=\"bypass -h admin_spawn_monster " + mobs.get(i).getId() + "\">"
                    + mobs.get(i).getName() + "</a><br1>");
        }

        if (i >= mobsCount) {
            tb.append("<br><center><button value=\"Back\" action=\"bypass -h admin_show_spawns\" width=40 height=15"
                    + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
        } else {
            tb.append("<br><center><button value=\"Next\" action=\"bypass -h admin_spawn_index " + level + " " + i
                    + "\" width=40 height=15 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"><button"
                    + " value=\"Back\" action=\"bypass -h admin_show_spawns\" width=40 height=15"
                    + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
        }

        activeChar.showHtml(new HtmlDialog(tb.toString()));
    }

    private void showNpcs(Player activeChar, String starting, int from) {
        final List<NpcTemplate> mobs = NpcData.getInstance().getAllNpcStartingWith(starting);
        final int mobsCount = mobs.size();
        final StringBuilder tb = new StringBuilder(500 + (mobsCount * 80));
        tb.append("<html><title>Spawn Monster:</title><body><p> There are " + mobsCount
                + " Npcs whose name starts with " + starting + ":<br>");

        int i = from;
        for (int j = 0; (i < mobsCount) && (j < 50); i++, j++) {
            tb.append("<a action=\"bypass -h admin_spawn_monster " + mobs.get(i).getId() + "\">"
                    + mobs.get(i).getName() + "</a><br1>");
        }

        if (i >= mobsCount) {
            tb.append("<br><center><button value=\"Back\" action=\"bypass -h admin_show_npcs\" width=40 height=15"
                    + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
        } else {
            tb.append("<br><center><button value=\"Next\" action=\"bypass -h admin_npc_index " + starting + " " + i
                    + "\" width=40 height=15 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"><button"
                    + " value=\"Back\" action=\"bypass -h admin_show_npcs\" width=40 height=15"
                    + " back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
        }

        activeChar.showHtml(new HtmlDialog(tb.toString()));
    }
}
