/*
 * Copyright (C) 2024-2026 The MegaMek Team. All Rights Reserved.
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
package megamek.common.loaders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Vector;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import megamek.common.Configuration;
import megamek.common.units.Entity;
import megamek.common.units.UnitType;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CacheRebuildTest {

    @BeforeEach
    void setUp() throws Exception {
        Configuration.setDataDir(new File("testresources/data"));
        resetCacheSingleton();
    }

    /**
     * Tests that every single unit can load successfully.
     */
    @Test
    void testCacheRebuild() {
        File cacheFile = new File(MekSummaryCache.getUnitCacheDir(), MekSummaryCache.FILENAME_UNITS_CACHE);
        if (cacheFile.exists()) {
            assertTrue(cacheFile.delete(), "Couldn't delete cache");
        }

        MekSummaryCache cache = MekSummaryCache.getInstance(true);
        MekSummaryCache.refreshUnitData(true);

        // This is here as a safety measure when this breaks.
        for (Map.Entry<String, String> entry : cache.getFailedFiles().entrySet()) {
            System.out.println("Failed to load " + entry.getKey() + ": " + entry.getValue());
        }

        // Make sure no units failed to load
        assertTrue(cache.getFailedFiles().isEmpty());

        // Sanity check to make sure the loader thread didn't fail outright
        assertTrue(cache.getAllMeks().length > 0);

        MekSummaryCache.rebuildUnitData(true);

        for (Map.Entry<String, String> entry : cache.getFailedFiles().entrySet()) {
            System.out.println("Failed to rebuild " + entry.getKey() + ": " + entry.getValue());
        }

        assertTrue(cache.getFailedFiles().isEmpty());
        assertTrue(cache.getAllMeks().length > 0);
    }

    @Test
    void oldUnitFolderIsNeitherScannedNorRestoredFromCache(@TempDir Path data) throws Exception {
        Path units = Files.createDirectories(data.resolve("mekfiles"));
        Path legacy = Files.createDirectories(data.resolve("storyarcs/old/data/mekfiles"));
        Path design = Files.copy(Path.of("testresources/data/mekfiles/Archer ARC-2R.mtf"), legacy.resolve("old.mtf"));
        MekSummary summary = new MekSummary();
        summary.setName("Archer ARC-2R");
        summary.setSourceFile(design.toFile());
        try (ObjectOutputStream cache = new ObjectOutputStream(
              Files.newOutputStream(units.resolve(MekSummaryCache.FILENAME_UNITS_CACHE)))) {
            cache.writeObject(1);
            cache.writeObject(summary);
        }

        File original = Configuration.dataDir();
        try {
            Configuration.setDataDir(data.toFile());
            assertFalse(MekSummaryCache.isInUnitListFolder(design.toFile()));
            assertNull(MekSummaryCache.getInstance().getMek("Archer ARC-2R"));
        } finally {
            Configuration.setDataDir(original);
            resetCacheSingleton();
        }
    }

    @Test
    void officialListSkipsUnofficialFoldersInLooseAndZippedUnits(@TempDir Path units) throws Exception {
        Path fixtures = Path.of("testresources/data/mekfiles");
        Path unofficial = Files.createDirectories(units.resolve("meks/unofficial"));
        Files.copy(fixtures.resolve("Archer ARC-2R.mtf"), unofficial.resolve("Archer ARC-2R.mtf"));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(units.resolve("unit_files.zip")))) {
            zip.putNextEntry(new ZipEntry("meks/Unofficial/Archer ARC-7Y.mtf"));
            Files.copy(fixtures.resolve("Archer ARC-7Y.mtf"), zip);
            zip.putNextEntry(new ZipEntry("meks/Archer ARC-8Z.mtf"));
            Files.copy(fixtures.resolve("Archer ARC-8Z.mtf"), zip);
        }

        try {
            Configuration.setUnitsDir(units.toFile());
            MekSummaryCache cache = MekSummaryCache.getInstance();
            assertNotNull(cache.getMek("Archer ARC-2R"));
            assertNotNull(cache.getMek("Archer ARC-7Y"));
            assertNotNull(cache.getMek("Archer ARC-8Z"));

            MekSummaryCache.refreshUnitData(true);
            assertNull(cache.getMek("Archer ARC-2R"));
            assertNull(cache.getMek("Archer ARC-7Y"));
            assertNotNull(cache.getMek("Archer ARC-8Z"));
        } finally {
            Configuration.setUnitsDir(null);
            resetCacheSingleton();
        }
    }

    @Test
    void testRebuildFromScratchWhenUninitializedDoesNotReadUnitCache() throws Exception {
        File cacheFile = new File(MekSummaryCache.getUnitCacheDir(), MekSummaryCache.FILENAME_UNITS_CACHE);
        if (cacheFile.exists()) {
            assertTrue(cacheFile.delete(), "Couldn't delete cache");
        }

        MekSummaryCache initialLoad = MekSummaryCache.getInstance(false);
        assertTrue(initialLoad.getAllMeks().length > 0);
        assertTrue(cacheFile.exists(), "Expected test setup to create units.cache");

        resetCacheSingleton();

        MekSummaryCache.rebuildUnitData(false);
        MekSummaryCache rebuiltCache = MekSummaryCache.getInstance(false);

        assertTrue(rebuiltCache.getAllMeks().length > 0);
        assertTrue(rebuiltCache.getFailedFiles().isEmpty());
        assertEquals(0, rebuiltCache.getCacheCount());
    }

    @Test
    void testRebuildInterruptsRunningLoadAndStartsReplacementLoad() throws Exception {
        MekSummaryCache cache = queueReplacementLoad(true);

        assertTrue(cache.getAllMeks().length > 0);
        assertTrue(cache.getFailedFiles().isEmpty());
        assertEquals(0, cache.getCacheCount());
    }

    @Test
    void testRefreshInterruptsRunningLoadAndFallsBackToReplacementLoad() throws Exception {
        MekSummaryCache cache = queueReplacementLoad(false);

        assertTrue(cache.getAllMeks().length > 0);
        assertTrue(cache.getFailedFiles().isEmpty());
        assertEquals(0, cache.getCacheCount());
    }

    @Test
    void duplicateCacheKeysRetainFirstPublicLookupAndLogWarning() throws Exception {
        MekSummaryCache cache = newCacheInstance();
        Method resetLoadStats = MekSummaryCache.class.getDeclaredMethod("resetLoadStats");
        resetLoadStats.setAccessible(true);
        resetLoadStats.invoke(cache);
        MekSummary first = collidingAsset("first.bfs");
        MekSummary second = collidingAsset("second.bfs");
        MekSummary third = collidingAsset("third.bfs");
        Vector<MekSummary> summaries = new Vector<>(java.util.List.of(first, second, third));

        Method updateData = MekSummaryCache.class.getDeclaredMethod("updateData", Vector.class);
        updateData.setAccessible(true);
        assertTrue((boolean) updateData.invoke(cache, summaries));
        setInstanceField(cache, "initialized", true);

        assertSame(first, cache.getAsset("Duplicate Asset"));
        assertSame(first, cache.getByUnitFileUUID("duplicate-unit-uuid"));
        assertSame(first, cache.getLinkedAssetForUnitFileUUID("duplicate-linked-uuid"));

        CapturingAppender appender = new CapturingAppender();
        Logger cacheLogger = (Logger) LogManager.getLogger(MekSummaryCache.class);
        Level originalLevel = cacheLogger.getLevel();
        cacheLogger.addAppender(appender);
        cacheLogger.setLevel(Level.WARN);
        appender.start();
        try {
            Method logReport = MekSummaryCache.class.getDeclaredMethod("logReport");
            logReport.setAccessible(true);
            logReport.invoke(cache);
        } finally {
            cacheLogger.removeAppender(appender);
            cacheLogger.setLevel(originalLevel);
            appender.stop();
        }

        assertTrue(appender.message.contains("first-loaded results are retained"));
        assertTrue(appender.message.contains("Ambiguous Battlefield Support Asset name 'Duplicate Asset'"));
        assertTrue(appender.message.contains("retaining the first-loaded lookup result"));
    }

    /**
     * An upgrade ships a unit_files.zip newer than units.cache, so every zip entry is read again. The fresh summary
     * must replace the cached one rather than sit beside it, or each upgrade adds another copy of every unit.
     */
    @Test
    void reloadingAChangedZipReplacesTheCachedSummaries(@TempDir Path tempDir) throws Exception {
        File zipFile = tempDir.resolve("units.zip").toFile();
        String entryName = "meks/Archer ARC-2R.mtf";
        try (ZipOutputStream zipOutput = new ZipOutputStream(new FileOutputStream(zipFile))) {
            zipOutput.putNextEntry(new ZipEntry(entryName));
            zipOutput.write(Files.readAllBytes(Path.of("testresources/data/mekfiles/Archer ARC-2R.mtf")));
            zipOutput.closeEntry();
        }

        MekSummaryCache cache = newCacheInstance();
        Method resetLoadStats = MekSummaryCache.class.getDeclaredMethod("resetLoadStats");
        resetLoadStats.setAccessible(true);
        resetLoadStats.invoke(cache);
        Method loadMeksFromZipFile = MekSummaryCache.class.getDeclaredMethod("loadMeksFromZipFile",
              Vector.class, Set.class, long.class, File.class, boolean.class);
        loadMeksFromZipFile.setAccessible(true);

        Vector<MekSummary> summaries = new Vector<>();
        Set<String> knownFiles = new HashSet<>();
        loadMeksFromZipFile.invoke(cache, summaries, knownFiles, 0L, zipFile, false);
        assertEquals(1, summaries.size());
        MekSummary cachedSummary = summaries.getFirst();
        // A cache written by an affected version already holds one extra copy per earlier upgrade
        summaries.add(cachedSummary);

        // A last-check time of 0 makes the zip count as newer than the cache, as it does after an upgrade
        loadMeksFromZipFile.invoke(cache, summaries, knownFiles, 0L, zipFile, false);

        assertEquals(1, summaries.size(), "The reloaded unit should replace its cached summary");
        assertNotSame(cachedSummary, summaries.getFirst(), "The cached summary should be the one dropped");
    }

    private void resetCacheSingleton() throws Exception {
        setStaticField("instance", null);
        setStaticField("disposeInstance", false);
    }

    private MekSummaryCache queueReplacementLoad(boolean rebuild) throws Exception {
        MekSummaryCache cache = newCacheInstance();
        Method doneMethod = MekSummaryCache.class.getDeclaredMethod("done");
        doneMethod.setAccessible(true);
        CountDownLatch interruptedLatch = new CountDownLatch(1);

        Thread fakeLoader = new Thread(() -> {
            try {
                Thread.sleep(30_000);
            } catch (InterruptedException ex) {
                interruptedLatch.countDown();
                try {
                    doneMethod.invoke(cache);
                } catch (Exception reflectionException) {
                    throw new RuntimeException(reflectionException);
                }
            }
        }, "Test Mek Cache Loader");

        setStaticField("instance", cache);
        setInstanceField(cache, "initializing", true);
        setInstanceField(cache, "loader", fakeLoader);
        fakeLoader.start();

        if (rebuild) {
            MekSummaryCache.rebuildUnitData(true);
        } else {
            MekSummaryCache.refreshUnitData(true);
        }

        assertTrue(interruptedLatch.await(5, TimeUnit.SECONDS), "Expected the running load to be interrupted");
        return cache;
    }

    private MekSummaryCache newCacheInstance() throws Exception {
        Constructor<MekSummaryCache> constructor = MekSummaryCache.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private MekSummary collidingAsset(String sourceName) {
        MekSummary summary = new MekSummary();
        summary.setName("Duplicate Asset");
        summary.setSourceFile(new File(sourceName));
        summary.setUnitType(UnitType.getTypeName(UnitType.BATTLEFIELD_SUPPORT_ASSET));
        summary.setEntityType(Entity.ETYPE_BATTLEFIELD_SUPPORT_ASSET);
        summary.setUnitFileUUID("duplicate-unit-uuid");
        summary.setLinkedUnitId("duplicate-linked-uuid");
        return summary;
    }

    private static final class CapturingAppender extends AbstractAppender {
        private String message = "";

        private CapturingAppender() {
            super("CacheCollisionTest", null, PatternLayout.createDefaultLayout(), false, null);
        }

        @Override
        public void append(LogEvent event) {
            message += event.getMessage().getFormattedMessage();
        }
    }

    private void setStaticField(String fieldName, Object value) throws Exception {
        Field field = MekSummaryCache.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(null, value);
    }

    private void setInstanceField(MekSummaryCache cache, String fieldName, Object value) throws Exception {
        Field field = MekSummaryCache.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(cache, value);
    }
}
