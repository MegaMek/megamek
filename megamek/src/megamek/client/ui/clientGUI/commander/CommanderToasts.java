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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import megamek.client.ui.Messages;
import megamek.client.ui.clientGUI.commander.CommanderPalette.Role;
import megamek.client.ui.util.UIUtil;
import megamek.client.ui.widget.MegaMekButton;
import megamek.client.ui.widget.SkinSpecification;

/**
 * Toasts: the urgent alerts, and the warnings when the commander wants them, as cards near the top of the map where the
 * eye is, each with its priority's mark, what happened, and buttons to go to the unit, acknowledge, and do what the
 * alert offers. Urgent toasts stay until acknowledged; the others fade into the list after a few seconds. At most three
 * show at once; the rest wait behind a "+ more" card.
 */
public final class CommanderToasts extends JPanel {

    /** A warning's toast fades after this long, in milliseconds. */
    public static final long FADE_MILLIS = 6000;
    /** At most this many toasts at once. */
    public static final int SHOWN = 3;

    private final CommanderEvents events;
    private final CommanderPalette palette;
    private final CommanderType type;
    private final AlertActions actions;
    private final LongSupplier clock;
    // the toasts waiting or shown, oldest first, and when each came
    private final List<CommanderEvents.Event> toasts = new ArrayList<>();
    private final List<Long> since = new ArrayList<>();
    private CommanderEvents.Event more;
    private List<Object> shownCards = List.of();

    /**
     * @param events  the events
     * @param palette the colours
     * @param type    the type sizes
     * @param actions what the buttons do
     * @param clock   the time in milliseconds
     */
    public CommanderToasts(CommanderEvents events, CommanderPalette palette, CommanderType type, AlertActions actions,
          LongSupplier clock) {
        this.events = events;
        this.palette = palette;
        this.type = type;
        this.actions = actions;
        this.clock = clock;
        setName("commanderToasts");
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        events.addToastListener(event -> SwingUtilities.invokeLater(() -> add(event)));
        events.addListener(() -> SwingUtilities.invokeLater(this::rebuild));
        fading = new Timer(500, tick -> fade());
        fading.start();
    }

    private final Timer fading;

    /** Stops the fading when the window closes. */
    public void dispose() {
        fading.stop();
    }

    private void add(CommanderEvents.Event event) {
        if (event.id() == 0) {
            more = event;
        } else {
            toasts.add(event);
            since.add(clock.getAsLong());
        }
        rebuild();
    }

    /** Lets the warnings' toasts go once their time is up. */
    private void fade() {
        long now = clock.getAsLong();
        boolean changed = false;
        for (int index = toasts.size() - 1; index >= 0; index--) {
            if ((toasts.get(index).priority() != CommanderEvents.Priority.P1)
                  && ((now - since.get(index)) >= FADE_MILLIS)) {
                toasts.remove(index);
                since.remove(index);
                changed = true;
            }
        }
        if (changed) {
            rebuild();
        }
    }

    private void rebuild() {
        // an alert acknowledged anywhere takes its toast away; a merged one shows its newest text
        for (int index = toasts.size() - 1; index >= 0; index--) {
            var now = events.event(toasts.get(index).id());
            if (now.isEmpty() || now.get().acknowledged()) {
                toasts.remove(index);
                since.remove(index);
            } else {
                toasts.set(index, now.get());
            }
        }
        // the cards are made again only when what they show changes: the events change many times a second in a
        // busy round, and a card made again under the mouse loses the click on its button
        List<Object> shownKey = new ArrayList<>();
        toasts.forEach(toast -> shownKey.add(List.of(toast.id(), toast.text(), toast.unitIds())));
        shownKey.add(more == null ? "" : List.of(more.round(), more.text()));
        if (shownKey.equals(shownCards)) {
            return;
        }
        shownCards = shownKey;
        removeAll();
        // the urgent first
        List<Integer> order = new ArrayList<>();
        for (int index = 0; index < toasts.size(); index++) {
            order.add(index);
        }
        order.sort((first, second) -> toasts.get(first).priority().compareTo(toasts.get(second).priority()));
        int shown = 0;
        for (int index : order) {
            if (shown == SHOWN) {
                break;
            }
            add(card(toasts.get(index)));
            add(Box.createVerticalStrut(UIUtil.scaleForGUI(4)));
            shown++;
        }
        int waiting = toasts.size() - shown;
        boolean overflowOpen = (more != null) && events.open().stream().anyMatch(event -> (event.round()
              == more.round()) && !event.toasted() && (event.priority() != CommanderEvents.Priority.P3));
        if ((waiting > 0) || overflowOpen) {
            JLabel label = new JLabel(Messages.getString("Commander.toast.more", Math.max(waiting, 1)));
            label.setName("commanderToastMore");
            label.setFont(type.label());
            label.setForeground(palette.colour(Role.VALUE));
            label.setAlignmentX(Component.CENTER_ALIGNMENT);
            add(label);
        }
        java.awt.Rectangle was = getBounds();
        setVisible(getComponentCount() > 0);
        revalidate();
        repaint();
        if (getParent() != null) {
            getParent().revalidate();
            // the place the cards held, painted again with the map under it
            getParent().repaint(was.x, was.y, was.width, was.height);
            getParent().repaint();
        }
    }

    private JPanel card(CommanderEvents.Event event) {
        JPanel card = new JPanel(new BorderLayout(UIUtil.scaleForGUI(8), 2)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                graphics.setColor(palette.colour(Role.STRIP));
                Boxes.fill((java.awt.Graphics2D) graphics, 0, 0, getWidth(), getHeight(), 8, 8);
                graphics.setColor(palette.colour(CommanderAlertList.alertRole(event.priority())));
                Boxes.draw((java.awt.Graphics2D) graphics, 0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            }
        };
        card.setName("commanderToast-" + event.id());
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        card.setAlignmentX(Component.CENTER_ALIGNMENT);
        int glyph = type.alert().getSize();
        JLabel mark = new JLabel(new GlyphIcon(event.priority().number(), glyph,
              palette.colour(CommanderAlertList.alertRole(event.priority()))));
        card.add(mark, BorderLayout.WEST);
        JLabel text = new JLabel(event.text());
        text.setName("commanderToastText");
        text.setFont(type.alert());
        text.setForeground(palette.colour(Role.HEADING));
        JLabel stamp = new JLabel(event.stamp());
        stamp.setFont(type.label());
        stamp.setForeground(palette.colour(Role.LABEL));
        JPanel words = new JPanel(new BorderLayout());
        words.setOpaque(false);
        words.add(text, BorderLayout.CENTER);
        words.add(stamp, BorderLayout.SOUTH);
        card.add(words, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        buttons.setOpaque(false);
        if (event.unitId().isPresent()) {
            buttons.add(button("commanderToastGoTo", Messages.getString("Commander.toast.goTo"),
                  () -> actions.goTo(event)));
        }
        event.type().remedy().ifPresent(remedy -> {
            if (event.unitId().isPresent()) {
                buttons.add(button("commanderToastRemedy", remedy.displayName(), () -> actions.remedy(event, remedy)));
            }
        });
        buttons.add(button("commanderToastAcknowledge", Messages.getString("Commander.toast.acknowledge"),
              () -> acknowledge(event)));
        card.add(buttons, BorderLayout.EAST);
        card.setMaximumSize(new Dimension(UIUtil.scaleForGUI(720), card.getPreferredSize().height));
        return card;
    }

    /** Acknowledge: the toast goes at once, whatever else the acknowledgement sets going. */
    private void acknowledge(CommanderEvents.Event event) {
        for (int index = toasts.size() - 1; index >= 0; index--) {
            if (toasts.get(index).id() == event.id()) {
                toasts.remove(index);
                since.remove(index);
            }
        }
        actions.acknowledge(event);
        if (toasts.isEmpty()) {
            more = null;
        }
        rebuild();
    }

    /** @return the toasts waiting or shown, for the checks */
    public int count() {
        return toasts.size();
    }

    private static AbstractButton button(String name, String text, Runnable action) {
        // the command card's own buttons, so the toasts' read as orders of the same kind
        AbstractButton button = new MegaMekButton(text, SkinSpecification.UIComponents.PhaseDisplayButton.getComp());
        button.setName(name);
        // the map keeps the keyboard
        button.setFocusable(false);
        button.addActionListener(event -> action.run());
        return button;
    }

    /** A priority's mark as an icon. */
    private record GlyphIcon(int priority, int size, Color colour) implements Icon {
        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            PriorityGlyph.paint((Graphics2D) graphics, priority, x + (size / 2.0), y + (size / 2.0), size - 2,
                  colour);
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
