/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.boot.settings.MovedSettings;
import app.l2nx.boot.settings.ReloadableSettings;
import app.l2nx.boot.settings.Setting;
import app.l2nx.highfive.autoplay.AutoHuntSettings;
import app.l2nx.highfive.autoplay.AutoPotionSettings;
import app.l2nx.highfive.block.SilenceSettings;
import app.l2nx.highfive.character.BirthdaySettings;
import app.l2nx.highfive.character.CharacterCreationSettings;
import app.l2nx.highfive.character.CharacterDeletionSettings;
import app.l2nx.highfive.character.OfflinePlaySettings;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.chat.ChatModerationSettings;
import app.l2nx.highfive.chat.ChatSettings;
import app.l2nx.highfive.chat.PlayerCommandSettings;
import app.l2nx.highfive.clan.ClanSettings;
import app.l2nx.highfive.combat.CombatSettings;
import app.l2nx.highfive.combat.DeathPenaltySettings;
import app.l2nx.highfive.combat.FakeDeathSettings;
import app.l2nx.highfive.combat.HigherMonsterSettings;
import app.l2nx.highfive.communityboard.CommunityBoardSettings;
import app.l2nx.highfive.couple.CoupleSettings;
import app.l2nx.highfive.cursedweapon.CursedWeaponSettings;
import app.l2nx.highfive.death.DeathSettings;
import app.l2nx.highfive.enchant.AttributeSettings;
import app.l2nx.highfive.enchant.EnchantSettings;
import app.l2nx.highfive.enchant.SkillEnchantSettings;
import app.l2nx.highfive.fame.FameSettings;
import app.l2nx.highfive.fishing.FishingSettings;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.hellbound.HellboundSettings;
import app.l2nx.highfive.html.EntryNewsSettings;
import app.l2nx.highfive.html.LanguageSettings;
import app.l2nx.highfive.item.AugmentationSettings;
import app.l2nx.highfive.item.FreightSettings;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.SoulCrystalSettings;
import app.l2nx.highfive.item.TransmogSettings;
import app.l2nx.highfive.item.WarehouseSettings;
import app.l2nx.highfive.itemauction.ItemAuctionSettings;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.loot.LootSettings;
import app.l2nx.highfive.manor.ManorSettings;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiegeSettings;
import app.l2nx.highfive.mechanics.stats.StatSettings;
import app.l2nx.highfive.mechanics.undergroundColiseum.UndergroundColiseumSettings;
import app.l2nx.highfive.message.WelcomeSettings;
import app.l2nx.highfive.minigame.BlockCheckerSettings;
import app.l2nx.highfive.minigame.LotterySettings;
import app.l2nx.highfive.minigame.MonsterRaceSettings;
import app.l2nx.highfive.mount.MountSettings;
import app.l2nx.highfive.movement.KeyboardSettings;
import app.l2nx.highfive.movement.TalkPauseSettings;
import app.l2nx.highfive.npc.MonsterSettings;
import app.l2nx.highfive.npc.NpcMultipliersSettings;
import app.l2nx.highfive.npc.NpcSettings;
import app.l2nx.highfive.npcservice.SchemeBufferSettings;
import app.l2nx.highfive.olympiad.OlympiadSettings;
import app.l2nx.highfive.party.PartySettings;
import app.l2nx.highfive.party.PartyXpSettings;
import app.l2nx.highfive.penalty.GradePenaltySettings;
import app.l2nx.highfive.pet.PetSettings;
import app.l2nx.highfive.pet.SummonSettings;
import app.l2nx.highfive.petition.PetitionSettings;
import app.l2nx.highfive.playerclass.SubclassSettings;
import app.l2nx.highfive.punishment.BotReportSettings;
import app.l2nx.highfive.punishment.CaptchaSettings;
import app.l2nx.highfive.punishment.JailSettings;
import app.l2nx.highfive.pvp.PvpSettings;
import app.l2nx.highfive.quest.QuestSettings;
import app.l2nx.highfive.quest.TutorialSettings;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.recipe.CraftingSettings;
import app.l2nx.highfive.reflection.ReflectionSettings;
import app.l2nx.highfive.residence.ClanHallSettings;
import app.l2nx.highfive.residence.FortressSettings;
import app.l2nx.highfive.sevensigns.RiftSettings;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import app.l2nx.highfive.shop.ShopSettings;
import app.l2nx.highfive.shortcut.KeyMappingSettings;
import app.l2nx.highfive.siege.FortSiegeSettings;
import app.l2nx.highfive.siege.SiegeSettings;
import app.l2nx.highfive.skill.EffectSettings;
import app.l2nx.highfive.skill.RaidBossSupportSettings;
import app.l2nx.highfive.skill.SkillCheckSettings;
import app.l2nx.highfive.skill.SkillLearningSettings;
import app.l2nx.highfive.skill.SkillTimesSettings;
import app.l2nx.highfive.skill.TriggerSkillSettings;
import app.l2nx.highfive.teleport.TeleportSettings;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.trade.BuffSaleSettings;
import app.l2nx.highfive.trade.OfflineTradeSettings;
import app.l2nx.highfive.trade.PrivateStoreDistanceSettings;
import app.l2nx.highfive.trade.PrivateStoreSlotsSettings;
import app.l2nx.highfive.util.FloodProtectionSettings;
import app.l2nx.highfive.vehicle.VehicleSettings;
import app.l2nx.highfive.vitality.NevitSettings;
import app.l2nx.highfive.vitality.VitalitySettings;
import jakarta.validation.Validation;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

/** The settings of the game that are no {@code .ini} files any more, in place before the first bean is made. */
public class GameSettings implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    public static final Setting<DevelopmentSettings> DEVELOPMENT = Setting.of(DevelopmentSettings.class);

    public static final Setting<GeoEditorSettings> GEO_EDITOR = Setting.of(GeoEditorSettings.class);

    public static final Setting<ListingSettings> LISTING = Setting.of(ListingSettings.class);

    public static final Setting<NameSettings> NAMES = Setting.of(NameSettings.class);

    public static final Setting<AccountSettings> ACCOUNTS = Setting.of(AccountSettings.class);

    public static final Setting<HardwareIdSettings> HARDWARE_ID = Setting.of(HardwareIdSettings.class);

    public static final Setting<CharacterCreationSettings> CHARACTER_CREATION =
            Setting.of(CharacterCreationSettings.class);

    public static final Setting<PlayersPerAddressSettings> PLAYERS_PER_ADDRESS =
            Setting.of(PlayersPerAddressSettings.class);

    public static final Setting<ChatModerationSettings> CHAT_MODERATION = Setting.of(ChatModerationSettings.class);

    public static final Setting<LanguageSettings> LANGUAGES = Setting.of(LanguageSettings.class);

    public static final Setting<PrivateStoreDistanceSettings> PRIVATE_STORE_DISTANCE =
            Setting.of(PrivateStoreDistanceSettings.class);

    public static final Setting<UndergroundColiseumSettings> UNDERGROUND_COLISEUM =
            Setting.of(UndergroundColiseumSettings.class);

    public static final Setting<ClanHallSiegeSettings> CLAN_HALL_SIEGE = Setting.of(ClanHallSiegeSettings.class);

    public static final Setting<FloodProtectionSettings> FLOOD_PROTECTION = Setting.of(FloodProtectionSettings.class);

    public static final Setting<PvpSettings> PVP = Setting.of(PvpSettings.class);

    public static final Setting<RaidBossSettings> RAID_BOSS = Setting.of(RaidBossSettings.class);

    public static final Setting<GraciaSettings> GRACIA = Setting.of(GraciaSettings.class);

    public static final Setting<RaidBossSupportSettings> RAID_BOSS_SUPPORT = Setting.of(RaidBossSupportSettings.class);

    public static final Setting<OlympiadSettings> OLYMPIAD = Setting.of(OlympiadSettings.class);

    public static final Setting<RatesSettings> RATES = Setting.of(RatesSettings.class);

    public static final Setting<PetitionSettings> PETITION = Setting.of(PetitionSettings.class);

    public static final Setting<DeathSettings> DEATH = Setting.of(DeathSettings.class);

    public static final Setting<RespawnSettings> RESPAWN = Setting.of(RespawnSettings.class);

    public static final Setting<KeyboardSettings> KEYBOARD = Setting.of(KeyboardSettings.class);

    public static final Setting<TutorialSettings> TUTORIAL = Setting.of(TutorialSettings.class);

    public static final Setting<GradePenaltySettings> GRADE_PENALTY = Setting.of(GradePenaltySettings.class);

    public static final Setting<KeyMappingSettings> KEY_MAPPING = Setting.of(KeyMappingSettings.class);

    public static final Setting<SilenceSettings> SILENCE = Setting.of(SilenceSettings.class);

    public static final Setting<TriggerSkillSettings> TRIGGER_SKILL = Setting.of(TriggerSkillSettings.class);

    public static final Setting<TeleportSettings> TELEPORT = Setting.of(TeleportSettings.class);

    public static final Setting<LootSettings> LOOT = Setting.of(LootSettings.class);

    public static final Setting<ItemSettings> ITEM = Setting.of(ItemSettings.class);

    public static final Setting<CharacterDeletionSettings> CHARACTER_DELETION =
            Setting.of(CharacterDeletionSettings.class);

    public static final Setting<PartyXpSettings> PARTY_XP = Setting.of(PartyXpSettings.class);

    public static final Setting<SkillLearningSettings> SKILL_LEARNING = Setting.of(SkillLearningSettings.class);

    public static final Setting<SubclassSettings> SUBCLASS = Setting.of(SubclassSettings.class);

    public static final Setting<FakeDeathSettings> FAKE_DEATH = Setting.of(FakeDeathSettings.class);

    public static final Setting<EffectSettings> EFFECTS = Setting.of(EffectSettings.class);

    public static final Setting<CombatSettings> COMBAT = Setting.of(CombatSettings.class);

    public static final Setting<SkillTimesSettings> SKILL_TIMES = Setting.of(SkillTimesSettings.class);

    public static final Setting<ClanSettings> CLAN = Setting.of(ClanSettings.class);

    public static final Setting<PartySettings> PARTY = Setting.of(PartySettings.class);

    public static final Setting<KarmaSettings> KARMA = Setting.of(KarmaSettings.class);

    public static final Setting<FameSettings> FAME = Setting.of(FameSettings.class);

    public static final Setting<HigherMonsterSettings> HIGHER_MONSTERS = Setting.of(HigherMonsterSettings.class);

    public static final Setting<NpcSettings> NPC = Setting.of(NpcSettings.class);

    public static final Setting<MonsterSettings> MONSTER = Setting.of(MonsterSettings.class);

    public static final Setting<PetSettings> PET = Setting.of(PetSettings.class);

    public static final Setting<SevenSignsSettings> SEVEN_SIGNS = Setting.of(SevenSignsSettings.class);

    public static final Setting<AdminSettings> ADMIN = Setting.of(AdminSettings.class);

    public static final Setting<AuditSettings> AUDIT = Setting.of(AuditSettings.class);

    public static final Setting<SkillCheckSettings> SKILL_CHECK = Setting.of(SkillCheckSettings.class);

    public static final Setting<JailSettings> JAIL = Setting.of(JailSettings.class);

    public static final Setting<ChatSettings> CHAT = Setting.of(ChatSettings.class);

    public static final Setting<ShopSettings> SHOP = Setting.of(ShopSettings.class);

    public static final Setting<ReflectionSettings> REFLECTION = Setting.of(ReflectionSettings.class);

    public static final Setting<WorldRegionSettings> WORLD_REGIONS = Setting.of(WorldRegionSettings.class);

    public static final Setting<QuestSettings> QUEST = Setting.of(QuestSettings.class);

    public static final Setting<FishingSettings> FISHING = Setting.of(FishingSettings.class);

    public static final Setting<VehicleSettings> VEHICLE = Setting.of(VehicleSettings.class);

    public static final Setting<CursedWeaponSettings> CURSED_WEAPON = Setting.of(CursedWeaponSettings.class);

    public static final Setting<MonsterRaceSettings> MONSTER_RACE = Setting.of(MonsterRaceSettings.class);

    public static final Setting<CommunityBoardSettings> COMMUNITY_BOARD = Setting.of(CommunityBoardSettings.class);

    public static final Setting<EntryNewsSettings> ENTRY_NEWS = Setting.of(EntryNewsSettings.class);

    public static final Setting<ManorSettings> MANOR = Setting.of(ManorSettings.class);

    public static final Setting<LotterySettings> LOTTERY = Setting.of(LotterySettings.class);

    public static final Setting<ItemAuctionSettings> ITEM_AUCTION = Setting.of(ItemAuctionSettings.class);

    public static final Setting<RiftSettings> RIFT = Setting.of(RiftSettings.class);

    public static final Setting<SkillEnchantSettings> SKILL_ENCHANT = Setting.of(SkillEnchantSettings.class);

    public static final Setting<BirthdaySettings> BIRTHDAY = Setting.of(BirthdaySettings.class);

    public static final Setting<BlockCheckerSettings> BLOCK_CHECKER = Setting.of(BlockCheckerSettings.class);

    public static final Setting<HellboundSettings> HELLBOUND = Setting.of(HellboundSettings.class);

    public static final Setting<BotReportSettings> BOT_REPORTS = Setting.of(BotReportSettings.class);

    public static final Setting<ClanHallSettings> CLAN_HALL = Setting.of(ClanHallSettings.class);

    public static final Setting<FortressSettings> FORTRESS = Setting.of(FortressSettings.class);

    public static final Setting<MountSettings> MOUNT = Setting.of(MountSettings.class);

    public static final Setting<TalkPauseSettings> TALK_PAUSE = Setting.of(TalkPauseSettings.class);

    public static final Setting<InventorySettings> INVENTORY = Setting.of(InventorySettings.class);

    public static final Setting<WarehouseSettings> WAREHOUSE = Setting.of(WarehouseSettings.class);

    public static final Setting<FreightSettings> FREIGHT = Setting.of(FreightSettings.class);

    public static final Setting<PrivateStoreSlotsSettings> PRIVATE_STORE_SLOTS =
            Setting.of(PrivateStoreSlotsSettings.class);

    public static final Setting<StatSettings> STAT = Setting.of(StatSettings.class);

    public static final Setting<ExperienceSettings> EXPERIENCE = Setting.of(ExperienceSettings.class);

    public static final Setting<LevelSettings> LEVEL = Setting.of(LevelSettings.class);

    public static final Setting<EnchantSettings> ENCHANT = Setting.of(EnchantSettings.class);

    public static final Setting<AttributeSettings> ATTRIBUTE = Setting.of(AttributeSettings.class);

    public static final Setting<AugmentationSettings> AUGMENTATION = Setting.of(AugmentationSettings.class);

    public static final Setting<SoulCrystalSettings> SOUL_CRYSTAL = Setting.of(SoulCrystalSettings.class);

    public static final Setting<CraftingSettings> CRAFTING = Setting.of(CraftingSettings.class);

    public static final Setting<DeathPenaltySettings> DEATH_PENALTY = Setting.of(DeathPenaltySettings.class);
    public static final Setting<SummonSettings> SUMMON = Setting.of(SummonSettings.class);

    public static final Setting<VitalitySettings> VITALITY = Setting.of(VitalitySettings.class);

    public static final Setting<NevitSettings> NEVIT = Setting.of(NevitSettings.class);
    public static final Setting<DatapackSettings> DATAPACK = Setting.of(DatapackSettings.class);

    public static final Setting<ScheduledRestartSettings> SCHEDULED_RESTART =
            Setting.of(ScheduledRestartSettings.class);

    public static final Setting<RestartUnderLoadSettings> RESTART_UNDER_LOAD =
            Setting.of(RestartUnderLoadSettings.class);

    public static final Setting<SiegeSettings> SIEGE = Setting.of(SiegeSettings.class);

    public static final Setting<FortSiegeSettings> FORT_SIEGE = Setting.of(FortSiegeSettings.class);

    public static final Setting<PlayerCommandSettings> PLAYER_COMMANDS = Setting.of(PlayerCommandSettings.class);

    public static final Setting<WelcomeSettings> WELCOME = Setting.of(WelcomeSettings.class);

    public static final Setting<SchemeBufferSettings> SCHEME_BUFFER = Setting.of(SchemeBufferSettings.class);

    public static final Setting<BuffSaleSettings> BUFF_SALE = Setting.of(BuffSaleSettings.class);

    public static final Setting<TransmogSettings> TRANSMOG = Setting.of(TransmogSettings.class);

    public static final Setting<CoupleSettings> COUPLE = Setting.of(CoupleSettings.class);

    public static final Setting<CaptchaSettings> CAPTCHA = Setting.of(CaptchaSettings.class);

    public static final Setting<AutoHuntSettings> AUTO_HUNT = Setting.of(AutoHuntSettings.class);

    public static final Setting<AutoPotionSettings> AUTO_POTIONS = Setting.of(AutoPotionSettings.class);

    public static final Setting<OfflinePlaySettings> OFFLINE_PLAY = Setting.of(OfflinePlaySettings.class);

    public static final Setting<OfflineTradeSettings> OFFLINE_TRADE = Setting.of(OfflineTradeSettings.class);

    public static final Setting<ChampionSettings> CHAMPION = Setting.of(ChampionSettings.class);

    public static final Setting<PremiumSettings> PREMIUM = Setting.of(PremiumSettings.class);

    public static final Setting<PremiumRatesSettings> PREMIUM_RATES = Setting.of(PremiumRatesSettings.class);

    public static final Setting<PcCafeSettings> PC_CAFE = Setting.of(PcCafeSettings.class);

    public static final Setting<NpcMultipliersSettings> NPC_MULTIPLIERS = Setting.of(NpcMultipliersSettings.class);

    public static final Setting<ClassBalanceSettings> CLASS_BALANCE = Setting.of(ClassBalanceSettings.class);

    static final List<Setting<?>> RELOADABLE = List.of(
            DEVELOPMENT,
            GEO_EDITOR,
            LISTING,
            NAMES,
            ACCOUNTS,
            HARDWARE_ID,
            CHARACTER_CREATION,
            PLAYERS_PER_ADDRESS,
            CHAT_MODERATION,
            LANGUAGES,
            PRIVATE_STORE_DISTANCE,
            UNDERGROUND_COLISEUM,
            CLAN_HALL_SIEGE,
            FLOOD_PROTECTION,
            PVP,
            RAID_BOSS,
            GRACIA,
            RAID_BOSS_SUPPORT,
            OLYMPIAD,
            RATES,
            PETITION,
            DEATH,
            RESPAWN,
            KEYBOARD,
            GRADE_PENALTY,
            KEY_MAPPING,
            SILENCE,
            TRIGGER_SKILL,
            TELEPORT,
            LOOT,
            ITEM,
            CHARACTER_DELETION,
            PARTY_XP,
            SKILL_LEARNING,
            SUBCLASS,
            FAKE_DEATH,
            EFFECTS,
            COMBAT,
            CLAN,
            PARTY,
            KARMA,
            FAME,
            HIGHER_MONSTERS,
            NPC,
            MONSTER,
            PET,
            SEVEN_SIGNS,
            ADMIN,
            AUDIT,
            SKILL_CHECK,
            JAIL,
            CHAT,
            SHOP,
            REFLECTION,
            QUEST,
            FISHING,
            VEHICLE,
            CURSED_WEAPON,
            MONSTER_RACE,
            COMMUNITY_BOARD,
            ENTRY_NEWS,
            MANOR,
            LOTTERY,
            ITEM_AUCTION,
            RIFT,
            SKILL_ENCHANT,
            BIRTHDAY,
            BLOCK_CHECKER,
            HELLBOUND,
            BOT_REPORTS,
            CLAN_HALL,
            FORTRESS,
            MOUNT,
            WAREHOUSE,
            WELCOME,
            SCHEME_BUFFER,
            TALK_PAUSE,
            INVENTORY,
            FREIGHT,
            PRIVATE_STORE_SLOTS,
            STAT,
            EXPERIENCE,
            ENCHANT,
            ATTRIBUTE,
            AUGMENTATION,
            SOUL_CRYSTAL,
            CRAFTING,
            DEATH_PENALTY,
            SUMMON,
            VITALITY,
            NEVIT,
            CHAMPION,
            PREMIUM_RATES,
            PC_CAFE,
            NPC_MULTIPLIERS,
            CLASS_BALANCE);

    /** Those without a constant beans take through their constructor. Here they are checked before the first bean is made. */
    static final List<Setting<?>> OF_THE_START = List.of(
            DATAPACK,
            SCHEDULED_RESTART,
            RESTART_UNDER_LOAD,
            Setting.of(GeoSettings.class),
            Setting.of(GameClientSettings.class),
            Setting.of(RegistrationSettings.class),
            SIEGE,
            FORT_SIEGE,
            Setting.of(TerritoryWarSettings.class),
            TUTORIAL,
            SKILL_TIMES,
            WORLD_REGIONS,
            PLAYER_COMMANDS,
            BUFF_SALE,
            TRANSMOG,
            COUPLE,
            CAPTCHA,
            AUTO_HUNT,
            AUTO_POTIONS,
            OFFLINE_PLAY,
            OFFLINE_TRADE,
            LEVEL,
            PREMIUM);

    private static final Path FOLDER = Path.of("config");
    static final String MOVED = "moved-settings.txt";

    /** Files that move by parts: what is left in them is still read. */
    // TODO: goes with the last .ini file.
    static final Set<String> STILL_READ = Set.of("Custom/CommunityBoard.ini");

    // Set before the start makes its first thread; the background part of a reload asks it.
    private static ConfigurableEnvironment environment = new StandardEnvironment();

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        MovedSettings.read(context.getClassLoader(), MOVED).check(FOLDER, STILL_READ);
        environment = context.getEnvironment();
        settings(OF_THE_START).read(environment).putInPlace().run();
        settings(RELOADABLE).read(environment).putInPlace().run();
    }

    /** Changes nothing. @throws RuntimeException when a value is bad */
    static void check(ConfigurableEnvironment environment) {
        settings(OF_THE_START).read(environment);
        settings(RELOADABLE).read(environment);
    }

    static ReloadableSettings.Read readAgain() {
        return settings(RELOADABLE).readAgain(environment, GameSettings.class.getClassLoader());
    }

    private static ReloadableSettings settings(List<Setting<?>> settings) {
        return new ReloadableSettings(
                settings,
                new SpringValidatorAdapter(
                        Validation.buildDefaultValidatorFactory().getValidator()));
    }
}
