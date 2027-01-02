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

import static megamek.client.ui.util.UIUtil.fontHTML;
import static megamek.client.ui.util.UIUtil.uiGreen;

import java.awt.Color;
import java.awt.Component;
import java.awt.Image;
import java.text.NumberFormat;
import java.util.ArrayList;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.ClientGUI;
import megamek.client.ui.clientGUI.tooltip.PilotToolTip;
import megamek.client.ui.clientGUI.tooltip.UnitToolTip;
import megamek.client.ui.tileset.EntityImage;
import megamek.client.ui.tileset.MMStaticDirectoryManager;
import megamek.client.ui.util.UIUtil;
import megamek.common.Configuration;
import megamek.common.Player;
import megamek.common.force.Force;
import megamek.common.game.InGameObject;
import megamek.common.icons.Camouflage;
import megamek.common.icons.Portrait;
import megamek.common.icons.portrait.BuiltPortraits;
import megamek.common.loaders.MapSettings;
import megamek.common.options.OptionsConstants;
import megamek.common.preference.PreferenceManager;
import megamek.common.units.Entity;
import megamek.common.util.ImageUtil;
import megamek.common.util.fileUtils.MegaMekFile;
import megamek.logging.MMLogger;

public class MekTableModel extends AbstractTableModel {
    private static final MMLogger logger = MMLogger.create(MekTableModel.class);

    // region Variable Declarations
    private enum COLS {
        UNIT, PILOT, PLAYER, FORMATION, BV
    }

    public static final int COL_UNIT = COLS.UNIT.ordinal();
    public static final int COL_FORMATION = COLS.FORMATION.ordinal();
    public static final int COL_PILOT = COLS.PILOT.ordinal();
    public static final int COL_PLAYER = COLS.PLAYER.ordinal();
    public static final int COL_BV = COLS.BV.ordinal();
    public static final int N_COL = COLS.values().length;

    // Some Unicode symbols. These work on Windows when setting the font
    // to Dialog (which I believe uses Arial). I hope they work on other systems.
    public static final String DOT_SPACER = " \u2B1D ";

    /**
     * Control value for the size of camo and portraits in the table at GUI scale == 1.
     */
    static final int MEK_TABLE_IMG_HEIGHT = 60;

    private static final String UNKNOWN_UNIT = new MegaMekFile(Configuration.miscImagesDir(),
          "unknown_unit.gif").toString();
    private static final String DEF_PORTRAIT = new MegaMekFile(Configuration.portraitImagesDir(),
          Portrait.DEFAULT_PORTRAIT_FILENAME).toString();

    // Parent access
    private final ClientGUI clientGui;
    private final ChatLounge chatLounge;

    /** The displayed entities. This list is the actual table data. */
    private final ArrayList<InGameObject> entities = new ArrayList<>();
    /**
     * The contents of the battle value column. Gets formatted for display (font scaling).
     */
    private final ArrayList<Integer> bv = new ArrayList<>();
    /** The displayed contents of the Unit column. */
    private final ArrayList<String> unitCells = new ArrayList<>();
    /** The displayed contents of the Pilot column. */
    private final ArrayList<String> pilotCells = new ArrayList<>();
    /** The list of cached tooltips for the displayed units. */
    private final ArrayList<String> unitTooltips = new ArrayList<>();
    /** The list of cached tooltips for the displayed pilots. */
    private final ArrayList<String> pilotTooltips = new ArrayList<>();
    /** The displayed contents of the Player column. */
    private final ArrayList<String> playerCells = new ArrayList<>();
    /** The displayed contents of the Formation column. */
    private final ArrayList<String> formationCells = new ArrayList<>();
    /** The tooltips of the Formation column: the whole formation chain with full names. */
    private final ArrayList<String> formationTooltips = new ArrayList<>();
    /**
     * The formation of the row last added, so a row in the same formation shows only its name; {@code null} when that
     * row showed no formation.
     */
    private Integer previousFormationId;
    // endregion Variable Declarations

    // region Constructors
    public MekTableModel(ClientGUI cg, ChatLounge cl) {
        clientGui = cg;
        chatLounge = cl;
    }
    // endregion Constructors

    @Override
    public Object getValueAt(int row, int col) {
        final InGameObject entity = entities.get(row);
        if (entity == null) {
            return "Error: Unit not found";
        }

        if (col == COLS.BV.ordinal()) {
            boolean isEnemy = clientGui.getClient().getLocalPlayer().isEnemyOf(ownerOf(entity));
            boolean isBlindDrop = clientGui.getClient().getGame().getOptions()
                  .booleanOption(OptionsConstants.BASE_BLIND_DROP);
            boolean localGM = clientGui.getClient().getLocalPlayer().isGameMaster();
            boolean hideEntity = !localGM && isEnemy && isBlindDrop;
            float size = chatLounge.isCompact() ? 0 : 0.2f;
            return hideEntity ? "" : fontHTML(size) + NumberFormat.getIntegerInstance().format(bv.get(row));

        } else if (col == COLS.PLAYER.ordinal()) {
            return playerCells.get(row);

        } else if (col == COLS.PILOT.ordinal()) {
            return pilotCells.get(row);

        } else if (col == COLS.UNIT.ordinal()) {
            return unitCells.get(row);

        } else if (col == COLS.FORMATION.ordinal()) {
            return formationCells.get(row);

        } else {
            return "";
        }
    }

    @Override
    public int getRowCount() {
        return entities.size();
    }

    /** Clears all saved data of the model including the entities. */
    public void clearData() {
        entities.clear();
        bv.clear();
        unitTooltips.clear();
        pilotTooltips.clear();
        unitCells.clear();
        pilotCells.clear();
        playerCells.clear();
        formationCells.clear();
        formationTooltips.clear();
        previousFormationId = null;
        fireTableDataChanged();
    }

    /**
     * Rebuilds the display content of the table cells from the present entity list. Used when the GUI scale changes.
     */
    public void refreshCells() {
        bv.clear();
        unitTooltips.clear();
        pilotTooltips.clear();
        playerCells.clear();
        unitCells.clear();
        pilotCells.clear();
        formationCells.clear();
        formationTooltips.clear();
        previousFormationId = null;
        for (InGameObject entity : entities) {
            addCellData(entity);
        }
        fireTableDataChanged();
    }

    /** Adds the given entity to the table and builds the display content. */
    public void addUnit(InGameObject entity) {
        entities.add(entity);
        addCellData(entity);
        fireTableDataChanged();
    }

    /**
     * Adds display content for the given entity. The entity is assumed to be the last entity added to the table and the
     * display content will be added as a new last table row.
     */
    private void addCellData(InGameObject entity) {
        bv.add(entity.getStrength());
        playerCells.add(playerCellContent(entity));

        Player owner = ownerOf(entity);
        // Note that units of a player's bots are obscured because they could be added
        // from
        // a MekHQ AtB campaign. Thus, the player can still configure them and so can
        // identify
        // the obscured units but has to actively decide to do it.
        boolean localGM = clientGui.getClient().getLocalPlayer().isGameMaster();
        boolean hideEntity = !localGM && clientGui.getClient().getLocalPlayer().isEnemyOf(owner)
              && clientGui.getClient().getGame().getOptions().booleanOption(OptionsConstants.BASE_BLIND_DROP);

        if (hideEntity) {
            unitTooltips.add(null);
            pilotTooltips.add(null);
        } else {
            MapSettings mapSettings = chatLounge.mapSettings;
            Player lPlayer = clientGui.getClient().getLocalPlayer();
            String s = UnitToolTip.lobbyTip(entity, lPlayer, mapSettings).toString();
            unitTooltips.add(UnitToolTip.wrapWithHTML(s));
            s = PilotToolTip.lobbyTip(entity).toString();
            if (entity instanceof Entity) {
                s += PilotToolTip.getCrewAdvantages((Entity) entity, true).toString();
            }
            pilotTooltips.add(UnitToolTip.wrapWithHTML(s));
        }
        final boolean rpgSkills = clientGui.getClient().getGame().getOptions()
              .booleanOption(OptionsConstants.RPG_RPG_GUNNERY);
        unitCells.add(LobbyMekCellFormatter.unitTableEntry(entity, chatLounge, false, chatLounge.isCompact()));
        pilotCells.add(LobbyMekCellFormatter.pilotTableEntry(entity, chatLounge.isCompact(), hideEntity, rpgSkills));
        addFormationCell(entity, hideEntity);
    }

    /**
     * Adds the Formation column content for the given entity, the latest row. While "Group by Formation" is on, a row
     * in the same formation as the row above shows only the formation's name; otherwise rows only sit together by
     * chance and each shows its whole chain.
     */
    private void addFormationCell(InGameObject entity, boolean hideEntity) {
        if (hideEntity || !(entity instanceof Entity unit)) {
            formationCells.add("");
            formationTooltips.add(null);
            previousFormationId = null;
            return;
        }
        int formationId = unit.getForceId();
        boolean grouped = PreferenceManager.getClientPreferences().getLobbyGroupByFormation()
              || chatLounge.isSortingByFormation();
        boolean firstOfBlock = !grouped || (formationId == Force.NO_FORCE)
              || !Integer.valueOf(formationId).equals(previousFormationId);
        formationCells.add(LobbyMekCellFormatter.formationTableEntry(unit, chatLounge, chatLounge.isCompact(),
              firstOfBlock));
        formationTooltips.add(LobbyMekCellFormatter.formationTooltip(unit, chatLounge));
        previousFormationId = formationId;
    }

    /** Returns the tooltip for the given row and column from the tooltip cache. */
    public String getTooltip(int row, int col) {
        if (col == COLS.PILOT.ordinal()) {
            return pilotTooltips.get(row);
        } else if (col == COLS.UNIT.ordinal()) {
            return unitTooltips.get(row);
        } else {
            return null;
        }
    }

    /**
     * Returns the column header for the given column. The header text is HTML and scaled according to the GUI scale.
     */
    @Override
    public String getColumnName(int column) {
        String result = "<HTML>" + UIUtil.fontHTML(0.2f);
        if (column == COLS.PILOT.ordinal()) {
            return result + Messages.getString("ChatLounge.colPilot");
        } else if (column == COLS.UNIT.ordinal()) {
            return result + Messages.getString("ChatLounge.colUnit");
        } else if (column == COLS.PLAYER.ordinal()) {
            return result + Messages.getString("ChatLounge.colPlayer");
        } else if (column == COLS.BV.ordinal()) {
            return result + Messages.getString("ChatLounge.colBV");
        } else if (column == COLS.FORMATION.ordinal()) {
            return result + Messages.getString("ChatLounge.colFormation");
        } else {
            return "??";
        }
    }

    /**
     * Returns the owner of the given entity. Prefer this over entity.getOwner().
     */
    private Player ownerOf(InGameObject entity) {
        return clientGui.getClient().getGame().getPlayer(entity.getOwnerId());
    }

    /**
     * Creates and returns the display content of the "Player" column for the given entity.
     */
    private String playerCellContent(final InGameObject entity) {
        if (entity == null) {
            return "";
        }

        StringBuilder result = new StringBuilder("<HTML><NOBR>");
        Player owner = ownerOf(entity);
        boolean isEnemy = clientGui.getClient().getLocalPlayer().isEnemyOf(owner);
        String sep = chatLounge.isCompact() ? DOT_SPACER : "<BR>";
        result.append(UIUtil.fontHTML(owner.getColour().getColour())).append(owner.getName())
              .append("</FONT>").append(fontHTML()).append(sep).append("</FONT>")
              .append(UIUtil.fontHTML(isEnemy ? Color.RED : uiGreen()))
              .append(owner.getTeamName());
        return result.toString();
    }

    /** Returns the entity of the given table row. */
    public InGameObject getEntityAt(int row) {
        return entities.get(row);
    }

    /**
     * Returns the subclassed cell renderer for all columns except the force column.
     */
    public MekTableModel.Renderer getRenderer() {
        return new MekTableModel.Renderer();
    }

    /** A specialized renderer for the mek table. */
    public class Renderer extends DefaultTableCellRenderer {

        @Override
        public Component getTableCellRendererComponent(final JTable table, Object value, boolean isSelected,
              boolean hasFocus, int row, final int column) {

            final InGameObject unit = getEntityAt(row);
            if ((unit == null) || (value == null)) {
                return super.getTableCellRendererComponent(table, "", isSelected, hasFocus, row, column);
            }

            setIconTextGap(UIUtil.scaleForGUI(10));
            super.getTableCellRendererComponent(table, "<HTML>" + value, isSelected, hasFocus, row, column);
            boolean compact = chatLounge.isCompact();
            if (compact) {
                setIcon(null);
            }

            Player owner = ownerOf(unit);
            boolean localGM = clientGui.getClient().getLocalPlayer().isGameMaster();
            boolean showAsUnknown = !localGM && clientGui.getClient().getLocalPlayer().isEnemyOf(owner)
                  && clientGui.getClient().getGame().getOptions().booleanOption(OptionsConstants.BASE_BLIND_DROP);
            int size = UIUtil.scaleForGUI(MEK_TABLE_IMG_HEIGHT);

            if (showAsUnknown) {
                setToolTipText(null);
                if (column == COLS.UNIT.ordinal()) {
                    if (!compact) {
                        setIcon(getToolkit().getImage(UNKNOWN_UNIT), size);
                    }
                } else if (column == COLS.PILOT.ordinal()) {
                    if (!compact) {
                        setIcon(getToolkit().getImage(DEF_PORTRAIT), size);
                    }
                }
            } else {
                if (column == COLS.UNIT.ordinal()) {
                    setToolTipText(unitTooltips.get(row));
                    if (unit instanceof Entity entity) {
                        final Camouflage camouflage = entity.getCamouflageOrElseOwners();
                        final Image base = MMStaticDirectoryManager.getMekTileset().imageFor(entity);
                        final Image icon = new EntityImage(base, camouflage, this, entity).loadPreviewImage(
                              true);
                        if (!compact) {
                            setIcon(icon, size);
                            setIconTextGap(UIUtil.scaleForGUI(10));
                        } else {
                            setIcon(icon, size / 3);
                            setIconTextGap(UIUtil.scaleForGUI(5));
                        }
                    }
                } else if (column == COLS.PILOT.ordinal()) {
                    setToolTipText(pilotTooltips.get(row));
                    if (!compact && (unit instanceof Entity entity)) {
                        Portrait portrait = entity.getCrew().getPortrait(0);
                        if (BuiltPortraits.isInPreparation(portrait)) {
                            portrait = new Portrait();
                        }
                        setIcon(new ImageIcon(portrait.getImage(size)));
                    }
                } else if (column == COLS.FORMATION.ordinal()) {
                    setToolTipText(formationTooltips.get(row));
                } else {
                    setToolTipText(null);
                }
            }

            setHorizontalAlignment(column == COLS.BV.ordinal() ? JLabel.CENTER : JLabel.LEFT);

            return this;
        }

        private void setIcon(Image image, int height) {
            if ((image.getHeight(null) > 0) && (image.getWidth(null) > 0)) {
                int width = height * image.getWidth(null) / image.getHeight(null);
                setIcon(new ImageIcon(ImageUtil.getScaledImage(image, width, height)));
            } else {
                logger.error("Trying to resize a unit icon of height or width 0!");
                setIcon(null);
            }
        }
    }

    @Override
    public int getColumnCount() {
        return N_COL;
    }

    @Override
    public Class<?> getColumnClass(int c) {
        return getValueAt(0, c).getClass();
    }

}
