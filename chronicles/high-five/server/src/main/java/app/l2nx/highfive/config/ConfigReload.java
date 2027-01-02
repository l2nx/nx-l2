/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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

import app.l2nx.highfive.reload.Reload;
import java.io.IOException;
import java.util.List;
import lombok.Getter;

/** The settings and the words of the chat filter, read again while the server runs. */
public class ConfigReload implements Reload<ConfigFiles> {
    /** What the last reload has found changed and cannot change while the server runs. */
    @Getter
    private List<String> needsAStart = List.of();

    @Override
    public ConfigFiles read() throws IOException {
        return new ConfigFiles(ServerConfig.readChatFilter(), GameSettings.readAgain());
    }

    @Override
    public void swap(ConfigFiles files) {
        // First, since it alone can refuse: nothing has changed then.
        ConfigLoader.checkItemTemplates(files.settings().environment());
        ServerConfig.FILTER_LIST = files.chatFilter();
        files.settings().putInPlace().run();
        needsAStart = files.settings().start();
    }
}
