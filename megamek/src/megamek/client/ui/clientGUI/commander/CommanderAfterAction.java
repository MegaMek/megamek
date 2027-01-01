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

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.common.board.Coords;

/**
 * The after-action view, from File: the battle round by round on the board, each unit's projected move dashed against
 * the path it took solid, and where it left its projection marked with the deviation's class.
 */
public final class CommanderAfterAction extends JDialog {

    private final List<DeviationTracker.RoundRecord> rounds;
    private final BufferedImage board;
    private final Function<Coords, Point2D.Double> hexCenter;
    private final CommanderPalette palette;
    private final JLabel caption = new JLabel();
    private int shown;

    /**
     * @param owner     the Commander window
     * @param rounds    the rounds as planned and played
     * @param board     a picture of the board, in map pixels
     * @param hexCenter a hex's middle in map pixels
     * @param palette   the colours
     */
    public CommanderAfterAction(Window owner, List<DeviationTracker.RoundRecord> rounds, BufferedImage board,
          Function<Coords, Point2D.Double> hexCenter, CommanderPalette palette) {
        super(owner, Messages.getString("Commander.afterAction.title"), ModalityType.MODELESS);
        setName("commanderAfterAction");
        this.rounds = rounds;
        this.board = board;
        this.hexCenter = hexCenter;
        this.palette = palette;
        JPanel picture = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                paintRound((Graphics2D) graphics, getWidth(), getHeight());
            }
        };
        picture.setName("commanderAfterActionPicture");
        picture.setPreferredSize(new Dimension(760, 560));
        JSlider slider = new JSlider(0, Math.max(0, rounds.size() - 1), Math.max(0, rounds.size() - 1));
        slider.setName("commanderAfterActionRound");
        slider.addChangeListener(event -> {
            shown = slider.getValue();
            updateCaption();
            picture.repaint();
        });
        shown = slider.getValue();
        updateCaption();
        getContentPane().add(caption, BorderLayout.NORTH);
        getContentPane().add(picture, BorderLayout.CENTER);
        getContentPane().add(slider, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }

    private void updateCaption() {
        if (rounds.isEmpty()) {
            caption.setText(Messages.getString("Commander.afterAction.none"));
            return;
        }
        DeviationTracker.RoundRecord round = rounds.get(shown);
        caption.setText(Messages.getString("Commander.afterAction.caption", round.round(), round.projected().size(),
              round.executed().size(), round.deviations().size()));
    }

    /** @return the round shown, for the checks */
    public int shownRound() {
        return rounds.isEmpty() ? -1 : rounds.get(shown).round();
    }

    private void paintRound(Graphics2D graphics, int width, int height) {
        graphics.setColor(palette.colour(Role.BACKGROUND));
        graphics.fillRect(0, 0, width, height);
        double scale = Math.min(width / (double) board.getWidth(), height / (double) board.getHeight());
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.scale(scale, scale);
        graphics.drawImage(board, 0, 0, null);
        graphics.setColor(palette.colour(Role.WASH));
        graphics.fillRect(0, 0, board.getWidth(), board.getHeight());
        if (rounds.isEmpty()) {
            return;
        }
        DeviationTracker.RoundRecord round = rounds.get(shown);
        float pixel = (float) (1 / scale);
        for (Map.Entry<Integer, MoveProjection> projected : round.projected().entrySet()) {
            Coords start = round.starts().get(projected.getKey());
            if (start == null) {
                continue;
            }
            Path2D.Double planned = new Path2D.Double();
            Point2D.Double from = hexCenter.apply(start);
            planned.moveTo(from.x, from.y);
            for (Coords step : projected.getValue().hexes()) {
                planned.lineTo(hexCenter.apply(step).x, hexCenter.apply(step).y);
            }
            graphics.setColor(palette.colour(Role.STAGED));
            graphics.setStroke(new BasicStroke(2 * pixel, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f,
                  new float[] { 6 * pixel, 4 * pixel }, 0f));
            graphics.draw(planned);
        }
        for (Map.Entry<Integer, List<Coords>> went : round.executed().entrySet()) {
            Path2D.Double path = new Path2D.Double();
            Coords start = round.starts().getOrDefault(went.getKey(), went.getValue().get(0));
            Point2D.Double from = hexCenter.apply(start);
            path.moveTo(from.x, from.y);
            for (Coords step : went.getValue()) {
                path.lineTo(hexCenter.apply(step).x, hexCenter.apply(step).y);
            }
            graphics.setColor(palette.colour(Role.OWN_LINE));
            graphics.setStroke(new BasicStroke(2.2f * pixel));
            graphics.draw(path);
        }
        for (DeviationTracker.Deviation deviation : round.deviations().values()) {
            Point2D.Double at = hexCenter.apply(deviation.at());
            graphics.setColor((deviation.kind() == BotReasons.Deviation.OVERRIDE) ? palette.colour(Role.ALERT_P1)
                  : palette.colour(Role.HEADING));
            graphics.setStroke(new BasicStroke(2 * pixel));
            graphics.drawOval((int) (at.x - 7), (int) (at.y - 7), 14, 14);
            graphics.setFont(graphics.getFont().deriveFont(12 * pixel));
            graphics.drawString(deviation.kind().displayName(), (float) at.x + 9, (float) at.y - 4);
        }
    }
}
