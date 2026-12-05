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

import static megamek.common.bays.Bay.UNSET_BAY;

import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.StringTokenizer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;

import jakarta.annotation.Nullable;
import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.client.ui.dialogs.abstractDialogs.BVDisplayDialog;
import megamek.client.ui.dialogs.abstractDialogs.CostDisplayDialog;
import megamek.client.ui.dialogs.randomArmy.ForceGeneratorViewUi;
import megamek.client.ui.dialogs.randomArmy.RatTableModel;
import megamek.client.ui.dialogs.unitSelectorDialogs.EntityReadoutDialog;
import megamek.client.ui.entityreadout.LiveReadoutDialog;
import megamek.client.ui.models.UnitTableModel;
import megamek.client.ui.util.UIUtil;
import megamek.codeUtilities.MathUtility;
import megamek.common.Player;
import megamek.common.battleArmor.BattleArmorHandlesTank;
import megamek.common.bays.Bay;
import megamek.common.equipment.TankTrailerHitch;
import megamek.common.equipment.Transporter;
import megamek.common.force.Force;
import megamek.common.game.Game;
import megamek.common.loaders.EntityLoadingException;
import megamek.common.loaders.MapSettings;
import megamek.common.loaders.MekFileParser;
import megamek.common.loaders.MekSummary;
import megamek.common.options.OptionsConstants;
import megamek.common.units.Entity;
import megamek.common.units.FighterSquadron;
import megamek.common.units.FighterSquadronRules;
import megamek.common.util.C3Util;
import megamek.logging.MMLogger;

/**
 * This class provides static helper functions for the Lobby aka ChatLounge.
 *
 * @author Simon
 */
public class LobbyUtility {
    private static final MMLogger logger = MMLogger.create(LobbyUtility.class);
    private static final String ONLY_FIGHTERS_JOIN_SQUADRONS =
          "Only aerospace and conventional fighters can join squadrons.";

    /**
     * Returns true when the starting position of the given player is valid in the given game. This is not the case only
     * when the options "Double Blind" and "Exclusive Starting Positions" are on and the starting position overlaps with
     * that of other players, if "Teams Share Vision" is off, or enemy players, if "Teams Share Vision" is on.
     * <p>
     * See also {@link #startPosOverlap(int, int)}
     */
    static boolean isValidStartPos(Game game, Player player) {
        return isValidStartPos(game, player, player.getStartingPos());
    }

    /**
     * Returns true when the given starting position pos is valid for the given player in the given game. This is not
     * the case only when the options "Double Blind" and "Exclusive Starting Positions" are on and the starting position
     * overlaps with that of other players, if "Teams Share Vision" is off, or enemy players, if "Teams Share Vision" is
     * on.
     * <p>
     * See also {@link #startPosOverlap(int, int)}
     */
    static boolean isValidStartPos(Game game, Player player, int pos) {
        if (!isExclusiveDeployment(game)) {
            return true;
        } else {
            final var gOpts = game.getOptions();
            List<Player> players = game.getPlayersList();

            if (gOpts.booleanOption(OptionsConstants.BASE_SET_PLAYER_DEPLOYMENT_TO_PLAYER_0) &&
                  !player.isBot() &&
                  player.getId() != 0) {
                return true;
            }

            if (gOpts.booleanOption(OptionsConstants.BASE_SET_PLAYER_DEPLOYMENT_TO_PLAYER_0)) {
                players = players.stream().filter(p -> p.isBot() || p.getId() == 0).toList();
            }

            if (isTeamsShareVision(game)) {
                return players.stream()
                      .filter(p -> p.isEnemyOf(player))
                      .noneMatch(p -> startPosOverlap(pos, p.getStartingPos()));
            } else {
                return players.stream()
                      .filter(p -> !p.equals(player))
                      .noneMatch(p -> startPosOverlap(pos, p.getStartingPos()));
            }
        }
    }

    /**
     * Returns true when double-blind and exclusive deployment are on, meaning that player's deployment zones may not
     * overlap.
     */
    static boolean isExclusiveDeployment(Game game) {
        final var gOpts = game.getOptions();
        return gOpts.booleanOption(OptionsConstants.ADVANCED_DOUBLE_BLIND) &&
              gOpts.booleanOption(OptionsConstants.BASE_EXCLUSIVE_DB_DEPLOYMENT);
    }

    /**
     * Returns true when blind drop is on.
     */
    static boolean isBlindDrop(Game game) {
        final var gOpts = game.getOptions();
        return gOpts.booleanOption(OptionsConstants.BASE_BLIND_DROP);
    }

    /**
     * Returns true when real blind drop is on.
     */
    static boolean isRealBlindDrop(Game game) {
        final var gOpts = game.getOptions();
        return gOpts.booleanOption(OptionsConstants.BASE_REAL_BLIND_DROP);
    }

    /**
     * Returns true when teams share vision is on, regardless of whether double-blind is on.
     */
    static boolean isTeamsShareVision(Game game) {
        final var gOpts = game.getOptions();
        return gOpts.booleanOption(OptionsConstants.ADVANCED_TEAM_VISION);
    }

    /** Returns true if the given entities all belong to the same player. */
    static boolean haveSingleOwner(Collection<Entity> entities) {
        return entities.stream().mapToInt(e -> e.getOwner().getId()).distinct().count() == 1;
    }

    /**
     * Returns true if any of the given entities are embarked (transported by something).
     */
    static boolean containsTransportedUnit(Collection<Entity> entities) {
        return entities.stream().anyMatch(e -> e.getTransportId() != Entity.NONE);
    }

    /**
     * Returns true when the given board name does not start with one of the control strings of MapSettings signalling a
     * random, generated or surprise board.
     */
    static boolean isBoardFile(String board) {
        return !board.startsWith(MapSettings.BOARD_GENERATED) &&
              !board.startsWith(MapSettings.BOARD_RANDOM) &&
              !board.startsWith(MapSettings.BOARD_SURPRISE);
    }

    /**
     * Returns a formatted and colored tooltip string warning that a board is invalid.
     */
    static String invalidBoardTip() {
        return UIUtil.fontHTML(GUIPreferences.getInstance().getWarningColorForTheme()) +
              Messages.getString("ChatLounge.map.invalidTip") +
              "</FONT>";
    }

    /**
     * Draws the given text (the board name or special text) as a label on the lower edge of the image for which the
     * graphics g is given.
     */
    public static void drawMinimapLabel(String text, int w, int h, Graphics g, boolean invalid) {
        if (text.isBlank()) {
            return;
        }
        UIUtil.setHighQualityRendering(g);
        // The text size may grow with the width of the image, but no bigger than
        // 16*gui scale
        // to avoid huge text
        int fontSize = Math.min(w / 10, UIUtil.scaleForGUI(16));
        Font font = new Font(MMConstants.FONT_DIALOG, Font.PLAIN, fontSize);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics(font);
        int th = fm.getAscent() + fm.getDescent(); // The text height
        int cx = (w - fm.stringWidth(text)) / 2; // The left edge for centered text
        // When the text is wider than the image, let the text start close to the left
        // edge
        cx = Math.max(w / 20, cx);
        int cy = h - th / 2;
        Color col = new Color(250, 250, 250, 140);
        if (text.startsWith(Messages.getString("ChatLounge.MapSurprise"))) {
            col = new Color(250, 250, 50, 140);
        } else if (text.startsWith(Messages.getString("ChatLounge.MapGenerated"))) {
            col = new Color(50, 50, 250, 140);
        }
        if (invalid) {
            col = GUIPreferences.getInstance().getWarningColor();
        }
        g.setColor(col);
        g.fillRoundRect(cx - 3, cy - fm.getAscent(), w - 2 * cx + 6, th, fontSize / 2, fontSize / 2);
        // Clip the text to inside the image with a margin of w/20
        g.setClip(w / 20, 0, w - w / 10, h);
        g.setColor(Color.BLACK);
        g.drawString(text, cx, cy);
        g.setClip(null);
    }

    /**
     * Removes the board size ("16x17") and file path from the given board name if it is a board file. Also,
     * reconstructs the text if it's a surprise map or generated map.
     */
    public static String cleanBoardName(String boardName, MapSettings mapSettings) {
        // Remove the file path
        if (isBoardFile(boardName)) {
            boardName = new File(boardName).getName();
        }
        // Construct the text if it's a surprise map
        if (boardName.startsWith(MapSettings.BOARD_SURPRISE)) {
            int numBoards = extractSurpriseMaps(boardName).size();
            boardName = Messages.getString("ChatLounge.MapSurprise") + " (" + numBoards + " boards)";
        }
        // Construct the text if it's a generated map
        if (boardName.startsWith(MapSettings.BOARD_GENERATED)) {
            boardName = Messages.getString("ChatLounge.MapGenerated");
        }
        // Remove board sizes ("16x17")
        String boardSize = mapSettings.getBoardWidth() + "x" + mapSettings.getBoardHeight();
        return boardName.replace(boardSize, "").replace(".board", "").trim();
    }

    /**
     * Specialized method that returns a list of board names from the given boardsString that starts with the prefix for
     * a Surprise board.
     */
    public static ArrayList<String> extractSurpriseMaps(String boardsString) {
        if (boardsString.startsWith(MapSettings.BOARD_SURPRISE)) {
            boardsString = boardsString.substring(MapSettings.BOARD_SURPRISE.length());
        }
        String[] boards = boardsString.split("\n");
        return new ArrayList<>(Arrays.asList(boards));
    }

    /**
     * Converts an id list of the form 1,2,4,12 to a set of corresponding entities. Ignores entity ids that don't exist.
     * The resulting list may be empty but not null.
     */
    public static HashSet<Entity> getEntities(Game game, String idList) {
        StringTokenizer st = new StringTokenizer(idList, ",");
        HashSet<Entity> result = new HashSet<>();
        while (st.hasMoreTokens()) {
            int id = Integer.parseInt(st.nextToken());
            Entity entity = game.getEntity(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    /**
     * Converts an id list of the form 1,2,4,12 to a set of corresponding forces. Ignores force ids that don't exist.
     * The resulting list may be empty but not null.
     */
    public static HashSet<Force> getForces(Game game, String idList) {
        StringTokenizer st = new StringTokenizer(idList, ",");
        HashSet<Force> result = new HashSet<>();
        while (st.hasMoreTokens()) {
            int id = Integer.parseInt(st.nextToken());
            Force force = game.getForces().getForce(id);
            if (force != null) {
                result.add(force);
            }
        }
        return result;
    }

    /**
     * Returns true if a and b share at least one non-hierarchic C3 system (C3i, Naval C3, Nova CEWS). Symmetrical (the
     * order of a and b does not matter).
     *
     * @deprecated Use {@link megamek.common.util.C3Util#sameNhC3System(Entity, Entity)} instead as it provides the same
     *       functionality.
     */
    @Deprecated(since = "0.50.06", forRemoval = true)
    public static boolean sameNhC3System(Entity a, Entity b) {
        return C3Util.sameNhC3System(a, b);
    }

    /** Returns the string with some content shortened like Battle Armor -> BA */
    static String abbreviateUnitName(String unitName) {
        return unitName.replace("(Standard)", "")
              .replace("Battle Armor", "BA")
              .replace("Standard", "Std.")
              .replace("Vehicle", "Veh.")
              .replace("Medium", "Med.")
              .replace("Support", "Spt.")
              .replace("Heavy", "Hvy.")
              .replace("Light", "Lgt.");
    }

    static boolean hasYellowWarning(Entity entity) {
        return (entity instanceof FighterSquadron && entity.getLoadedUnits().isEmpty()) ||
              ((entity.hasC3i() || entity.hasNavalC3()) && (entity.calculateFreeC3Nodes() == 5)) ||
              (entity.hasNovaCEWS() && (entity.calculateFreeC3Nodes() == 2)) ||
              ((entity.getC3Master() == null) && entity.hasC3S());
    }

    /**
     * Checks whether these units may join the squadron in the lobby (see {@link FighterSquadronRules}).
     *
     * @param squadron the squadron being joined
     * @param entities the units joining it
     *
     * @return the error message to show, or {@code null} if they may join
     */
    private static @Nullable String squadronLoadError(FighterSquadron squadron, Collection<Entity> entities) {
        List<Entity> members = new ArrayList<>();
        for (Entity entity : entities) {
            if (entity instanceof FighterSquadron) {
                return ONLY_FIGHTERS_JOIN_SQUADRONS;
            }
            members.add(entity);
        }
        members.add(squadron);
        return switch (FighterSquadronRules.checkFormation(members, squadron.getMaxSize())) {
            case NOT_A_FIGHTER -> ONLY_FIGHTERS_JOIN_SQUADRONS;
            case MIXED_KINDS -> Messages.getString("FighterSquadron.mixedKinds");
            case TOO_MANY -> Messages.getString("FighterSquadron.toomany");
            case NONE -> null;
        };
    }

    /**
     * Returns true when the entities can embark onto loader given the other constraints. If false, the passed errorMsg
     * contains a suitable error message for display.
     */
    static boolean validateLobbyLoad(Collection<Entity> entities, Entity loader, int bayNumber, boolean loadRear,
          StringBuilder errorMsg) {
        // ProtoMek loading uses only 1 entity, get that (doesn't matter if it's something else)
        Optional<Entity> optionalProtoMek = entities.stream().findFirst();
        double capacity;
        boolean hasEnoughCargoCapacity = false;
        String errorMessage = "";

        if (optionalProtoMek.isPresent()) {
            Entity soleProtoMek = entities.stream().findAny().get();

            if (bayNumber != UNSET_BAY) {
                Bay bay = loader.getBayById(bayNumber);
                if (bay != null) {
                    double loadSize = entities.stream().mapToDouble(bay::spaceForUnit).sum();
                    capacity = bay.getUnused();
                    hasEnoughCargoCapacity = loadSize <= capacity;
                    errorMessage = Messages.getString("LoadingBay.baytoomany",
                          (int) bay.getUnusedSlots(),
                          bay.getDefaultSlotDescription());
                } else if (loader.hasETypeFlag(Entity.ETYPE_MEK) && soleProtoMek.hasETypeFlag(Entity.ETYPE_PROTOMEK)) {
                    // We're also using bay number to distinguish between front and rear locations
                    // for ProtoMek mag clamp systems
                    hasEnoughCargoCapacity = entities.size() == 1;
                    errorMessage = Messages.getString("LoadingBay.protostoomany");
                } else if (loader.getTransports().get(Integer.MAX_VALUE - bayNumber).canLoad(soleProtoMek)) {
                    // FIXME #7640: Update once we can properly specify any transporter an entity has, and properly load
                    //  into that transporter.
                    hasEnoughCargoCapacity = entities.size() == 1;
                } else {
                    errorMessage = Messages.getString("LoadingBay.bayNumberNotFound", bayNumber);
                }
            } else {
                HashMap<Long, Double> capacities = new HashMap<>();
                HashMap<Long, Double> counts = new HashMap<>();
                HashMap<Transporter, Double> potentialLoad = new HashMap<>();
                // Get the counts and capacities for all present types
                for (Entity e : entities) {
                    long entityType = e.getEntityType();
                    long loaderType = loader.getEntityType();
                    double unitSize;
                    if ((entityType & Entity.ETYPE_MEK) != 0) {
                        entityType = Entity.ETYPE_MEK;
                        unitSize = 1;
                    } else if ((entityType & Entity.ETYPE_INFANTRY) != 0) {
                        entityType = Entity.ETYPE_INFANTRY;
                        boolean useCount = true;
                        if ((loaderType & Entity.ETYPE_TANK) != 0) {
                            // This is a super hack... When getting
                            // capacities, troopspace gives unused space in
                            // terms of tons, and BattleArmorHandles gives
                            // it in terms of unit count. If I call
                            // getUnused, it sums these together, and is
                            // meaningless, so we'll go through all
                            // transporters....
                            boolean hasTroopSpace = false;
                            for (Transporter t : loader.getTransports()) {
                                if (t instanceof TankTrailerHitch) {
                                    continue;
                                }
                                double loadWeight = e.getWeight();
                                if (potentialLoad.containsKey(t)) {
                                    loadWeight += potentialLoad.get(t);
                                }
                                if (!(t instanceof BattleArmorHandlesTank) &&
                                      t.canLoad(e) &&
                                      (loadWeight <= t.getUnused())) {
                                    hasTroopSpace = true;
                                    potentialLoad.put(t, loadWeight);
                                    break;
                                }
                            }
                            if (hasTroopSpace) {
                                useCount = false;
                            }
                        }
                        // TroopSpace uses tonnage
                        // bays and BA handlebars use a count
                        if (useCount) {
                            unitSize = 1;
                        } else {
                            unitSize = e.getWeight();
                        }
                    } else if ((entityType & Entity.ETYPE_PROTOMEK) != 0) {
                        entityType = Entity.ETYPE_PROTOMEK;
                        unitSize = 1;
                        // Loading using mag clamps; user can specify front or rear.
                        // Make use of bayNumber field
                        if ((loaderType & Entity.ETYPE_MEK) != 0) {
                            bayNumber = loadRear ? 1 : 0;
                        }
                    } else if ((entityType & Entity.ETYPE_DROPSHIP) != 0) {
                        entityType = Entity.ETYPE_DROPSHIP;
                        unitSize = 1;
                    } else if ((entityType & Entity.ETYPE_JUMPSHIP) != 0) {
                        entityType = Entity.ETYPE_JUMPSHIP;
                        unitSize = 1;
                    } else if ((entityType & Entity.ETYPE_AERO) != 0) {
                        entityType = Entity.ETYPE_AERO;
                        unitSize = 1;
                    } else if ((entityType & Entity.ETYPE_TANK) != 0) {
                        entityType = Entity.ETYPE_TANK;
                        unitSize = 1;
                    } else {
                        unitSize = 1;
                    }

                    Double count = counts.get(entityType);
                    if (count == null) {
                        count = 0.0;
                    }
                    count = count + unitSize;
                    counts.put(entityType, count);

                    Double cap = capacities.get(entityType);
                    if (cap == null) {
                        cap = loader.getUnused(e);
                        capacities.put(entityType, cap);
                    }
                }
                hasEnoughCargoCapacity = true;
                for (Long typeId : counts.keySet()) {
                    double currCount = counts.get(typeId);
                    double currCapacity = capacities.get(typeId);
                    if (currCount > currCapacity) {
                        hasEnoughCargoCapacity = false;
                        capacity = currCapacity;
                        String messageName;
                        if (typeId == Entity.ETYPE_INFANTRY) {
                            messageName = "LoadingBay.nonbaytoomanyInf";
                        } else {
                            messageName = "LoadingBay.nonbaytoomany";
                        }
                        errorMessage = Messages.getString(messageName,
                              currCount,
                              Entity.getEntityTypeName(typeId),
                              currCapacity);
                    }
                }
            }
            if (loader instanceof FighterSquadron squadron) {
                String squadronError = squadronLoadError(squadron, entities);
                if (squadronError != null) {
                    errorMessage = squadronError;
                    hasEnoughCargoCapacity = false;
                }
            }
        }

        errorMsg.append(errorMessage);
        return hasEnoughCargoCapacity;
    }

    /**
     * Returns true when the two starting positions overlap, i.e. if they are equal or adjacent (e.g. E and NE, SW and
     * S). ANY overlaps all others.
     */
    private static boolean startPosOverlap(int pos1, int pos2) {
        if (pos1 > 10) {
            pos1 -= 10;
        }
        if (pos2 > 10) {
            pos2 -= 10;
        }
        if (pos1 == pos2) {
            return true;
        }
        int a = Math.max(pos1, pos2);
        int b = Math.min(pos1, pos2);
        // Out of bounds values:
        if (b < 0 || a > 10) {
            throw new IllegalArgumentException("The given starting position is invalid!");
        }
        // ANY (0) overlaps all others, EDG (9) overlaps all others but CTR (10)
        if (b == 0 || a == 9) {
            return true;
        }
        // EDG and CTR don't overlap
        if (a == 10 && b == 9) {
            return false;
        }
        // the rest of the positions overlap if they're 1 apart
        // NW = 1 and W = 8 also overlap
        return ((a - b == 1) || (a == 8 && b == 1));
    }

    /**
     * Converts an id list of the form 1,2,4,12 to a set of corresponding entities. Ignores entity ids that don't exist.
     * The resulting list may be empty but not null.
     */
    public static HashSet<Entity> getEntities(String idList, AbstractTableModel utm) {
        StringTokenizer st = new StringTokenizer(idList, ",");
        HashSet<Entity> result = new HashSet<>();

        while (st.hasMoreTokens()) {
            int id = MathUtility.parseInt(st.nextToken(), -1);

            MekSummary mekSummary = null;

            if (utm instanceof UnitTableModel) {
                mekSummary = ((UnitTableModel) utm).getUnitAt(id);
            } else if (utm instanceof RatTableModel) {
                mekSummary = ((RatTableModel) utm).getUnitAt(id);
            } else if (utm instanceof ForceGeneratorViewUi.ChosenEntityModel) {
                mekSummary = ((ForceGeneratorViewUi.ChosenEntityModel) utm).getUnitAt(id);
            }

            if (mekSummary != null) {
                try {
                    Entity e = new MekFileParser(mekSummary.getSourceFile(), mekSummary.getEntryName()).getEntity();
                    e.setId(id);
                    result.add(e);
                } catch (EntityLoadingException ex) {
                    logger.error(ex,
                          "Unable to load Mek: {}: {}",
                          mekSummary.getSourceFile(),
                          mekSummary.getEntryName());
                }
            }
        }

        return result;
    }

    /**
     * Returns a list of the selected model row indices in the given table, taking care of row sorting, if a row sorter
     * is applied. The list may be empty but not null.
     */
    public static List<Integer> getSelectedEntities(JTable table) {
        return Arrays.stream(table.getSelectedRows()).map(table::convertRowIndexToModel).boxed().toList();
    }

    /**
     * Shows the unit summaries for the given units, but not for hidden units (blind drop) and not for more than 10
     * units at a time (because that's likely a misclick). The Entity Readout(s) will use a game listener to stay
     * updated. Use this only for units that have been added to an actual game.
     */
    public static void liveEntityReadoutAction(Collection<Integer> entities, boolean canSeeAll, JFrame frame,
          Game game) {
        if (entities.size() > 10) {
            LobbyErrors.showTenUnits(frame);
        } else if (!canSeeAll) {
            LobbyErrors.showCannotViewHidden(frame);
        } else {
            int index = 0;
            for (int id : entities) {
                LiveReadoutDialog dialog = new LiveReadoutDialog(frame, game, id);
                dialog.setVisible(true);
                dialog.setLocation(dialog.getLocation().x + index * 10, dialog.getLocation().y + index * 10);
                index++;
            }
        }
    }

    /**
     * Shows the unit summaries for the given units, but not for hidden units (blind drop) and not for more than 10
     * units at a time (because that's likely a misclick).
     */
    public static void mekReadoutAction(Collection<Entity> entities, boolean canSeeAll, boolean modal, JFrame frame) {
        if (entities.size() > 10) {
            LobbyErrors.showTenUnits(frame);
        } else if (!canSeeAll) {
            LobbyErrors.showCannotViewHidden(frame);
        } else {
            int index = 0;

            for (Entity entity : entities) {
                mekReadout(entity, index++, modal, frame);
            }
        }
    }

    /**
     * Shows the unit summary for the given unit. Moves the dialog a bit depending on index so that multiple dialogs
     * don't appear exactly on top of each other.
     */
    public static void mekReadout(Entity entity, int index, boolean modal, JFrame frame) {
        final EntityReadoutDialog dialog = new EntityReadoutDialog(frame, entity);
        dialog.setModal(modal);
        dialog.setVisible(true);
        dialog.setLocation(dialog.getLocation().x + index * 10, dialog.getLocation().y + index * 10);
    }

    /**
     * Shows the battle value calculation for the given units, but not for hidden units (blind drop) and not for more
     * than 10 units at a time (because that's likely a misclick).
     *
     * @param entities The units to the bv report for
     */
    public static void mekBVAction(final Collection<Entity> entities, boolean canSeeAll, boolean modal, JFrame frame) {
        if (entities.size() > 10) {
            LobbyErrors.showTenUnits(frame);
        } else if (!canSeeAll) {
            LobbyErrors.showCannotViewHidden(frame);
        } else {
            for (final Entity entity : entities) {
                new BVDisplayDialog(frame, modal, entity).setVisible(true);
            }
        }
    }

    /**
     * Shows the cost calculation for the given units, but not for hidden units (blind drop) and not for more than 10
     * units at a time (because that's likely a misclick).
     *
     * @param entities The units to the cost report for
     */
    public static void mekCostAction(final Collection<Entity> entities, boolean canSeeAll, boolean modal, JFrame frame) {
        if (entities.size() > 10) {
            LobbyErrors.showTenUnits(frame);
        } else if (!canSeeAll) {
            LobbyErrors.showCannotViewHidden(frame);
        } else {
            for (final Entity entity : entities) {
                new CostDisplayDialog(frame, modal, entity).setVisible(true);
            }
        }
    }

    /**
     * Returns a command string token containing the IDs of the given entities and a leading | E.g. |2,14,44,22
     */
    public static String enToken(Collection<Integer> entities) {
        if (entities.isEmpty()) {
            return "|-1";
        }

        List<String> ids = entities.stream().map(Object::toString).collect(Collectors.toList());
        return "|" + String.join(",", ids);
    }
}
