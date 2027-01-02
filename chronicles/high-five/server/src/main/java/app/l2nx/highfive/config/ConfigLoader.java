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

import app.l2nx.highfive.character.BirthdaySettings;
import app.l2nx.highfive.config.custom.FreeMountsConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.config.custom.RebirthConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.fishing.FishingSettings;
import java.util.List;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * Central configuration loader for initializing all server configuration components.<br>
 * This class serves as the entry point for loading all server configuration settings from various configuration files.<br>
 * The configurations are typically located in the config directory within the server root folder.
 * @author Mobius
 */
public class ConfigLoader {
    /** In the order they are read: some take a value of an earlier one. */
    static final List<Settings> SETTINGS = List.of(
            new Settings(FreeMountsConfig.class, FreeMountsConfig::load),
            new Settings(MerchantZeroSellPriceConfig.class, MerchantZeroSellPriceConfig::load),
            new Settings(RebirthConfig.class, RebirthConfig::load));

    /** Needs loaded item templates, so at start it runs after the settings, not inside {@link #init()}. */
    public static void checkItemTemplates() {
        checkItemTemplates(GameSettings.BIRTHDAY.get(), GameSettings.FISHING.get());
    }

    /** @param read the settings of a reload, which are not in place yet */
    static void checkItemTemplates(ConfigurableEnvironment read) {
        final Binder binder = Binder.get(read);
        checkItemTemplates(
                binder.bindOrCreate(GameSettings.BIRTHDAY.prefix(), BirthdaySettings.class),
                binder.bindOrCreate(GameSettings.FISHING.prefix(), FishingSettings.class));
    }

    private static void checkItemTemplates(BirthdaySettings birthday, FishingSettings fishing) {
        checkItemTemplate(GameSettings.BIRTHDAY.prefix() + ".gift", birthday.gift());
        checkItemTemplate(
                GameSettings.FISHING.prefix() + ".championship.prize-item",
                fishing.championship().prizeItem());
    }

    private static void checkItemTemplate(String setting, int itemId) {
        if (ItemData.getInstance().getTemplate(itemId) == null) {
            throw new IllegalStateException(setting + " names no item template: " + itemId);
        }
    }

    public static void init() {
        ServerConfig.load();
        SETTINGS.forEach(settings -> settings.load().run());
    }

    public static ConfigReload reload() {
        return new ConfigReload(SETTINGS);
    }

    record Settings(Class<?> type, Runnable load) {}
}
