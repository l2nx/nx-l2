/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ZoneManager;
import java.util.List;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.mockito.MockedStatic;

/**
 * Zones and options of items that hold nothing, for a test that comes past them. The real ones refuse to load without the
 * skills, items and clan halls their files name. {@link ExtendWith} it.
 */
public final class EmptyDatapackExtension implements BeforeEachCallback, AfterEachCallback {
    private List<MockedStatic<?>> bound = List.of();

    @Override
    public void beforeEach(ExtensionContext context) {
        final MockedStatic<OptionData> options =
                mockStatic(OptionData.class, withSettings().stubOnly());
        final MockedStatic<EnchantItemOptionsData> enchants =
                mockStatic(EnchantItemOptionsData.class, withSettings().stubOnly());
        final MockedStatic<ZoneManager> zones =
                mockStatic(ZoneManager.class, withSettings().stubOnly());
        bound = List.of(options, enchants, zones);

        final OptionData noOptions = mock(OptionData.class, withSettings().stubOnly());
        options.when(OptionData::getInstance).thenReturn(noOptions);
        final EnchantItemOptionsData noEnchants =
                mock(EnchantItemOptionsData.class, withSettings().stubOnly());
        enchants.when(EnchantItemOptionsData::getInstance).thenReturn(noEnchants);
        final ZoneRegion nowhere = mock(ZoneRegion.class, withSettings().stubOnly());
        final ZoneManager noZones = mock(ZoneManager.class, withSettings().stubOnly());
        when(noZones.getRegion(any(ILocational.class))).thenReturn(nowhere);
        when(noZones.getRegion(anyInt(), anyInt())).thenReturn(nowhere);
        zones.when(ZoneManager::getInstance).thenReturn(noZones);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        bound.forEach(MockedStatic::close);
        bound = List.of();
    }
}
