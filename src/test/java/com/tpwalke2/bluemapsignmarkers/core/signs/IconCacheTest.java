package com.tpwalke2.bluemapsignmarkers.core.signs;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class IconCacheTest {
    static void client(Path dir) throws IOException {
        var data = Files.createDirectories(dir.resolve("test data"));
        Files.writeString(dir.resolve("core.conf"), "# data: ignored\ndata = \"" +
                data.toString().replace('\\','/') + "\" # relative to server\n");
        try (var zip = new ZipOutputStream(Files.newOutputStream(data.resolve("minecraft-client-26.3.jar")))) {
            zip.putNextEntry(new ZipEntry("assets/minecraft/items/carrot.json"));
            zip.write("""
                    {"model":{"type":"minecraft:model","model":"minecraft:item/carrot"}}
                    """.getBytes());
            zip.putNextEntry(new ZipEntry("assets/minecraft/models/item/carrot.json"));
            zip.write("""
                    {"textures":{"layer0":"minecraft:item/carrot"}}
                    """.getBytes());
            zip.putNextEntry(new ZipEntry("assets/minecraft/textures/item/carrot.png"));
            var texture = new BufferedImage(1,1,BufferedImage.TYPE_INT_ARGB);
            texture.setRGB(0,0,0xffee8800);
            ImageIO.write(texture,"png",zip);
        }
    }

    @Test
    void journeyMapOnlyUsesPublishedVanillaItemTextures(@TempDir Path dir) throws Exception {
        client(dir);
        var cache = new IconCache(dir, dir, "26.3");
        try (var archive = FileSystems.newFileSystem(cache.client())) {
            Files.writeString(archive.getPath("/assets/minecraft/items/stone.json"), "{}");
            Files.createDirectories(archive.getPath("/assets/minecraft/textures/block"));
            var carrot = archive.getPath("/assets/minecraft/textures/item/carrot.png");
            Files.copy(carrot, archive.getPath("/assets/minecraft/textures/block/stone.png"));
            Files.copy(carrot, archive.getPath("/assets/minecraft/textures/item/custom.png"));
        }
        var names = Set.of("stone", "carrot", "custom");
        var textures = ItemIcons.itemTextures(cache, names);
        assertEquals(java.util.Map.of("signmarkers/items/carrot.png", "minecraft:textures/item/carrot.png"), textures);
        assertNull(textures.get("https://example.org/signmarkers/items/carrot.png"));
        assertNull(textures.get("signmarkers/items/../carrot.png"));
        assertTrue(ItemIcons.itemTextures(cache, Set.of("stone")).isEmpty());
        Files.delete(cache.client());
        assertTrue(ItemIcons.itemTextures(cache, names).isEmpty());
    }

    @Test
    void unsupportedModelDoesNotShiftAtlasOrAbortCatalog(@TempDir Path dir) throws Exception {
        client(dir);
        var cache = new IconCache(dir,dir,"26.3");
        try (var archive=FileSystems.newFileSystem(cache.client())) {
            Files.writeString(archive.getPath("/assets/minecraft/items/aaa.json"),"""
                    {"model":{"type":"minecraft:future_item"}}
                    """);
        }
        var pack=cache.prepare();
        assertEquals(Set.of("carrot"),ItemIcons.validate(pack));
        try (var zip=new java.util.zip.ZipFile(pack.toFile())) {
            assertNull(zip.getEntry("aaa.png"));
            assertEquals(0xffee8800, ImageIO.read(zip.getInputStream(zip.getEntry("atlas.png"))).getRGB(0,0));
        }
    }

    @Test
    void reuseRepairAndOverride(@TempDir Path dir) throws Exception {
        var cache = new IconCache(dir,dir,"26.3");
        assertEquals(Path.of("bluemap/minecraft-client-26.3.jar"),cache.client());
        client(dir);
        var pack = cache.prepare();
        assertEquals(Set.of("carrot"), ItemIcons.validate(pack));
        Files.setLastModifiedTime(pack, FileTime.fromMillis(100000));
        var stamp = Files.getLastModifiedTime(pack);
        assertEquals(pack,cache.prepare());
        assertEquals(stamp,Files.getLastModifiedTime(pack));
        Files.writeString(pack,"partial");
        assertEquals(Set.of("carrot"),ItemIcons.validate(cache.prepare()));
        assertThrows(IOException.class, () -> new IconCache(dir,dir,"26.4.1").prepare());
        var custom = Files.copy(pack,dir.resolve("item-icons.zip"));
        Files.delete(cache.client());
        assertEquals(custom,cache.prepare());
    }

    @Test
    void independentConsumersShareOnlyGeneratedFiles(@TempDir Path dir) throws Exception {
        client(dir);
        var a = new IconCache(Files.createDirectory(dir.resolve("one")),dir,"26.3");
        var b = new IconCache(Files.createDirectory(dir.resolve("two")),dir,"26.3");
        try (var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first=pool.submit(a::prepare);
            var second=pool.submit(b::prepare);
            var generated=first.get();
            assertEquals(generated,second.get());
            assertEquals(dir.resolve("test data/item-icon-cache"),generated.getParent());
            var override=Files.copy(generated,a.folder().resolve("item-icons.zip"));
            assertEquals(override,a.prepare());
            assertEquals(generated,b.prepare());
            Files.delete(override);
            Files.delete(a.folder());
            assertEquals(generated,b.prepare());
        }
    }

    @Test
    void failedRenderLeavesNoPartialPack(@TempDir Path dir) throws Exception {
        client(dir);
        var cache = new IconCache(dir,dir,"26.3");
        Files.writeString(cache.client(),"invalid");
        assertThrows(IOException.class,cache::prepare);
        try (var files = Files.list(dir.resolve("test data/item-icon-cache"))) {
            assertEquals(0,files.count());
        }
    }

    @Test
    void missingSharedArchiveIsRenderedFromBlueMapOnly(@TempDir Path dir) throws Exception {
        var blueMap = Files.createDirectory(dir.resolve("BlueMap"));
        client(blueMap);
        var privateFolder = Files.createDirectory(dir.resolve("BlueMapSignMarkers"));
        var cache = new IconCache(privateFolder, blueMap, "26.3");
        var shared = cache.prepare();
        assertEquals(blueMap.resolve("test data/item-icon-cache"), shared.getParent());
        var other = Files.move(shared, Files.createDirectory(privateFolder.resolve("cache")).resolve(shared.getFileName()));
        try (var archive = FileSystems.newFileSystem(other)) {
            Files.writeString(archive.getPath("/private.txt"), "private");
        }
        byte[] original = Files.readAllBytes(other);
        assertEquals(shared, cache.prepare());
        try (var archive = FileSystems.newFileSystem(shared)) {
            assertTrue(Files.exists(archive.getPath("/carrot.png")));
            assertFalse(Files.exists(archive.getPath("/private.txt")));
        }
        assertArrayEquals(original, Files.readAllBytes(other));
        Files.setLastModifiedTime(shared, FileTime.fromMillis(100000));
        var stamp = Files.getLastModifiedTime(shared);
        assertEquals(shared, cache.prepare());
        assertEquals(stamp, Files.getLastModifiedTime(shared));
    }
}
