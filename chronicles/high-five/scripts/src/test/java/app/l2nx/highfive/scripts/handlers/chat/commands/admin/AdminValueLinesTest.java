/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clan.ClanDissolution;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.clan.ClanLeadership;
import app.l2nx.highfive.clan.ClanSettings;
import app.l2nx.highfive.clan.ClanSkillGrants;
import app.l2nx.highfive.clan.ClanSkills;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.AdminSettings;
import app.l2nx.highfive.config.ChampionSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PremiumSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.stat.PetStat;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.PremiumManager;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.reload.Reloads;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.highfive.vitality.model.Recommendation;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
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
import org.mockito.MockedStatic;

/** The lines of the commands that ask for a clan, a residence, a pet or the database. All others are played on the server. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("GameSettings.CLAN")
@ResourceLock("GameSettings.PREMIUM")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ADMIN")
@ResourceLock("GameSettings.CHAMPION")
class AdminValueLinesTest {
    private static final int WOLVES = 7;
    private static final int BEARS = 9;
    private static final int CASTLE = 3;
    private static final int HALL = 22;
    private static final int FORT = 101;
    private static final int LEADER = 5;

    private final Player admin = mock(Player.class);
    private final Player leader = mock(Player.class);
    private final Clan wolves = clan(WOLVES, "Wolves");
    private final Clan bears = clan(BEARS, "Bears");
    private final ClanTable clans = mock(ClanTable.class);
    private final RecordedLogs logs = RecordedLogs.of("gmvalues");
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private ChangedSetting<PremiumSettings> premium;
    private ChangedSetting<ClanSettings> clanSettings;

    @BeforeEach
    void theAdminTargetsTheLeaderOfTheWolves() {
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenReturn("");
        bind(HtmCache.class, HtmCache::getInstance, pages);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(clans.getClan(WOLVES)).thenReturn(wolves);
        when(clans.getClan(BEARS)).thenReturn(bears);
        when(leader.isPlayer()).thenReturn(true);
        when(leader.asPlayer()).thenReturn(leader);
        when(leader.controller()).thenReturn(leader);
        when(leader.getObjectId()).thenReturn(LEADER);
        when(leader.getName()).thenReturn("Ann");
        when(leader.getClan()).thenReturn(wolves);
        when(leader.isClanLeader()).thenReturn(true);
        givePossessions(leader);
        givePossessions(admin);
        WorldLoopExtension.runInPass(() -> {
            for (Player player : List.of(leader, admin)) {
                Recommendation.KEY.attach(player, new Recommendation());
                Vitality.startWith(player, 0);
            }
        });
        when(admin.getName()).thenReturn("Gm");
        when(admin.getTarget()).thenReturn(leader);
        premium = ChangedSetting.of(GameSettings.PREMIUM, "enabled=true", "account-wide=false");
        clanSettings = ChangedSetting.of(GameSettings.CLAN, "takes-circlets-back=true");
    }

    @AfterEach
    void unbind() {
        premium.close();
        clanSettings.close();
        bridges.forEach(MockedStatic::close);
        logs.close();
    }

    private static void givePossessions(Player player) {
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        final AccessLevel level = accessLevel(0);
        when(player.getAccessLevel()).thenReturn(level);
    }

    private static AccessLevel accessLevel(int number) {
        final AccessLevel level = mock(AccessLevel.class);
        when(level.getLevel()).thenReturn(number);
        return level;
    }

    private static Clan clan(int handle, String name) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(handle);
        when(clan.getName()).thenReturn(name);
        when(clan.getLevel()).thenReturn(5);
        when(clan.getSkills()).thenReturn(mock(ClanSkills.class));
        when(clan.getWarehouse()).thenReturn(mock(ItemContainer.class));
        return clan;
    }

    private <T> MockedStatic<T> bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridges.add(bridge);
        if (getInstance != null) {
            bridge.when(getInstance).thenReturn(instance);
        }
        return bridge;
    }

    private void run(IAdminCommandHandler handler, String command) {
        assertThat(handler.valueCommands()).contains(command.split(" ")[0]);
        WorldLoopExtension.runInPass(() -> ValueDeed.run(admin, command, () -> handler.onCommand(command, admin)));
    }

    /** @param receiver as the line begins it, {@code -} for nobody */
    private void assertLine(String receiver, String change) {
        assertThat(logs.events()).extracting(ILoggingEvent::getFormattedMessage).anySatisfy(line -> {
            final String[] parts = line.split("\t");
            assertThat(parts).hasSize(4);
            assertThat(parts[0]).startsWith("Gm [");
            assertThat(parts[1]).isEqualTo(receiver);
            assertThat(parts[3]).contains(change);
        });
    }

    @Test
    void setcastle_shouldNameTheNewOwnerAndTheFormer() {
        final Castle castle = castle();
        when(castle.getOwnerId()).thenReturn(BEARS);
        doAnswer(_ -> when(wolves.getCastleId()).thenReturn(CASTLE))
                .when(castle)
                .setOwner(wolves);

        run(new AdminSiege(), "admin_setcastle Giran");

        assertLine("Ann [5]", "clan castle: 0 -> 3");
        assertLine("-", "castle 3, its owner before: Bears [9]");
        assertLine("-", "the members of the clan Bears lose the circlets of the castle");
    }

    @Test
    void setcastle_shouldTellOfTheCircletsOfTheNewOwner_whenItGivesUpAnotherCastle() {
        castle();
        when(wolves.getCastleId()).thenReturn(CASTLE + 1);

        run(new AdminSiege(), "admin_setcastle Giran");

        assertLine("-", "the members of the clan Wolves lose the circlets of the castle");
    }

    @Test
    void removecastle_shouldNameTheFormerOwner() {
        when(castle().getOwnerId()).thenReturn(BEARS);

        run(new AdminSiege(), "admin_removecastle Giran");

        assertLine("-", "castle 3, its owner before: Bears [9]");
    }

    private Castle castle() {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE);
        when(castle.getName()).thenReturn("Giran");
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastle("Giran")).thenReturn(castle);
        bind(CastleManager.class, CastleManager::getInstance, castles);
        return castle;
    }

    @Test
    void clanhallset_shouldNameTheNewOwner() {
        final ClanHallTable halls = hall(false, 0);
        doAnswer(_ -> when(wolves.getHideoutId()).thenReturn(HALL)).when(halls).setOwner(HALL, wolves);
        bind(ClanHallAuctionManager.class, ClanHallAuctionManager::getInstance, mock(ClanHallAuctionManager.class));

        run(new AdminSiege(), "admin_clanhallset " + HALL);

        assertLine("Ann [5]", "clan hall: 0 -> 22");
    }

    @Test
    void clanhalldel_shouldNameTheFormerOwner() {
        hall(true, BEARS);

        run(new AdminSiege(), "admin_clanhalldel " + HALL);

        assertLine("-", "clan hall 22, its owner before: Bears [9]");
    }

    private ClanHallTable hall(boolean siegable, int owner) {
        final ClanHall hall = mock(ClanHall.class);
        when(hall.getId()).thenReturn(HALL);
        when(hall.isSiegableHall()).thenReturn(siegable);
        when(hall.getOwnerId()).thenReturn(owner);
        final ClanHallTable halls = mock(ClanHallTable.class);
        when(halls.getClanHallById(HALL)).thenReturn(hall);
        bind(ClanHallTable.class, ClanHallTable::getInstance, halls);
        return halls;
    }

    /** A clan with a castle does not get it: the fort goes back to nobody. */
    @ParameterizedTest(name = "taken: {0}")
    @CsvSource({"true, Wolves [7]", "false, none"})
    void setfort_shouldTellWhoHasItAfterwards(boolean taken, String owner) {
        final Fort fort = fort();
        doAnswer(_ -> {
                    WorldPartition.loop().execute(() -> {
                        when(fort.getOwnerClan()).thenReturn(taken ? wolves : null);
                        when(wolves.getReputationScore()).thenReturn(200);
                    });
                    return null;
                })
                .when(fort)
                .endOfSiege(wolves);
        when(fort.getOwnerClan()).thenReturn(bears);

        run(new AdminFortSiege(), "admin_setfort " + FORT);
        WorldLoopExtension.runInPass(() -> {});

        assertLine("-", "fort 101, its owner before: Bears [9]");
        assertLine("-", "fort 101, its owner now: " + owner);
        assertLine("Ann [5]", "compared a pass later, with all that happened by then: clan reputation: 0 -> 200");
    }

    @Test
    void removefort_shouldNameTheFormerOwner() {
        when(fort().getOwnerClan()).thenReturn(bears);

        run(new AdminFortSiege(), "admin_removefort " + FORT);

        assertLine("-", "fort 101, its owner before: Bears [9]");
    }

    private Fort fort() {
        final Fort fort = mock(Fort.class);
        when(fort.getResidenceId()).thenReturn(FORT);
        when(fort.getName()).thenReturn("Shanty");
        final FortManager forts = mock(FortManager.class);
        when(forts.getFortById(FORT)).thenReturn(fort);
        bind(FortManager.class, FortManager::getInstance, forts);
        return fort;
    }

    /** The clan goes over to somebody else, with all it owns. */
    @ParameterizedTest
    @ValueSource(strings = {"admin_clan_changeleader", "admin_clan_force_pending 7"})
    void clan_shouldBeInTheLineWithBothLeaders(String command) {
        final ClanMember next = mock(ClanMember.class);
        when(wolves.getLeaderName()).thenReturn("Bob");
        when(wolves.getClanMember(LEADER)).thenReturn(next);
        final MockedStatic<ClanLeadership> leadership = bind(ClanLeadership.class, null, null);
        leadership.when(() -> ClanLeadership.change(wolves, next)).then(_ -> {
            when(wolves.getLeaderName()).thenReturn("Ann");
            return null;
        });
        leadership.when(() -> ClanLeadership.changeNamed(wolves)).then(_ -> {
            when(wolves.getLeaderName()).thenReturn("Ann");
            return true;
        });

        run(new AdminClan(), command);

        assertLine("-", "clan Wolves [7] leader: Bob -> Ann");
    }

    @Test
    void pledge_shouldTellTheLevelAndTheReputation() {
        bind(ClanGrowth.class, null, null)
                .when(() -> ClanGrowth.changeLevel(wolves, 8))
                .then(_ -> {
                    when(wolves.getLevel()).thenReturn(8);
                    return null;
                });
        doAnswer(_ -> when(wolves.getReputationScore()).thenReturn(10))
                .when(wolves)
                .addReputationScore(10);

        run(new AdminPledge(), "admin_pledge setlevel 8");
        run(new AdminPledge(), "admin_pledge rep 10");

        assertLine("Ann [5]", "clan level: 5 -> 8");
        assertLine("Ann [5]", "clan reputation: 0 -> 10");
    }

    @Test
    void pledge_shouldTellTheAlliance() {
        doAnswer(_ -> when(wolves.getAllyId()).thenReturn(WOLVES)).when(wolves).setAllyId(WOLVES);

        run(new AdminPledge(), "admin_pledge ally Pack");

        assertLine("Ann [5]", "alliance: - -> 7");
    }

    /** All of it goes later, when the members have left. */
    @Test
    void pledge_shouldTellWhatADissolvedClanHolds() {
        when(wolves.getCastleId()).thenReturn(CASTLE);
        final Item adena = mock(Item.class);
        when(adena.getId()).thenReturn(57);
        when(wolves.getWarehouse().getItems()).thenReturn(List.of(adena, mock(Item.class)));
        when(wolves.getWarehouse().getAdena()).thenReturn(2_000_000_000L);
        when(wolves.getAllyId()).thenReturn(WOLVES);
        when(wolves.getAllyName()).thenReturn("Pack");
        bind(ClanDissolution.class, ClanDissolution::getInstance, mock(ClanDissolution.class));

        run(new AdminPledge(), "admin_pledge dismiss");

        assertLine(
                "-",
                "it holds castle 3, fort 0, hall 0, 2000000000 adena and 1 other stacks in its warehouse, alliance Pack");
    }

    /** The database answers later whether the name is free. */
    @ParameterizedTest(name = "founded: {0}")
    @CsvSource({"true, clan Pack is founded", "false, 'nothing changed, no clan is founded'"})
    void pledge_shouldHaveALineOfItsOwn_whenTheAnswerComes(boolean founded, String answer) {
        final ClanFounding founding = mock(ClanFounding.class);
        final List<Consumer<Boolean>> told = new ArrayList<>();
        doAnswer(call -> told.add(call.getArgument(2))).when(founding).found(eq(leader), eq("Pack"), any());
        bind(ClanFounding.class, ClanFounding::getInstance, founding);

        run(new AdminPledge(), "admin_pledge create Pack");
        assertLine("-", "asked, a line with the answer follows if it is done");
        WorldLoopExtension.runInPass(() -> told.getFirst().accept(founded));

        assertLine("-", answer);
    }

    @ParameterizedTest
    @CsvSource({
        "admin_premium_add1 Ann, 30 days more: Player Ann",
        "admin_premium_add2 Ann, 60 days more: Player Ann",
        "admin_premium_add3 Ann, 90 days more: Player Ann",
        "admin_premium_remove Ann, Player Ann loses the premium until"
    })
    void premium_shouldTellTheAnswer(String command, String change) {
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getIdByName("Ann")).thenReturn(LEADER);
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        final PremiumManager manager = mock(PremiumManager.class);
        doAnswer(call -> {
                    call.<LongConsumer>getArgument(3).accept(1_000);
                    return null;
                })
                .when(manager)
                .addPremiumTime(eq(LEADER), anyInt(), any(), any());
        doAnswer(call -> {
                    call.<LongConsumer>getArgument(1).accept(1_000);
                    return null;
                })
                .when(manager)
                .findPremiumExpiration(eq(LEADER), any());
        bind(PremiumManager.class, PremiumManager::getInstance, manager);

        run(new AdminPremium(), command);

        assertLine("-", change);
    }

    /** The settings hold the rates of the server and the rights of each level. */
    @Test
    void reload_shouldTellWhatIsReadAgain() {
        bind(Reloads.class, Reloads::getInstance, mock(Reloads.class));
        bind(MultisellData.class, MultisellData::getInstance, mock(MultisellData.class));

        run(new AdminReload(), "admin_reload multisell");

        assertLine("-", "asked to read again: multisell");
    }

    @Test
    void kill_shouldTellThatAMonsterGivesLater() {
        final Monster monster = mock(Monster.class);
        when(monster.isCreature()).thenReturn(true);
        when(monster.asCreature()).thenReturn(monster);
        when(monster.isAttackable()).thenReturn(true);
        when(admin.getTarget()).thenReturn(monster);

        run(new AdminKill(), "admin_kill");

        assertLine("-", "what the monster gives is given later");
    }

    /** A blow at a champion is divided by its HP factor: 300,000,000 HP times 8 are more than an int holds. */
    @ParameterizedTest
    @ValueSource(strings = {"admin_kill", "admin_kill_menu"})
    void kill_shouldTakeAllTheHpOfAChampion_whenTheyAreMoreThanAnIntHolds(String command) {
        final Monster champion = mock(Monster.class);
        when(champion.isCreature()).thenReturn(true);
        when(champion.asCreature()).thenReturn(champion);
        when(champion.isChampion()).thenReturn(true);
        when(champion.getMaxHp()).thenReturn(300_000_000);
        when(admin.getTarget()).thenReturn(champion);

        try (ChangedSetting<ChampionSettings> _ =
                ChangedSetting.of(GameSettings.CHAMPION, "enabled=true", "strength.hp=8")) {
            run(command.endsWith("menu") ? new AdminMenu() : new AdminKill(), command);
        }

        verify(champion).reduceCurrentHp(2_400_000_001d, admin, null);
    }

    @Test
    void gm_shouldTellThatTheRightsAreLaidDown() {
        final AccessLevel master = accessLevel(100);
        final AccessLevel nobody = accessLevel(0);
        when(admin.isGM()).thenReturn(true);
        when(admin.getAccessLevel()).thenReturn(master);
        doAnswer(_ -> when(admin.getAccessLevel()).thenReturn(nobody))
                .when(admin)
                .setAccessLevel(0);

        run(new AdminGm(), "admin_gm");

        assertLine("Gm [0]", "access level: 100 -> 0");
    }

    /** What {@code //setskill} has given goes with it. */
    @Test
    void switchGmBuffs_shouldTellWhichSkillsComeAndGo() {
        final ChangedSetting<AdminSettings> configured =
                ChangedSetting.of(GameSettings.ADMIN, "target-skills=true", "aura-skills=false");
        final Skill given = skill(4);
        final Skill special = skill(7_029);
        final SkillTreeData trees = mock(SkillTreeData.class);
        when(trees.getGMSkillTree()).thenReturn(Map.of(7_029, special));
        when(trees.getGMAuraSkillTree()).thenReturn(Map.of(7_029, special));
        bind(SkillTreeData.class, SkillTreeData::getInstance, trees);
        WorldLoopExtension.runInPass(() -> Skills.grant(admin, SkillSource.GAME_MASTER, List.of(given)));
        try {
            run(new AdminBuffs(), "admin_switch_gm_buffs");
        } finally {
            configured.close();
        }

        assertLine("Gm [0]", "GAME_MASTER skill 4: 1 -> -; GAME_MASTER skill 7029: - -> 1");
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(1);
        return skill;
    }

    @Test
    void givehero_shouldNameTheHero() {
        final Hero heroes = mock(Hero.class);
        when(heroes.isUnclaimedHero(LEADER)).thenReturn(true);
        doAnswer(_ -> {
                    Ranks.keep(leader, false, true);
                    return null;
                })
                .when(heroes)
                .claimHero(leader);
        bind(Hero.class, Hero::getInstance, heroes);

        run(new AdminAdmin(), "admin_givehero");

        assertLine("Ann [5]", "hero: false -> true");
    }

    @Test
    void endolympiad_shouldNameTheHeroes() {
        final Olympiad olympiad = mock(Olympiad.class);
        final Hero heroes = mock(Hero.class);
        when(heroes.getHeroes()).thenReturn(Map.of(LEADER, new StatSet()));
        bind(Hero.class, Hero::getInstance, heroes);
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(LEADER)).thenReturn("Ann");
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        when(olympiad.manualSelectHeroes()).thenReturn(true);
        when(olympiad.isOlympiadEnd()).thenReturn(true);
        bind(Olympiad.class, Olympiad::getInstance, olympiad);

        run(new AdminAdmin(), "admin_endolympiad");

        WorldLoopExtension.runInPass(() -> {});
        assertLine("-", "may claim to be a hero: [Ann [5]]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin_give_clan_skills", "admin_give_all_clan_skills", "admin_add_clan_skill 370 1"})
    void clanSkill_shouldBeInTheLineOfTheLeader(String command) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(370);
        when(skill.getLevel()).thenReturn(1);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(skill);
        bind(SkillData.class, SkillData::getInstance, skills);
        final SkillTreeData trees = mock(SkillTreeData.class);
        when(trees.getMaxPledgeSkills(eq(wolves), anyBoolean())).thenReturn(Map.of(370, mock(SkillLearn.class)));
        bind(SkillTreeData.class, SkillTreeData::getInstance, trees);
        final ClanSkills ofTheWolves = wolves.getSkills();
        bind(ClanSkillGrants.class, null, null)
                .when(() -> ClanSkillGrants.learn(wolves, skill))
                .then(_ -> {
                    when(ofTheWolves.getAll()).thenReturn(List.of(skill));
                    return null;
                });

        run(new AdminSkill(), command);

        assertLine("Ann [5]", "clan skill 370: - -> 1");
    }

    @Test
    void summonSetlvl_shouldNameTheOwnerOfThePet() {
        final Pet pet = mock(Pet.class);
        final PetStat stat = mock(PetStat.class);
        when(pet.isPet()).thenReturn(true);
        when(pet.asPet()).thenReturn(pet);
        when(pet.controller()).thenReturn(leader);
        when(pet.getStat()).thenReturn(stat);
        when(stat.getExpForLevel(10)).thenReturn(100L);
        when(stat.addExp(100L)).then(_ -> {
            when(stat.getExp()).thenReturn(100L);
            return true;
        });
        when(leader.getSummon()).thenReturn(pet);
        when(admin.getTarget()).thenReturn(pet);

        run(new AdminEditChar(), "admin_summon_setlvl 10");

        assertLine("Ann [5]", "pet exp: 0 -> 100");
    }
}
