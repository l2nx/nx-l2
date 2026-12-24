/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.character.view.DiceRolled;
import app.l2nx.highfive.character.view.MountChanged;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.character.view.TitleChanged;
import app.l2nx.highfive.combat.view.StatusIconsShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.view.CalculatorShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Dice;
import app.l2nx.highfive.network.protocol.p267.serverpackets.EtcStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GMViewCharacterInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NewCharacterSuccess;
import app.l2nx.highfive.network.protocol.p267.serverpackets.NicknameChanged;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetStatusShow;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetitionVotePacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Ride;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetSummonRemainTime;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowCalculator;
import app.l2nx.highfive.network.protocol.p267.serverpackets.UserInfo;
import app.l2nx.highfive.pet.view.ServitorTimeShown;
import app.l2nx.highfive.pet.view.SummonWindowShown;
import app.l2nx.highfive.petition.view.PetitionRatingAsked;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CharacterMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(StartingClassesShown.class, NewCharacterSuccess::new),
                shared(CharacterInspected.class, GMViewCharacterInfo::new),
                perViewer(OwnStateShown.class, CharacterMappers::ownState),
                shared(SummonWindowShown.class, PetStatusShow::new),
                shared(ServitorTimeShown.class, SetSummonRemainTime::new),
                shared(DiceRolled.class, Dice::new),
                shared(CalculatorShown.class, event -> new ShowCalculator(event.itemTemplateId())),
                shared(PetitionRatingAsked.class, _ -> PetitionVotePacket.STATIC_PACKET),
                shared(TitleChanged.class, NicknameChanged::new),
                shared(MountChanged.class, Ride::new),
                shared(OwnVitalsShown.class, CharacterMappers::ownVitals),
                shared(StatusIconsShown.class, EtcStatusUpdate::new));
    }

    /** The event is about the character of the viewer, so its packets still read the character itself. */
    private static Object ownState(OwnStateShown event, GameClient viewer) {
        final Player player = viewer.getPlayer();
        return List.of(new UserInfo(player), new ExBrExtraUserInfo(event.handle(), event.looks()));
    }

    private static Object ownVitals(OwnVitalsShown event) {
        final VitalsView vitals = event.vitals();
        return new SStatusUpdate(
                event.handle(),
                List.of(
                        new Attribute(SStatusUpdate.MAX_HP, vitals.maxHp()),
                        new Attribute(SStatusUpdate.CUR_HP, (int) vitals.hp()),
                        new Attribute(SStatusUpdate.MAX_MP, vitals.maxMp()),
                        new Attribute(SStatusUpdate.CUR_MP, (int) vitals.mp()),
                        new Attribute(SStatusUpdate.MAX_CP, vitals.maxCp()),
                        new Attribute(SStatusUpdate.CUR_CP, (int) vitals.cp())));
    }
}
