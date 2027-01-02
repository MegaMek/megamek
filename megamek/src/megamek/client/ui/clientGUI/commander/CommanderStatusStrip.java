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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import megamek.MMConstants;
import megamek.client.ui.Messages;
import megamek.client.ui.util.UIUtil;
import megamek.common.enums.GamePhase;
import megamek.common.event.GameListenerAdapter;
import megamek.common.event.GamePhaseChangeEvent;
import megamek.common.game.Game;

/**
 * The top of the Commander window's right-hand column, the glance that answers "where are we": the round, the phase
 * on a track of the round's phases, and whether the game is paused, in a banner nobody can miss. While the game loads
 * it holds the loading bar.
 */
public final class CommanderStatusStrip extends JPanel {

    /** The phases of a round shown on the track, in order. */
    static final List<GamePhase> TRACK = List.of(GamePhase.INITIATIVE, GamePhase.MOVEMENT, GamePhase.FIRING,
          GamePhase.PHYSICAL, GamePhase.END);

    private static final Color CURRENT = new Color(0, 158, 115);
    private static final Color PAUSED = new Color(213, 94, 0);

    private final Supplier<Game> game;
    private final JLabel round = new JLabel();
    private final Map<GamePhase, JLabel> track = new EnumMap<>(GamePhase.class);
    private final JLabel pause = new JLabel();
    private volatile boolean paused;
    private volatile @jakarta.annotation.Nullable CommanderPalette palette;

    /**
     * @param palette from now on, the colours of the current phase and the paused mark
     */
    public void setPalette(CommanderPalette palette) {
        this.palette = palette;
    }

    /**
     * @param game       the game
     * @param loadingBar shown under the round while the game loads, and with the round's text after
     */
    public CommanderStatusStrip(Supplier<Game> game, JComponent loadingBar) {
        super(new BorderLayout(0, 2));
        this.game = game;
        setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        round.setFont(new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, UIUtil.scaleForGUI(16)));
        round.setName("commanderRound");
        JPanel phases = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (GamePhase phase : TRACK) {
            JLabel label = new JLabel(phase.localizedName());
            label.setOpaque(true);
            label.setBorder(BorderFactory.createEmptyBorder(1, 4, 1, 4));
            track.put(phase, label);
            phases.add(label);
        }
        pause.setOpaque(true);
        pause.setHorizontalAlignment(JLabel.CENTER);
        pause.setFont(new Font(MMConstants.FONT_SANS_SERIF, Font.BOLD, UIUtil.scaleForGUI(14)));
        pause.setName("commanderPauseState");
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.add(round, BorderLayout.WEST);
        top.add(pause, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(phases, BorderLayout.CENTER);
        add(loadingBar, BorderLayout.SOUTH);
        showState();
        game.get().addGameListener(new GameListenerAdapter() {
            @Override
            public void gamePhaseChange(GamePhaseChangeEvent event) {
                SwingUtilities.invokeLater(CommanderStatusStrip.this::showState);
            }
        });
    }

    /**
     * @param paused {@code true} while the game is paused
     */
    public void setPaused(boolean paused) {
        this.paused = paused;
        SwingUtilities.invokeLater(this::showState);
    }

    /**
     * @return {@code true} while the strip shows the game paused
     */
    public boolean isPaused() {
        return paused;
    }

    private void showState() {
        Game current = game.get();
        GamePhase phase = current.getPhase();
        round.setText((current.getCurrentRound() < 1) ? phase.localizedName()
              : Messages.getString("Commander.status.round", current.getCurrentRound()));
        for (Map.Entry<GamePhase, JLabel> entry : track.entrySet()) {
            boolean isCurrent = isAt(phase, entry.getKey());
            entry.getValue().setBackground(isCurrent ? ((palette == null) ? CURRENT
                  : palette.colour(CommanderPalette.Role.OWN)) : getBackground());
            entry.getValue().setForeground(isCurrent ? Color.WHITE : UIUtil.uiGray());
        }
        pause.setText(Messages.getString(paused ? "Commander.status.paused" : "Commander.status.running"));
        pause.setBackground(paused ? ((palette == null) ? PAUSED : palette.colour(CommanderPalette.Role.PAUSE_BACK))
              : getBackground());
        pause.setForeground(paused ? Color.WHITE : UIUtil.uiGray());
    }

    /** A phase counts as its place on the track: the reports and declarations around it light the step they follow. */
    static boolean isAt(GamePhase phase, GamePhase step) {
        return switch (step) {
            case INITIATIVE -> phase.isInitiative() || phase.isInitiativeReport() || phase.isDeployment()
                  || phase.isDeployMinefields() || phase.isSetArtilleryAutoHitHexes();
            case MOVEMENT -> phase.isMovement() || phase.isMovementReport() || phase.isPremovement();
            // the offboard and targeting report phases are deprecated for removal: they are no longer played
            case FIRING -> phase.isFiring() || phase.isFiringReport() || phase.isPreFiring() || phase.isOffboard()
                  || phase.isTargeting();
            case PHYSICAL -> phase.isPhysical() || phase.isPhysicalReport() || phase.isPreEndDeclarations()
                  || phase.isInfantryVsInfantryCombat();
            case END -> phase.isEnd() || phase.isEndReport() || phase.isVictory();
            default -> phase == step;
        };
    }
}
