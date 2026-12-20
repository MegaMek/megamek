/*
 * Copyright (C) 2020-2026 The MegaMek Team. All Rights Reserved.
 *
 * This file is part of MegaMek.
 *
 * MegaMek is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License (GPL),
 * version 3 or (at your option) any later version,
 * as published by the Free Software Foundation.
 *
 * MegaMek is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * A copy of the GPL should have been included with this project;
 * if not, see <https://www.gnu.org/licenses/>.
 *
 * NOTICE: The MegaMek organization is a non-profit group of volunteers
 * creating free software for the BattleTech community.
 *
 * MechWarrior, BattleMech, `Mech and AeroTech are registered trademarks
 * of The Topps Company, Inc. All Rights Reserved.
 *
 * Catalyst Game Labs and the Catalyst Game Labs logo are trademarks of
 * InMediaRes Productions, LLC.
 *
 * MechWarrior Copyright Microsoft Corporation. MegaMek was created under
 * Microsoft's "Game Content Usage Rules"
 * <https://www.xbox.com/en-US/developers/rules> and it is not endorsed by or
 * affiliated with Microsoft.
 */
package megamek.client.ui.panels.phaseDisplay.lobby;

import static megamek.client.ui.Messages.getString;
import static megamek.client.ui.util.UIUtil.*;
import static megamek.common.options.PilotOptions.LVL3_ADVANTAGES;
import static megamek.common.options.PilotOptions.MD_ADVANTAGES;

import java.awt.Color;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.annotation.Nullable;
import megamek.SuiteOptions;
import megamek.client.Client;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.util.PlayerColour;
import megamek.client.ui.util.UIUtil;
import megamek.common.Player;
import megamek.common.alphaStrike.AlphaStrikeElement;
import megamek.common.battlefieldSupport.BattlefieldSupportAsset;
import megamek.common.board.Board;
import megamek.common.force.Force;
import megamek.common.force.Forces;
import megamek.common.game.Game;
import megamek.common.game.InGameObject;
import megamek.common.interfaces.ForceAssignable;
import megamek.common.interfaces.IStartingPositions;
import megamek.common.loaders.MapSettings;
import megamek.common.options.GameOptions;
import megamek.common.options.OptionsConstants;
import megamek.common.orders.LanceRole;
import megamek.common.orders.LanceRoles;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.*;
import megamek.common.util.CollectionUtil;
import megamek.common.util.CrewSkillSummaryUtil;

class LobbyMekCellFormatter {

    private static final GUIPreferences GUIP = GUIPreferences.getInstance();

    /**
     * Corner of the branch drawn before a carried or towed unit. Escaped to keep the source plain ASCII.
     */
    private static final String BRANCH_CORNER = "\u2514";

    /**
     * One length of branch. Repeated once per level, so a deeper load reads as a longer arm.
     */
    private static final String BRANCH_ARM = "\u2500";

    /**
     * Top of the bracket drawn on the first member of a masterless C3 network (C3i, NC3, Nova CEWS).
     */
    private static final String BRANCH_TOP = "\u250c";

    /**
     * Middle rung of the bracket drawn on inner members of a masterless C3 network.
     */
    private static final String BRANCH_TEE = "\u251c";

    /**
     * Stops a malformed C3 master chain from spinning while counting how deep a unit sits.
     */
    private static final int MAX_C3_DEPTH = 3;

    /**
     * Stops a malformed load loop from spinning while counting how deep a unit sits.
     */
    private static final int MAX_CARRIER_DEPTH = 16;

    private LobbyMekCellFormatter() {
    }

    static String unitTableEntry(InGameObject unit,
          ChatLounge lobby,
          boolean forceView,
          boolean compactView) {
        if (unit instanceof Entity) {
            return compactView ? formatUnitCompact((Entity) unit, lobby, forceView)
                  : formatUnitFull((Entity) unit, lobby, forceView);
        } else if (unit instanceof AlphaStrikeElement) {
            return MekTableASUnitEntry.fullEntry((AlphaStrikeElement) unit, lobby, forceView, compactView);
            // TODO : Provide a suitable lobby table entry
        } else {
            return "This type of object has currently no table entry.";
        }
    }

    static String pilotTableEntry(InGameObject unit,
          boolean compactView,
          boolean hide,
          boolean rpgSkills) {
        if (unit instanceof Entity) {
            return compactView ? formatPilotCompact((Entity) unit, hide, rpgSkills)
                  : formatPilotFull((Entity) unit, hide);
        } else if (unit instanceof AlphaStrikeElement) {
            // TODO : Provide a suitable lobby table entry
            return "AlphaStrikeElement " + ((AlphaStrikeElement) unit).getName();
        } else {
            return "This type of object has currently no table entry.";
        }
    }

    /**
     * Returns the branch drawn in front of a unit that rides on another, indented and lengthened by how deeply it sits.
     * A Mek inside a DropShip inside a JumpShip is drawn further in than the DropShip carrying it, so a stack reads as
     * a tree rather than a flat run of identical marks.
     */
    static String carriedBranch(Entity entity) {
        int depth = carriedDepth(entity);

        if (depth <= 0) {
            return "";
        }

        return "&nbsp;".repeat(depth) + BRANCH_CORNER + BRANCH_ARM.repeat(depth) + "&nbsp;";
    }

    /**
     * How many carriers sit above this unit: 1 for a DropShip in a JumpShip, 2 for a Mek inside that DropShip.
     */
    private static int carriedDepth(Entity entity) {
        int depth = 0;
        Entity current = entity;

        while ((current != null) && (depth < MAX_CARRIER_DEPTH)) {
            Entity carrier = carrierOf(current);

            if ((carrier == null) || (carrier.getId() == current.getId())) {
                break;
            }
            depth++;
            current = carrier;
        }

        return depth;
    }

    /**
     * The unit this one rides on, carried in a bay or towed behind, or {@code null} when neither.
     */
    private static Entity carrierOf(Entity entity) {
        if (entity.getGame() == null) {
            return null;
        }

        if (entity.getTransportId() != Entity.NONE) {
            return entity.getGame().getEntity(entity.getTransportId());
        }
        if (entity.getTractor() != Entity.NONE) {
            return entity.getGame().getEntity(entity.getTractor());
        }

        return null;
    }

    /**
     * Returns the tractor heading the train this unit is towed by, or {@code null} when it is not towed.
     * <p>
     * Deployment belongs to that tractor: a train goes where it goes. A trailer only gets a setting of its own once the
     * game starts and the tractor's is copied onto it, so the lobby has to read it from the head of the train.
     * </p>
     */
    private static Entity trainHeadOf(Entity entity) {
        if ((entity == null) || (entity.getGame() == null) || (entity.getTractor() == Entity.NONE)) {
            return null;
        }

        return entity.getGame().getEntity(entity.getTractor());
    }

    /**
     * Returns the branch drawn in front of a C3 network member, so a network reads as the tree from the rulebook's
     * configuration diagram. The C3 sorter wrapper keeps members adjacent in hierarchy order under every sorter, so the
     * branch always points at the row above it. Hierarchical C3 draws a corner per level below the network's top unit
     * (lance masters one level in, their slaves two). C3i, NC3 and Nova CEWS networks have no master, so their members
     * are drawn as a flat bracket instead: a top corner on the first member, rungs on inner members and a bottom corner
     * on the last, showing they belong together without inventing a hierarchy.
     */
    static String c3Branch(Entity entity) {
        if (!entity.hasAnyC3System()) {
            return "";
        }

        if (entity.hasNhC3()) {
            return peerNetworkBracket(entity);
        }

        int depth = c3Depth(entity);

        if (depth <= 0) {
            // The network's top unit opens the block with a top corner, the way a peer bracket opens - it heads
            // the tree rather than hanging from anything, but it should not look like an ordinary lone unit
            return hierarchicalNetworkTopBranch(entity);
        }

        return "&nbsp;".repeat(depth) + BRANCH_CORNER + BRANCH_ARM.repeat(depth) + "&nbsp;";
    }

    /**
     * Returns what is drawn in front of a C3 unit: the network branch, or in the Sortable View a plain "C3" tag when
     * the network's members sit in different formations. Formations are kept together there, so such a network is not
     * one block of rows and a branch would point at the wrong row.
     */
    private static String c3Marker(Entity entity, ChatLounge lobby, boolean forceView) {
        if (!forceView && lobby.formationDisplay().isSplitC3Network(entity)) {
            return "C3&nbsp;";
        }
        return c3Branch(entity);
    }

    /**
     * The opening corner for a unit heading a hierarchical C3 network; empty for units networked with no one.
     */
    private static String hierarchicalNetworkTopBranch(Entity entity) {
        Game game = entity.getGame();
        if ((game == null) || !entity.hasC3()) {
            return "";
        }
        for (Entity other : game.inGameTWEntities()) {
            if (!other.equals(entity) && entity.onSameC3NetworkAs(other)) {
                return BRANCH_TOP + BRANCH_ARM + "&nbsp;";
            }
        }
        return "";
    }

    /**
     * How many masters sit above this unit: 1 for a lance master under a company commander, 2 for its slaves.
     */
    private static int c3Depth(Entity entity) {
        int depth = 0;
        Entity current = entity;

        while (depth < MAX_C3_DEPTH) {
            Entity master = current.getC3Master();

            if ((master == null) || (master.getId() == current.getId())) {
                break;
            }
            depth++;
            current = master;
        }

        return depth;
    }

    /**
     * The flat bracket for masterless networks; empty when the unit is not networked with anyone.
     */
    private static String peerNetworkBracket(Entity entity) {
        Game game = entity.getGame();
        String netId = entity.getC3NetId();

        if ((game == null) || (netId == null)) {
            return "";
        }

        // Only peers shown in the same table block bracket together: the table groups rows by player first, so a
        // network spanning allied players draws one bracket per player rather than one pointing across the table.
        List<Integer> peerIds = new ArrayList<>();
        for (Entity other : game.inGameTWEntities()) {
            if (other.hasNhC3() && (other.getOwnerId() == entity.getOwnerId())
                  && netId.equals(other.getC3NetId())) {
                peerIds.add(other.getId());
            }
        }

        if (peerIds.size() < 2) {
            return "";
        }

        Collections.sort(peerIds);
        String corner;
        if (entity.getId() == peerIds.get(0)) {
            corner = BRANCH_TOP;
        } else if (entity.getId() == peerIds.get(peerIds.size() - 1)) {
            corner = BRANCH_CORNER;
        } else {
            corner = BRANCH_TEE;
        }

        return corner + BRANCH_ARM + "&nbsp;";
    }

    /**
     * Creates and returns the display content of the Unit column for the given entity and for the non-compact display
     * mode. When blindDrop is true, the unit details are not given.
     */
    static String formatUnitFull(Entity entity,
          ChatLounge lobby,
          boolean forceView) {
        StringBuilder result = new StringBuilder("<HTML><NOBR>" + fontHTML());

        Client client = lobby.getClientGUI().getClient();
        Game game = client.getGame();

        GameOptions options = game.getOptions();
        Player localPlayer = client.getLocalPlayer();
        Player owner = entity.getOwner();
        boolean localGM = localPlayer.isGameMaster();
        boolean hideEntity = !localGM && owner.isEnemyOf(localPlayer)
              && options.booleanOption(OptionsConstants.BASE_BLIND_DROP);
        if (hideEntity) {
            result.append(MekTableModel.DOT_SPACER);
            if (entity instanceof Infantry) {
                result.append(Messages.getString("ChatLounge.0"));
            } else if (entity instanceof ProtoMek) {
                result.append(Messages.getString("ChatLounge.1"));
            } else if (entity.isBuildingEntityOrGunEmplacement()) {
                result.append(Messages.getString("ChatLounge.2"));
            } else if (entity.isSupportVehicle()) {
                result.append(entity.getWeightClassName());
            } else if (entity.isFighter()) {
                result.append(entity.getWeightClassName()).append(Messages.getString("ChatLounge.4"));
            } else if (entity instanceof Mek) {
                result.append(entity.getWeightClassName()).append(Messages.getString("ChatLounge.3"));
            } else if (entity instanceof Tank) {
                result.append(entity.getWeightClassName()).append(Messages.getString("ChatLounge.6"));
            } else {
                result.append(entity.getWeightClassName());
            }
            result.append(MekTableModel.DOT_SPACER);
            return result.toString();
        }

        boolean isCarried = entity.getTransportId() != Entity.NONE;
        boolean isTowed = entity.getTowedBy() != Entity.NONE;
        boolean hasWarning = false;
        boolean hasCritical = false;
        int mapType = lobby.mapSettings.getMedium();

        // First line
        // Draw a branch on anything riding on another unit, carried or towed, so a carrier and its load read as one
        // block in the list rather than as unrelated rows that happen to sit next to each other.
        if (isCarried || isTowed) {
            result.append(UIUtil.fontHTML(uiGray())).append(carriedBranch(entity)).append("</FONT>");
        }

        // Networked C3 units draw the network as a tree the same way - the C3 sorter wrapper keeps a network's
        // members adjacent in hierarchy order inside a formation, so the branch points at the master above. A network
        // split across formations gets a plain tag instead (see c3Marker).
        result.append(UIUtil.fontHTML(uiC3Color())).append(c3Marker(entity, lobby, forceView)).append("</FONT>");

        if (LobbyUtility.hasYellowWarning(entity)) {
            result.append(UIUtil.fontHTML(uiYellow()));
            result.append(WARNING_SIGN + "</FONT>");
            hasWarning = true;
        }

        // Critical (Red) Warnings
        if ((game.getPlanetaryConditions().whyDoomed(entity, entity.getGame()) != null)
              || (entity.doomedInAtmosphere() && mapType == MapSettings.MEDIUM_ATMOSPHERE)
              || (entity.doomedOnGround() && mapType == MapSettings.MEDIUM_GROUND)
              || (entity.doomedInSpace() && mapType == MapSettings.MEDIUM_SPACE)
              || (!entity.isDesignValid())) {
            result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
            result.append(WARNING_SIGN + "</FONT>");
            hasCritical = true;
        }

        // Unit Name
        if (hasCritical) {
            result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
        } else if (hasWarning || (entity instanceof BattlefieldSupportAsset)) {
            // Battlefield Support Assets always show their name in yellow to stand out from ordinary units.
            result.append(UIUtil.fontHTML(uiYellow()));
        } else {
            result.append(fontHTML());
        }
        result.append("<B>").append(entity.getShortNameRaw()).append("</B></FONT>");

        // ID
        if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
            result.append(UIUtil.fontHTML(uiGray()));
            result.append(" [ID: ").append(entity.getId()).append("]</FONT>");
        }
        if (!forceView) {
            result.append("<BR>");
        }

        // Tonnage
        result.append(fontHTML());
        if (forceView) {
            result.append(MekTableModel.DOT_SPACER);
        }
        if (entity instanceof BattlefieldSupportAsset) {
            // Assets have no weight; show what they are instead of a "0 Tons" reading.
            result.append(Messages.getString("ChatLounge.BFSAsset"));
        } else {
            NumberFormat formatter = NumberFormat.getNumberInstance(SuiteOptions.getNumberFormatLocale());
            result.append(formatter.format(entity.getWeight()));
            result.append(Messages.getString("ChatLounge.Tons"));
        }
        result.append("</FONT>");

        // Alpha Strike Unit Role
        if (!entity.isUnitGroup()) {
            result.append(MekTableModel.DOT_SPACER);
            result.append(entity.getRole().toString());
        }

        // Invalid Design
        if (!forceView) {
            if (!entity.isDesignValid()) {
                result.append(MekTableModel.DOT_SPACER);
                result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
                result.append("\u26D4 ").append(Messages.getString("ChatLounge.invalidDesign"));
                result.append("</FONT>");
            }
        }

        // Shutdown
        if (!forceView) {
            if (entity.isShutDown()) {
                result.append(MekTableModel.DOT_SPACER);
                result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
                result.append(WARNING_SIGN).append(Messages.getString("ChatLounge.shutdown"));
                result.append("</FONT>");
            }
        }

        // ECM
        if (entity.hasActiveECM()) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiC3Color()));
            result.append(ECM_SIGN + " ");
            result.append(Messages.getString("BoardView1.ecmSource"));
            result.append("</FONT>");
        }

        // Quirk Count
        int quirkCount = entity.countQuirks() + entity.countWeaponQuirks();
        if (quirkCount > 0) {
            result.append(MekTableModel.DOT_SPACER);
            result.append(UIUtil.fontHTML(uiQuirksColor()));
            result.append(QUIRKS_SIGN);
            result.append(Messages.getString("ChatLounge.Quirks"));
            result.append("</FONT>");
        }

        // Pilot
        if (forceView) {
            Crew pilot = entity.getCrew();
            result.append(fontHTML());
            result.append(MekTableModel.DOT_SPACER);

            if (pilot.getSlotCount() > 1 || entity instanceof FighterSquadron) {
                result.append("<I>").append(Messages.getString("ChatLounge.multipleCrew")).append("</I>");
            } else if ((pilot.getNickname(0) != null) && !pilot.getNickname(0).isEmpty()) {
                result.append(UIUtil.fontHTML(uiNickColor())).append("<B>'");
                result.append(pilot.getNickname(0).toUpperCase()).append("'</B></FONT>");
                if (!pilot.getStatusDesc(0).isEmpty()) {
                    result.append(" (").append(pilot.getStatusDesc(0)).append(")");
                }
            } else {
                result.append(pilot.getDesc(0));
            }

            final boolean rpgSkills = options.booleanOption(OptionsConstants.RPG_RPG_GUNNERY);
            result.append(" (").append(CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpgSkills)).append(")");
            if (pilot.countOptions() > 0) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiQuirksColor()));
                result.append(Messages.getString("ChatLounge.abilities"));
                result.append("</FONT>");
            }

            // Owner
            if (!localPlayer.equals(owner)) {
                result.append(MekTableModel.DOT_SPACER);
                result.append(UIUtil.fontHTML(owner.getColour().getColour()));
                result.append("\u2691 ");
                result.append(entity.getOwner().getName()).append("</FONT>");
            }

            // Info sign (i)
            result.append(UIUtil.fontHTML(uiGreen()));
            result.append("&nbsp;  \u24D8</FONT>");
        }

        // SECOND OR THIRD LINE in Force View / Table
        result.append("<BR>");

        // Controls the separator dot character
        boolean firstEntry = true;

        // Start Position
        int sp = entity.getStartingPos(true);
        int spe = entity.getStartingPos(false);
        if ((!entity.isOffBoard())
              && (sp >= 0)) {
            firstEntry = dotSpacer(result, firstEntry);
            if (spe != Board.START_NONE) {
                result.append(UIUtil.fontHTML(uiLightGreen()));
            }
            String msg_start = Messages.getString("ChatLounge.Start");
            result.append(" ").append(msg_start).append(": ");

            if (sp <= Board.NUM_ZONES) {
                result.append(IStartingPositions.START_LOCATION_NAMES[sp]);
            } else {
                result.append(" Zone ").append(Board.decodeCustomDeploymentZoneID(sp));
            }

            if (sp == 0) {
                int NWx = entity.getStartingAnyNWx() + 1;
                int NWy = entity.getStartingAnyNWy() + 1;
                int SEx = entity.getStartingAnySEx() + 1;
                int SEy = entity.getStartingAnySEy() + 1;
                int hexes = (1 + SEx - NWx) * (1 + SEy - NWy);
                if ((NWx + NWy + SEx + SEy) > 0) {
                    result.append(" (")
                          .append(NWx)
                          .append(", ")
                          .append(NWy)
                          .append(")-(")
                          .append(SEx)
                          .append(", ")
                          .append(SEy)
                          .append(") (")
                          .append(hexes)
                          .append(")");
                }
            }
            int so = entity.getStartingOffset(true);
            int sw = entity.getStartingWidth(true);
            if ((so != 0) || !(sw == 3 || (sw == 1 && Game.rulesManager.getRulesGame().isWalkOnDeployment()))) {
                result.append(", ").append(so);
                result.append(", ").append(sw);
            }
            if (spe != Board.START_NONE) {
                result.append("</FONT>");
            }
        }

        // Invalid Design
        if (forceView) {
            if (!entity.isDesignValid()) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
                result.append("\u26D4 </FONT>").append(Messages.getString("ChatLounge.invalidDesign"));
            }
        }

        // C3 ...
        if (entity.hasC3i()) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(UIUtil.fontHTML(uiC3Color()));
            if (entity.calculateFreeC3Nodes() >= 5) {
                result.append("C3i" + UNCONNECTED_SIGN);
            } else {
                result.append("C3i" + CONNECTED_SIGN).append(entity.getC3NetId());
                if (entity.calculateFreeC3Nodes() > 0) {
                    result.append(Messages.getString("ChatLounge.C3iNodes", entity.calculateFreeC3Nodes()));
                }
            }
            result.append("</FONT>");
        }

        if (entity.hasNavalC3()) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(UIUtil.fontHTML(uiC3Color()));
            if (entity.calculateFreeC3Nodes() >= 5) {
                result.append("NC3" + UNCONNECTED_SIGN);
            } else {
                result.append("NC3" + CONNECTED_SIGN).append(entity.getC3NetId());
                if (entity.calculateFreeC3Nodes() > 0) {
                    result.append(Messages.getString("ChatLounge.C3iNodes", entity.calculateFreeC3Nodes()));
                }
            }
            result.append("</FONT>");
        }

        if (entity.hasNovaCEWS()) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(UIUtil.fontHTML(uiC3Color()));
            if (entity.calculateFreeC3Nodes() >= 2) {
                result.append("Nova CEWS").append(UNCONNECTED_SIGN);
            } else {
                result.append("Nova CEWS").append(CONNECTED_SIGN).append(entity.getC3NetId());
            }
            result.append("</FONT>");
        }

        if (entity.hasC3()) {
            if (entity.getC3Master() == null) {
                if (entity.hasC3S()) {
                    firstEntry = dotSpacer(result, firstEntry);
                    result.append(UIUtil.fontHTML(uiC3Color()))
                          .append(Messages.getString("ChatLounge.C3S"))
                          .append(UNCONNECTED_SIGN);
                    result.append("</FONT>");
                }

                if (entity.hasC3M()) {
                    firstEntry = dotSpacer(result, firstEntry);
                    result.append(UIUtil.fontHTML(uiC3Color())).append(Messages.getString("ChatLounge.C3Master"));
                    int freeS = entity.calculateFreeC3Nodes();
                    if (freeS == 0) {
                        result.append(" (full)");
                    } else {
                        result.append(Messages.getString("ChatLounge.C3SNodes", entity.calculateFreeC3Nodes()));
                    }
                    result.append("</FONT>");
                }
            } else if (entity.C3MasterIs(entity)) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiC3Color())).append(Messages.getString("ChatLounge.C3CC"));
                if (entity.hasC3MM()) {
                    String msgFreeC3MNodes = Messages.getString("ChatLounge.FreeC3MNodes");
                    result.append(MessageFormat.format(" " + msgFreeC3MNodes,
                          entity.calculateFreeC3MNodes(), entity.calculateFreeC3Nodes()));
                } else {
                    result.append(getString("ChatLounge.C3MNodes", entity.calculateFreeC3MNodes()));
                }
                result.append("</FONT>");
            } else {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiC3Color()));
                if (entity.hasC3S()) {
                    result.append(getString("ChatLounge.C3S")).append(CONNECTED_SIGN);
                } else {
                    result.append(getString("ChatLounge.C3Master"));
                    int freeS = entity.calculateFreeC3Nodes();
                    if (freeS == 0) {
                        result.append(getString("ChatLounge.C3full"));
                    } else {
                        result.append(getString("ChatLounge.C3SNodes", entity.calculateFreeC3Nodes()));
                    }
                    result.append(CONNECTED_SIGN + "(CC) ");
                }
                result.append(entity.getC3Master().getChassis());
                result.append("</FONT>");
            }
        }

        // Loaded onto transport
        result.append(UIUtil.fontHTML(uiGreen()));
        if (isCarried) {
            firstEntry = dotSpacer(result, firstEntry);
            Entity loader = entity.getGame().getEntity(entity.getTransportId());

            if (loader != null) {
                result.append(UIUtil.fontHTML(uiGreen())).append(LOADED_SIGN);
                result.append("<I> ")
                      .append(Messages.getString("ChatLounge.aboard"))
                      .append(" ")
                      .append(loader.getChassis());
            }

            if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
                result.append(" [").append(entity.getTransportId()).append("]");
            }
            result.append("</I></FONT>");

        } else if (isTowed) { // Towed
            firstEntry = dotSpacer(result, firstEntry);
            Entity tractor = entity.getGame().getEntity(entity.getTowedBy());

            if (tractor != null) {
                result.append(UIUtil.fontHTML(uiGreen())).append(LOADED_SIGN);
                result.append("<I> ")
                      .append(Messages.getString("ChatLounge.towedBy"))
                      .append(" ")
                      .append(tractor.getChassis());

                // Say where in the train it sits. A convoy can carry several identical carriages, so the name alone
                // does not say which is which, and the order decides which hex each one ends up in.
                String trainPosition = UIUtil.trainPositionLabel(entity);
                if (!trainPosition.isEmpty()) {
                    result.append(" (").append(trainPosition).append(')');
                }

                // A train deploys wherever its tractor does, so show the tractor's off board setting here too. The
                // trailer does not carry one of its own until the game starts and the tractor's is copied onto it.
                Entity trainHead = trainHeadOf(entity);
                if ((trainHead != null) && trainHead.isOffBoard()) {
                    result.append(", ").append(getString("ChatLounge.deploysOffBoard"));
                    result.append(",  ").append(trainHead.getOffBoardDirection());
                    result.append(", ").append(trainHead.getOffBoardDistance());
                }
            }

            if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
                result.append(" [").append(entity.getTransportId()).append("]");
            }
            result.append("</I></FONT>");

        } else { // Hide deployment info when a unit is carried or towed
            if (entity.isHidden() && mapType == MapSettings.MEDIUM_GROUND) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(getString("ChatLounge.compact.hidden"));
            }

            if (entity.isHullDown()) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(getString("ChatLounge.hulldown"));
            }

            if (entity.isProne()) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(getString("ChatLounge.prone"));
            }

            if ((entity instanceof Infantry dugInInfantry)
                  && (dugInInfantry.getDugIn() == Infantry.DUG_IN_COMPLETE)) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(getString("ChatLounge.dugIn"));
            }
        }

        if (entity.isOffBoard()) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(getString("ChatLounge.deploysOffBoard"));
            result.append(",  ").append(entity.getOffBoardDirection());
            result.append(", ").append(entity.getOffBoardDistance());
        }

        if (entity.getDeployRound() == Entity.DEPLOY_ROUND_PRE_GAME) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(getString("ChatLounge.deploysPreGame"));
        }
        if (entity.getDeployRound() > 0) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(getString("ChatLounge.deploysAfterRound", entity.getDeployRound()));
        }
        result.append("</FONT>");

        // Starting heat
        if (entity.getHeat() != 0 && entity.tracksHeat()) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(UIUtil.fontHTML(uiLightRed()));
            result.append(entity.getHeat()).append(" Heat").append("</FONT>");
        }

        // Partial Repairs
        int partRepCount = entity.countPartialRepairs();
        if ((partRepCount > 0)) {
            firstEntry = dotSpacer(result, firstEntry);
            result.append(UIUtil.fontHTML(uiLightRed()));
            result.append(Messages.getString("ChatLounge.PartialRepairs"));
            result.append("</FONT>");
        }

        // Starting values for Altitude / Velocity / Elevation
        if (!isCarried) {
            if (entity.isAero()) {
                IAero aero = (IAero) entity;
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.velocity")).append(": ");
                result.append(aero.getCurrentVelocity());
                if (mapType != MapSettings.MEDIUM_SPACE) {
                    result.append(", ").append(Messages.getString("ChatLounge.compact.altitude")).append(": ");
                    result.append(aero.getAltitude());
                }
                if (options.booleanOption(OptionsConstants.ADVANCED_AERO_RULES_FUEL_CONSUMPTION)) {
                    result.append(", ").append(Messages.getString("ChatLounge.compact.fuel")).append(": ");
                    result.append(aero.getCurrentFuel());
                }
                result.append("</I></FONT>");
            } else if ((entity.getElevation() != 0) || (entity instanceof VTOL)) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.elevation")).append(": ");
                result.append(entity.getElevation()).append("</I></FONT>");
            }
        }

        // Auto Eject
        String msgAutoEjectDisabled = Messages.getString("ChatLounge.AutoEjectDisabled");
        if (entity instanceof Mek mek) {
            if ((mek.hasEjectSeat()) && (!mek.isAutoEject())) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiYellow()));
                result.append(WARNING_SIGN + "\u23CF<I>");
                result.append(msgAutoEjectDisabled);
                result.append("</I></FONT>");
            }
        }
        if ((entity instanceof Aero aero)
              && (!(entity instanceof Jumpship))
              && (!(entity instanceof SmallCraft))) {
            if ((aero.hasEjectSeat())
                  && (!aero.isAutoEject())) {
                firstEntry = dotSpacer(result, firstEntry);
                result.append(UIUtil.fontHTML(uiYellow()));
                result.append(WARNING_SIGN + "\u23CF<I>");
                result.append(msgAutoEjectDisabled);
                result.append("</I></FONT>");
            }
        }

        return result.toString();
    }

    /**
     * Creates and returns the display content of the C3-MekTree cell for the given entity and for the compact display
     * mode. Assumes that no enemy or blind-drop-hidden units are provided.
     */
    static String formatUnitCompact(Entity entity,
          ChatLounge lobby,
          boolean forceView) {
        Client client = lobby.getClientGUI().getClient();
        Game game = client.getGame();
        GameOptions options = game.getOptions();
        Player localPlayer = client.getLocalPlayer();
        Player owner = entity.getOwner();
        boolean localGM = localPlayer.isGameMaster();
        boolean hideEntity = !localGM && owner.isEnemyOf(localPlayer)
              && options.booleanOption(OptionsConstants.BASE_BLIND_DROP);
        if (hideEntity) {
            String value = "<HTML><NOBR>&nbsp;&nbsp;";
            if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
                value += UIUtil.fontHTML(uiGray());
                value += MessageFormat.format("[{0}] </FONT>", entity.getId());
            }
            String uType;
            if (entity instanceof Infantry) {
                uType = Messages.getString("ChatLounge.0");
            } else if (entity instanceof ProtoMek) {
                uType = Messages.getString("ChatLounge.1");
            } else if (entity.isBuildingEntityOrGunEmplacement()) {
                uType = Messages.getString("ChatLounge.2");
            } else if (entity.isSupportVehicle()) {
                uType = entity.getWeightClassName();
            } else if (entity.isFighter()) {
                uType = entity.getWeightClassName() + Messages.getString("ChatLounge.4");
            } else if (entity instanceof Mek) {
                uType = entity.getWeightClassName() + Messages.getString("ChatLounge.3");
            } else if (entity instanceof Tank) {
                uType = entity.getWeightClassName() + Messages.getString("ChatLounge.6");
            } else {
                uType = entity.getWeightClassName();
            }
            return value + fontHTML() + MekTableModel.DOT_SPACER + uType + MekTableModel.DOT_SPACER;
        }

        StringBuilder result = new StringBuilder("<HTML><NOBR>&nbsp;&nbsp;" + fontHTML());
        boolean isCarried = entity.getTransportId() != Entity.NONE;
        int mapType = lobby.mapSettings.getMedium();

        Color color = GUIP.getEnemyUnitColor();
        if (owner.getId() == localPlayer.getId()) {
            color = GUIP.getMyUnitColor();
        } else if (!localPlayer.isEnemyOf(owner)) {
            color = GUIP.getAllyUnitColor();
        }
        color = addGray(color, 128).brighter();

        if (entity.getForceId() == Force.NO_FORCE && forceView) {
            result.append(UIUtil.fontHTML(color));
            result.append("\u25AD </FONT>");
        }

        // Signs before the unit name
        // ID
        if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
            result.append(UIUtil.fontHTML(uiGray()));
            result.append(MessageFormat.format("[{0}] </FONT>", entity.getId()));
        }

        // Critical (Red) Warnings
        if ((game.getPlanetaryConditions().whyDoomed(entity, entity.getGame()) != null)
              || (entity.doomedInAtmosphere() && mapType == MapSettings.MEDIUM_ATMOSPHERE)
              || (entity.doomedOnGround() && mapType == MapSettings.MEDIUM_GROUND)
              || (entity.doomedInSpace() && mapType == MapSettings.MEDIUM_SPACE)
              || (!entity.isDesignValid())) {
            result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
            result.append(WARNING_SIGN + "</FONT>");
        }

        // General (Yellow) Warnings
        if (LobbyUtility.hasYellowWarning(entity)) {
            result.append(UIUtil.fontHTML(uiYellow()));
            result.append(WARNING_SIGN + "</FONT>");
        }

        // Loaded unit. Towed units get the same treatment: both are riding on another unit in the list.
        boolean isTowed = entity.getTowedBy() != Entity.NONE;
        if (isCarried || isTowed) {
            result.append(UIUtil.fontHTML(uiGray())).append(carriedBranch(entity)).append("</FONT>");
        }

        // Networked C3 units draw the network as a tree the same way (see formatUnitFull)
        result.append(UIUtil.fontHTML(uiC3Color())).append(c3Marker(entity, lobby, forceView)).append("</FONT>");

        if (isCarried) {
            result.append(UIUtil.fontHTML(uiGreen())).append(LOADED_SIGN).append("</FONT>");
        }

        // Unit name
        // Gray out if the unit is a fighter in a squadron
        if (entity.isPartOfFighterSquadron()) {
            result.append(UIUtil.fontHTML(uiGray()));
            result.append(entity.getShortNameRaw()).append("</FONT>");
        } else if (entity instanceof BattlefieldSupportAsset) {
            // Battlefield Support Assets show their name in yellow to stand out from ordinary units.
            result.append(UIUtil.fontHTML(uiYellow()));
            result.append(entity.getShortNameRaw()).append("</FONT>");
        } else {
            result.append(entity.getShortNameRaw());
        }

        // Pilot
        if (forceView) {
            Crew pilot = entity.getCrew();
            result.append(fontHTML());
            result.append(MekTableModel.DOT_SPACER);

            if (pilot.getSlotCount() > 1 || entity instanceof FighterSquadron) {
                result.append("<I>").append(Messages.getString("ChatLounge.multipleCrew")).append("</I>");
            } else if ((pilot.getNickname(0) != null) && !pilot.getNickname(0).isEmpty()) {
                result.append(UIUtil.fontHTML(uiNickColor())).append("<B>'");
                result.append(pilot.getNickname(0).toUpperCase()).append("'</B></FONT>");
                if (!pilot.getStatusDesc(0).isEmpty()) {
                    result.append(" (").append(pilot.getStatusDesc(0)).append(")");
                }
            } else {
                result.append(pilot.getDesc(0));
            }

            final boolean rpgSkills = options.booleanOption(OptionsConstants.RPG_RPG_GUNNERY);
            result.append(" (").append(CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpgSkills)).append(")");
            if (pilot.countOptions() > 0) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiQuirksColor()));
                result.append(Messages.getString("ChatLounge.abilities"));
            }

            // Owner
            if (!localPlayer.equals(owner)) {
                result.append(MekTableModel.DOT_SPACER);
                result.append(UIUtil.fontHTML(owner.getColour().getColour()));
                result.append("\u2691 ");
                result.append(entity.getOwner().getName()).append("</FONT>");
            }
        }

        // Invalid unit design
        if (!entity.isDesignValid()) {
            result.append(MekTableModel.DOT_SPACER);
            result.append(UIUtil.fontHTML(GUIP.getWarningColorForTheme()));
            result.append("\u26D4 </FONT>").append(Messages.getString("ChatLounge.invalidDesign"));
        }

        // ECM
        if (entity.hasActiveECM()) {
            result.append(fontHTML(uiC3Color()));
            result.append(ECM_SIGN);
            result.append("</FONT>");
        }

        // Quirk Count
        int quirkCount = entity.countQuirks() + entity.countWeaponQuirks();
        if (quirkCount > 0) {
            result.append(fontHTML(uiQuirksColor()));
            result.append(QUIRKS_SIGN);
            result.append("</FONT>");
        }

        // C3 ...
        if (entity.hasC3i() || entity.hasNavalC3() || entity.hasNovaCEWS()) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiC3Color()));
            String msg_c3i = Messages.getString("ChatLounge.C3i");
            String msg_nc3 = Messages.getString("ChatLounge.NC3");

            String c3Name;
            int maxNodes;
            if (entity.hasC3i()) {
                c3Name = msg_c3i;
                maxNodes = 5;
            } else if (entity.hasNavalC3()) {
                c3Name = msg_nc3;
                maxNodes = 5;
            } else { // Nova CEWS
                c3Name = "Nova CEWS";
                maxNodes = 2;
            }

            if (entity.calculateFreeC3Nodes() >= maxNodes) {
                result.append(c3Name).append(UNCONNECTED_SIGN);
            } else {
                result.append(c3Name).append(CONNECTED_SIGN).append(entity.getC3NetId());
            }
            result.append("</FONT>");
        }

        if (entity.hasC3()) {
            String msgC3SAbbreviation = Messages.getString("ChatLounge.C3SAbrv");
            String msg_c3m = Messages.getString("ChatLounge.C3M");
            String msg_c3mcc = Messages.getString("ChatLounge.C3MCC");

            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiC3Color()));
            if (entity.getC3Master() == null) {
                if (entity.hasC3S()) {
                    result.append(msgC3SAbbreviation).append(UNCONNECTED_SIGN);
                }
                if (entity.hasC3M()) {
                    result.append(msg_c3m);
                }
            } else if (entity.C3MasterIs(entity)) {
                result.append(msg_c3mcc);
            } else {
                if (entity.hasC3S()) {
                    result.append(msgC3SAbbreviation).append(CONNECTED_SIGN);
                } else {
                    result.append(msg_c3m).append(CONNECTED_SIGN);
                }
                result.append(entity.getC3Master().getChassis());
            }
            result.append("</FONT>");
        }

        // Loaded onto another unit
        if (isCarried) {
            Entity loader = entity.getGame().getEntity(entity.getTransportId());

            if (loader != null) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>(");
                result.append(loader.getChassis());
                if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
                    result.append(" [").append(entity.getTransportId()).append("]");
                }
                result.append(")</I></FONT>");
            }
        }

        // Deployment info, doesn't matter when the unit is carried
        if (!isCarried) {
            if (entity.isHidden()) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.hidden")).append("</I></FONT>");
            }

            if (entity.isHullDown()) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.hulldown")).append("</I></FONT>");
            }

            if (entity.isProne()) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.prone")).append("</I></FONT>");
            }

            if ((entity instanceof Infantry dugInInfantry)
                  && (dugInInfantry.getDugIn() == Infantry.DUG_IN_COMPLETE)) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.dugIn")).append("</I></FONT>");
            }
        }

        if (entity.countPartialRepairs() > 0) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiLightRed()));
            result.append("Partial Repairs</FONT>");
        }

        // Offboard deployment. A towed unit shows its tractor's setting, since the train deploys as one and the
        // trailer does not carry a setting of its own until the game starts.
        Entity offBoardSource = entity.isOffBoard() ? entity : trainHeadOf(entity);
        if ((offBoardSource != null) && offBoardSource.isOffBoard()) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
            result.append(Messages.getString("ChatLounge.compact.deploysOffBoard")).append("</I></FONT>");
        } else if (entity.getDeployRound() > 0) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
            result.append(Messages.getString("ChatLounge.compact.deployRound", entity.getDeployRound()));
            if (entity.getStartingPos(false) != Board.START_NONE) {
                result.append(Messages.getString("ChatLounge.compact.deployZone",
                      IStartingPositions.START_LOCATION_NAMES[entity.getStartingPos(false)]));
            }
            result.append("</I></FONT>");
        }

        // Starting values for Altitude / Velocity / Elevation
        if (!isCarried) {
            if (entity.isAero()) {
                IAero aero = (IAero) entity;
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.velocity")).append(": ");
                result.append(aero.getCurrentVelocity());
                if (mapType != MapSettings.MEDIUM_SPACE) {
                    result.append(", ").append(Messages.getString("ChatLounge.compact.altitude")).append(": ");
                    result.append(aero.getAltitude());
                }
                if (options.booleanOption(OptionsConstants.ADVANCED_AERO_RULES_FUEL_CONSUMPTION)) {
                    result.append(", ").append(Messages.getString("ChatLounge.compact.fuel")).append(": ");
                    result.append(aero.getCurrentFuel());
                }
                result.append("</I></FONT>");
            } else if ((entity.getElevation() != 0) || (entity instanceof VTOL)) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen())).append("<I>");
                result.append(Messages.getString("ChatLounge.compact.elevation")).append(": ");
                result.append(entity.getElevation()).append("</I></FONT>");
            }
        }

        // Starting heat
        if (entity.getHeat() != 0 && entity.tracksHeat()) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen()));
            result.append("<I>Heat: ").append(entity.getHeat()).append(" </I></FONT>");
        }

        result.append("</FONT>");

        // Info tooltip sign
        if (forceView) {
            result.append(fontHTML(uiGreen()));
            result.append("&nbsp;  \u24D8");
        }

        // Auto Eject
        if (entity instanceof Mek mek) {
            if ((mek.hasEjectSeat()) && (!mek.isAutoEject())) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen()));
                result.append(UIUtil.fontHTML(uiYellow()));
                result.append(WARNING_SIGN + "\u23CF</FONT>");
            }
        }
        if ((entity instanceof Aero aero)
              && (!(entity instanceof Jumpship))
              && (!(entity instanceof SmallCraft))) {
            if ((aero.hasEjectSeat())
                  && (!aero.isAutoEject())) {
                result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiGreen()));
                result.append(UIUtil.fontHTML(uiYellow()));
                result.append(WARNING_SIGN + "\u23CF</FONT>");
            }
        }

        return LobbyUtility.abbreviateUnitName(result.toString());
    }

    /**
     * Creates and returns the display content of the C3-MekTree cell for the given entity and for the compact display
     * mode. Assumes that no enemy or blind-drop-hidden units are provided.
     */
    static String formatForceCompact(Force force,
          ChatLounge lobby) {
        return formatForce(force, lobby);
    }

    /**
     * Creates and returns the display content of the C3-MekTree cell for the given entity and for the compact display
     * mode. Assumes that no enemy or blind-drop-hidden units are provided.
     */
    static String formatForceFull(Force force,
          ChatLounge lobby) {
        return formatForce(force, lobby);
    }

    /**
     * @return the lance's role as a short tag - "Convoy, exits North" or "Escort of Bravo Lance" - or {@code null}
     *       when none of its own units has one
     */
    private static @Nullable String roleTag(Force force, Game game) {
        List<Entity> units = new ArrayList<>();
        for (int unitId : force.getEntities()) {
            Entity unit = game.getEntity(unitId);
            if (unit != null) {
                units.add(unit);
            }
        }
        LanceRole role = LanceRoles.roleOf(units);
        if (role == null) {
            return null;
        }
        if (role.isConvoy() && role.isWaitingAtRouteEnd()) {
            return Messages.getString("BotCommandPanel.Role.tag.convoyWaits");
        }
        if (role.isConvoy()) {
            return Messages.getString("BotCommandPanel.Role.tag.convoy",
                  Messages.getString("BotCommandPanel.Role.edge." + role.getExitEdge().name()));
        }
        Force convoy = game.getForces().getForce(role.getConvoyForceId());
        return Messages.getString("BotCommandPanel.Role.tag.escort", (convoy == null)
              ? Messages.getString("BotCommandPanel.Role.tag.convoyGone") : convoy.getName());
    }

    private static String formatForce(Force force,
          ChatLounge lobby) {
        Client client = lobby.getClientGUI().getClient();
        Game game = client.getGame();
        Player localPlayer = client.getLocalPlayer();
        int ownerId = game.getForces().getOwnerId(force);
        Player owner = game.getPlayer(ownerId);

        // Get the my / ally / enemy color and desaturate it
        Color color = GUIP.getEnemyUnitColor();
        if (ownerId == localPlayer.getId()) {
            color = GUIP.getMyUnitColor();
        } else if (!localPlayer.isEnemyOf(owner)) {
            color = GUIP.getAllyUnitColor();
        }
        color = addGray(color, 128).brighter();

        StringBuilder result = new StringBuilder("<HTML><NOBR>");
        result.append(fontHTML(color));

        // A top-level / sub force special char
        if (force.isTopLevel()) {
            result.append("\u2327&nbsp;&nbsp; ");
        } else {
            result.append("\u25E5&nbsp;&nbsp; ");
        }

        // Name
        result.append("<B>").append(force.getName()).append("</B></FONT>");

        // ID
        if (PreferenceManager.getClientPreferences().getLobbyShowUnitId()) {
            result.append(fontHTML(uiGray()));
            result.append(" [").append(force.getId()).append("]</FONT>");
        }

        // A bot lance's role, set from its Role menu
        String roleTag = roleTag(force, game);
        if (roleTag != null) {
            result.append(fontHTML(uiGray()));
            result.append(MekTableModel.DOT_SPACER).append(roleTag).append("</FONT>");
        }

        // Display force owner
        if ((ownerId != client.getLocalPlayerNumber()) && (owner != null)) {
            result.append(fontHTML());
            result.append(MekTableModel.DOT_SPACER).append("</FONT>");

            PlayerColour ownerColour = (owner.getColour() == null) ? PlayerColour.FIRE_BRICK : owner.getColour();
            result.append(fontHTML(ownerColour.getColour()));
            result.append("\u2691 ");
            result.append(owner.getName()).append("</FONT>");
        }

        // BV
        List<Entity> fullEntities = ForceAssignable.filterToEntityList(lobby.game().getForces().getFullEntities(force));
        result.append(fontHTML(color));
        result.append(MekTableModel.DOT_SPACER);
        int totalBv = fullEntities.stream().filter(e -> !e.isPartOfFighterSquadron())
              .mapToInt(Entity::calculateBattleValue).sum();
        if (totalBv > 0) {
            String msgBVPlain = Messages.getString("ChatLounge.BVplain");
            result.append(msgBVPlain).append(" ").append(String.format("%,d", totalBv));
            // Unit Type
            long unitTypes = fullEntities.stream().map(e -> Entity.getEntityMajorTypeName(e.getEntityType())).distinct()
                  .count();
            result.append(fontHTML(color));
            result.append(MekTableModel.DOT_SPACER);
            if (unitTypes > 1) {
                String msg_mixed = Messages.getString("ChatLounge.Mixed");
                result.append(" ").append(msg_mixed);
            } else if (unitTypes == 1) {
                Entity entity = CollectionUtil.anyOneElement(fullEntities);
                result.append(UnitType.getTypeName(entity.getUnitType()));
            }
        } else {
            result.append("Empty");
        }
        result.append("</FONT>");

        return result.toString();
    }

    /**
     * Creates the display content of the Formation column. The first row of a formation's block shows the unit's own
     * formation in bold, in the owner's my / ally / enemy colour, then in gray its parent and, on a third line, the
     * formations above the parent, nearest first ("2nd Battalion &lt; 1st Regiment"). The other rows of the block
     * show only the formation's name, in the same colour but not bold, since the row above already says the rest.
     * Rows are only treated as a block while "Group by Formation" is on; otherwise every row shows its whole chain. Names are cut at their first
     * bracket ("A-1 Assault Lance (Heavy Mek Lance (Assault))" shows as "A-1 Assault Lance"); the tooltip has them
     * whole. Compact view puts everything on one line. A unit outside any formation shows "None".
     *
     * @param entity       the unit
     * @param lobby        the lobby
     * @param compactView  {@code true} for the one-line compact view
     * @param firstOfBlock {@code true} when the row above is not in the same formation
     *
     * @return the cell's HTML
     */
    static String formationTableEntry(Entity entity, ChatLounge lobby, boolean compactView, boolean firstOfBlock) {
        Forces forces = lobby.game().getForces();
        List<Force> chain = forces.forceChain(entity);
        StringBuilder result = new StringBuilder("<HTML><NOBR>");
        if (chain.isEmpty()) {
            result.append(fontHTML(uiGray())).append(Messages.getString("ChatLounge.noFormation")).append("</FONT>");
            return result.toString();
        }

        Force formation = chain.get(chain.size() - 1);
        String formationName = shortFormationName(formation.getName());
        Client client = lobby.getClientGUI().getClient();
        Player localPlayer = client.getLocalPlayer();
        Player owner = client.getGame().getPlayer(forces.getOwnerId(formation));
        Color color = GUIP.getEnemyUnitColor();
        if ((owner != null) && (owner.getId() == localPlayer.getId())) {
            color = GUIP.getMyUnitColor();
        } else if ((owner != null) && !localPlayer.isEnemyOf(owner)) {
            color = GUIP.getAllyUnitColor();
        }
        color = addGray(color, 128).brighter();
        if (!firstOfBlock) {
            result.append(fontHTML(color)).append(formationName).append("</FONT>");
            return result.toString();
        }
        result.append(fontHTML(color)).append("<B>").append(formationName).append("</B></FONT>");

        if (chain.size() < 2) {
            return result.toString();
        }
        // Parents nearest first: the formation's own parent, then its parent, up to the top-level formation
        List<String> parentNames = new ArrayList<>();
        for (int index = chain.size() - 2; index >= 0; index--) {
            parentNames.add(shortFormationName(chain.get(index).getName()));
        }
        result.append(fontHTML(uiGray()));
        if (compactView) {
            result.append(MekTableModel.DOT_SPACER).append(String.join(" &lt; ", parentNames));
        } else {
            // Three lines, as tall as the Unit column: the formation, its parent, then the rest above the parent
            result.append("<BR>").append(parentNames.get(0));
            if (parentNames.size() > 1) {
                result.append("<BR>").append(String.join(" &lt; ", parentNames.subList(1, parentNames.size())));
            }
        }
        result.append("</FONT>");
        return result.toString();
    }

    /**
     * Creates the tooltip of the Formation column: the unit's whole formation chain with full names, one formation per
     * line, from the top-level formation down to the unit's own.
     *
     * @param entity the unit
     * @param lobby  the lobby
     *
     * @return the tooltip HTML, or {@code null} for a unit outside any formation
     */
    static @Nullable String formationTooltip(Entity entity, ChatLounge lobby) {
        List<Force> chain = lobby.game().getForces().forceChain(entity);
        if (chain.isEmpty()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (Force force : chain) {
            names.add(force.getName());
        }
        return "<HTML>" + String.join("<BR>", names);
    }

    /**
     * Returns a formation name without the bracketed type the force generator appends: "A-1 Assault Lance (Heavy Mek
     * Lance (Assault))" becomes "A-1 Assault Lance". A name that starts with a bracket, or has none, is kept whole.
     */
    static String shortFormationName(String name) {
        int bracket = name.indexOf(" (");
        return (bracket > 0) ? name.substring(0, bracket) : name;
    }

    /**
     * Creates and returns the display content of the Pilot column for the given entity and for the compact display
     * mode. When blindDrop is true, the pilot details are not given.
     */
    static String formatPilotCompact(Entity entity,
          boolean blindDrop,
          boolean rpgSkills) {
        Crew pilot = entity.getCrew();
        StringBuilder result = new StringBuilder("<HTML><NOBR>");
        result.append(fontHTML());

        if (blindDrop) {
            result.append(Messages.getString("ChatLounge.Unknown"));
            return result.toString();
        }

        if (pilot.getSlotCount() > 1 || entity instanceof FighterSquadron) {
            result.append("<I>").append(Messages.getString("ChatLounge.multipleCrew")).append("</I>");
        } else if ((pilot.getNickname(0) != null) && !pilot.getNickname(0).isEmpty()) {
            result.append(UIUtil.fontHTML(uiNickColor())).append("<B>'");
            result.append(pilot.getNickname(0).toUpperCase()).append("'</B></FONT>");
            if (!pilot.getStatusDesc(0).isEmpty()) {
                result.append(" (").append(pilot.getStatusDesc(0)).append(")");
            }
        } else {
            result.append(pilot.getDesc(0));
        }

        result.append(" (");
        if (entity instanceof BattlefieldSupportAsset asset) {
            result.append(asset.getCrewSkillLevelDisplay());
        } else {
            result.append(CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpgSkills));
        }
        result.append(")");
        if (pilot.countOptions() > 0) {
            result.append(MekTableModel.DOT_SPACER).append(UIUtil.fontHTML(uiQuirksColor()));
            result.append(Messages.getString("ChatLounge.abilities"));
        }

        result.append("</FONT>");
        return result.toString();
    }

    /**
     * Creates and returns the display content of the Pilot column for the given entity and for the non-compact display
     * mode. When blindDrop is true, the pilot details are not given.
     */
    static String formatPilotFull(Entity entity,
          boolean blindDrop) {
        StringBuilder result = new StringBuilder("<HTML><NOBR>");

        final Crew crew = entity.getCrew();
        final GameOptions options = entity.getGame().getOptions();
        final boolean rpgSkills = options.booleanOption(OptionsConstants.RPG_RPG_GUNNERY);

        result.append(fontHTML());

        if (blindDrop) {
            result.append("<B>").append(Messages.getString("ChatLounge.Unknown")).append("</B>");
            return result.toString();
        }

        // Uncrewed
        if (entity.isUncrewed()) {
            result.append("<I>").append(Messages.getString("ChatLounge.noCrew")).append("</I>");
            result.append("<BR>");
        } else {
            if (crew.getSlotCount() == 1 && !(entity instanceof FighterSquadron)) { // Single-person crew
                if (crew.isMissing(0)) {
                    result.append("<B>No ").append(crew.getCrewType().getRoleName(0)).append("</B>");
                } else {
                    if ((crew.getNickname(0) != null) && !crew.getNickname(0).isEmpty()) {
                        result.append(fontHTML(uiNickColor()));
                        result.append("<B>'").append(crew.getNickname(0).toUpperCase()).append("'</B></FONT>");
                    } else {
                        result.append("<B>").append(crew.getDesc(0)).append("</B>");
                    }
                }
                result.append("<BR>");
            } else { // Multi-person crew
                result.append("<I>").append(Messages.getString("ChatLounge.multipleCrew")).append("</I>");
                result.append("<BR>");
            }
            if (entity instanceof BattlefieldSupportAsset asset) {
                // Assets show base or improved Skill, not gunnery/piloting numbers.
                result.append("<B>").append(asset.getCrewSkillLevelDisplay()).append("</B><BR>");
            } else {
                result.append(CrewSkillSummaryUtil.getSkillNames(entity)).append(": ");
                result.append("<B>").append(CrewSkillSummaryUtil.getEffectiveSkillsAsString(entity, rpgSkills))
                      .append("</B><BR>");
                String implantAdjustments = CrewSkillSummaryUtil.getImplantAdjustmentsDescription(entity);
                if (!implantAdjustments.isEmpty()) {
                    result.append(implantAdjustments).append("<BR>");
                }
            }

            // Advantages, MD, Edge
            if ((crew.countOptions(LVL3_ADVANTAGES) > 0) || (crew.countOptions(MD_ADVANTAGES) > 0)) {
                result.append(fontHTML(uiQuirksColor()));
                result.append(Messages.getString("ChatLounge.abilities"));
                result.append("</FONT>");
            }
        }
        result.append("</FONT>");
        return result.toString();
    }

    static void formatSpan(StringBuilder current,
          Color color) {
        current.append("<SPAN style=color:");
        current.append(Integer.toHexString(color.getRGB() & 0xFFFFFF));
        current.append(";>");
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    static void formatSpan(StringBuilder current,
          String hexColor) {
        current.append("<SPAN style=color:");
        current.append(hexColor);
        current.append(";>");
    }

    @Deprecated(since = "0.51.0", forRemoval = true)
    static void fullIDString(StringBuilder current,
          int id) {
        formatSpan(current, uiGray());
        current.append(" [ID: ").append(id).append("]</SPAN>");
    }

    static boolean dotSpacer(StringBuilder current,
          boolean firstElement) {
        if (!firstElement) {
            current.append(MekTableModel.DOT_SPACER);
        }
        return false;
    }
}
