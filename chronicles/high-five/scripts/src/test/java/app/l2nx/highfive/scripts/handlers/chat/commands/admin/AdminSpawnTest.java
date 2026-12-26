/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.SpawnGroupTable;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
import app.l2nx.highfive.entity.spawns.SpawnSelection;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.DayNightSpawnManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.logging.RecordedLogs;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminSpawnTest {
    private static final int GREMLIN = 20_001;
    private static final int GREY_WOLF = 20_002;
    private static final int RAID_BOSS = 25_001;
    private static final int FAKE_PLAYER = 80_001;
    private static final int INSTANCE = 300_001;
    private static final int GAME_MASTER = 7;
    private static final int HEADING = 100;

    private final Player player = mock(Player.class);
    private final NpcData npcs = mock(NpcData.class, withSettings().stubOnly());
    private final SpawnTable spawnTable = mock(SpawnTable.class);
    private final SpawnGroupTable pools = mock(SpawnGroupTable.class);
    private final InstanceManager instances = mock(InstanceManager.class);
    private final DayNightSpawnManager dayAndNight = mock(DayNightSpawnManager.class);
    private final RaidBossSpawnManager raidBosses = mock(RaidBossSpawnManager.class);
    private final Map<NpcTemplate, Npc> spawnedNpcs = new HashMap<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final MockedStatic<AdminHtml> pages = mockStatic(AdminHtml.class);
    private final MockedStatic<World> world = mockStatic(World.class);
    private final MockedConstruction<Spawn> spawns = mockConstruction(Spawn.class, (spawn, context) -> {
        final NpcTemplate template = (NpcTemplate) context.arguments().getFirst();
        final int npcId = template.getId();
        final Npc npc = spawnedNpcs.get(template);
        when(spawn.getId()).thenReturn(npcId);
        when(spawn.getTemplate()).thenReturn(template);
        when(spawn.getLastSpawn()).thenReturn(npc);
    });

    @BeforeEach
    void aGameMasterWithoutATarget() {
        bind(NpcData.class, NpcData::getInstance, npcs);
        bind(SpawnTable.class, SpawnTable::getInstance, spawnTable);
        bind(SpawnGroupTable.class, SpawnGroupTable::getInstance, pools);
        bind(InstanceManager.class, InstanceManager::getInstance, instances);
        bind(DayNightSpawnManager.class, DayNightSpawnManager::getInstance, dayAndNight);
        bind(RaidBossSpawnManager.class, RaidBossSpawnManager::getInstance, raidBosses);
        when(player.getObjectId()).thenReturn(GAME_MASTER);
        when(player.getHeading()).thenReturn(HEADING);
        when(player.getX()).thenReturn(1000);
        when(player.getY()).thenReturn(2000);
        when(player.getZ()).thenReturn(-300);
        template(GREMLIN, "Gremlin");
        template(GREY_WOLF, "Grey Wolf");
    }

    @AfterEach
    void releaseBridges() {
        spawns.close();
        world.close();
        pages.close();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private NpcTemplate template(int id, String name) {
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getId()).thenReturn(id);
        when(template.getDisplayId()).thenReturn(id);
        when(template.getName()).thenReturn(name);
        when(npcs.getTemplate(id)).thenReturn(template);
        when(npcs.getTemplateByName(name)).thenReturn(template);
        spawnedNpcs.put(template, mock(Npc.class));
        return template;
    }

    private List<NpcTemplate> templatesFrom(int firstId, int count) {
        return IntStream.range(firstId, firstId + count)
                .mapToObj(id -> template(id, "Npc " + id))
                .toList();
    }

    private static Npc npcAt(int x, int y, int z) {
        final Npc npc = mock(Npc.class);
        when(npc.getX()).thenReturn(x);
        when(npc.getY()).thenReturn(y);
        when(npc.getZ()).thenReturn(z);
        when(npc.getLocation()).thenReturn(new Location(x, y, z));
        return npc;
    }

    private Spawn storedSpawn(String label, int x, int y, int z) {
        final NpcTemplate template = npcs.getTemplate(GREMLIN);
        final Spawn spawn = mock(Spawn.class);
        when(spawn.toString()).thenReturn(label);
        when(spawn.getId()).thenReturn(GREMLIN);
        when(spawn.getTemplate()).thenReturn(template);
        when(spawn.getX()).thenReturn(x);
        when(spawn.getY()).thenReturn(y);
        when(spawn.getZ()).thenReturn(z);
        when(spawn.getLocation()).thenReturn(new Location(x, y, z));
        return spawn;
    }

    private void enterInstance() {
        when(player.isInInstance()).thenReturn(true);
        when(player.getInstanceId()).thenReturn(INSTANCE);
    }

    private void command(String command) {
        assertThat(WorldLoopExtension.callInPass(() -> new AdminSpawn().onCommand(command, player)))
                .isTrue();
    }

    private Spawn onlySpawn() {
        assertThat(spawns.constructed()).hasSize(1);
        return spawns.constructed().getFirst();
    }

    private String shownHtml() {
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        return page.getValue().getHtml();
    }

    private void assertPage(String page) {
        pages.verify(() -> AdminHtml.showAdminHtml(player, page));
        pages.verifyNoMoreInteractions();
    }

    private void assertNothingSpawned() {
        assertThat(spawns.constructed()).isEmpty();
        verifyNoInteractions(spawnTable);
    }

    private void assertOnlyAnswer(MessageKey answer) {
        verify(player).tell(answer);
        verify(player, never()).sendMessage(anyString());
        verify(player, never()).sendSysMessage(anyString());
        pages.verifyNoInteractions();
    }

    private void assertNothingSaid() {
        verify(player, never()).sendMessage(anyString());
        verify(player, never()).sendSysMessage(anyString());
        verify(player, never()).tell(any(MessageKey.class));
        verify(player, never()).showHtml(any());
        pages.verifyNoInteractions();
    }

    @ParameterizedTest
    @CsvSource({"admin_show_spawns, spawns.htm", "admin_show_npcs, npcs.htm", "admin_spawn_debug_menu, spawns_debug.htm"
    })
    void menuCommand_shouldShowItsPage(String command, String page) {
        command(command);

        assertPage(page);
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_show_spawns 1",
                "admin_show_npcs 1",
                "admin_list_pools 1",
                "admin_spawn_misc 20001",
                "admin_spawnmisc 20001",
                "admin_spawn_debug_menu 20001"
            })
    void commandWithoutArguments_shouldDoNothing_whenItGetsOne(String command) {
        command(command);

        assertNothingSaid();
        assertNothingSpawned();
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            value = {
                "0 | ('',1,20001,10,20,30,0,0,40,60,0,0),",
                "1 | <spawn npcId=\"20001\" x=\"10\" y=\"20\" z=\"30\" heading=\"40\" respawn=\"0\" />",
                "2 | { 20001, 10, 20, 30, 40 },",
                "9 | ('',1,20001,10,20,30,0,0,40,60,0,0),"
            })
    void debugPrint_shouldLogTheSpawnOfTheTarget(int type, String line) {
        targetASpawnedGremlin();

        assertLogs("admin_spawn_debug_print " + type, line);

        assertNothingSaid();
    }

    @Test
    void debugPrintMenu_shouldShowTheMenuAgain() {
        targetASpawnedGremlin();

        assertLogs("admin_spawn_debug_print_menu 2", "{ 20001, 10, 20, 30, 40 },");

        assertPage("spawns_debug.htm");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"admin_spawn_debug_print", "admin_spawn_debug_print_menu", "admin_spawn_debug_print_menu x"})
    void debugPrint_shouldSayNothing_whenTheTypeIsNoNumber(String command) {
        targetASpawnedGremlin();

        command(command);

        assertNothingSaid();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn_debug_print 0", "admin_spawn_debug_print_menu 0"})
    void debugPrint_shouldRefuse_whenTheTargetIsNoNpc(String command) {
        command(command);

        verify(player).tell(MessageKey.INVALID_TARGET);
        pages.verifyNoInteractions();
    }

    private void targetASpawnedGremlin() {
        final Spawn spawn = storedSpawn("spawn", 10, 20, 30);
        when(spawn.getHeading()).thenReturn(40);
        final Npc target = mock(Npc.class);
        when(target.asNpc()).thenReturn(target);
        when(target.getId()).thenReturn(GREMLIN);
        when(target.getSpawn()).thenReturn(spawn);
        when(player.getTarget()).thenReturn(target);
    }

    private void assertLogs(String command, String line) {
        try (RecordedLogs logs = RecordedLogs.of(AdminSpawn.class)) {
            command(command);

            assertThat(logs.events())
                    .filteredOn(event ->
                            event.getThreadName().equals(Thread.currentThread().getName()))
                    .singleElement()
                    .satisfies(event -> assertThat(event.getFormattedMessage()).isEqualTo(line));
        }
    }

    @Test
    void spawnIndex_shouldShowFiftyMonstersOfTheLevel_andALinkToTheNext() {
        final List<NpcTemplate> monsters = templatesFrom(101, 60);
        when(npcs.getAllMonstersOfLevel(40)).thenReturn(monsters);

        command("admin_spawn_index 40");

        assertThat(shownHtml())
                .contains("Level : 40<br>Total NPCs : 60<br>")
                .contains("<a action=\"bypass -h admin_spawn_monster 101\">Npc 101</a>", "admin_spawn_monster 150\"")
                .doesNotContain("admin_spawn_monster 151\"")
                .contains("bypass -h admin_spawn_index 40 50\"", "bypass -h admin_show_spawns\"");
    }

    @Test
    void spawnIndex_shouldShowTheRest_whenItStartsLater() {
        final List<NpcTemplate> monsters = templatesFrom(101, 60);
        when(npcs.getAllMonstersOfLevel(40)).thenReturn(monsters);

        command("admin_spawn_index 40 50");

        assertThat(shownHtml())
                .contains("admin_spawn_monster 151\"", "admin_spawn_monster 160\"", "bypass -h admin_show_spawns\"")
                .doesNotContain("admin_spawn_monster 150\"", "admin_spawn_index");
    }

    @Test
    void npcIndex_shouldShowFiftyNpcsOfTheLetter_andALinkToTheNext() {
        final List<NpcTemplate> folk = templatesFrom(101, 60);
        when(npcs.getAllNpcStartingWith("N")).thenReturn(folk);

        command("admin_npc_index N");

        assertThat(shownHtml())
                .contains("There are 60 Npcs whose name starts with N:<br>")
                .contains("<a action=\"bypass -h admin_spawn_monster 101\">Npc 101</a>", "admin_spawn_monster 150\"")
                .doesNotContain("admin_spawn_monster 151\"")
                .contains("bypass -h admin_npc_index N 50\"", "bypass -h admin_show_npcs\"");
    }

    @Test
    void npcIndex_shouldShowTheRest_whenItStartsLater() {
        final List<NpcTemplate> folk = templatesFrom(101, 60);
        when(npcs.getAllNpcStartingWith("N")).thenReturn(folk);

        command("admin_npc_index N 50");

        assertThat(shownHtml())
                .contains("admin_spawn_monster 151\"", "admin_spawn_monster 160\"", "bypass -h admin_show_npcs\"")
                .doesNotContain("admin_spawn_monster 150\"", "admin_npc_index");
    }

    @ParameterizedTest
    @CsvSource({"admin_spawn_index 40 1000, admin_show_spawns", "admin_npc_index N 1000, admin_show_npcs"})
    void index_shouldOnlyLeadBack_whenItStartsPastTheEnd(String command, String back) {
        final List<NpcTemplate> found = templatesFrom(101, 60);
        when(npcs.getAllMonstersOfLevel(40)).thenReturn(found);
        when(npcs.getAllNpcStartingWith("N")).thenReturn(found);

        command(command);

        assertThat(shownHtml()).contains("bypass -h " + back + "\"").doesNotContain("Next", "admin_spawn_monster");
    }

    @ParameterizedTest
    @CsvSource({
        "admin_spawn_index, spawns.htm",
        "admin_spawn_index x, spawns.htm",
        "admin_spawn_index 40 x, spawns.htm",
        "admin_spawn_index 40 -1, spawns.htm",
        "admin_npc_index, npcs.htm",
        "admin_npc_index N x, npcs.htm",
        "admin_npc_index N -1, npcs.htm"
    })
    void index_shouldShowTheMenu_whenItCannotBeRead(String command, String page) {
        final List<NpcTemplate> found = templatesFrom(101, 1);
        when(npcs.getAllMonstersOfLevel(40)).thenReturn(found);
        when(npcs.getAllNpcStartingWith("N")).thenReturn(found);

        command(command);

        assertPage(page);
        verify(player, never()).showHtml(any());
    }

    @Test
    void instanceSpawns_shouldListFiftyLivingNpcs_andCountTheOthers() {
        final List<Npc> inside = new ArrayList<>();
        final Npc dead = npcAt(9, 9, 9);
        when(dead.isDead()).thenReturn(true);
        inside.add(dead);
        for (int i = 1; i <= 53; i++) {
            final Npc npc = npcAt(i, 2, 3);
            when(npc.getName()).thenReturn("Guard" + i);
            inside.add(npc);
        }
        final Instance instance = mock(Instance.class);
        when(instance.getNpcs()).thenReturn(inside);
        when(instances.getInstance(INSTANCE)).thenReturn(instance);

        command("admin_instance_spawns " + INSTANCE);

        assertThat(shownHtml())
                .contains("Spawns for 300001<")
                .contains("<tr><td>Guard1</td><td><a action=\"bypass -h admin_move_to 1 2 3\">Go</a></td></tr>")
                .contains("Guard50<")
                .doesNotContain("Guard51<", "admin_move_to 9 9 9")
                .endsWith("<tr><td>Skipped:</td><td>3</td></tr></table></body></html>");
    }

    @ParameterizedTest
    @CsvSource({
        "admin_instance_spawns, Usage //instance_spawns <instance_number>",
        "admin_instance_spawns x, Usage //instance_spawns <instance_number>",
        "admin_instance_spawns 299999, Invalid instance number.",
        "admin_instance_spawns 300000, Cannot find instance 300000"
    })
    void instanceSpawns_shouldSayWhy_whenThereIsNoSuchInstance(String command, String answer) {
        command(command);

        verify(player).sendSysMessage(answer);
        verify(player, never()).showHtml(any());
    }

    @Test
    void spawnDay_shouldBringTheCreaturesOfTheDay() {
        command("admin_spawnday");

        verify(dayAndNight).spawnDayCreatures();
        verifyNoMoreInteractions(dayAndNight);
        assertNothingSpawned();
    }

    @Test
    void spawnNight_shouldBringTheCreaturesOfTheNight() {
        command("admin_spawnnight");

        verify(dayAndNight).spawnNightCreatures();
        verifyNoMoreInteractions(dayAndNight);
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn_misc", "admin_spawnmisc"})
    void spawnMisc_shouldPutTheNpcsSideBySide_andTakeTheGameMasterThere(String command) {
        final NpcTemplate monster = template(1, "Queen");
        final Monster queen = mock(Monster.class);
        final Monster minion = mock(Monster.class);
        final MinionList minions = mock(MinionList.class);
        when(queen.isMonster()).thenReturn(true);
        when(queen.asMonster()).thenReturn(queen);
        when(queen.hasMinions()).thenReturn(true);
        when(queen.getMinionList()).thenReturn(minions);
        when(minions.getSpawnedMinions()).thenReturn(List.of(minion));
        spawnedNpcs.put(monster, queen);
        final NpcTemplate grandBoss = template(2, "Antharas");
        when(grandBoss.isType("GrandBoss")).thenReturn(true);
        final NpcTemplate lookalike = template(3, "Lookalike");
        when(lookalike.getDisplayId()).thenReturn(1);
        final NpcTemplate fakePlayer = template(4, "Bot");
        when(fakePlayer.isFakePlayer()).thenReturn(true);

        command(command);

        assertThat(spawns.constructed()).extracting(Spawn::getId).containsExactly(1, GREMLIN, GREY_WOLF);
        final Spawn first = spawns.constructed().getFirst();
        final InOrder steps = inOrder(first, spawnTable, queen, minion);
        steps.verify(first).setXYZ(new Location(-128_670, -230_115, -15_536));
        steps.verify(first).setAmount(1);
        steps.verify(first).setHeading(0);
        steps.verify(first).setRespawnDelay(60);
        steps.verify(first).init();
        steps.verify(spawnTable).addSpawn(first);
        steps.verify(first).stopRespawn();
        steps.verify(queen).setImmobilized(true);
        steps.verify(queen).disableCoreAI(true);
        steps.verify(queen).broadcastInfo();
        steps.verify(minion).decayMe();
        verify(spawns.constructed().get(1)).setXYZ(new Location(-128_470, -230_115, -15_536));
        verify(player).sendSysMessage(startsWith("WARNING: There are several known issues regarding this feature."));
        verify(player).teleToLocation(new Location(-128_070, -230_115, -15_536));
    }

    @Test
    void spawnMisc_shouldLeaveAPlaceEmpty_whenItsNpcDoesNotCome() {
        final NpcTemplate broken = template(1, "Broken");
        spawnedNpcs.remove(broken);

        command("admin_spawn_misc");

        assertThat(spawns.constructed()).hasSize(3);
        verify(spawnTable, never()).addSpawn(spawns.constructed().getFirst());
        verify(spawns.constructed().get(1)).setXYZ(new Location(-128_470, -230_115, -15_536));
    }

    @Test
    void spawnMisc_shouldLeaveOutOnlyTheRaidBossesThatTheirManagerKnows() {
        final int knownBoss = 1;
        final NpcTemplate known = template(knownBoss, "Madness Beast");
        when(known.isType("RaidBoss")).thenReturn(true);
        when(raidBosses.isDefined(knownBoss)).thenReturn(true);
        raidBossTemplate();

        command("admin_spawn_misc");

        assertThat(spawns.constructed()).extracting(Spawn::getId).containsExactly(GREMLIN, GREY_WOLF, RAID_BOSS);
        verify(spawns.constructed().getFirst()).setXYZ(new Location(-128_670, -230_115, -15_536));
    }

    @Test
    void spawnMisc_shouldBringEachNpcInItsTurn_whenAnotherCrowdHasTheTime() {
        try (RecordedLogs logs = RecordedLogs.of(AdminSpawn.class);
                BusyMassWork busy = new BusyMassWork()) {
            command("admin_spawn_misc");

            assertNothingSpawned();
            verify(player).teleToLocation(new Location(-128_270, -230_115, -15_536));
            assertThat(logs.events()).noneMatch(event -> event.getMessage().contains("spawned all NPCs"));

            busy.end();

            assertThat(spawns.constructed()).extracting(Spawn::getId).containsExactly(GREMLIN, GREY_WOLF);
            assertThat(logs.events()).anyMatch(event -> event.getMessage().contains("spawned all NPCs"));
        }
    }

    @Test
    void spawnMisc_shouldBeginANewRow_whenTheRowIsFull() {
        templatesFrom(1, 140);

        command("admin_spawn_misc");

        verify(spawns.constructed().get(141)).setXYZ(new Location(-100_470, -230_115, -15_536));
        verify(player).teleToLocation(new Location(-128_670, -230_315, -15_536));
    }

    @ParameterizedTest
    @CsvSource({"admin_spawnat 20001 1 2 3, 100", "admin_spawnat 20001 1 2 3 55, 55"})
    void spawnAt_shouldSpawnTheNpcAtThePlace(String command, int heading) {
        command(command);

        final Spawn spawn = onlySpawn();
        final Npc npc = spawnedNpcs.get(npcs.getTemplate(GREMLIN));
        final InOrder steps = inOrder(spawn, spawnTable, npc);
        steps.verify(spawn).setXYZ(1, 2, 3);
        steps.verify(spawn).setAmount(1);
        steps.verify(spawn).setHeading(heading);
        steps.verify(spawn).setRespawnDelay(60);
        steps.verify(spawn).init();
        steps.verify(spawnTable).addSpawn(spawn);
        steps.verify(npc).broadcastInfo();
        verify(spawn, never()).stopRespawn();
        verify(player).sendSysMessage("Created Gremlin on 7");
    }

    @ParameterizedTest
    @CsvSource({
        "admin_spawn 20001, 20001, 1, 60",
        "admin_spawn_monster 20001, 20001, 1, 60",
        "admin_spawn 20001 3, 20001, 3, 60",
        "admin_spawn 20001 3 90, 20001, 3, 90",
        "admin_spawn Gremlin, 20001, 1, 60",
        "admin_spawn Gremlin 3 90, 20001, 3, 90",
        "admin_spawn Grey Wolf, 20002, 1, 60",
        "admin_spawn Grey Wolf 3 90, 20002, 3, 90",
        "admin_spawn Grey_Wolf 3 90, 20002, 3, 90",
        "admin_spawn  Gremlin, 20001, 1, 60",
        "admin_spawn  Grey Wolf 3 90, 20002, 3, 90",
        "admin_spawn 20001 50, 20001, 50, 60",
        "admin_spawn_monster 20001 50, 20001, 50, 60",
        "admin_spawn_once 20001 50, 20001, 50, 60"
    })
    void spawn_shouldSpawnTheNpcOnTheGameMaster(String command, int npcId, int amount, int respawn) {
        command(command);

        final Spawn spawn = onlySpawn();
        assertThat(spawn.getId()).isEqualTo(npcId);
        final InOrder steps = inOrder(spawn, spawnTable);
        steps.verify(spawn).setXYZ(player);
        steps.verify(spawn).setAmount(amount);
        steps.verify(spawn).setHeading(HEADING);
        steps.verify(spawn).setRespawnDelay(respawn);
        steps.verify(spawn).setInstanceId(0);
        steps.verify(spawn).init();
        steps.verify(spawnTable).addSpawn(spawn);
        verify(player).sendSysMessage("Created " + npcs.getTemplate(npcId).getName() + " on 7");
    }

    @Test
    void spawn_shouldSpawnTheNpcOnTheTarget_whenThereIsOne() {
        final Npc target = mock(Npc.class);
        when(target.getObjectId()).thenReturn(8);
        when(player.getTarget()).thenReturn(target);

        command("admin_spawn 20001");

        verify(onlySpawn()).setXYZ(target);
        verify(player).sendSysMessage("Created Gremlin on 8");
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn 20001", "admin_spawn_monster 20001"})
    void spawn_shouldGoOnRespawning(String command) {
        command(command);

        verify(onlySpawn(), never()).stopRespawn();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_spawn 20001 51",
                "admin_spawn 20001 0",
                "admin_spawn 20001 99999999999",
                "admin_spawn_monster 20001 51",
                "admin_spawn_monster 20001 0",
                "admin_spawn_once 20001 51",
                "admin_spawn_once 20001 0",
                "admin_circlespawn 20001 51 100",
                "admin_circlespawn 20001 0 100",
                "admin_circlespawn 20001 99999999999 100"
            })
    void spawn_shouldRefuseACountOutsideTheLimits(String command) {
        command(command);

        verify(player).sendSysMessage("The count must be from 1 to 50.");
        verify(player, never()).sendMessage(anyString());
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawnat 20001 1 2 3", "admin_spawn 20001", "admin_circlespawn 20001 3 100"})
    void spawn_shouldSayThatThereIsNoTarget_whenTheNpcDoesNotCome(String command) {
        spawnedNpcs.remove(npcs.getTemplate(GREMLIN));

        command(command);

        verify(onlySpawn()).init();
        verifyNoInteractions(spawnTable);
        assertOnlyAnswer(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn_once 20001", "admin_spawn 20001 1 0"})
    void spawn_shouldNotRespawn_whenItIsForOnce(String command) {
        command(command);

        verify(onlySpawn()).stopRespawn();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawnat 20001 1 2 3", "admin_spawn 20001", "admin_circlespawn 20001 1 100"})
    void spawn_shouldSpawnOnceInTheInstance_whenTheGameMasterIsInOne(String command) {
        enterInstance();

        command(command);

        verify(onlySpawn()).setInstanceId(INSTANCE);
        verify(onlySpawn()).stopRespawn();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_spawnat",
                "admin_spawnat 20001",
                "admin_spawnat 20001 1 2",
                "admin_spawnat 20001 1 2 z",
                "admin_spawnat 20001 1 2 3 h",
                "admin_spawnat Gremlin 1 2 3",
                "admin_spawnat 5 1 2 3",
                "admin_spawn",
                "admin_spawn_monster",
                "admin_spawn_once",
                "admin_spawn 5",
                "admin_spawn Nobody",
                "admin_spawn 99999999999",
                "admin_spawn 20001 x",
                "admin_spawn 20001 1 x"
            })
    void spawn_shouldShowTheMenu_whenItCannotBeRead(String command) {
        command(command);

        assertPage("spawns.htm");
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawnat 80001 1 2 3", "admin_spawn 80001"})
    void spawn_shouldRefuseAFakePlayer_whenTheyAreOff(String command) {
        final NpcTemplate fakePlayer = template(FAKE_PLAYER, "Bot");
        when(fakePlayer.isFakePlayer()).thenReturn(true);

        command(command);

        verify(player).tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawnat 20001 1 2 3", "admin_spawn 20001"})
    void spawn_shouldSayThatThereIsNoTarget_whenTheNpcCannotBeSpawned(String command) {
        doThrow(new IllegalStateException()).when(spawnTable).addSpawn(any());

        command(command);

        verify(player).tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        verify(player, never()).sendSysMessage(anyString());
    }

    private NpcTemplate raidBossTemplate() {
        final NpcTemplate boss = template(RAID_BOSS, "Greyclaw Kutus");
        when(boss.isType("RaidBoss")).thenReturn(true);
        return boss;
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_spawn 25001",
                "admin_spawn 25001 1 90",
                "admin_spawnat 25001 1 2 3",
                "admin_circlespawn 25001 1 100",
                "admin_circlespawn 25001 1 100 90 true"
            })
    void spawn_shouldBringARaidBossOnce_whenItsManagerDoesNotKnowIt(String command) {
        raidBossTemplate();

        command(command);

        final Spawn spawn = onlySpawn();
        final InOrder steps = inOrder(spawn);
        steps.verify(spawn).init();
        steps.verify(spawn).stopRespawn();
        steps.verify(spawn).setRespawnDelay(0);
        verify(spawnTable).addSpawn(spawn);
        verify(raidBosses, never()).addNewSpawn(any(), anyLong(), anyDouble(), anyDouble());
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn 25001 5", "admin_circlespawn 25001 3 100"})
    void spawn_shouldRefuseSeveralOfARaidBoss(String command) {
        raidBossTemplate();

        command(command);

        assertRaidBossRefused("There can be only one Greyclaw Kutus: the count must be 1.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_spawn 25001", "admin_spawnat 25001 1 2 3", "admin_circlespawn 25001 1 100"})
    void spawn_shouldRefuseASecondRaidBoss(String command) {
        raidBossTemplate();
        when(raidBosses.isDefined(RAID_BOSS)).thenReturn(true);

        command(command);

        assertRaidBossRefused("You cannot spawn another instance of Greyclaw Kutus.");
    }

    private void assertRaidBossRefused(String answer) {
        verify(player).sendSysMessage(answer);
        verify(player, times(1)).sendSysMessage(anyString());
        verify(player, never()).sendMessage(anyString());
        verify(raidBosses, never()).addNewSpawn(any(), anyLong(), anyDouble(), anyDouble());
        assertThat(spawns.constructed())
                .allSatisfy(spawn -> verify(spawn, never()).init());
        verifyNoInteractions(spawnTable);
    }

    @Test
    void listPools_shouldSayThatThereAreNone() {
        command("admin_list_pools");

        verify(player).sendSysMessage("There are no spawn groups.");
    }

    @Test
    void listPools_shouldListEachPoolWithItsEntries() {
        final Spawn slot = storedSpawn("slot", 1, 2, 3);
        final SpawnGroup capped = pool("wolves", 5, slot);
        final SpawnGroup open = pool("bears", 0, slot);
        when(pools.getGroups()).thenReturn(List.of(capped, open));

        command("admin_list_pools");

        final InOrder lines = inOrder(player);
        lines.verify(player).sendSysMessage("wolves [ALL cap 5] alive 2");
        lines.verify(player).sendSysMessage("- Gremlin (20001) 1/4 in 1 territories");
        lines.verify(player).sendSysMessage("bears [ALL] alive 2");
        lines.verify(player).sendSysMessage("- Gremlin (20001) 1/4 in 1 territories");
    }

    private static SpawnGroup pool(String name, int cap, Spawn slot) {
        final SpawnGroupEntry entry = mock(SpawnGroupEntry.class);
        when(entry.getSlots()).thenReturn(List.of(slot));
        when(entry.getAliveOrReserved()).thenReturn(1);
        when(entry.getTotal()).thenReturn(4);
        final SpawnGroup group = mock(SpawnGroup.class);
        when(group.getName()).thenReturn(name);
        when(group.getSelection()).thenReturn(SpawnSelection.ALL);
        when(group.getMaximumNpc()).thenReturn(cap);
        when(group.getAliveOrReserved()).thenReturn(2);
        when(group.getEntries()).thenReturn(List.of(entry));
        when(group.getEntryBySlot(slot)).thenReturn(entry);
        return group;
    }

    @ParameterizedTest
    @CsvSource({
        "admin_list_spawns 20001, 1 2 3",
        "admin_list_spawns Gremlin, 1 2 3",
        "admin_list_spawns 20001 99999999999, 1 2 3",
        "admin_list_positions 20001, 10 20 30",
        "admin_list_spawns  20001, 1 2 3",
        "admin_list_positions  20001, 10 20 30"
    })
    void listSpawns_shouldListThePlacesOfTheNpc(String command, String place) {
        aGremlinAwayFromItsSpawn_andASpawnWithoutOne();

        command(command);

        verify(player).sendMessage("1 - Gremlin (first): " + place);
        verify(player).sendMessage("2 - Gremlin (second): 4 5 6");
        verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
    }

    @Test
    void listSpawns_shouldNameThePoolOfASpawn() {
        final Spawn spawn = storedSpawn("first", 1, 2, 3);
        final Npc npc = npcAt(10, 20, 30);
        when(spawn.getLastSpawn()).thenReturn(npc);
        final SpawnGroup wolves = pool("wolves", 5, spawn);
        when(spawn.getGroup()).thenReturn(wolves);
        when(spawnTable.getSpawns(GREMLIN)).thenReturn(List.of(spawn));

        command("admin_list_spawns 20001");

        verify(player).sendMessage("1 - Gremlin (first): 1 2 3 [pool wolves 1/4 HERE]");
    }

    @ParameterizedTest
    @CsvSource({
        "admin_list_spawns 20001 1, 1, 2, 3",
        "admin_list_spawns Gremlin 2, 4, 5, 6",
        "admin_list_positions 20001 1, 10, 20, 30",
        "admin_list_positions 20001 2, 4, 5, 6",
        "admin_list_spawns  20001  1, 1, 2, 3",
        "admin_list_positions  20001  1, 10, 20, 30"
    })
    void listSpawns_shouldTakeTheGameMasterThere_whenItGetsANumberOfTheList(String command, int x, int y, int z) {
        aGremlinAwayFromItsSpawn_andASpawnWithoutOne();

        command(command);

        verify(player).teleToLocation(new Location(x, y, z), true);
        verify(player).sendSysMessage("You have been teleported.");
        verify(player, never()).sendMessage(anyString());
    }

    private void aGremlinAwayFromItsSpawn_andASpawnWithoutOne() {
        final Spawn first = storedSpawn("first", 1, 2, 3);
        final Spawn second = storedSpawn("second", 4, 5, 6);
        final Npc npc = npcAt(10, 20, 30);
        when(first.getLastSpawn()).thenReturn(npc);
        when(spawnTable.getSpawns(GREMLIN)).thenReturn(List.of(first, second));
    }

    @Test
    void listSpawns_shouldFindANameOfSeveralWords() {
        final Spawn den = storedSpawn("den", 1, 2, 3);
        when(spawnTable.getSpawns(GREY_WOLF)).thenReturn(List.of(den));

        command("admin_list_spawns Grey Wolf 1");

        verify(player).teleToLocation(new Location(1, 2, 3), true);
    }

    @Test
    @ResourceLock("GameSettings.TELEPORT")
    void listSpawns_shouldTakeTheGameMasterToTheNpc_whenItsSpawnIsNotStored() {
        final Npc npc = npcAt(10, 20, 30);
        when(npc.getInstanceId()).thenReturn(INSTANCE);
        world.when(() -> World.getNpc(GREMLIN)).thenReturn(npc);

        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.TELEPORT, "spread=25")) {
            command("admin_list_spawns 20001");
        }

        verify(player).teleToLocation(new Location(10, 20, 30), INSTANCE, 25);
        verify(player).sendMessage("The current spawn is not stored.");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_list_spawns",
                "admin_list_spawns 5",
                "admin_list_spawns Nobody",
                "admin_list_spawns Nobody 1",
                "admin_list_spawns 99999999999",
                "admin_list_positions"
            })
    void listSpawns_shouldSayThatThereIsNone(String command) {
        command(command);

        verify(player).sendMessage("The specified teleport target does not exist.");
    }

    @ParameterizedTest
    @CsvSource({"admin_topspawncount, 5", "admin_top_spawn_count, 5", "admin_topspawncount 2, 2"})
    void topSpawnCount_shouldListTheMostNumerousNpcs(String command, int count) {
        final Int2IntOpenHashMap counts = new Int2IntOpenHashMap();
        for (NpcTemplate template : templatesFrom(101, 7)) {
            counts.put(template.getId(), template.getId() * 10);
        }
        world.when(World::npcCounts).thenReturn(counts);

        command(command);

        final InOrder lines = inOrder(player);
        lines.verify(player).sendSysMessage("Top " + count + " spawn count.");
        lines.verify(player).sendSysMessage("Npc 107 (107): 1070");
        lines.verify(player).sendSysMessage("Npc 106 (106): 1060");
        verify(player, times(count + 1)).sendSysMessage(anyString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"99999999999", "x", "-2", "0"})
    void topSpawnCount_shouldShowItsUsage_whenTheCountIsWrong(String count) {
        command("admin_topspawncount " + count);

        verify(player).sendSysMessage("Usage: //topspawncount [count]");
        verify(player, times(1)).sendSysMessage(anyString());
    }

    @Test
    void circleSpawn_shouldPutTheNpcsInACircleAroundTheGameMaster() {
        command("admin_circlespawn 20001 4 100");

        assertThat(spawns.constructed()).hasSize(4);
        verify(spawns.constructed().get(0)).setXYZ(1100, 2000, -300);
        verify(spawns.constructed().get(1)).setXYZ(1000, 2100, -300);
        verify(spawns.constructed().get(2)).setXYZ(900, 2000, -300);
        verify(spawns.constructed().get(3)).setXYZ(1000, 1900, -300);
        assertThat(spawns.constructed()).allSatisfy(spawn -> {
            final InOrder steps = inOrder(spawn, spawnTable);
            steps.verify(spawn).setAmount(1);
            steps.verify(spawn).setHeading(HEADING);
            steps.verify(spawn).setRespawnDelay(60);
            steps.verify(spawn).init();
            steps.verify(spawnTable).addSpawn(spawn);
            verify(spawn, never()).stopRespawn();
            verify(spawn, never()).setInstanceId(anyInt());
        });
        verify(player).sendMessage("Spawn circle created: 4 Gremlin");
    }

    @Test
    void circleSpawn_shouldSpawnAsManyAsTheLimit() {
        command("admin_circlespawn 20001 50 100");

        assertThat(spawns.constructed()).hasSize(50);
        verify(player).sendMessage("Spawn circle created: 50 Gremlin");
    }

    @Test
    void circleSpawn_shouldFindANameWithUnderscores() {
        command("admin_circlespawn Grey_Wolf 1 100 90");

        assertThat(onlySpawn().getId()).isEqualTo(GREY_WOLF);
        verify(onlySpawn()).setRespawnDelay(90);
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_circlespawn 20001 2 100 60 false", "admin_circlespawn 20001 2 100 0"})
    void circleSpawn_shouldNotRespawn_whenItIsForOnce(String command) {
        command(command);

        assertThat(spawns.constructed())
                .hasSize(2)
                .allSatisfy(spawn -> verify(spawn).stopRespawn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_circlespawn 5 1 100", "admin_circlespawn Nobody 1 100"})
    void circleSpawn_shouldSayThatThereIsNoSuchNpc(String command) {
        command(command);

        verify(player).sendMessage("NPC not found.");
        assertNothingSpawned();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin_circlespawn",
                "admin_circlespawn 20001",
                "admin_circlespawn 20001 1",
                "admin_circlespawn 20001 x 100",
                "admin_circlespawn 20001 1 100 x"
            })
    void circleSpawn_shouldShowItsUsage_whenItCannotBeRead(String command) {
        command(command);

        verify(player).sendMessage("Us: //circlespawn <npcId|name> <quantity> <radio> [respawn] [permanent]");
        assertNothingSpawned();
    }
}
