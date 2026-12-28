package com.tpwalke2.bluemapsignmarkers.core.signs;

import com.tpwalke2.bluemapsignmarkers.config.ConfigManager;
import com.tpwalke2.bluemapsignmarkers.config.ConfigProvider;
import com.tpwalke2.bluemapsignmarkers.core.markers.MarkerGroup;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SignDisplayTest {
    private final SignLinesParser parser = new SignLinesParser(
            List.of(MarkerGroup.DEFAULT_POI_GROUP), true, true, List.of("Reserved"));
    private static final String PIN = "[Pin:Parking]";

    private List<String> display(boolean external, boolean center, String... lines) {
        List<Component> source = Arrays.stream(lines).<Component>map(Component::text).toList();
        var result = SignDisplay.layout(source, parser.parse(lines), external, center, "pink_harness"::equals);
        assertEquals(Arrays.asList(lines), source.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList());
        return result == null ? null : result.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
    }

    @Test void parkingAndOptionalCentering() {
        String[] sign = {PIN, ":pink_harness:", "Get in, close trap", "& fence gate"};
        assertEquals(List.of("", sign[2], sign[3], ""), display(false, true, sign));
        assertEquals(List.of("", "", sign[2], sign[3]), display(false, false, sign));
        assertEquals(List.of("", "Barn", "", ""), display(false, true, PIN, "", "Barn", ""));
        assertEquals(List.of("A","B","C",""), display(false, true, PIN,"A","B","C"));
        assertEquals(List.of("A","","C",""), display(false, true, PIN,"A","","C"));
        assertEquals(List.of("","","",""), display(false, true, PIN,":pink_harness:","",""));
    }

    @Test void iconRecognitionAndNonPins() {
        assertEquals(List.of("", "Barn", ":unknown:", ""), display(false,true,PIN,"Barn:PINK_HARNESS:",":unknown:",""));
        for (String tag : List.of("[Line:Rail]", "[Area:Park]", "[Volume:Mine]"))
            assertEquals(List.of("",":pink_harness:","",""),display(false,true,tag,":pink_harness:","",""));
        assertEquals(List.of("", "Barn", "", ""),display(false,true,"","[poi] Barn","",""));
        assertNull(display(false,true,"Price",":pink_harness:","[poi]",""));
        assertNull(display(false,true,"[Pin:Reserved]","Market","",""));
        assertNull(display(false,true,"[Line:Rail]","","",""));
    }

    @Test void externalTagsOnlyHideTheHeader() {
        assertNull(display(false,true,"[Base]","Barn","",""));
        assertEquals(List.of("", "Barn", ":pink_harness:", ""),display(true,true,"[Base]","Barn",":pink_harness:",""));
    }

    @Test void preserveFormatting() {
        var name = Component.text("Barn", NamedTextColor.RED);
        var view = SignDisplay.layout(List.of(Component.text(PIN), Component.empty(), name, Component.empty()),
                parser.parse(new String[]{PIN,"","Barn",""}), false, true, id -> false);
        assertEquals(name, view.get(1));
    }

    @Test void onlyMarkedFaceIsWrittenAndSnapshotNeverSaved() {
        var ordinary = List.<Component>of(Component.text("Hello"), Component.empty(), Component.empty(), Component.empty());
        var marked = new ArrayList<Component>(List.of(Component.text(PIN), Component.text(":pink_harness:"),
                Component.text("Parking"), Component.empty()));
        var sign = (org.bukkit.block.Sign) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Sign.class}, (instance, method, args) -> {
                    if (!method.getName().equals("getSide")) throw new AssertionError(method);
                    var lines = args[0] == org.bukkit.block.sign.Side.FRONT ? ordinary : marked;
                    return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                            new Class<?>[]{org.bukkit.block.sign.SignSide.class}, (face, call, params) -> {
                                if (call.getName().equals("lines")) return List.copyOf(lines);
                                if (call.getName().equals("line") && params.length == 2) {
                                    lines.set((int) params[0], (Component) params[1]);
                                    return null;
                                }
                                throw new AssertionError(call);
                            });
                });
        assertTrue(SignDisplay.render(sign, parser::parse, raw -> false, true, id -> true));
        assertEquals(List.of(Component.empty(), Component.text("Parking"), Component.empty(), Component.empty()), marked);
        assertFalse(SignDisplay.render(sign, parser::parse, raw -> false, true, id -> true));
    }

    @Test void configuration(@TempDir Path dir) throws Exception {
        ConfigProvider.setDataFolder(dir);
        var file = dir.resolve("BMSM-Core.json");
        ConfigManager.reload();
        assertTrue(ConfigManager.get().hideMarkerMetadata());
        assertTrue(com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                .get("hideMarkerMetadata").getAsBoolean());
        Files.writeString(file, "{}");
        ConfigManager.reload();
        assertTrue(ConfigManager.get().hideMarkerMetadata());
        assertTrue(ConfigManager.get().centerVisibleText());
        for (var json : List.of("{\"hideMarkerMetadata\":false}", """
                {"hideMarkerMetadata":"true","centerVisibleText":1,"displayOnlyTags":false}
                """)) {
            Files.writeString(file, json);
            ConfigManager.reload();
            assertFalse(ConfigManager.get().hideMarkerMetadata());
            assertTrue(ConfigManager.get().centerVisibleText());
            assertTrue(ConfigManager.get().displayOnlyTags().isEmpty());
        }
        Files.writeString(file, """
                {"hideMarkerMetadata":true,"centerVisibleText":false,"displayOnlyTags":["[Base]","",true,null]}
                """);
        ConfigManager.reload();
        assertTrue(ConfigManager.get().hideMarkerMetadata());
        assertFalse(ConfigManager.get().centerVisibleText());
        assertEquals(List.of("[Base]"),ConfigManager.get().displayOnlyTags());
    }
}
