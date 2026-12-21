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
package app.l2nx.highfive.handler;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.EnumMap;
import java.util.Map;

/**
 * This class handles all chat handlers
 * @author durgus
 */
@SingleWriter
public class ChatHandler implements IHandler<IChatHandler, ChatType> {
    private final Map<ChatType, IChatHandler> datatable = new EnumMap<>(ChatType.class);

    /**
     * Singleton constructor
     */
    protected ChatHandler() {}

    /**
     * Register a new chat handler
     * @param handler
     */
    @Override
    public void registerHandler(IChatHandler handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        for (ChatType type : handler.getChatTypeList()) {
            datatable.put(type, handler);
        }
    }

    @Override
    public void removeHandler(IChatHandler handler) {
        WorldPartition.assertOwner();
        for (ChatType type : handler.getChatTypeList()) {
            datatable.remove(type);
        }
    }

    /**
     * Get the chat handler for the given chat type
     * @param chatType
     * @return
     */
    @Override
    public IChatHandler getHandler(ChatType chatType) {
        WorldPartition.assertOwner();
        return datatable.get(chatType);
    }

    /**
     * Returns the size
     * @return
     */
    @Override
    public int size() {
        WorldPartition.assertOwner();
        return datatable.size();
    }

    public static ChatHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final ChatHandler INSTANCE = new ChatHandler();
    }
}
