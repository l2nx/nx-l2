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
package app.l2nx.highfive.config;

import app.l2nx.highfive.config.custom.AllowedPlayerRacesConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.AutoPotionsConfig;
import app.l2nx.highfive.config.custom.BankingConfig;
import app.l2nx.highfive.config.custom.BossAnnouncementsConfig;
import app.l2nx.highfive.config.custom.CancelReturnConfig;
import app.l2nx.highfive.config.custom.CaptchaConfig;
import app.l2nx.highfive.config.custom.ChampionMonstersConfig;
import app.l2nx.highfive.config.custom.ChatModerationConfig;
import app.l2nx.highfive.config.custom.ClassBalanceConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.config.custom.DelevelManagerConfig;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.config.custom.ExperienceCommandConfig;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.config.custom.FindPvpConfig;
import app.l2nx.highfive.config.custom.FreeMountsConfig;
import app.l2nx.highfive.config.custom.HellboundStatusConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.config.custom.NoblessMasterConfig;
import app.l2nx.highfive.config.custom.NpcStatMultipliersConfig;
import app.l2nx.highfive.config.custom.OfflinePlayConfig;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.config.custom.OnlineInfoConfig;
import app.l2nx.highfive.config.custom.PasswordChangeConfig;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.config.custom.PrivateStoreRangeConfig;
import app.l2nx.highfive.config.custom.PvpAnnounceConfig;
import app.l2nx.highfive.config.custom.PvpRewardItemConfig;
import app.l2nx.highfive.config.custom.PvpTitleColorConfig;
import app.l2nx.highfive.config.custom.RandomSpawnsConfig;
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.config.custom.SchemeBufferConfig;
import app.l2nx.highfive.config.custom.ScreenWelcomeMessageConfig;
import app.l2nx.highfive.config.custom.SellBuffsConfig;
import app.l2nx.highfive.config.custom.ServerTimeConfig;
import app.l2nx.highfive.config.custom.StartingLocationConfig;
import app.l2nx.highfive.config.custom.StartingTitleConfig;
import app.l2nx.highfive.config.custom.TransmogConfig;
import app.l2nx.highfive.config.custom.WalkerBotProtectionConfig;
import app.l2nx.highfive.config.custom.WarehouseSortingConfig;
import app.l2nx.highfive.config.custom.WeddingConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.reload.Reload;
import java.util.List;

/**
 * Central configuration loader for initializing all server configuration components.<br>
 * This class serves as the entry point for loading all server configuration settings from various configuration files.<br>
 * The configurations are typically located in the config directory within the server root folder.
 * @author Mobius
 */
public class ConfigLoader {
    /** In the order they are read: some take a value of an earlier one. */
    static final List<Settings> SETTINGS = List.of(
            new Settings(ConquerableHallSiegeConfig.class, ConquerableHallSiegeConfig::load),
            new Settings(DevelopmentConfig.class, DevelopmentConfig::load),
            new Settings(FeatureConfig.class, FeatureConfig::load),
            new Settings(FloodProtectorConfig.class, FloodProtectorConfig::load),
            new Settings(GeneralConfig.class, GeneralConfig::load),
            new Settings(GeoEngineConfig.class, GeoEngineConfig::load),
            new Settings(GraciaSeedsConfig.class, GraciaSeedsConfig::load),
            new Settings(GrandBossConfig.class, GrandBossConfig::load),
            new Settings(NpcConfig.class, NpcConfig::load),
            new Settings(OlympiadConfig.class, OlympiadConfig::load),
            new Settings(PlayerConfig.class, PlayerConfig::load),
            new Settings(PvpConfig.class, PvpConfig::load),
            new Settings(RatesConfig.class, RatesConfig::load),
            new Settings(UndergroundColiseumConfig.class, UndergroundColiseumConfig::load),
            new Settings(AllowedPlayerRacesConfig.class, AllowedPlayerRacesConfig::load),
            new Settings(AutoPlayConfig.class, AutoPlayConfig::load),
            new Settings(AutoPotionsConfig.class, AutoPotionsConfig::load),
            new Settings(BankingConfig.class, BankingConfig::load),
            new Settings(BossAnnouncementsConfig.class, BossAnnouncementsConfig::load),
            new Settings(CancelReturnConfig.class, CancelReturnConfig::load),
            new Settings(CaptchaConfig.class, CaptchaConfig::load),
            new Settings(ChampionMonstersConfig.class, ChampionMonstersConfig::load),
            new Settings(ChatModerationConfig.class, ChatModerationConfig::load),
            new Settings(ClassBalanceConfig.class, ClassBalanceConfig::load),
            new Settings(CommunityBoardConfig.class, CommunityBoardConfig::load),
            new Settings(DelevelManagerConfig.class, DelevelManagerConfig::load),
            new Settings(DualboxCheckConfig.class, DualboxCheckConfig::load),
            new Settings(ExperienceCommandConfig.class, ExperienceCommandConfig::load),
            new Settings(FactionSystemConfig.class, FactionSystemConfig::load),
            new Settings(FakePlayersConfig.class, FakePlayersConfig::load),
            new Settings(FindPvpConfig.class, FindPvpConfig::load),
            new Settings(FreeMountsConfig.class, FreeMountsConfig::load),
            new Settings(HellboundStatusConfig.class, HellboundStatusConfig::load),
            new Settings(MerchantZeroSellPriceConfig.class, MerchantZeroSellPriceConfig::load),
            new Settings(MultilingualSupportConfig.class, MultilingualSupportConfig::load),
            new Settings(NoblessMasterConfig.class, NoblessMasterConfig::load),
            new Settings(NpcStatMultipliersConfig.class, NpcStatMultipliersConfig::load),
            new Settings(OfflinePlayConfig.class, OfflinePlayConfig::load),
            new Settings(OfflineTradeConfig.class, OfflineTradeConfig::load),
            new Settings(OnlineInfoConfig.class, OnlineInfoConfig::load),
            new Settings(PasswordChangeConfig.class, PasswordChangeConfig::load),
            new Settings(PremiumSystemConfig.class, PremiumSystemConfig::load),
            new Settings(PrivateStoreRangeConfig.class, PrivateStoreRangeConfig::load),
            new Settings(PvpAnnounceConfig.class, PvpAnnounceConfig::load),
            new Settings(PvpRewardItemConfig.class, PvpRewardItemConfig::load),
            new Settings(PvpTitleColorConfig.class, PvpTitleColorConfig::load),
            new Settings(RandomSpawnsConfig.class, RandomSpawnsConfig::load),
            new Settings(RebirthConfig.class, RebirthConfig::load),
            new Settings(SchemeBufferConfig.class, SchemeBufferConfig::load),
            new Settings(ScreenWelcomeMessageConfig.class, ScreenWelcomeMessageConfig::load),
            new Settings(SellBuffsConfig.class, SellBuffsConfig::load),
            new Settings(ServerTimeConfig.class, ServerTimeConfig::load),
            new Settings(StartingLocationConfig.class, StartingLocationConfig::load),
            new Settings(StartingTitleConfig.class, StartingTitleConfig::load),
            new Settings(TransmogConfig.class, TransmogConfig::load),
            new Settings(WalkerBotProtectionConfig.class, WalkerBotProtectionConfig::load),
            new Settings(WarehouseSortingConfig.class, WarehouseSortingConfig::load),
            new Settings(WeddingConfig.class, WeddingConfig::load));

    /** Needs loaded item templates, so at start it runs after the settings, not inside {@link #init()}. */
    public static void checkItemTemplates() {
        GeneralConfig.checkBirthdayGift(itemTemplateId -> ItemData.getInstance().getTemplate(itemTemplateId) != null);
    }

    public static void init() {
        ServerConfig.load();
        SETTINGS.forEach(settings -> settings.load().run());
        DualboxCheckConfig.DUALBOX_CHECK_WHITELIST = DualboxCheckConfig.readWhitelist(false);
    }

    public static Reload<ConfigFiles> reload() {
        return new ConfigReload(SETTINGS);
    }

    record Settings(Class<?> type, Runnable load) {}
}
