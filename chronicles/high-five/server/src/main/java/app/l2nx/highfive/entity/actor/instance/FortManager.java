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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Fort.FortFunction;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.residence.RentDialog;
import app.l2nx.highfive.residence.Rental;
import app.l2nx.highfive.warehouse.SortedWarehouses;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.Warehouses;
import java.util.StringTokenizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * Fortress Foreman implementation used for: Area Teleports, Support Magic, Clan Warehouse, Exp Loss Reduction
 */
@Slf4j
@SingleWriter
public class FortManager extends Merchant {
    protected static final int COND_ALL_FALSE = 0;
    protected static final int COND_BUSY_BECAUSE_OF_SIEGE = 1;
    protected static final int COND_OWNER = 2;

    public FortManager(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.FortManager);
    }

    @Override
    public boolean isWarehouse() {
        WorldPartition.assertOwner();
        return true;
    }

    private void sendHtmlMessage(Player player, HtmlDialog html) {
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%npcId%", String.valueOf(getId()));
        player.showHtml(html);
    }

    @Override
    public void onBypassFeedback(Player player, String command) {
        WorldPartition.assertOwner();
        if (Talks.npcOf(player) != this) {
            return;
        }

        final int condition = validateCondition(player);
        if (condition <= COND_ALL_FALSE) {
            return;
        } else if (condition == COND_BUSY_BECAUSE_OF_SIEGE) {
            return;
        } else if (condition == COND_OWNER) {
            final StringTokenizer st = new StringTokenizer(command, " ");
            final String actualCommand = st.nextToken();
            String val = "";
            if (st.countTokens() >= 1) {
                val = st.nextToken();
            }

            if (isRefusedFunctions(player, actualCommand)) {
                return;
            }

            if (actualCommand.equalsIgnoreCase("expel")) {
                if (player.hasAccess(ClanAccess.CASTLE_BANISH)) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-expel.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    player.showHtml(html);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    player.showHtml(html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("banish_foreigner")) {
                if (player.hasAccess(ClanAccess.CASTLE_BANISH)) {
                    getFort().banishForeigners();
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-expeled.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    player.showHtml(html);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    player.showHtml(html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("receive_report")) {
                if (getFort().getFortState() < 2) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-report.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    if (!GameSettings.FORTRESS.get().isHeldForever()) {
                        final int hour = getFort().getTimeTillRebelArmy() / 3600;
                        final int minutes = (getFort().getTimeTillRebelArmy() - (hour * 3600)) / 60;
                        html.replace("%hr%", String.valueOf(hour));
                        html.replace("%min%", String.valueOf(minutes));
                    } else {
                        final int hour = getFort().getOwnedTime() / 3600;
                        final int minutes = (getFort().getOwnedTime() - (hour * 3600)) / 60;
                        html.replace("%hr%", String.valueOf(hour));
                        html.replace("%min%", String.valueOf(minutes));
                    }

                    player.showHtml(html);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-castlereport.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    int hour;
                    int minutes;
                    if (!GameSettings.FORTRESS.get().isHeldForever()) {
                        hour = getFort().getTimeTillRebelArmy() / 3600;
                        minutes = (getFort().getTimeTillRebelArmy() - (hour * 3600)) / 60;
                        html.replace("%hr%", String.valueOf(hour));
                        html.replace("%min%", String.valueOf(minutes));
                    } else {
                        hour = getFort().getOwnedTime() / 3600;
                        minutes = (getFort().getOwnedTime() - (hour * 3600)) / 60;
                        html.replace("%hr%", String.valueOf(hour));
                        html.replace("%min%", String.valueOf(minutes));
                    }

                    hour = (int) (getFort().getTimeTillNextFortUpdate() / 3600);
                    minutes = (int) ((getFort().getTimeTillNextFortUpdate() - (hour * 3600)) / 60);
                    html.replace("%castle%", getFort().getContractedCastle().getName());
                    html.replace("%hr2%", String.valueOf(hour));
                    html.replace("%min2%", String.valueOf(minutes));
                    player.showHtml(html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("operate_door")) {
                if (player.hasAccess(ClanAccess.CASTLE_OPEN_DOOR)) {
                    if (!val.isEmpty()) {
                        final boolean open = (Integer.parseInt(val) == 1);
                        while (st.hasMoreTokens()) {
                            getFort().openCloseDoor(player, Integer.parseInt(st.nextToken()), open);
                        }

                        if (open) {
                            final HtmlDialog html = new HtmlDialog(getObjectId());
                            html.setFile(player, "data/html/fortress/foreman-opened.htm");
                            html.replace("%objectId%", String.valueOf(getObjectId()));
                            player.showHtml(html);
                        } else {
                            final HtmlDialog html = new HtmlDialog(getObjectId());
                            html.setFile(player, "data/html/fortress/foreman-closed.htm");
                            html.replace("%objectId%", String.valueOf(getObjectId()));
                            player.showHtml(html);
                        }
                    } else {
                        final HtmlDialog html = new HtmlDialog(getObjectId());
                        html.setFile(
                                player, "data/html/fortress/" + getTemplate().getId() + "-d.htm");
                        html.replace("%objectId%", String.valueOf(getObjectId()));
                        html.replace("%npcname%", getName());
                        player.showHtml(html);
                    }
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
                    html.replace("%objectId%", String.valueOf(getObjectId()));
                    player.showHtml(html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("manage_vault")) {
                final HtmlDialog html = new HtmlDialog(getObjectId());
                if (player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)) {
                    if (val.equalsIgnoreCase("deposit")) {
                        Warehouses.showDeposit(player, WarehouseKind.CLAN);
                    } else if (val.equalsIgnoreCase("withdraw")) {
                        if (GameSettings.WAREHOUSE.get().sortsClan()) {
                            final String htmFile = "data/html/mods/WhSortedC.htm";
                            final String htmContent = HtmCache.getInstance().getHtm(player, htmFile);
                            if (htmContent != null) {
                                final HtmlDialog npcHtmlMessage = new HtmlDialog(getObjectId());
                                npcHtmlMessage.setHtml(htmContent);
                                npcHtmlMessage.replace("%objectId%", String.valueOf(getObjectId()));
                                player.showHtml(npcHtmlMessage);
                            } else {
                                log.warn("Missing htm: {} !", htmFile);
                            }
                        } else {
                            Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
                        }
                    } else {
                        html.setFile(player, "data/html/fortress/foreman-vault.htm");
                        sendHtmlMessage(player, html);
                    }
                } else {
                    html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.startsWith("WithdrawSortedC")) {
                if (player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)) {
                    SortedWarehouses.show(player, WarehouseKind.CLAN, command);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("functions")) {
                if (val.equalsIgnoreCase("tele")) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    final FortFunction func = getFort().getFunction(Fort.FUNC_TELEPORT);
                    if (func == null) {
                        html.setFile(player, "data/html/fortress/foreman-nac.htm");
                        sendHtmlMessage(player, html);
                    } else {
                        final int funcLvl = func.getLevel();
                        if (funcLvl > 0) {
                            final TeleportHolder holder =
                                    TeleporterData.getInstance().getHolder(getId(), "tel" + funcLvl);
                            if (holder != null) {
                                holder.showTeleportList(player, this, "npc_" + getObjectId() + "_goto");
                            }
                        }
                    }
                } else if (val.equalsIgnoreCase("support")) {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    if (getFort().getFunction(Fort.FUNC_SUPPORT) == null) {
                        html.setFile(player, "data/html/fortress/foreman-nac.htm");
                    } else {
                        html.setFile(
                                player,
                                "data/html/fortress/support"
                                        + getFort()
                                                .getFunction(Fort.FUNC_SUPPORT)
                                                .getLevel() + ".htm");
                        html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                    }

                    sendHtmlMessage(player, html);
                } else if (val.equalsIgnoreCase("back")) {
                    showChatWindow(player);
                } else {
                    final HtmlDialog html = new HtmlDialog(getObjectId());
                    html.setFile(player, "data/html/fortress/foreman-functions.htm");
                    if (getFort().getFunction(Fort.FUNC_RESTORE_EXP) != null) {
                        html.replace(
                                "%xp_regen%",
                                String.valueOf(getFort()
                                        .getFunction(Fort.FUNC_RESTORE_EXP)
                                        .getLevel()));
                    } else {
                        html.replace("%xp_regen%", "0");
                    }

                    if (getFort().getFunction(Fort.FUNC_RESTORE_HP) != null) {
                        html.replace(
                                "%hp_regen%",
                                String.valueOf(getFort()
                                        .getFunction(Fort.FUNC_RESTORE_HP)
                                        .getLevel()));
                    } else {
                        html.replace("%hp_regen%", "0");
                    }

                    if (getFort().getFunction(Fort.FUNC_RESTORE_MP) != null) {
                        html.replace(
                                "%mp_regen%",
                                String.valueOf(getFort()
                                        .getFunction(Fort.FUNC_RESTORE_MP)
                                        .getLevel()));
                    } else {
                        html.replace("%mp_regen%", "0");
                    }

                    sendHtmlMessage(player, html);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("manage")) {
                manage(player, val, st);
                return;
            } else if (actualCommand.equalsIgnoreCase("support")) {
                setTarget(player);
                Skill skill;
                if (val.isEmpty()) {
                    return;
                }

                try {
                    final int skillId = Integer.parseInt(val);
                    try {
                        if (getFort().getFunction(Fort.FUNC_SUPPORT) == null) {
                            return;
                        }

                        if (getFort().getFunction(Fort.FUNC_SUPPORT).getLevel() == 0) {
                            return;
                        }

                        final HtmlDialog html = new HtmlDialog(getObjectId());
                        int skillLevel = 0;
                        if (st.countTokens() >= 1) {
                            skillLevel = Integer.parseInt(st.nextToken());
                        }

                        skill = SkillData.getInstance().getSkill(skillId, skillLevel);
                        if (skill.hasEffectType(EffectType.SUMMON)) {
                            player.doCast(skill);
                        } else {
                            if ((skill.getMpConsume() + skill.getMpInitialConsume()) <= getCurrentMp()) {
                                doCast(skill);
                            } else {
                                html.setFile(player, "data/html/fortress/support-no_mana.htm");
                                html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                                sendHtmlMessage(player, html);
                                return;
                            }
                        }

                        html.setFile(player, "data/html/fortress/support-done.htm");
                        html.replace("%mp%", String.valueOf((int) getCurrentMp()));
                        sendHtmlMessage(player, html);
                    } catch (Exception e) {
                        player.tell(ServerText.INVALID_SKILL_LEVEL);
                    }
                } catch (Exception e) {
                    player.tell(ServerText.INVALID_SKILL_LEVEL);
                }
                return;
            } else if (actualCommand.equalsIgnoreCase("support_back")) {
                showSupport(player);
                return;
            } else if (actualCommand.equalsIgnoreCase("goto")) {
                final FortFunction func = getFort().getFunction(Fort.FUNC_TELEPORT);
                if (func == null) {
                    return;
                }

                final String listName = command.split(" ")[1];
                final TeleportHolder holder = TeleporterData.getInstance().getHolder(getId(), listName);
                if (holder == null) {
                    log.warn("{} requested unknown teleport list: {} for npc: {}!", player, listName, getId());
                    return;
                }

                holder.doTeleport(
                        player,
                        this,
                        st.hasMoreTokens() ? NumberUtils.toInt(st.nextToken().trim(), -1) : -1);
                return;
            }

            super.onBypassFeedback(player, command);
        }
    }

    /** A player who is refused is shown the page that says no. */
    private boolean isRefusedFunctions(Player player, String command) {
        final boolean function = command.equalsIgnoreCase("functions")
                || command.equalsIgnoreCase("support")
                || command.equalsIgnoreCase("support_back")
                || command.equalsIgnoreCase("goto");
        if (!function || player.hasAccess(ClanAccess.CASTLE_FUNCTIONS)) {
            return false;
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
        sendHtmlMessage(player, html);
        return true;
    }

    private void showSupport(Player player) {
        // The page stays open when the rent ends.
        final FortFunction support = getFort().getFunction(Fort.FUNC_SUPPORT);
        if ((support == null) || (support.getLevel() == 0)) {
            return;
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, "data/html/fortress/support" + support.getLevel() + ".htm");
        html.replace("%mp%", String.valueOf((int) getStatus().getCurrentMp()));
        sendHtmlMessage(player, html);
    }

    private void manage(Player player, String chosen, StringTokenizer asked) {
        if (!player.hasAccess(ClanAccess.CASTLE_MANAGE_FUNCTIONS)) {
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, "data/html/fortress/foreman-noprivs.htm");
            sendHtmlMessage(player, html);
            return;
        }
        if (chosen.equalsIgnoreCase("back")) {
            showChatWindow(player);
            return;
        }

        final RentDialog.Menu menu = RentDialog.Menu.of(chosen);
        if ((menu == null) || (menu == RentDialog.Menu.DECORATION)) {
            final HtmlDialog html = new HtmlDialog(getObjectId());
            html.setFile(player, "data/html/fortress/manage.htm");
            sendHtmlMessage(player, html);
            return;
        }
        RentDialog.OF_A_FORTRESS.open(player, this, new RentedFortress(getFort()), menu, asked);
    }

    @RequiredArgsConstructor
    private static final class RentedFortress implements RentDialog.Residence {
        private final Fort fortress;

        @Override
        public boolean hasOwner() {
            return fortress.getOwnerClan() != null;
        }

        @Override
        public int grade() {
            return 0;
        }

        @Override
        public FortFunction rented(Rental rental) {
            return fortress.getFunction(typeOf(rental));
        }

        @Override
        public boolean rent(Player player, Rental rental, int level, int fee, long periodMillis, boolean added) {
            return fortress.updateFunctions(player, typeOf(rental), level, fee, periodMillis, added);
        }

        private static int typeOf(Rental rental) {
            return switch (rental) {
                case HP -> Fort.FUNC_RESTORE_HP;
                case MP -> Fort.FUNC_RESTORE_MP;
                case EXP -> Fort.FUNC_RESTORE_EXP;
                case TELEPORT -> Fort.FUNC_TELEPORT;
                case SUPPORT -> Fort.FUNC_SUPPORT;
                case ITEMS, CURTAINS, FRONT_PLATFORM ->
                    throw new IllegalArgumentException("A fortress has no " + rental);
            };
        }
    }

    @Override
    public void showChatWindow(Player player) {
        WorldPartition.assertOwner();
        player.tell(ActionCancelled.INSTANCE);
        String filename = "data/html/fortress/foreman-no.htm";

        final int condition = validateCondition(player);
        if (condition > COND_ALL_FALSE) {
            if (condition == COND_BUSY_BECAUSE_OF_SIEGE) {
                filename = "data/html/fortress/foreman-busy.htm";
            } else if (condition == COND_OWNER) {
                filename = "data/html/fortress/foreman.htm";
            }
        }

        final HtmlDialog html = new HtmlDialog(getObjectId());
        html.setFile(player, filename);
        html.replace("%objectId%", String.valueOf(getObjectId()));
        html.replace("%npcname%", getName());
        player.showHtml(html);
    }

    protected int validateCondition(Player player) {
        if ((getFort() != null) && (getFort().getResidenceId() > 0) && (player.getClan() != null)) {
            if (getFort().getZone().isActive()) {
                return COND_BUSY_BECAUSE_OF_SIEGE;
            } else if ((getFort().getOwnerClan() != null)
                    && (getFort().getOwnerClan().getId() == player.getClanId())) {
                return COND_OWNER;
            }
        }

        return COND_ALL_FALSE;
    }
}
