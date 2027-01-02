/*
 * Copyright (C) 2027 The MegaMek Team. All Rights Reserved.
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
package megamek.client.ui.clientGUI.commander;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;

import jakarta.annotation.Nullable;
import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.GUIPreferences;
import megamek.common.Player;
import megamek.common.game.Game;
import megamek.common.units.Entity;
import megamek.common.units.EntityVisibilityUtils;

/**
 * The Commander window's list of units in the game, in their owners' colours. Clicking one of the player's units
 * selects it, and Shift-clicking adds or removes it, as on the map; the selected units are highlighted here and on the
 * map alike. Enemy and allied units are listed but cannot be selected.
 *
 * <p>The list draws the shared {@link UnitSelection} rather than keeping a selection of its own, so the two never
 * disagree.</p>
 */
public final class CommanderUnitList extends JList<Integer> {

    private static final Color SELECTED_BACKGROUND = new Color(40, 110, 60);

    private final DefaultListModel<Integer> model = new DefaultListModel<>();
    private final Supplier<Game> game;
    private final CommanderSide side;
    private final UnitSelection selection;
    private final UnitGroups groups;
    private volatile @jakarta.annotation.Nullable CommanderPalette palette;
    private volatile @jakarta.annotation.Nullable java.util.function.Function<Entity, String> statusText;

    /**
     * @param player the side's player
     * @param game   the game
     * @param enemy  an enemy unit
     *
     * @return {@code true} when the enemy is named in the roster: its side sees it. A contact known by sensors alone is
     *       not listed, since its name, kind and condition are not known; the map draws it as an unknown
     */
    public static boolean isListedEnemy(@Nullable Player player, Game game, Entity enemy) {
        return EntityVisibilityUtils.detectedOrHasVisual(player, game, enemy)
              && !EntityVisibilityUtils.onlyDetectedBySensors(player, enemy);
    }

    /**
     * @param statusText from now on, where each of the player's units' orders stands, shown on its row
     */
    public void setStatusText(java.util.function.Function<Entity, String> statusText) {
        this.statusText = statusText;
        repaint();
    }

    /**
     * @param palette from now on, the colours: the own and enemy hues in the tactical palettes
     */
    public void setPalette(CommanderPalette palette) {
        this.palette = palette;
        repaint();
    }

    private final java.util.function.Predicate<Entity> shows;

    /**
     * @param game      the game
     * @param side      whose units can be selected
     * @param selection the shared selection
     * @param groups    the unit groups, shown beside each unit
     */
    public CommanderUnitList(Supplier<Game> game, CommanderSide side, UnitSelection selection, UnitGroups groups) {
        this(game, side, selection, groups, unit -> true);
    }

    /**
     * @param game      the game
     * @param side      whose units are the player's
     * @param selection the shared selection
     * @param groups    the unit groups
     * @param shows     which units this list holds, such as one side's
     */
    public CommanderUnitList(Supplier<Game> game, CommanderSide side, UnitSelection selection, UnitGroups groups,
          java.util.function.Predicate<Entity> shows) {
        this.shows = shows;
        this.game = game;
        this.side = side;
        this.selection = selection;
        this.groups = groups;
        setModel(model);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // the list's own selection is never used: the highlight comes from the shared selection
        setSelectionModel(new NoSelectionModel());
        setFocusable(false);
        setCellRenderer(new UnitRenderer());
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                int index = locationToIndex(event.getPoint());
                if ((index < 0) || !getCellBounds(index, index).contains(event.getPoint())) {
                    return;
                }
                clicked(model.get(index), event.isShiftDown());
            }
        });
        selection.addListener(this::repaint);
    }

    /**
     * Selects a listed unit as a click on it does.
     *
     * @param unitId  the unit clicked
     * @param isShift {@code true} to add or remove it rather than select it alone
     */
    void clicked(int unitId, boolean isShift) {
        if (unitId < 0) {
            // a formation's heading: its whole group
            List<Integer> members = membersOf(leaderOfHeader(unitId));
            if (isShift) {
                selection.add(members);
            } else {
                selection.replace(members);
            }
            return;
        }
        Entity unit = game.get().getEntity(unitId);
        if (!side.isOrderable(unit)) {
            return;
        }
        if (isShift) {
            selection.toggle(unitId);
        } else {
            selection.replace(List.of(unitId));
        }
    }

    /**
     * Lists the units now in the game again; the player's own come first.
     */
    public void refresh() {
        List<Integer> mine = new ArrayList<>();
        List<Integer> others = new ArrayList<>();
        for (Entity entity : game.get().getEntitiesVector()) {
            if (shows.test(entity)) {
                (side.isOwnUnit(entity) ? mine : others).add(entity.getId());
            }
        }
        // the player's units by formation: each group under a heading with its shape, separation, speed and leader
        List<Integer> ordered = new ArrayList<>();
        java.util.Map<Integer, List<Integer>> byLeader = new java.util.LinkedHashMap<>();
        List<Integer> alone = new ArrayList<>();
        for (int unitId : mine) {
            Entity unit = game.get().getEntity(unitId);
            var formation = unit.getUnitOrders().getFormation();
            if (formation.isPresent()) {
                byLeader.computeIfAbsent(formation.get().getLeaderId(), leader -> new ArrayList<>()).add(unitId);
            } else {
                alone.add(unitId);
            }
        }
        for (java.util.Map.Entry<Integer, List<Integer>> group : byLeader.entrySet()) {
            if (group.getValue().size() < 2) {
                // a unit alone carrying the force's contact rule as a formation of one: no heading
                alone.addAll(group.getValue());
                continue;
            }
            ordered.add(headerOf(group.getKey()));
            List<Integer> members = new ArrayList<>(group.getValue());
            // the leader first
            members.sort(java.util.Comparator.comparing((Integer id) -> !id.equals(group.getKey())));
            ordered.addAll(members);
        }
        ordered.addAll(alone);
        ordered.addAll(others);
        List<Integer> current = new ArrayList<>();
        for (int index = 0; index < model.size(); index++) {
            current.add(model.get(index));
        }
        if (!current.equals(ordered)) {
            model.clear();
            model.addAll(ordered);
        }
        repaint();
    }

    /** @return the list entry that heads a formation, from its leader */
    static int headerOf(int leaderId) {
        return -(leaderId + 1);
    }

    /** @return the leader of the formation a heading entry heads */
    static int leaderOfHeader(int header) {
        return -header - 1;
    }

    /** @return the player's units following a leader, the leader with them */
    List<Integer> membersOf(int leaderId) {
        List<Integer> members = new ArrayList<>();
        for (Entity unit : game.get().getEntitiesVector()) {
            if (side.isOrderable(unit) && unit.getUnitOrders().getFormation()
                  .filter(order -> order.getLeaderId() == leaderId).isPresent()) {
                members.add(unit.getId());
            }
        }
        return members;
    }

    /** @return a formation heading's text: its shape, separation, speed and leader */
    String headerText(int leaderId) {
        Entity leader = game.get().getEntity(leaderId);
        var order = (leader == null) ? java.util.Optional.<megamek.common.orders.FormationOrder>empty()
              : leader.getUnitOrders().getFormation();
        if (order.isEmpty()) {
            for (Entity unit : game.get().getEntitiesVector()) {
                var theirs = unit.getUnitOrders().getFormation();
                if (theirs.isPresent() && (theirs.get().getLeaderId() == leaderId)) {
                    order = theirs;
                    break;
                }
            }
        }
        String shape = order.map(found -> FormationChoice.displayName(found.getShape())).orElse("?");
        int spacing = order.map(megamek.common.orders.FormationOrder::getSpacing).orElse(1);
        String speed = order.map(found -> FormationChoice.Speed.of(found).displayName()).orElse("");
        return Messages.getString("Commander.list.groupHeader", shape, spacing, speed,
              (leader == null) ? "?" : leader.getShortName(), membersOf(leaderId).size());
    }

    private final class UnitRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
              boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, false, false);
            int unitId = (Integer) value;
            if (unitId < 0) {
                label.setText(headerText(leaderOfHeader(unitId)));
                label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD));
                boolean all = !membersOf(leaderOfHeader(unitId)).isEmpty()
                      && selection.getIds().containsAll(membersOf(leaderOfHeader(unitId)));
                if (all) {
                    label.setOpaque(true);
                    label.setBackground(SELECTED_BACKGROUND.darker());
                    label.setForeground(Color.WHITE);
                }
                return label;
            }
            Entity entity = game.get().getEntity(unitId);
            if (entity == null) {
                label.setText(String.valueOf(unitId));
                return label;
            }
            StringBuilder text = new StringBuilder();
            text.append(entity.getId()).append(" - ").append(entity.getDisplayName());
            if (entity.isCrippled(true)) {
                text.append(' ').append(Messages.getString("Commander.list.crippled"));
            }
            List<Integer> unitGroups = groups.groupsOf(unitId);
            if (!unitGroups.isEmpty() && side.isOwnUnit(entity)) {
                text.append("  [");
                for (int number : unitGroups) {
                    text.append(number);
                }
                text.append(']');
            }
            // which formation it keeps, and whether it leads it
            if (side.isOwnUnit(entity)) {
                entity.getUnitOrders().getFormation().filter(formation -> membersOf(formation.getLeaderId())
                      .size() >= 2).ifPresent(formation -> text.append("  · ").append(
                      Messages.getString((formation.getLeaderId() == unitId) ? "Commander.list.formationLead"
                            : "Commander.list.formation", FormationChoice.displayName(formation.getShape()))));
            }
            java.util.function.Function<Entity, String> status = statusText;
            if ((status != null) && side.isOwnUnit(entity)) {
                text.append("  [").append(status.apply(entity)).append(']');
            }
            label.setText(text.toString());
            Player owner = entity.getOwner();
            Color color = (owner == null) ? UIManager.getColor("Label.foreground") : owner.getColour().getColour();
            if (GUIPreferences.getInstance().getTeamColoring() && (owner != null)) {
                color = side.isOwnUnit(entity) ? GUIPreferences.getInstance().getMyUnitColor()
                      : (side.isEnemy(entity) ? GUIPreferences.getInstance().getEnemyUnitColor()
                      : GUIPreferences.getInstance().getAllyUnitColor());
            }
            CommanderPalette colours = palette;
            boolean tactical = (colours != null) && colours.getPreset().isTactical();
            if (tactical) {
                color = colours.colour(side.isEnemy(entity) ? CommanderPalette.Role.ENEMY
                      : CommanderPalette.Role.OWN_LINE);
            }
            label.setForeground(color);
            if (selection.contains(unitId)) {
                label.setOpaque(true);
                label.setBackground(tactical ? colours.colour(CommanderPalette.Role.OWN).darker()
                      : SELECTED_BACKGROUND);
                label.setForeground(Color.WHITE);
                label.setText("▶ " + label.getText());
            }
            return label;
        }
    }

    /** A selection model that never selects, so only the shared selection is drawn. */
    private static final class NoSelectionModel extends javax.swing.DefaultListSelectionModel {
        @Override
        public void setSelectionInterval(int index0, int index1) {}

        @Override
        public void addSelectionInterval(int index0, int index1) {}
    }
}
