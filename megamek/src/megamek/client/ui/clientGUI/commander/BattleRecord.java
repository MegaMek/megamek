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

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.imageio.ImageIO;

import com.squareup.gifencoder.GifEncoder;
import com.squareup.gifencoder.ImageOptions;
import jakarta.annotation.Nullable;
import megamek.client.Client;
import megamek.client.ui.dialogs.minimap.MinimapPanel;
import megamek.common.Report;
import megamek.common.enums.GamePhase;
import megamek.common.game.Game;
import megamek.logging.MMLogger;

/**
 * The record of a battle the Commander window keeps for when it is over: a picture of the whole board after each
 * movement and firing phase, for the GIF the File menu saves, and the round reports, for the final report it prints.
 *
 * <p>Each picture is the board as the player's side saw it, the same summary picture MegaMek's own battle GIFs use,
 * so under double blind it shows only what the side could see. The pictures wait on disk, in a folder of their own
 * that is deleted when the window closes, rather than in memory: a long battle has hundreds.</p>
 */
public final class BattleRecord {

    private static final MMLogger LOGGER = MMLogger.create(BattleRecord.class);

    /** The zoom of the board pictures: MegaMek's own battle summaries use it. */
    static final int PICTURE_ZOOM = 4;
    /** How long each picture shows in the GIF, in milliseconds. */
    static final long FRAME_MILLIS = 400;

    private final Supplier<Game> game;
    private final List<File> frames = new ArrayList<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Commander battle record");
        thread.setDaemon(true);
        return thread;
    });
    private @Nullable Path folder;

    /**
     * @param game the window's game
     */
    public BattleRecord(Supplier<Game> game) {
        this.game = game;
    }

    /**
     * A phase has ended: after movement and firing, takes a picture of the board. Called as the game moves on, from
     * the thread that tells of it.
     *
     * @param ended the phase that ended
     */
    public void phaseEnded(GamePhase ended) {
        if ((!ended.isMovement() && !ended.isFiring()) || writer.isShutdown()) {
            return;
        }
        Game current = game.get();
        BufferedImage picture;
        try {
            picture = MinimapPanel.getMinimapImage(current, null, PICTURE_ZOOM, null, List.of(), 0);
        } catch (RuntimeException failure) {
            LOGGER.warn("Could not take the battle picture after {}: {}", ended, failure.toString());
            return;
        }
        int number;
        synchronized (frames) {
            number = frames.size();
            frames.add(null);
        }
        try {
            writer.execute(() -> save(picture, number));
        } catch (RejectedExecutionException closedMeanwhile) {
            // the window closed while this picture was being drawn; its slot stays empty and is skipped
            LOGGER.debug("Battle record closed; the picture after {} is not kept", ended);
        }
    }

    private void save(BufferedImage picture, int number) {
        try {
            File file = folder().resolve(String.format("frame_%05d.png", number)).toFile();
            ImageIO.write(picture, "png", file);
            synchronized (frames) {
                frames.set(number, file);
            }
        } catch (IOException failure) {
            LOGGER.warn("Could not keep the battle picture: {}", failure.toString());
        }
    }

    private synchronized Path folder() throws IOException {
        if (folder == null) {
            folder = Files.createTempDirectory("commander-battle");
        }
        return folder;
    }

    /**
     * @return how many pictures are kept
     */
    public int frameCount() {
        synchronized (frames) {
            return (int) frames.stream().filter(java.util.Objects::nonNull).count();
        }
    }

    /**
     * Saves the battle as a GIF, one picture after another. Runs on the record's own thread, after any pictures still
     * being written.
     *
     * @param target the file to write
     *
     * @return when it is done: how many pictures it holds
     */
    public Future<Integer> exportGif(File target) {
        return writer.submit(() -> writeGif(target));
    }

    private int writeGif(File target) throws IOException {
        List<File> kept;
        synchronized (frames) {
            kept = frames.stream().filter(java.util.Objects::nonNull).toList();
        }
        if (kept.isEmpty()) {
            return 0;
        }
        int written = 0;
        try (OutputStream out = new FileOutputStream(target)) {
            GifEncoder encoder = null;
            int width = 0;
            int height = 0;
            int[] pixels = null;
            for (File frame : kept) {
                BufferedImage picture = ImageIO.read(frame);
                if (picture == null) {
                    continue;
                }
                if (encoder == null) {
                    width = picture.getWidth();
                    height = picture.getHeight();
                    encoder = new GifEncoder(out, width, height, 0);
                }
                if ((picture.getWidth() != width) || (picture.getHeight() != height)) {
                    // a board that changed size mid-battle: the GIF keeps its first size
                    continue;
                }
                pixels = picture.getRGB(0, 0, width, height, pixels, 0, width);
                ImageOptions options = new ImageOptions();
                options.setDelay(FRAME_MILLIS, TimeUnit.MILLISECONDS);
                encoder.addImage(pixels, width, options);
                written++;
            }
            if (encoder != null) {
                encoder.finishEncoding();
            }
        }
        return written;
    }

    /**
     * @param client the window's client, which turns reports into text as the Reports tab shows them
     *
     * @return the final report: every round's report, in order, as HTML
     */
    public static String finalReportHtml(Client client) {
        Game current = client.getGame();
        StringBuilder html = new StringBuilder("<html><body>");
        int rounds = current.getCurrentRound();
        for (int round = 1; round <= rounds; round++) {
            List<Report> reports = current.getReports(round);
            if ((reports == null) || reports.isEmpty()) {
                continue;
            }
            html.append(client.receiveReport(reports));
        }
        return html.append("</body></html>").toString();
    }

    /**
     * Stops the record's thread and deletes its pictures, once the pictures and any GIF export already asked for
     * are done. Calling it again does nothing.
     */
    public synchronized void dispose() {
        if (writer.isShutdown()) {
            return;
        }
        // The clean-up is the record thread's last task, so pictures still being saved and a GIF still being
        // exported finish first. Deleting here instead pulled the pictures out from under an export that was
        // running when the window closed ("Scenario Completed" right after Export GIF), which then failed.
        writer.execute(this::deletePictures);
        writer.shutdown();
    }

    private void deletePictures() {
        Path kept;
        synchronized (this) {
            kept = folder;
        }
        if (kept == null) {
            return;
        }
        try (var files = Files.list(kept)) {
            files.forEach(file -> file.toFile().delete());
        } catch (IOException failure) {
            LOGGER.debug("Could not clear the battle pictures: {}", failure.toString());
        }
        kept.toFile().delete();
    }
}
